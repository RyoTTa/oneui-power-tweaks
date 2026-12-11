package com.galaxy.powermanager.permission

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object PermissionManager {
    const val PERMISSION = Manifest.permission.WRITE_SECURE_SETTINGS

    fun hasWriteSecureSettings(context: Context): Boolean =
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** The exact command a user runs from a PC (Method A). */
    fun adbGrantCommand(context: Context): String =
        "adb shell pm grant ${context.packageName} $PERMISSION"

    fun adbVerifyCommands(): List<String> = listOf(
        "adb shell settings get global restricted_device_performance",
        "adb shell settings get global low_power_back_data_off",
    )
}

/** Device information shown on the Advanced screen. */
data class DeviceInfo(
    val model: String,
    val manufacturer: String,
    val androidVersion: String,
    val sdkInt: Int,
    val oneUiVersion: String?,
) {
    val isSamsung: Boolean get() = manufacturer.equals("samsung", ignoreCase = true)

    companion object {
        fun current(): DeviceInfo = DeviceInfo(
            model = Build.MODEL,
            manufacturer = Build.MANUFACTURER,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            oneUiVersion = readOneUiVersion(),
        )

        /**
         * Samsung exposes the One UI version as Build.VERSION.SEM_PLATFORM_INT
         * (e.g. 150100 -> One UI 6.1) on most firmware. Not part of the public SDK,
         * so null is returned when it is not available.
         */
        private fun readOneUiVersion(): String? = try {
            val field = Build.VERSION::class.java.getDeclaredField("SEM_PLATFORM_INT")
            val sem = field.getInt(null)
            val v = sem - 90000
            if (v <= 0) null else "${v / 10000}.${(v % 10000) / 100}"
        } catch (_: Throwable) {
            null
        }
    }
}
