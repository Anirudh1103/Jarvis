package com.jarvis.assistant.wakeword

import kotlinx.coroutines.flow.Flow

enum class WakeWordBackendKind(
    val id: String,
    val displayName: String,
    val modelHint: String,
) {
    OPEN_WAKE_WORD_ONNX(
        id = "open_wake_word_onnx",
        displayName = "openWakeWord (ONNX)",
        modelHint = "Slot for local hey_jarvis.onnx (16 kHz PCM)",
    ),
    PORCUPINE(
        id = "porcupine",
        displayName = "Porcupine (Jarvis)",
        modelHint = "Slot for local jarvis_android.ppn + key",
    ),
    ;

    companion object {
        fun fromId(id: String?): WakeWordBackendKind =
            entries.firstOrNull { it.id == id } ?: OPEN_WAKE_WORD_ONNX
    }
}

enum class WakeWordState {
    STOPPED,
    LISTENING,
    PAUSED,
    ERROR,
}

sealed interface WakeWordEvent {
    data class Detected(
        val keyword: String,
        val confidence: Float,
        val speakerScore: Float? = null,
        val timestampMs: Long = System.currentTimeMillis(),
    ) : WakeWordEvent

    data class Rejected(
        val keyword: String,
        val speakerScore: Float,
        val reason: String,
        val timestampMs: Long = System.currentTimeMillis(),
    ) : WakeWordEvent

    data class Error(val message: String) : WakeWordEvent
    data class StateChanged(val state: WakeWordState) : WakeWordEvent
}

data class WakeWordDetection(
    val keyword: String,
    val confidence: Float,
)

/**
 * Pluggable on-device wake-word detector adapter.
 * Implement with Porcupine (`jarvis_android.ppn`) or openWakeWord ONNX (`hey_jarvis.onnx`).
 * Audio frames remain strictly on-device and are never uploaded to cloud APIs.
 */
interface WakeWordDetectorAdapter {
    val backendKind: WakeWordBackendKind
    val sampleRateHz: Int
        get() = 16_000
    val frameLengthSamples: Int
        get() = 512

    fun initialize(sensitivity: Float, allowShortJarvis: Boolean)
    fun updateConfig(sensitivity: Float, allowShortJarvis: Boolean)
    fun processFrame(pcmFrame: ShortArray): WakeWordDetection?
    fun release()
}

/**
 * Core wake-word engine contract consumed by [WakeWordForegroundService] and tests.
 */
interface WakeWordEngine {
    val events: Flow<WakeWordEvent>

    fun start()
    fun stop()
    fun pauseForAudio()
    fun resumeAfterAudio()
    fun setSensitivity(sensitivity: Float)
    fun setAllowShortJarvisKeyword(enabled: Boolean)
    fun setSpeakerVerifier(verifier: SpeakerVerifier?) = Unit
    fun setSingleSpeakerLockEnabled(enabled: Boolean) = Unit
}

/**
 * Safe placeholder adapter for Porcupine "Jarvis" until the developer adds their
 * `.ppn` keyword file and SDK dependency.
 */
class PorcupineAdapterPlaceholder : WakeWordDetectorAdapter {
    override val backendKind: WakeWordBackendKind = WakeWordBackendKind.PORCUPINE
    private var currentSensitivity: Float = 0.6f
    private var allowShortKeyword: Boolean = false

    override fun initialize(sensitivity: Float, allowShortJarvis: Boolean) {
        updateConfig(sensitivity, allowShortJarvis)
    }

    override fun updateConfig(sensitivity: Float, allowShortJarvis: Boolean) {
        currentSensitivity = sensitivity.coerceIn(0f, 1f)
        allowShortKeyword = allowShortJarvis
    }

    override fun processFrame(pcmFrame: ShortArray): WakeWordDetection? = null

    override fun release() = Unit
}

/**
 * Safe placeholder adapter for openWakeWord ONNX (`hey_jarvis`) until the developer
 * drops in `hey_jarvis.onnx` and the ONNX Runtime Android artifact.
 */
class OpenWakeWordOnnxAdapterPlaceholder : WakeWordDetectorAdapter {
    override val backendKind: WakeWordBackendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX
    private var currentSensitivity: Float = 0.6f
    private var allowShortKeyword: Boolean = false

    override fun initialize(sensitivity: Float, allowShortJarvis: Boolean) {
        updateConfig(sensitivity, allowShortJarvis)
    }

    override fun updateConfig(sensitivity: Float, allowShortJarvis: Boolean) {
        currentSensitivity = sensitivity.coerceIn(0f, 1f)
        allowShortKeyword = allowShortJarvis
    }

    override fun processFrame(pcmFrame: ShortArray): WakeWordDetection? = null

    override fun release() = Unit
}

object WakeWordKeywords {
    const val HEY_JARVIS = "Hey Jarvis"
    const val JARVIS = "Jarvis"

    fun activeKeywords(allowShortJarvis: Boolean): List<String> =
        if (allowShortJarvis) listOf(HEY_JARVIS, JARVIS) else listOf(HEY_JARVIS)

    fun isKeywordAllowed(keyword: String, allowShortJarvis: Boolean): Boolean =
        when (keyword) {
            HEY_JARVIS -> true
            JARVIS -> allowShortJarvis
            else -> false
        }
}
