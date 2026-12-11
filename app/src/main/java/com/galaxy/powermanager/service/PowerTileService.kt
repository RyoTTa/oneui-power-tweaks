package com.galaxy.powermanager.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.galaxy.powermanager.MainActivity
import com.galaxy.powermanager.R
import com.galaxy.powermanager.data.AppGraph
import com.galaxy.powermanager.data.AppPreferences
import com.galaxy.powermanager.data.PowerProfile

/**
 * Quick Settings tile: switches between Original and Custom Power Saving.
 * Its state is computed from the real Settings.Global values each time the panel opens.
 */
class PowerTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val repo = AppGraph.repository(this)
        if (!repo.hasWritePermission()) {
            openApp(MainActivity.SCREEN_PERMISSION)
            return
        }
        val prefs = AppPreferences(this)
        val current = repo.detectProfile()
        val target = if (current == PowerProfile.CUSTOM_POWER_SAVING) PowerProfile.ORIGINAL else PowerProfile.CUSTOM_POWER_SAVING
        val results = repo.applyProfile(target, prefs.customTargets())
        prefs.lastProfile = target
        val failed = results.count { !it.success }
        if (failed > 0) {
            Toast.makeText(this, getString(R.string.tile_apply_failed, failed), Toast.LENGTH_LONG).show()
        }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val repo = AppGraph.repository(this)
        tile.label = getString(R.string.tile_label)
        if (!repo.hasWritePermission()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = getString(R.string.tile_no_permission)
        } else {
            val profile = repo.detectProfile()
            tile.state = if (profile == PowerProfile.CUSTOM_POWER_SAVING) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = getString(
                when (profile) {
                    PowerProfile.ORIGINAL -> R.string.profile_original
                    PowerProfile.CUSTOM_POWER_SAVING -> R.string.profile_power_saving
                    PowerProfile.CUSTOM -> R.string.profile_custom
                }
            )
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openApp(screen: String) {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_SCREEN, screen)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val launch = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this, 0, intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
        if (isLocked) unlockAndRun { launch() } else launch()
    }
}
