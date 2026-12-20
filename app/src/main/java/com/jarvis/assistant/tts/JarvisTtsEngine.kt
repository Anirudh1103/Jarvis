package com.jarvis.assistant.tts

import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.jarvis.assistant.wakeword.WakeWordEventBus
import com.jarvis.assistant.wakeword.WakeWordForegroundService
import com.jarvis.assistant.wakeword.WakeWordState
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsZipVoiceModelConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tanh

enum class JarvisVoiceVariant(
    val id: String,
    val label: String,
    val description: String,
) {
    LUX_ZIPVOICE(
        id = "jarvis-lux-zipvoice",
        label = "Jarvis Lux (ZipVoice)",
        description = "Flow-matching ZipVoice Distill int8 + Vocos 24 kHz cloning JarvisLuxTTS sample.mp3.",
    ),
    SYSTEM_ANDROID(
        id = "system-android",
        label = "System Voice",
        description = "Android built-in British TTS engine for instant playback or comparison.",
    ),
}

enum class TtsBackendLabel(val display: String) {
    LUX_ZIPVOICE("Jarvis Lux (ZipVoice 24 kHz)"),
    SYSTEM_TTS_FALLBACK("System Voice (Fallback)"),
}

/**
 * User-customizable Jarvis Lux / ZipVoice parameters persisted in SharedPreferences.
 */
data class TtsVoiceSettings(
    val variant: JarvisVoiceVariant = JarvisVoiceVariant.LUX_ZIPVOICE,
    val speed: Float = 0.98f,
    val numSteps: Int = 6,
    val guidanceScale: Float = 2.8f,
    val tShift: Float = 0.90f,
    val silenceScale: Float = 0.22f,
    val outputGain: Float = 0.92f,
    val softLimiterEnabled: Boolean = true,
    val warmthFilterEnabled: Boolean = true,
) {
    val sanitized: TtsVoiceSettings
        get() = copy(
            speed = speed.coerceIn(0.60f, 1.40f),
            numSteps = numSteps.coerceIn(2, 10),
            guidanceScale = guidanceScale.coerceIn(1.0f, 4.0f),
            tShift = tShift.coerceIn(0.20f, 1.00f),
            silenceScale = silenceScale.coerceIn(0.10f, 0.80f),
            outputGain = outputGain.coerceIn(0.35f, 1.00f),
        )

    fun modelConfigKey(modelDir: String): String =
        "$modelDir|ts=%.2f|gs=%.2f|ss=%.2f".format(Locale.US, tShift, guidanceScale, silenceScale)
}

data class TtsAudioStats(
    val sampleRate: Int,
    val frameCount: Int,
    val rawPeak: Float,
    val rms: Float,
    val clippedBeforeLimit: Int,
)

data class TtsPlaybackState(
    val activeMessageId: String? = null,
    val isLoading: Boolean = false,
    val isSpeaking: Boolean = false,
    val activeBackend: TtsBackendLabel = TtsBackendLabel.SYSTEM_TTS_FALLBACK,
    val voiceSettings: TtsVoiceSettings = TtsVoiceSettings(),
    val luxModelInstalled: Boolean = false,
    val referenceAudioReady: Boolean = false,
    val lastStats: TtsAudioStats? = null,
    val statusNote: String? = null,
    val errorMessage: String? = null,
) {
    val preferredVariant: JarvisVoiceVariant get() = voiceSettings.variant
}

/**
 * Clean PCM post-processor:
 * - Removes DC offset per chunk
 * - Auto-normalizes quiet waveforms or trims hot peaks to clean broadcast headroom
 * - Applies smooth `tanh` soft-limiter (when enabled) + 4 ms fade at sentence boundaries
 */
object TtsAudioProcessor {
    fun processToPcm16(
        samples: FloatArray,
        sampleRate: Int,
        outputGain: Float,
        softLimiter: Boolean,
        warmthFilter: Boolean = false,
    ): Pair<ShortArray, TtsAudioStats> {
        if (samples.isEmpty()) {
            return ShortArray(0) to TtsAudioStats(sampleRate, 0, 0f, 0f, 0)
        }

        val gain = outputGain.coerceIn(0.1f, 1.0f)

        var sum = 0.0
        var rawPeak = 0f
        var clippedCount = 0
        for (s in samples) {
            val v = if (s.isFinite()) s else 0f
            sum += v
            val a = abs(v)
            if (a > rawPeak) rawPeak = a
            if (a >= 0.99f) clippedCount++
        }
        val dcOffset = (sum / samples.size).toFloat()

        // Transparent peak scaling: zero harmonic distortion on normal neural waveforms,
        // smooth soft-knee limiting ONLY when a sample would actually overshoot ±0.90.
        val peakCompensation = when {
            rawPeak > 0.98f -> 0.92f / rawPeak
            rawPeak in 0.02f..0.70f -> (0.86f / rawPeak).coerceAtMost(3.5f)
            else -> 1.0f
        }
        val effectiveGain = gain * peakCompensation

        // Gentle 1-pole low-pass de-harshing filter (~6.8 kHz cutoff at 24 kHz)
        // removes subtle int8 vocoder metallic shimmer while keeping vocal clarity crisp.
        val rcAlpha = if (warmthFilter) {
            val cutoffHz = 6_800.0
            val dt = 1.0 / sampleRate.coerceAtLeast(8_000)
            val rc = 1.0 / (2.0 * Math.PI * cutoffHz)
            (dt / (rc + dt)).toFloat()
        } else {
            1.0f
        }
        var lpState = 0f

        val fadeSamples = minOf((sampleRate * 0.005f).toInt().coerceAtLeast(16), samples.size / 4)
        val out = ShortArray(samples.size)
        var sqSum = 0.0
        for (i in samples.indices) {
            val raw = if (samples[i].isFinite()) samples[i] - dcOffset else 0f
            var scaled = raw * effectiveGain
            if (warmthFilter) {
                lpState += rcAlpha * (scaled - lpState)
                scaled = lpState
            }
            if (softLimiter && abs(scaled) > 0.90f) {
                // Soft-knee limiter engages strictly above 0.90 to avoid coloring normal speech.
                val sign = if (scaled >= 0f) 1f else -1f
                val excess = abs(scaled) - 0.90f
                scaled = sign * (0.90f + 0.09f * tanh((excess / 0.09f).toDouble()).toFloat())
            }
            val env = when {
                i < fadeSamples -> i.toFloat() / fadeSamples
                i >= samples.size - fadeSamples -> (samples.size - 1 - i).toFloat() / fadeSamples
                else -> 1f
            }
            val finalVal = (scaled * env).coerceIn(-0.99f, 0.99f)
            sqSum += finalVal * finalVal
            out[i] = (finalVal * 32767f).roundToInt().toShort()
        }
        val rms = sqrt(sqSum / samples.size).toFloat()
        return out to TtsAudioStats(
            sampleRate = sampleRate,
            frameCount = samples.size,
            rawPeak = rawPeak,
            rms = rms,
            clippedBeforeLimit = clippedCount,
        )
    }
}

/**
 * Strips markdown formatting and splits longer replies into crisp sentences for fast
 * first-word latency with ZipVoice flow matching.
 */
object SpeechTextSanitizer {
    private val codeBlockRegex = Regex("```[\\s\\S]*?```")
    private val inlineCodeRegex = Regex("`([^`]+)`")
    private val linkRegex = Regex("\\[([^]]+)]\\([^)]+\\)")
    private val headingRegex = Regex("(?m)^#{1,6}\\s*")
    private val bulletRegex = Regex("(?m)^\\s*[-*•]\\s+")
    private val emphasisRegex = Regex("[*_~]+")
    private val multiSpaceRegex = Regex("\\s+")

    fun cleanForSpeech(raw: String): String {
        return raw
            .replace(codeBlockRegex, " Code block omitted. ")
            .replace(linkRegex, "$1")
            .replace(inlineCodeRegex, "$1")
            .replace(headingRegex, "")
            .replace(bulletRegex, ". ")
            .replace(emphasisRegex, "")
            .replace(Regex("(?<=\\S)\\n+(?=\\S)"), ". ")
            .replace("..", ".")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    fun splitIntoSentences(cleaned: String): List<String> {
        val raw = cleaned.split(Regex("(?<=[.!?])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (raw.isEmpty()) return emptyList()
        // Merge tiny fragments (e.g. "1.") with the following sentence.
        val merged = mutableListOf<String>()
        var buf = ""
        for (part in raw) {
            buf = if (buf.isEmpty()) part else "$buf $part"
            if (buf.length >= 12 || part == raw.last()) {
                merged.add(buf)
                buf = ""
            }
        }
        if (buf.isNotEmpty()) merged.add(buf)
        return merged
    }
}

/**
 * On-device Jarvis Lux TTS engine powered by `sherpa-onnx` 1.13.8 **ZipVoice Distill int8**
 * + **Vocos 24 kHz** neural vocoder cloning `JarvisLuxTTS-main/sample.mp3`, with full
 * sentence-level streaming playback and Android `TextToSpeech` fallback.
 */
class JarvisTtsEngine(
    private val context: Context,
) {
    companion object {
        private const val TAG = "JarvisTtsEngine"
        private const val PREFS_NAME = "jarvis_lux_tts_prefs_v3"
        private const val KEY_VARIANT = "tts_variant"
        private const val KEY_SPEED = "tts_speed"
        private const val KEY_NUM_STEPS = "tts_num_steps"
        private const val KEY_GUIDANCE_SCALE = "tts_guidance_scale"
        private const val KEY_T_SHIFT = "tts_t_shift"
        private const val KEY_SILENCE_SCALE = "tts_silence_scale"
        private const val KEY_OUTPUT_GAIN = "tts_output_gain"
        private const val KEY_SOFT_LIMITER = "tts_soft_limiter"
        private const val KEY_WARMTH_FILTER = "tts_warmth_filter"
        private const val ESPEAK_MARKER = ".espeak_v1_ready"

        // Exact transcript of JarvisLuxTTS-main/sample.mp3 verified directly via audio inspection.
        const val DEFAULT_REFERENCE_TEXT =
            "Accessing alarm and interface settings. In this window you can set up your customized greeting and alarm preferences."
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(TtsPlaybackState())
    val state: StateFlow<TtsPlaybackState> = _state.asStateFlow()

    private var offlineTts: OfflineTts? = null
    private var loadedConfigKey: String? = null
    private var cachedRefAudio: DecodedReferenceAudio? = null
    private var cachedRefMtime: Long = -1L

    @Volatile private var activeTrack: AudioTrack? = null
    private var systemTts: TextToSpeech? = null
    @Volatile private var systemTtsReady = false
    private var playbackJob: Job? = null
    private val cancelRequested = AtomicBoolean(false)
    private val pausedWakeWordForSpeech = AtomicBoolean(false)

    val ttsRootDir: File
        get() = File(appContext.filesDir, "tts").apply { mkdirs() }

    val zipVoiceDir: File
        get() = File(ttsRootDir, "zipvoice").apply { mkdirs() }

    init {
        val defaults = TtsVoiceSettings()
        val savedId = prefs.getString(KEY_VARIANT, defaults.variant.id)
        val initialVariant = JarvisVoiceVariant.entries.firstOrNull { it.id == savedId }
            ?: defaults.variant
        val loaded = TtsVoiceSettings(
            variant = initialVariant,
            speed = prefs.getFloat(KEY_SPEED, defaults.speed),
            numSteps = prefs.getInt(KEY_NUM_STEPS, defaults.numSteps),
            guidanceScale = prefs.getFloat(KEY_GUIDANCE_SCALE, defaults.guidanceScale),
            tShift = prefs.getFloat(KEY_T_SHIFT, defaults.tShift),
            silenceScale = prefs.getFloat(KEY_SILENCE_SCALE, defaults.silenceScale),
            outputGain = prefs.getFloat(KEY_OUTPUT_GAIN, defaults.outputGain),
            softLimiterEnabled = prefs.getBoolean(KEY_SOFT_LIMITER, defaults.softLimiterEnabled),
            warmthFilterEnabled = prefs.getBoolean(KEY_WARMTH_FILTER, defaults.warmthFilterEnabled),
        ).sanitized
        _state.value = _state.value.copy(voiceSettings = loaded)
        refreshAvailability()
    }

    fun selectPreferredVariant(variant: JarvisVoiceVariant) {
        updateVoiceSettings(_state.value.voiceSettings.copy(variant = variant))
    }

    fun updateVoiceSettings(updated: TtsVoiceSettings) {
        val clean = updated.sanitized
        prefs.edit()
            .putString(KEY_VARIANT, clean.variant.id)
            .putFloat(KEY_SPEED, clean.speed)
            .putInt(KEY_NUM_STEPS, clean.numSteps)
            .putFloat(KEY_GUIDANCE_SCALE, clean.guidanceScale)
            .putFloat(KEY_T_SHIFT, clean.tShift)
            .putFloat(KEY_SILENCE_SCALE, clean.silenceScale)
            .putFloat(KEY_OUTPUT_GAIN, clean.outputGain)
            .putBoolean(KEY_SOFT_LIMITER, clean.softLimiterEnabled)
            .putBoolean(KEY_WARMTH_FILTER, clean.warmthFilterEnabled)
            .apply()

        _state.value = _state.value.copy(voiceSettings = clean, errorMessage = null)

        val desiredKey = clean.modelConfigKey(zipVoiceDir.absolutePath)
        if (loadedConfigKey != null && loadedConfigKey != desiredKey) {
            releaseOfflineTts()
        }
        refreshAvailability()
    }

    fun resetVoiceSettings() {
        updateVoiceSettings(TtsVoiceSettings(variant = _state.value.voiceSettings.variant))
        _state.value = _state.value.copy(statusNote = "Jarvis Lux settings reset to balanced defaults.")
    }

    fun refreshAvailability(): TtsPlaybackState {
        val files = resolveZipVoiceFiles()
        val refFile = resolveReferenceAudioFile()
        val modelReady = files != null
        val refReady = refFile != null
        val backend = when {
            _state.value.voiceSettings.variant == JarvisVoiceVariant.SYSTEM_ANDROID -> TtsBackendLabel.SYSTEM_TTS_FALLBACK
            modelReady && refReady -> TtsBackendLabel.LUX_ZIPVOICE
            else -> TtsBackendLabel.SYSTEM_TTS_FALLBACK
        }
        val next = _state.value.copy(
            luxModelInstalled = modelReady,
            referenceAudioReady = refReady,
            activeBackend = backend,
        )
        _state.value = next
        return next
    }

    suspend fun importReferenceAudio(uri: Uri): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val dest = File(zipVoiceDir, "sample.mp3")
                val tmp = File(zipVoiceDir, "sample_import.tmp")
                val input = appContext.contentResolver.openInputStream(uri)
                    ?: error("Unable to open selected audio file.")
                input.use { src ->
                    FileOutputStream(tmp).use { dst -> src.copyTo(dst) }
                }
                if (tmp.length() < 4_000L) {
                    tmp.delete()
                    error("Selected reference audio looks too small.")
                }
                if (dest.exists()) dest.delete()
                check(tmp.renameTo(dest)) { "Failed to save reference audio." }
                cachedRefAudio = null
                cachedRefMtime = -1L
                refreshAvailability()
                _state.value = _state.value.copy(
                    statusNote = "Reference voice clip updated (${dest.length() / 1024} KB).",
                    errorMessage = null,
                )
                dest
            }.onFailure { err ->
                _state.value = _state.value.copy(errorMessage = err.message ?: "Reference import failed.")
            }
        }

    fun toggleSpeak(messageId: String, rawText: String) {
        val current = _state.value
        if (current.activeMessageId == messageId && (current.isSpeaking || current.isLoading)) {
            stop()
            return
        }
        speak(messageId, rawText)
    }

    fun speak(messageId: String, rawText: String) {
        val cleaned = SpeechTextSanitizer.cleanForSpeech(rawText)
        if (cleaned.isEmpty()) return

        stop()
        cancelRequested.set(false)
        val availability = refreshAvailability()
        val settings = availability.voiceSettings

        _state.value = availability.copy(
            activeMessageId = messageId,
            isLoading = true,
            isSpeaking = false,
            errorMessage = null,
            statusNote = null,
        )

        pauseWakeWordIfListening()

        playbackJob = scope.launch {
            val files = resolveZipVoiceFiles()
            val refFile = resolveReferenceAudioFile()
            if (settings.variant == JarvisVoiceVariant.LUX_ZIPVOICE && files != null && refFile != null) {
                try {
                    speakWithZipVoice(messageId, cleaned, files, refFile, settings)
                    return@launch
                } catch (e: Throwable) {
                    Log.e(TAG, "Jarvis Lux ZipVoice playback failed; falling back to system TTS", e)
                    _state.value = _state.value.copy(
                        errorMessage = "Jarvis Lux failed (${e.message ?: "error"}); using system fallback.",
                    )
                }
            }
            speakWithSystemTtsFallback(messageId, cleaned, settings)
        }
    }

    fun stop() {
        cancelRequested.set(true)
        playbackJob?.cancel()
        playbackJob = null

        try {
            activeTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                }
                track.stop()
                track.release()
            }
        } catch (_: Exception) {
        } finally {
            activeTrack = null
        }

        try {
            systemTts?.stop()
        } catch (_: Exception) {
        }

        resumeWakeWordIfPaused()
        _state.value = _state.value.copy(
            activeMessageId = null,
            isLoading = false,
            isSpeaking = false,
        )
    }

    fun release() {
        stop()
        releaseOfflineTts()
        try {
            systemTts?.shutdown()
        } catch (_: Exception) {
        } finally {
            systemTts = null
            systemTtsReady = false
        }
        scope.cancel()
    }

    private fun releaseOfflineTts() {
        try {
            offlineTts?.release()
        } catch (_: Exception) {
        } finally {
            offlineTts = null
            loadedConfigKey = null
        }
    }

    private data class ZipVoiceFiles(
        val encoder: File,
        val decoder: File,
        val vocoder: File,
        val tokens: File,
        val lexicon: File,
    )

    private fun resolveZipVoiceFiles(): ZipVoiceFiles? {
        val enc = File(zipVoiceDir, "encoder.int8.onnx")
        val dec = File(zipVoiceDir, "decoder.int8.onnx")
        val voc = File(zipVoiceDir, "vocos_24khz.onnx")
        val tok = File(zipVoiceDir, "tokens.txt")
        val lex = File(zipVoiceDir, "lexicon.txt")
        return if (
            enc.exists() && enc.length() > 100_000L &&
            dec.exists() && dec.length() > 1_000_000L &&
            voc.exists() && voc.length() > 1_000_000L &&
            tok.exists() && lex.exists()
        ) {
            ZipVoiceFiles(enc, dec, voc, tok, lex)
        } else {
            null
        }
    }

    private fun resolveReferenceAudioFile(): File? {
        val mp3 = File(zipVoiceDir, "sample.mp3")
        val wav = File(zipVoiceDir, "sample.wav")
        return listOf(wav, mp3).firstOrNull { it.exists() && it.length() > 4_000L }
    }

    private fun loadReferenceAudio(file: File): DecodedReferenceAudio {
        val mtime = file.lastModified()
        val cached = cachedRefAudio
        if (cached != null && cachedRefMtime == mtime) return cached
        val decoded = ReferenceAudioDecoder.decodeToMono24k(file)
        Log.i(TAG, "Decoded reference ${file.name}: ${decoded.samples.size} samples @ ${decoded.sampleRate} Hz")
        cachedRefAudio = decoded
        cachedRefMtime = mtime
        return decoded
    }

    private fun speakWithZipVoice(
        messageId: String,
        text: String,
        files: ZipVoiceFiles,
        refFile: File,
        settings: TtsVoiceSettings,
    ) {
        val espeakDir = ensureEspeakDataExtracted()
        val refAudio = loadReferenceAudio(refFile)

        val desiredKey = settings.modelConfigKey(zipVoiceDir.absolutePath)
        val tts = synchronized(this) {
            if (offlineTts == null || loadedConfigKey != desiredKey) {
                releaseOfflineTts()
                val zipConfig = OfflineTtsZipVoiceModelConfig(
                    tokens = files.tokens.absolutePath,
                    encoder = files.encoder.absolutePath,
                    decoder = files.decoder.absolutePath,
                    vocoder = files.vocoder.absolutePath,
                    dataDir = espeakDir.absolutePath,
                    lexicon = files.lexicon.absolutePath,
                    featScale = 0.1f,
                    tShift = settings.tShift,
                    targetRms = 0.1f,
                    guidanceScale = settings.guidanceScale,
                )
                val modelConfig = OfflineTtsModelConfig(
                    zipvoice = zipConfig,
                    numThreads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4),
                    debug = false,
                    provider = "cpu",
                )
                val cfg = OfflineTtsConfig(
                    model = modelConfig,
                    maxNumSentences = 1,
                    silenceScale = settings.silenceScale,
                )
                OfflineTts(assetManager = null, config = cfg).also {
                    offlineTts = it
                    loadedConfigKey = desiredKey
                }
            } else {
                offlineTts!!
            }
        }

        val sampleRate = tts.sampleRate().takeIf { it > 0 } ?: 24_000
        val sentences = SpeechTextSanitizer.splitIntoSentences(text)
        val genConfig = GenerationConfig(
            silenceScale = settings.silenceScale,
            speed = settings.speed,
            sid = 0,
            referenceAudio = refAudio.samples,
            referenceSampleRate = refAudio.sampleRate,
            referenceText = DEFAULT_REFERENCE_TEXT,
            numSteps = settings.numSteps,
            extra = emptyMap(),
        )

        // Pre-synthesize all sentences cleanly BEFORE starting AudioTrack so playback is 100%
        // gapless with ZERO AudioTrack buffer underruns (which caused stuttering/robotic glitches).
        val pauseSamples = (sampleRate * 0.14f).toInt()
        val pauseChunk = FloatArray(pauseSamples)
        val renderedChunks = ArrayList<FloatArray>()
        var totalRawSamples = 0
        var savedPreview = false

        for ((idx, sentence) in sentences.withIndex()) {
            if (cancelRequested.get() || !scope.isActive) return
            _state.value = _state.value.copy(
                isLoading = true,
                isSpeaking = false,
                statusNote = if (sentences.size > 1) "Synthesizing (${idx + 1}/${sentences.size})…" else "Synthesizing…",
            )
            val audio = tts.generateWithConfig(text = sentence, config = genConfig)
            val samples = audio.samples
            if (samples.isEmpty()) continue

            if (!savedPreview) {
                savedPreview = true
                try {
                    audio.save(File(zipVoiceDir, "last_preview_raw.wav").absolutePath)
                } catch (_: Throwable) {
                }
            }

            if (renderedChunks.isNotEmpty()) {
                renderedChunks.add(pauseChunk)
                totalRawSamples += pauseChunk.size
            }
            renderedChunks.add(samples)
            totalRawSamples += samples.size
        }

        if (cancelRequested.get() || !scope.isActive) return
        if (renderedChunks.isEmpty() || totalRawSamples == 0) {
            Log.w(TAG, "ZipVoice generated 0 audio frames for message=$messageId")
            _state.value = _state.value.copy(
                activeMessageId = null,
                isLoading = false,
                isSpeaking = false,
                errorMessage = "Jarvis Lux produced no audio frames. Check zipvoice files.",
            )
            resumeWakeWordIfPaused()
            return
        }

        val combinedFloat = FloatArray(totalRawSamples)
        var writePos = 0
        for (chunk in renderedChunks) {
            chunk.copyInto(combinedFloat, writePos)
            writePos += chunk.size
        }

        val (pcm16, stats) = TtsAudioProcessor.processToPcm16(
            samples = combinedFloat,
            sampleRate = sampleRate,
            outputGain = settings.outputGain,
            softLimiter = settings.softLimiterEnabled,
            warmthFilter = settings.warmthFilterEnabled,
        )

        val pcmBytes = pcm16.size * 2
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(sampleRate)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(maxOf(minBufBytes * 4, sampleRate * 2))
            .build()

        activeTrack = track

        try {
            _state.value = _state.value.copy(
                isLoading = false,
                isSpeaking = true,
                activeBackend = TtsBackendLabel.LUX_ZIPVOICE,
                statusNote = null,
            )

            // Pre-fill hardware buffer before calling play() for instant zero-underrun start.
            val chunkSize = sampleRate / 2
            var offset = 0
            val initialEnd = minOf(chunkSize, pcm16.size)
            val prewritten = track.write(pcm16, 0, initialEnd, AudioTrack.WRITE_BLOCKING)
            if (prewritten > 0) offset = prewritten
            track.play()

            while (offset < pcm16.size && !cancelRequested.get() && scope.isActive) {
                val count = minOf(chunkSize, pcm16.size - offset)
                val written = track.write(pcm16, offset, count, AudioTrack.WRITE_BLOCKING)
                if (written <= 0) break
                offset += written
            }

            if (!cancelRequested.get()) {
                // Drain remaining frames cleanly before stopping/releasing.
                val remainingFrames = (pcmBytes / 2) - track.playbackHeadPosition
                if (remainingFrames > 0) {
                    val waitMs = ((remainingFrames.toLong() * 1000L) / sampleRate).coerceIn(40L, 4000L)
                    Thread.sleep(waitMs)
                }
                track.stop()
            }

            Log.i(
                TAG,
                "Played LuxZipVoice (gapless) sr=$sampleRate frames=${stats.frameCount} speed=${settings.speed} " +
                    "steps=${settings.numSteps} gs=${settings.guidanceScale} ts=${settings.tShift} " +
                    "peak=%.3f rms=%.3f clippedRaw=%d".format(Locale.US, stats.rawPeak, stats.rms, stats.clippedBeforeLimit),
            )
            _state.value = _state.value.copy(lastStats = stats)
        } finally {
            try {
                track.release()
            } catch (_: Exception) {
            }
            if (activeTrack === track) activeTrack = null
            if (_state.value.activeMessageId == messageId) {
                resumeWakeWordIfPaused()
                _state.value = _state.value.copy(
                    activeMessageId = null,
                    isLoading = false,
                    isSpeaking = false,
                )
            }
        }
    }

    private suspend fun speakWithSystemTtsFallback(
        messageId: String,
        text: String,
        settings: TtsVoiceSettings,
    ) {
        withContext(Dispatchers.Main) {
            if (systemTts == null) {
                val init = CompletableDeferred<Boolean>()
                systemTts = TextToSpeech(appContext) { status ->
                    val ok = status == TextToSpeech.SUCCESS
                    if (ok) {
                        val engine = systemTts
                        engine?.language = Locale.UK
                        val britishVoice = engine?.voices
                            ?.firstOrNull {
                                it.locale.language == "en" &&
                                    it.locale.country == "GB" &&
                                    (it.name.contains("male", ignoreCase = true) ||
                                        it.name.contains("en-gb-x-rjs", ignoreCase = true) ||
                                        it.name.contains("en-gb-x-gbd", ignoreCase = true))
                            }
                            ?: engine?.voices?.firstOrNull { it.locale == Locale.UK }
                        if (britishVoice != null) {
                            engine?.voice = britishVoice
                        }
                        engine?.setPitch(0.92f)
                    }
                    systemTtsReady = ok
                    init.complete(ok)
                }
                init.await()
            }

            val engine = systemTts
            if (!systemTtsReady || engine == null) {
                resumeWakeWordIfPaused()
                _state.value = _state.value.copy(
                    activeMessageId = null,
                    isLoading = false,
                    isSpeaking = false,
                    errorMessage = "TTS unavailable. Check files/tts/zipvoice/ on device.",
                )
                return@withContext
            }

            engine.setSpeechRate(settings.speed)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId == messageId) {
                        _state.value = _state.value.copy(
                            isLoading = false,
                            isSpeaking = true,
                            activeBackend = TtsBackendLabel.SYSTEM_TTS_FALLBACK,
                        )
                    }
                }

                override fun onDone(utteranceId: String?) {
                    if (utteranceId == messageId && _state.value.activeMessageId == messageId) {
                        resumeWakeWordIfPaused()
                        _state.value = _state.value.copy(
                            activeMessageId = null,
                            isLoading = false,
                            isSpeaking = false,
                        )
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (utteranceId == messageId && _state.value.activeMessageId == messageId) {
                        resumeWakeWordIfPaused()
                        _state.value = _state.value.copy(
                            activeMessageId = null,
                            isLoading = false,
                            isSpeaking = false,
                            errorMessage = "System speech playback failed.",
                        )
                    }
                }
            })

            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, messageId)
        }
    }

    private fun ensureEspeakDataExtracted(): File {
        val targetDir = File(ttsRootDir, "espeak-ng-data")
        val marker = File(targetDir, ESPEAK_MARKER)
        if (marker.exists() && File(targetDir, "phontab").exists()) {
            return targetDir
        }
        targetDir.mkdirs()
        copyAssetDir(appContext.assets, "espeak-ng-data", targetDir)
        marker.writeText("ok")
        return targetDir
    }

    private fun copyAssetDir(assets: AssetManager, assetPath: String, outDir: File) {
        val entries = assets.list(assetPath) ?: return
        if (entries.isEmpty()) {
            outDir.parentFile?.mkdirs()
            assets.open(assetPath).use { input ->
                FileOutputStream(outDir).use { output -> input.copyTo(output) }
            }
        } else {
            outDir.mkdirs()
            entries.forEach { name ->
                copyAssetDir(assets, "$assetPath/$name", File(outDir, name))
            }
        }
    }

    private fun pauseWakeWordIfListening() {
        if (WakeWordEventBus.status.value.state == WakeWordState.LISTENING &&
            pausedWakeWordForSpeech.compareAndSet(false, true)
        ) {
            try {
                appContext.startService(
                    Intent(appContext, WakeWordForegroundService::class.java)
                        .setAction(WakeWordForegroundService.ACTION_PAUSE_FOR_TTS),
                )
            } catch (_: Exception) {
                pausedWakeWordForSpeech.set(false)
            }
        }
    }

    private fun resumeWakeWordIfPaused() {
        if (!pausedWakeWordForSpeech.compareAndSet(true, false)) return
        try {
            appContext.startService(
                Intent(appContext, WakeWordForegroundService::class.java)
                    .setAction(WakeWordForegroundService.ACTION_RESUME_AFTER_TTS),
            )
        } catch (_: Exception) {
        }
    }
}
