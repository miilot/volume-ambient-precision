package com.example.smartambientvolume.audio

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.log10
import kotlin.math.sqrt

class AmbientMeter {
    private var recorder: AudioRecord? = null

    fun start(): Boolean {
        val sampleRate = 16_000
        val minimumBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minimumBytes <= 0) return false

        val created = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minimumBytes * 2, 4096)
        )
        if (created.state != AudioRecord.STATE_INITIALIZED) {
            created.release()
            return false
        }

        created.startRecording()
        recorder = created
        return true
    }

    fun readDbFs(): Double? {
        val activeRecorder = recorder ?: return null
        val samples = ShortArray(2048)
        val count = activeRecorder.read(samples, 0, samples.size)
        if (count <= 0) return null

        var sumSquares = 0.0
        for (index in 0 until count) {
            val sample = samples[index].toDouble()
            sumSquares += sample * sample
        }
        val rms = sqrt(sumSquares / count)
        if (rms <= 1e-6) return -90.0
        return 20.0 * log10(rms / Short.MAX_VALUE.toDouble())
    }

    fun stop() {
        recorder?.let { activeRecorder ->
            if (activeRecorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                try {
                    activeRecorder.stop()
                } catch (_: IllegalStateException) {
                    // The recorder can already be stopped while service teardown races a read.
                }
            }
            activeRecorder.release()
        }
        recorder = null
    }
}
