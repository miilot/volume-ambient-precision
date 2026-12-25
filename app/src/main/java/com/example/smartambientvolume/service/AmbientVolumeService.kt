package com.example.smartambientvolume.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.smartambientvolume.MainActivity
import com.example.smartambientvolume.audio.AmbientMeter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AmbientVolumeService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val meter = AmbientMeter()
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private var meterJob: Job? = null
    private var smoothedDbFs: Double? = null
    private var lastVolumeChangeAt = 0L

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) = refreshRoute()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) = refreshRoute()
    }

    private val playbackCallback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
            refreshPlayback(configs)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
        audioManager.registerAudioPlaybackCallback(playbackCallback, null)
        refreshRoute()
        refreshPlayback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SET_AMBIENT_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_MODE)
                AmbientMode.entries.firstOrNull { it.name == modeName }?.let { mode ->
                    AmbientState.update { it.copy(ambientMode = mode) }
                }
            }
            ACTION_SET_CONTENT_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_MODE)
                ContentMode.entries.firstOrNull { it.name == modeName }?.let { mode ->
                    AmbientState.update { it.copy(contentMode = mode) }
                }
            }
            else -> startMonitoring()
        }
        return START_STICKY
    }

    private fun startMonitoring() {
        startAsForeground()
        if (meterJob?.isActive == true) return
        if (!meter.start()) {
            AmbientState.update { it.copy(isRunning = false, status = "ไมโครโฟนใช้ไม่ได้") }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        AmbientState.update {
            it.copy(
                isRunning = true,
                currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC),
                maxVolume = maxVolume,
                status = "กำลังทำงาน"
            )
        }

        meterJob = serviceScope.launch {
            while (isActive) {
                val rawDbFs = meter.readDbFs()
                if (rawDbFs != null) {
                    val smoothed = smoothedDbFs?.let { previous ->
                        previous + 0.22 * (rawDbFs - previous)
                    } ?: rawDbFs
                    smoothedDbFs = smoothed
                    AmbientState.update { it.copy(ambientDbFs = smoothed) }
                    applyAutomaticVolume(smoothed)
                    updateNotification()
                }
                delay(300L)
            }
        }
    }

    private fun applyAutomaticVolume(ambientDbFs: Double) {
        val state = AmbientState.state.value
        if (!state.isSpeakerRoute || !state.isPlaybackActive) return

        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        val base = ((ambientDbFs + 80.0) / 60.0).coerceIn(0.0, 1.0)
        val baseIndex = min + (base * (max - min)).roundToInt()
        val contentOffset = state.contentMode.offsetSteps
        val modeOffset = state.ambientMode.offsetSteps
        val cap = if (state.ambientMode == AmbientMode.SAFE) {
            min + ((max - min) * 0.6).roundToInt()
        } else {
            max
        }
        val target = (baseIndex + contentOffset + modeOffset).coerceIn(min, cap)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val now = SystemClock.elapsedRealtime()

        if (kotlin.math.abs(target - current) >= 2 && now - lastVolumeChangeAt >= 3_500L) {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            lastVolumeChangeAt = now
            AmbientState.update { it.copy(currentVolume = target) }
        } else {
            AmbientState.update { it.copy(currentVolume = current) }
        }
    }

    private fun refreshRoute() {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val externalRoute = outputs.any { device ->
            device.type in setOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLE_HEADSET
            )
        }
        AmbientState.update {
            it.copy(isSpeakerRoute = !externalRoute, status = when {
                externalRoute -> "หยุดควบคุม: หูฟังภายนอก"
                it.isPlaybackActive -> "กำลังควบคุมเสียงสื่อที่ลำโพง"
                else -> "รอเสียงสื่อ"
            })
        }
    }

    private fun refreshPlayback(
        configs: List<AudioPlaybackConfiguration> = audioManager.activePlaybackConfigurations
    ) {
        val active = configs.any { config ->
            val usage = config.audioAttributes.usage
            val supported = usage == AudioAttributes.USAGE_MEDIA ||
                usage == AudioAttributes.USAGE_GAME ||
                usage == AudioAttributes.USAGE_ASSISTANT
            val playbackActive = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                true
            } else {
                runCatching {
                    val method = config.javaClass.getMethod("isActive")
                    method.invoke(config) as? Boolean == true
                }.getOrElse { true }
            }
            supported && playbackActive
        }
        AmbientState.update {
            it.copy(
                isPlaybackActive = active,
                status = when {
                    !it.isSpeakerRoute -> "หยุดควบคุม: หูฟังภายนอก"
                    active -> "กำลังควบคุมเสียงสื่อที่ลำโพง"
                    else -> "รอเสียงสื่อ"
                }
            )
        }
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(com.example.smartambientvolume.R.string.notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
            .setContentTitle(getString(com.example.smartambientvolume.R.string.notification_title))
            .setContentText(AmbientState.state.value.status)
            .setContentIntent(openApp)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification())
    }

    private fun stopMonitoring() {
        meterJob?.cancel()
        meterJob = null
        meter.stop()
        smoothedDbFs = null
        AmbientState.update { it.copy(isRunning = false, status = "หยุดอยู่") }
    }

    override fun onDestroy() {
        stopMonitoring()
        audioManager.unregisterAudioPlaybackCallback(playbackCallback)
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val CHANNEL_ID = "volume_ambient_channel"
        const val NOTIFICATION_ID = 101
        const val ACTION_START = "com.example.smartambientvolume.START"
        const val ACTION_STOP = "com.example.smartambientvolume.STOP"
        const val ACTION_SET_AMBIENT_MODE = "com.example.smartambientvolume.SET_AMBIENT"
        const val ACTION_SET_CONTENT_MODE = "com.example.smartambientvolume.SET_CONTENT"
        const val EXTRA_MODE = "mode"

        fun start(context: Context) {
            val intent = Intent(context, AmbientVolumeService::class.java).setAction(ACTION_START)
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, AmbientVolumeService::class.java).setAction(ACTION_STOP)
            )
        }

        fun setAmbientMode(context: Context, mode: AmbientMode) {
            AmbientState.update { it.copy(ambientMode = mode) }
            if (AmbientState.state.value.isRunning) {
                context.startService(
                    Intent(context, AmbientVolumeService::class.java)
                        .setAction(ACTION_SET_AMBIENT_MODE)
                        .putExtra(EXTRA_MODE, mode.name)
                )
            }
        }

        fun setContentMode(context: Context, mode: ContentMode) {
            AmbientState.update { it.copy(contentMode = mode) }
            if (AmbientState.state.value.isRunning) {
                context.startService(
                    Intent(context, AmbientVolumeService::class.java)
                        .setAction(ACTION_SET_CONTENT_MODE)
                        .putExtra(EXTRA_MODE, mode.name)
                )
            }
        }
    }
}
