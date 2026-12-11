package com.galaxy.powermanager.data

/** Minimal string key/value persistence, so the backup logic is testable without Android. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
    fun remove(key: String)
    fun contains(key: String): Boolean
}

/**
 * Original value of a setting, captured right before this app changed it for the first time.
 *
 * @property existed false when the setting did not exist (Settings.Global returned null);
 *   restoring then means deleting the setting again.
 * @property originalValue the raw value; always null when [existed] is false.
 */
data class BackupEntry(
    val existed: Boolean,
    val originalValue: String?,
    val capturedAtMillis: Long,
)

/**
 * Stores the first-seen original value per settings key.
 * A backup is written once and never overwritten by later changes.
 */
class SettingsBackupStore(private val kv: KeyValueStore) {

    fun get(setting: ManagedSetting): BackupEntry? {
        val k = setting.key
        if (!kv.contains(existedKey(k))) return null
        val existed = kv.getString(existedKey(k)) == "1"
        return BackupEntry(
            existed = existed,
            originalValue = if (existed) kv.getString(valueKey(k)) else null,
            capturedAtMillis = kv.getString(timeKey(k))?.toLongOrNull() ?: 0L,
        )
    }

    /**
     * Saves [currentValue] as the original value only if no backup exists yet.
     * @return true if a new backup was written, false if one already existed.
     */
    fun saveIfAbsent(setting: ManagedSetting, currentValue: String?, nowMillis: Long): Boolean {
        if (get(setting) != null) return false
        val k = setting.key
        kv.putString(valueKey(k), currentValue)
        kv.putString(timeKey(k), nowMillis.toString())
        // Written last: its presence marks the backup as complete.
        kv.putString(existedKey(k), if (currentValue != null) "1" else "0")
        return true
    }

    /** Forgets the backup (used only by an explicit user action). */
    fun clear(setting: ManagedSetting) {
        val k = setting.key
        kv.remove(existedKey(k))
        kv.remove(valueKey(k))
        kv.remove(timeKey(k))
    }

    private fun existedKey(k: String) = "backup.$k.existed"
    private fun valueKey(k: String) = "backup.$k.value"
    private fun timeKey(k: String) = "backup.$k.time"
}
