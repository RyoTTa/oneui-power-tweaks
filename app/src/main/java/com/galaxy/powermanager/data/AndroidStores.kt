package com.galaxy.powermanager.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** SharedPreferences-backed [KeyValueStore]. Writes are committed synchronously. */
class SharedPrefsKeyValueStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String?) = prefs.edit(commit = true) { putString(key, value) }
    override fun remove(key: String) = prefs.edit(commit = true) { remove(key) }
    override fun contains(key: String): Boolean = prefs.contains(key)
}

/**
 * App-level preferences. These never decide what the UI shows as the current setting
 * state; the UI always reads Settings.Global.
 */
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)

    var autoApplyOnBoot: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BOOT, false)
        set(value) = prefs.edit { putBoolean(KEY_AUTO_BOOT, value) }

    /** The profile the user last chose; used only for Auto Apply on Boot. */
    var lastProfile: PowerProfile
        get() = PowerProfile.fromName(prefs.getString(KEY_LAST_PROFILE, null)) ?: PowerProfile.ORIGINAL
        set(value) = prefs.edit { putString(KEY_LAST_PROFILE, value.name) }

    fun customTargets(): Map<ManagedSetting, Boolean> =
        ManagedSetting.entries.associateWith { prefs.getBoolean(KEY_CUSTOM_PREFIX + it.key, false) }

    fun setCustomTargets(targets: Map<ManagedSetting, Boolean>) = prefs.edit {
        targets.forEach { (s, enabled) -> putBoolean(KEY_CUSTOM_PREFIX + s.key, enabled) }
    }

    private companion object {
        const val KEY_AUTO_BOOT = "auto_apply_on_boot"
        const val KEY_LAST_PROFILE = "last_profile"
        const val KEY_CUSTOM_PREFIX = "custom_target."
    }
}

/** Single place that wires the repository for activities, the tile and the boot receiver. */
object AppGraph {
    fun backupStore(context: Context) = SettingsBackupStore(
        SharedPrefsKeyValueStore(
            context.applicationContext.getSharedPreferences("settings_backup", Context.MODE_PRIVATE)
        )
    )

    fun repository(context: Context): SettingsRepository {
        val app = context.applicationContext
        return SettingsRepository(
            access = GlobalSettingsAccess(app),
            backups = backupStore(app),
            log = { DebugLog.add(app, it) },
        )
    }
}
