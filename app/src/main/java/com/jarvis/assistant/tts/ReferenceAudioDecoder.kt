package com.jarvis.assistant.tts

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteOrder
import kotlin.math.roundToInt

data class DecodedReferenceAudio(
    val samples: FloatArray,
    val sampleRate: Int,
)

/**
 * Pure-Android audio decoder using `MediaExtractor` + `MediaCodec` to convert the
 * JarvisLuxTTS reference clip (`sample.mp3` or any imported `.mp3`/`.wav`) into a
 * normalized mono `FloatArray` at 24 kHz for ZipVoice zero-shot voice cloning.
 */
object ReferenceAudioDecoder {
    const val TARGET_SAMPLE_RATE = 24_000
    private const val MAX_DURATION_SECONDS = 10f

    fun decodeToMono24k(file: File): DecodedReferenceAudio {
        require(file.exists() && file.length() > 0L) { "Reference audio file missing: ${file.name}" }
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val trackFormat = extractor.getTrackFormat(i)
                val mime = trackFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = trackFormat
                    break
                }
            }
            require(audioTrackIndex >= 0 && format != null) { "No audio track found in ${file.name}" }
            extractor.selectTrack(audioTrackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sourceSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val sourceChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                val monoChunks = ArrayList<FloatArray>()
                var totalMonoSamples = 0
                val maxSourceSamples = (sourceSampleRate * MAX_DURATION_SECONDS).roundToInt()

                val info = MediaCodec.BufferInfo()
                var sawInputEos = false
                var sawOutputEos = false
                var outputChannels = sourceChannels
                var outputSampleRate = sourceSampleRate
                var outputPcmFloat = false

                while (!sawOutputEos && totalMonoSamples < maxSourceSamples) {
                    if (!sawInputEos) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                sawInputEos = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            outputChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                            outputSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                            outputPcmFloat = if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                                outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT
                            } else {
                                false
                            }
                        }

                        outIdx >= 0 -> {
                            if (info.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)!!
                                outBuf.position(info.offset)
                                outBuf.limit(info.offset + info.size)
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)

                                val mono = if (outputPcmFloat) {
                                    val totalFloats = info.size / 4
                                    val frames = totalFloats / outputChannels.coerceAtLeast(1)
                                    val floats = FloatArray(frames)
                                    val fb = outBuf.asFloatBuffer()
                                    for (f in 0 until frames) {
                                        var sum = 0f
                                        for (c in 0 until outputChannels) {
                                            sum += fb.get(f * outputChannels + c)
                                        }
                                        floats[f] = (sum / outputChannels).coerceIn(-1f, 1f)
                                    }
                                    floats
                                } else {
                                    val totalShorts = info.size / 2
                                    val frames = totalShorts / outputChannels.coerceAtLeast(1)
                                    val floats = FloatArray(frames)
                                    val sb = outBuf.asShortBuffer()
                                    for (f in 0 until frames) {
                                        var sum = 0f
                                        for (c in 0 until outputChannels) {
                                            sum += sb.get(f * outputChannels + c) / 32768f
                                        }
                                        floats[f] = (sum / outputChannels).coerceIn(-1f, 1f)
                                    }
                                    floats
                                }
                                monoChunks.add(mono)
                                totalMonoSamples += mono.size
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                                sawOutputEos = true
                            }
                        }
                    }
                }

                val merged = FloatArray(totalMonoSamples)
                var pos = 0
                for (chunk in monoChunks) {
                    chunk.copyInto(merged, pos)
                    pos += chunk.size
                }

                val resampled = resampleLinear(merged, outputSampleRate, TARGET_SAMPLE_RATE)
                return DecodedReferenceAudio(
                    samples = resampled,
                    sampleRate = TARGET_SAMPLE_RATE,
                )
            } finally {
                try {
                    codec.stop()
                } catch (_: Exception) {
                }
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }

    internal fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).roundToInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceAtMost(input.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            out[i] = input[idx0] * (1f - frac) + input[idx1] * frac
        }
        return out
    }
}
