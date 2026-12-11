package com.galaxy.powermanager.data

/**
 * Raw access to Settings.Global. Implemented by [GlobalSettingsAccess] on a device
 * and by fakes in unit tests. Implementations may throw SecurityException.
 */
interface SettingsAccess {
    fun hasWritePermission(): Boolean
    fun read(key: String): String?
    /** Writes the value. Throws if the system rejected the write. */
    fun write(key: String, value: String)
    /** Deletes the setting so that it no longer exists. Returns a description of the method used. */
    fun delete(key: String): String
}

data class SettingSnapshot(
    val setting: ManagedSetting,
    /** Value read from Settings.Global right now; null means "not set". */
    val currentValue: String?,
    /** Non-null when the value could not be read. */
    val readError: String?,
    val backup: BackupEntry?,
) {
    val isEnabled: Boolean get() = readError == null && currentValue == setting.enabledValue

    /** True if the current value equals the backed-up original (or nothing was ever changed). */
    val isAtOriginal: Boolean
        get() = when {
            readError != null -> false
            backup == null -> true
            backup.existed -> currentValue == backup.originalValue
            else -> currentValue == null
        }
}

enum class Action { ENABLE, RESTORE }

enum class Failure {
    NO_PERMISSION,
    SECURITY_EXCEPTION,
    WRITE_REJECTED,
    /** Write call returned, but reading back gave a different value. */
    VERIFY_MISMATCH,
    READ_FAILED,
}

enum class Note {
    ALREADY_ENABLED,
    ALREADY_ORIGINAL,
    /** Nothing was ever changed by this app, so there is nothing to restore. */
    NO_BACKUP,
    /** The original value is itself the "enabled" value, so restoring keeps it enabled. */
    ORIGINAL_EQUALS_ENABLED,
    /** The setting did not exist originally and was deleted again. */
    DELETED,
}

data class OperationResult(
    val setting: ManagedSetting,
    val action: Action,
    val success: Boolean,
    val expectedValue: String?,
    val actualValue: String?,
    val failure: Failure? = null,
    val note: Note? = null,
    val detail: String? = null,
)

/**
 * All logic for reading, changing, verifying and restoring the managed settings.
 *
 * "Success" here means the value stored in Settings.Global was verified by reading it back.
 * It does NOT prove that the firmware changed hardware behaviour.
 */
class SettingsRepository(
    private val access: SettingsAccess,
    private val backups: SettingsBackupStore,
    private val log: (String) -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
) {

    fun hasWritePermission(): Boolean = access.hasWritePermission()

    fun snapshot(setting: ManagedSetting): SettingSnapshot {
        val backup = backups.get(setting)
        return try {
            SettingSnapshot(setting, access.read(setting.key), null, backup)
        } catch (e: Exception) {
            SettingSnapshot(setting, null, e.describe(), backup)
        }
    }

    fun snapshots(): List<SettingSnapshot> = ManagedSetting.entries.map(::snapshot)

    fun detectProfile(snapshots: List<SettingSnapshot> = snapshots()): PowerProfile = when {
        snapshots.all { it.isAtOriginal } -> PowerProfile.ORIGINAL
        snapshots.all { it.isEnabled } -> PowerProfile.CUSTOM_POWER_SAVING
        else -> PowerProfile.CUSTOM
    }

    /** Writes the enabled value, backing up the original value first (once). */
    fun enable(setting: ManagedSetting): OperationResult {
        val target = setting.enabledValue
        if (!access.hasWritePermission()) {
            return fail(setting, Action.ENABLE, target, null, Failure.NO_PERMISSION)
        }
        val current = try {
            access.read(setting.key)
        } catch (e: Exception) {
            return fail(setting, Action.ENABLE, target, null, e.toFailure(Failure.READ_FAILED), e.describe())
        }
        if (backups.saveIfAbsent(setting, current, clock())) {
            log("Backup ${setting.key}: ${current ?: "<not set>"}")
        }
        if (current == target) {
            return OperationResult(setting, Action.ENABLE, true, target, current, note = Note.ALREADY_ENABLED)
        }
        return writeAndVerify(setting, Action.ENABLE, target)
    }

    /**
     * Restores the backed-up original value, or deletes the setting if it did not exist.
     * The backup itself is kept, so it is never replaced by a later value.
     */
    fun restore(setting: ManagedSetting): OperationResult {
        if (!access.hasWritePermission()) {
            return fail(setting, Action.RESTORE, null, null, Failure.NO_PERMISSION)
        }
        val current = try {
            access.read(setting.key)
        } catch (e: Exception) {
            return fail(setting, Action.RESTORE, null, null, e.toFailure(Failure.READ_FAILED), e.describe())
        }
        val backup = backups.get(setting)
            ?: return OperationResult(setting, Action.RESTORE, true, current, current, note = Note.NO_BACKUP)

        val equalsEnabledNote =
            if (backup.existed && backup.originalValue == setting.enabledValue) Note.ORIGINAL_EQUALS_ENABLED else null

        if (!backup.existed) {
            if (current == null) {
                return OperationResult(setting, Action.RESTORE, true, null, null, note = Note.ALREADY_ORIGINAL)
            }
            return try {
                val method = access.delete(setting.key)
                val after = access.read(setting.key)
                if (after == null) {
                    log("Deleted ${setting.key} via $method")
                    OperationResult(setting, Action.RESTORE, true, null, null, note = Note.DELETED, detail = method)
                } else {
                    fail(setting, Action.RESTORE, null, after, Failure.VERIFY_MISMATCH, method)
                }
            } catch (e: Exception) {
                fail(setting, Action.RESTORE, null, null, e.toFailure(Failure.WRITE_REJECTED), e.describe())
            }
        }

        val original = backup.originalValue!!
        if (current == original) {
            return OperationResult(
                setting, Action.RESTORE, true, original, current,
                note = equalsEnabledNote ?: Note.ALREADY_ORIGINAL,
            )
        }
        return writeAndVerify(setting, Action.RESTORE, original).let {
            if (it.success && equalsEnabledNote != null) it.copy(note = equalsEnabledNote) else it
        }
    }

    /** true = enable, false = restore original. Each setting is processed independently. */
    fun applyTargets(targets: Map<ManagedSetting, Boolean>): List<OperationResult> =
        targets.map { (setting, enabled) -> if (enabled) enable(setting) else restore(setting) }

    fun applyProfile(profile: PowerProfile, customTargets: Map<ManagedSetting, Boolean>): List<OperationResult> =
        when (profile) {
            PowerProfile.ORIGINAL -> applyTargets(PowerProfile.ORIGINAL_TARGETS)
            PowerProfile.CUSTOM_POWER_SAVING -> applyTargets(PowerProfile.POWER_SAVING_TARGETS)
            PowerProfile.CUSTOM -> applyTargets(customTargets)
        }

    fun restoreAll(): List<OperationResult> = applyTargets(PowerProfile.ORIGINAL_TARGETS)

    fun forgetBackup(setting: ManagedSetting) {
        backups.clear(setting)
        log("Backup cleared for ${setting.key}")
    }

    private fun writeAndVerify(setting: ManagedSetting, action: Action, value: String): OperationResult {
        // Defence in depth: only allow-listed keys can ever be written.
        require(setting.key in ManagedSetting.allowedKeys)
        return try {
            access.write(setting.key, value)
            val after = access.read(setting.key)
            if (after == value) {
                log("${action.name} ${setting.key} = $value (verified)")
                OperationResult(setting, action, true, value, after)
            } else {
                fail(setting, action, value, after, Failure.VERIFY_MISMATCH)
            }
        } catch (e: Exception) {
            fail(setting, action, value, null, e.toFailure(Failure.WRITE_REJECTED), e.describe())
        }
    }

    private fun fail(
        setting: ManagedSetting,
        action: Action,
        expected: String?,
        actual: String?,
        failure: Failure,
        detail: String? = null,
    ): OperationResult {
        log("FAILED ${action.name} ${setting.key}: $failure${detail?.let { " ($it)" } ?: ""}")
        return OperationResult(setting, action, false, expected, actual, failure = failure, detail = detail)
    }

    private fun Exception.toFailure(default: Failure) =
        if (this is SecurityException) Failure.SECURITY_EXCEPTION else default

    private fun Exception.describe() = "${javaClass.simpleName}: ${message ?: ""}".trim()
}
