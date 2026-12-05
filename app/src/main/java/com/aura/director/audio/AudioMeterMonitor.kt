package com.aura.director.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Standby VU Meter monitor. Always stopped cleanly BEFORE VideoCapture starts recording
 * so it never conflicts with the hardware microphone during video capture.
 * While recording, CameraX VideoRecordEvent.Status audioStats supplies dB natively.
 */
class AudioMeterMonitor {
    private var audioRecord: AudioRecord? = null
    private var monitorJob: Job? = null

    @SuppressLint("MissingPermission")
    fun start(scope: CoroutineScope, onDbUpdate: (Float) -> Unit) {
        stop()
        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) return

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull() ?: return

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }

        audioRecord = record
        monitorJob = scope.launch(Dispatchers.IO) {
            val buffer = ShortArray(minBuf)
            runCatching { record.startRecording() }.onFailure { return@launch }
            while (isActive) {
                val read = runCatching { record.read(buffer, 0, buffer.size) }.getOrDefault(0)
                if (read > 0) {
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val v = buffer[i].toDouble()
                        sumSq += v * v
                    }
                    val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                    val db = (20.0 * log10(rms / 32767.0)).toFloat().coerceIn(-48f, 0f)
                    onDbUpdate(db)
                }
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
    }
}
