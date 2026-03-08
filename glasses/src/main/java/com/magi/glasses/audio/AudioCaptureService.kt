package com.magi.glasses.audio

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Captures microphone audio at 16kHz mono PCM16.
 * Produces base64-encoded chunks (~100ms each, ~3.2KB raw).
 * Not an Android Service — helper class used while foreground service holds WakeLock.
 */
class AudioCaptureService(
    private val context: android.content.Context,
    private val scope: CoroutineScope,
) {
    companion object {
        const val SAMPLE_RATE = 16000
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        const val CHUNK_DURATION_MS = 100
        // 16kHz * 2 bytes/sample * 0.1s = 3200 bytes per chunk
        val CHUNK_SIZE = SAMPLE_RATE * 2 * CHUNK_DURATION_MS / 1000
    }

    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null
    private var chunkSeq = 0

    var onChunk: ((base64Data: String, seq: Int) -> Unit)? = null

    fun start(): Boolean {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val minBufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
        val bufferSize = maxOf(minBufferSize, CHUNK_SIZE * 4)

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize,
            )
        } catch (e: SecurityException) {
            return false
        }

        if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
            audioRecord?.release()
            audioRecord = null
            return false
        }

        chunkSeq = 0
        audioRecord?.startRecording()

        captureJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(CHUNK_SIZE)
            while (isActive) {
                val bytesRead = audioRecord?.read(buffer, 0, CHUNK_SIZE) ?: break
                if (bytesRead > 0) {
                    val data = if (bytesRead == CHUNK_SIZE) buffer else buffer.copyOf(bytesRead)
                    val base64 = Base64.encodeToString(data, Base64.NO_WRAP)
                    onChunk?.invoke(base64, ++chunkSeq)
                }
            }
        }

        return true
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        try {
            audioRecord?.stop()
        } catch (_: Exception) {}
        audioRecord?.release()
        audioRecord = null
    }

    val isRecording: Boolean
        get() = captureJob?.isActive == true
}
