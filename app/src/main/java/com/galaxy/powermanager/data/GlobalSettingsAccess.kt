package com.galaxy.powermanager.data

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings

/** [SettingsAccess] backed by the public Settings.Global API. No shell process is used. */
class GlobalSettingsAccess(context: Context) : SettingsAccess {
    private val appContext = context.applicationContext
    private val resolver: ContentResolver = appContext.contentResolver

    override fun hasWritePermission(): Boolean =
        appContext.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) ==
            PackageManager.PERMISSION_GRANTED

    override fun read(key: String): String? {
        checkAllowed(key)
        return Settings.Global.getString(resolver, key)
    }

    override fun write(key: String, value: String) {
        checkAllowed(key)
        if (!Settings.Global.putString(resolver, key, value)) {
            throw IllegalStateException("Settings.Global.putString returned false")
        }
    }

    /**
     * There is no public API to delete a Settings.Global row. We try, in order:
     * 1. SettingsProvider "DELETE_global" call (same path as `adb shell settings delete global`)
     * 2. ContentResolver.delete on the setting URI
     * 3. putString(null) as the last resort (row may remain with a null value; reads return null)
     * SecurityException is always propagated to the caller.
     */
    override fun delete(key: String): String {
        checkAllowed(key)
        try {
            resolver.call(Settings.Global.CONTENT_URI, CALL_METHOD_DELETE_GLOBAL, key, Bundle())
            if (Settings.Global.getString(resolver, key) == null) return "call($CALL_METHOD_DELETE_GLOBAL)"
        } catch (e: SecurityException) {
            throw e
        } catch (_: Exception) {
            // Fall through to the next method.
        }
        try {
            val rows = resolver.delete(Settings.Global.getUriFor(key), null, null)
            if (rows > 0 && Settings.Global.getString(resolver, key) == null) return "ContentResolver.delete"
        } catch (e: SecurityException) {
            throw e
        } catch (_: Exception) {
            // Fall through.
        }
        if (!Settings.Global.putString(resolver, key, null)) {
            throw IllegalStateException("Could not delete $key")
        }
        return "putString(null)"
    }

    private fun checkAllowed(key: String) {
        require(key in ManagedSetting.allowedKeys) { "Key not allowed: $key" }
    }

    companion object {
        /** Value of the hidden constant Settings.CALL_METHOD_DELETE_GLOBAL. */
        private const val CALL_METHOD_DELETE_GLOBAL = "DELETE_global"
    }
}
