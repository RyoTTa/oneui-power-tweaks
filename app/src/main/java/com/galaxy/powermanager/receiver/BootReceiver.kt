package com.galaxy.powermanager.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.galaxy.powermanager.data.AppGraph
import com.galaxy.powermanager.data.AppPreferences
import com.galaxy.powermanager.data.DebugLog
import com.galaxy.powermanager.data.PowerProfile

/**
 * Runs once per boot. It always records (locally) whether the permission and the
 * setting values survived the reboot, and re-applies the last profile only when the
 * user enabled "Auto Apply on Boot". No service is started and nothing keeps running.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val repo = AppGraph.repository(context)
        val prefs = AppPreferences(context)

        val permission = repo.hasWritePermission()
        val values = repo.snapshots().joinToString { "${it.setting.key}=${it.currentValue ?: "<not set>"}" }
        DebugLog.add(context, "Boot: permission=$permission, $values")

        if (!prefs.autoApplyOnBoot) return
        if (!permission) {
            DebugLog.add(context, "Boot: auto apply skipped, WRITE_SECURE_SETTINGS missing")
            return
        }
        val profile = prefs.lastProfile
        if (profile == PowerProfile.ORIGINAL) {
            DebugLog.add(context, "Boot: last profile is Original, nothing to apply")
            return
        }
        val results = repo.applyProfile(profile, prefs.customTargets())
        val failed = results.count { !it.success }
        DebugLog.add(context, "Boot: applied $profile, ${results.size - failed} ok, $failed failed")
    }
}
