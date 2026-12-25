package com.example.smartambientvolume.service

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import com.example.smartambientvolume.MainActivity

class AmbientTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile(AmbientState.state.value.isRunning)
    }

    override fun onClick() {
        super.onClick()
        val nextRunning = !AmbientState.state.value.isRunning
        if (nextRunning) {
            val hasMicrophonePermission = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
            val hasNotificationPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            if (!hasMicrophonePermission || !hasNotificationPermission) {
                updateTile(false)
                val intent = Intent(this, MainActivity::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val openApp = PendingIntent.getActivity(
                        this,
                        0,
                        intent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                    startActivityAndCollapse(openApp)
                } else {
                    startActivityAndCollapse(intent)
                }
                return
            }
            AmbientVolumeService.start(this)
        } else {
            AmbientVolumeService.stop(this)
        }
        updateTile(nextRunning)
    }

    private fun updateTile(running: Boolean) {
        qsTile?.apply {
            state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Volume Ambient"
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                subtitle = if (running) "เปิด" else "ปิด"
            }
            updateTile()
        }
    }
}
