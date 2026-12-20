package com.jarvis.assistant.wakeword

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Source of local 16 kHz mono PCM frames kept strictly in memory on-device.
 */
interface AudioFramePipeline {
    fun start(
        sampleRateHz: Int,
        frameLengthSamples: Int,
        onFrame: (ShortArray) -> Unit,
        onError: (String) -> Unit,
    )

    fun stop()
}

/**
 * Android [AudioRecord] implementation capturing local PCM frames for wake-word detection.
 * Raw audio buffers are overwritten in place and never persisted or uploaded.
 */
class AndroidAudioFramePipeline(
    private val scope: CoroutineScope,
) : AudioFramePipeline {
    private var captureJob: Job? = null

    @SuppressLint("MissingPermission")
    override fun start(
        sampleRateHz: Int,
        frameLengthSamples: Int,
        onFrame: (ShortArray) -> Unit,
        onError: (String) -> Unit,
    ) {
        stop()
        captureJob = scope.launch(Dispatchers.IO) {
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRateHz,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuffer <= 0) {
                onError("AudioRecord unavailable on this device configuration.")
                return@launch
            }
            val bufferSize = maxOf(minBuffer, frameLengthSamples * 2 * 4)
            var record: AudioRecord? = null
            try {
                record = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRateHz,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
                if (record.state != AudioRecord.STATE_INITIALIZED) {
                    onError("Microphone initialization failed (check RECORD_AUDIO permission or mic availability).")
                    return@launch
                }
                record.startRecording()
                val frame = ShortArray(frameLengthSamples)
                while (currentCoroutineContext().isActive) {
                    val read = record.read(frame, 0, frame.size)
                    if (read == frame.size) {
                        onFrame(frame)
                    } else if (read < 0) {
                        onError("AudioRecord read error ($read).")
                        break
                    }
                }
            } catch (se: SecurityException) {
                onError("Microphone permission denied: ${se.message ?: "RECORD_AUDIO required."}")
            } catch (e: Exception) {
                onError("Local audio capture stopped: ${e.message ?: "unknown error."}")
            } finally {
                try {
                    record?.stop()
                } catch (_: Exception) {
                }
                record?.release()
            }
        }
    }

    override fun stop() {
        captureJob?.cancel()
        captureJob = null
    }
}
