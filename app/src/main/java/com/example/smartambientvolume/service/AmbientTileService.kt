package com.example.smartambientvolume.service

import android.Manifest
import android.content.pm.PackageManager
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat

class AmbientTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile(AmbientState.state.value.isRunning)
    }

    override fun onClick() {
        super.onClick()
        val nextRunning = !AmbientState.state.value.isRunning
        if (nextRunning) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                updateTile(false)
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
