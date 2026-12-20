package com.jarvis.assistant.ui.onboarding

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.jarvis.assistant.onboarding.VoiceSampleMetrics
import com.jarvis.assistant.wakeword.AcousticSampleAnalyzer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

sealed interface VoiceCaptureResult {
    data class Captured(val metrics: VoiceSampleMetrics) : VoiceCaptureResult
    data class Failed(val message: String) : VoiceCaptureResult
}

/**
 * Captures a single short (~1.5 s) local 16 kHz PCM utterance for wake-word enrollment,
 * analyzes SNR/clipping in memory, and discards raw audio immediately.
 */
object VoiceEnrollmentRecorder {
    private const val SAMPLE_RATE_HZ = 16_000
    private const val CAPTURE_DURATION_MS = 1_500

    @SuppressLint("MissingPermission")
    suspend fun captureSample(
        sampleId: String,
    ): VoiceCaptureResult = withContext(Dispatchers.IO) {
        val totalSamples = (SAMPLE_RATE_HZ * CAPTURE_DURATION_MS) / 1_000
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuf <= 0) {
            return@withContext VoiceCaptureResult.Failed("Microphone unavailable on this device.")
        }

        val bufferSize = maxOf(minBuf, SAMPLE_RATE_HZ)
        val collected = ShortArray(totalSamples)
        var record: AudioRecord? = null
        try {
            record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext VoiceCaptureResult.Failed(
                    "Could not initialize microphone (check RECORD_AUDIO permission).",
                )
            }
            record.startRecording()
            var offset = 0
            while (offset < totalSamples && currentCoroutineContext().isActive) {
                val read = record.read(collected, offset, totalSamples - offset)
                if (read > 0) {
                    offset += read
                } else if (read < 0) {
                    return@withContext VoiceCaptureResult.Failed("AudioRecord read error ($read).")
                }
            }
            val finalPcm = if (offset == totalSamples) collected else collected.copyOf(offset)
            VoiceCaptureResult.Captured(AcousticSampleAnalyzer.analyzeSample(sampleId, finalPcm))
        } catch (se: SecurityException) {
            VoiceCaptureResult.Failed("Microphone permission denied: ${se.message ?: "RECORD_AUDIO required."}")
        } catch (e: Exception) {
            VoiceCaptureResult.Failed(e.message ?: "Voice sample capture failed.")
        } finally {
            try {
                record?.stop()
            } catch (_: Exception) {
            }
            record?.release()
        }
    }
}
