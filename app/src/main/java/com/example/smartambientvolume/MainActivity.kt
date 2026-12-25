package com.example.smartambientvolume

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.smartambientvolume.service.AmbientState
import com.example.smartambientvolume.service.AmbientVolumeService
import com.example.smartambientvolume.service.AmbientMode
import com.example.smartambientvolume.service.ContentMode
import com.example.smartambientvolume.ui.VolumeAmbientScreen

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        if (hasRequiredPermissions()) {
            AmbientVolumeService.start(this)
        } else if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(this, "ต้องอนุญาตไมโครโฟนเพื่อวัดเสียงรอบข้าง", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "ต้องอนุญาตการแจ้งเตือนเพื่อแสดงสถานะการทำงาน", Toast.LENGTH_LONG)
                .show()
        }
    }

    private fun hasRequiredPermissions(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by AmbientState.state.collectAsStateWithLifecycle()
            VolumeAmbientScreen(
                state = state,
                onStart = {
                    val missingPermissions = buildList {
                        if (!hasRequiredPermissions()) {
                            if (ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.RECORD_AUDIO
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                add(Manifest.permission.RECORD_AUDIO)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    this@MainActivity,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                add(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                    if (missingPermissions.isEmpty()) {
                        AmbientVolumeService.start(this)
                    } else {
                        permissionLauncher.launch(missingPermissions.toTypedArray())
                    }
                },
                onStop = { AmbientVolumeService.stop(this) },
                onAmbientMode = { AmbientVolumeService.setAmbientMode(this, it) },
                onContentMode = { AmbientVolumeService.setContentMode(this, it) }
            )
        }
    }
}
