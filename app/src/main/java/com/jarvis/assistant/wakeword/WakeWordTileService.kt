package com.jarvis.assistant.wakeword

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.jarvis.assistant.MainActivity

/**
 * Quick Settings Tile letting the user start/stop always-on wake-word listening
 * directly from the Galaxy Tab S9 Ultra notification shade.
 */
class WakeWordTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val isActive = WakeWordEventBus.status.value.state == WakeWordState.LISTENING ||
            WakeWordEventBus.status.value.state == WakeWordState.PAUSED

        if (isActive) {
            WakeWordForegroundService.stop(this)
        } else {
            val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                WakeWordForegroundService.start(this)
            } else {
                // Route into the app so the user can grant RECORD_AUDIO cleanly.
                val intent = Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val pi = PendingIntent.getActivity(
                        this,
                        209,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                    startActivityAndCollapse(pi)
                } else {
                    @Suppress("DEPRECATION")
                    startActivityAndCollapse(intent)
                }
            }
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val status = WakeWordEventBus.status.value
        tile.state = when (status.state) {
            WakeWordState.LISTENING -> Tile.STATE_ACTIVE
            WakeWordState.PAUSED -> Tile.STATE_INACTIVE
            WakeWordState.STOPPED, WakeWordState.ERROR -> Tile.STATE_INACTIVE
        }
        tile.subtitle = when (status.state) {
            WakeWordState.LISTENING -> "Listening"
            WakeWordState.PAUSED -> "Paused"
            WakeWordState.ERROR -> "Permission / error"
            WakeWordState.STOPPED -> "Off"
        }
        tile.updateTile()
    }
}
