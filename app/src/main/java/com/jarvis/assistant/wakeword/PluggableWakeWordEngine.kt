package com.jarvis.assistant.wakeword

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * On-device [WakeWordEngine] bridging an [AudioFramePipeline] to a pluggable
 * [WakeWordDetectorAdapter] (Porcupine or openWakeWord ONNX), with optional
 * single-speaker voiceprint gating via [SpeakerVerifier].
 */
class PluggableWakeWordEngine(
    private val adapter: WakeWordDetectorAdapter,
    private val pipeline: AudioFramePipeline,
    initialSensitivity: Float = WakeWordSettings.DEFAULT_SENSITIVITY,
    initialAllowShortJarvis: Boolean = false,
    initialSpeakerVerifier: SpeakerVerifier? = null,
    initialSingleSpeakerLockEnabled: Boolean = false,
) : WakeWordEngine {

    private val _events = MutableSharedFlow<WakeWordEvent>(extraBufferCapacity = 16)
    override val events: Flow<WakeWordEvent> = _events.asSharedFlow()

    private val running = AtomicBoolean(false)
    private val pausedForAudio = AtomicBoolean(false)
    private val sensitivityRef = AtomicReference(initialSensitivity.coerceIn(0.1f, 1.0f))
    private val allowShortRef = AtomicBoolean(initialAllowShortJarvis)
    private val verifierRef = AtomicReference(initialSpeakerVerifier)
    private val speakerLockRef = AtomicBoolean(initialSingleSpeakerLockEnabled)

    // Lightweight rolling ring buffer (~1.5s at 16 kHz) kept strictly in memory for speaker checks.
    private val ringBuffer = ShortArray(RING_BUFFER_CAPACITY)
    private var ringWriteIndex = 0
    private var ringFilled = false
    private val ringLock = Any()

    override fun start() {
        if (!running.compareAndSet(false, true)) return
        pausedForAudio.set(false)
        clearRingBuffer()
        try {
            adapter.initialize(sensitivityRef.get(), allowShortRef.get())
            _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.LISTENING))
            startPipeline()
        } catch (e: Exception) {
            running.set(false)
            _events.tryEmit(WakeWordEvent.Error(e.message ?: "Failed to initialize wake-word engine."))
            _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.ERROR))
        }
    }

    override fun stop() {
        if (!running.compareAndSet(true, false)) {
            pausedForAudio.set(false)
            _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.STOPPED))
            return
        }
        pausedForAudio.set(false)
        pipeline.stop()
        clearRingBuffer()
        adapter.release()
        _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.STOPPED))
    }

    override fun pauseForAudio() {
        if (!running.get()) return
        if (pausedForAudio.compareAndSet(false, true)) {
            pipeline.stop()
            _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.PAUSED))
        }
    }

    override fun resumeAfterAudio() {
        if (!running.get()) return
        if (pausedForAudio.compareAndSet(true, false)) {
            _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.LISTENING))
            startPipeline()
        }
    }

    override fun setSensitivity(sensitivity: Float) {
        val clamped = sensitivity.coerceIn(0.1f, 1.0f)
        sensitivityRef.set(clamped)
        adapter.updateConfig(clamped, allowShortRef.get())
    }

    override fun setAllowShortJarvisKeyword(enabled: Boolean) {
        allowShortRef.set(enabled)
        adapter.updateConfig(sensitivityRef.get(), enabled)
    }

    override fun setSpeakerVerifier(verifier: SpeakerVerifier?) {
        verifierRef.set(verifier)
    }

    override fun setSingleSpeakerLockEnabled(enabled: Boolean) {
        speakerLockRef.set(enabled)
    }

    private fun startPipeline() {
        pipeline.start(
            sampleRateHz = adapter.sampleRateHz,
            frameLengthSamples = adapter.frameLengthSamples,
            onFrame = { frame ->
                if (!running.get() || pausedForAudio.get()) return@start
                appendToRingBuffer(frame)
                val hit = adapter.processFrame(frame)
                if (hit != null && WakeWordKeywords.isKeywordAllowed(hit.keyword, allowShortRef.get())) {
                    evaluateSpeakerGateAndEmit(hit.keyword, hit.confidence.coerceIn(0f, 1f))
                }
            },
            onError = { message ->
                running.set(false)
                _events.tryEmit(WakeWordEvent.Error(message))
                _events.tryEmit(WakeWordEvent.StateChanged(WakeWordState.ERROR))
            },
        )
    }

    private fun evaluateSpeakerGateAndEmit(keyword: String, confidence: Float) {
        val verifier = verifierRef.get()
        val enforceSpeakerLock = speakerLockRef.get() && verifier != null && verifier.isEnrolled()
        if (!enforceSpeakerLock) {
            _events.tryEmit(WakeWordEvent.Detected(keyword = keyword, confidence = confidence))
            return
        }

        val recentAudio = snapshotRingBuffer()
        val result = verifier.verify(recentAudio)
        if (result.authorized) {
            _events.tryEmit(
                WakeWordEvent.Detected(
                    keyword = keyword,
                    confidence = confidence,
                    speakerScore = result.score,
                ),
            )
        } else {
            _events.tryEmit(
                WakeWordEvent.Rejected(
                    keyword = keyword,
                    speakerScore = result.score,
                    reason = result.reason,
                ),
            )
        }
    }

    private fun appendToRingBuffer(frame: ShortArray) {
        synchronized(ringLock) {
            for (sample in frame) {
                ringBuffer[ringWriteIndex] = sample
                ringWriteIndex += 1
                if (ringWriteIndex >= ringBuffer.size) {
                    ringWriteIndex = 0
                    ringFilled = true
                }
            }
        }
    }

    private fun snapshotRingBuffer(): ShortArray {
        synchronized(ringLock) {
            if (!ringFilled) {
                return ringBuffer.copyOf(ringWriteIndex)
            }
            val out = ShortArray(ringBuffer.size)
            val tailLen = ringBuffer.size - ringWriteIndex
            System.arraycopy(ringBuffer, ringWriteIndex, out, 0, tailLen)
            System.arraycopy(ringBuffer, 0, out, tailLen, ringWriteIndex)
            return out
        }
    }

    private fun clearRingBuffer() {
        synchronized(ringLock) {
            ringBuffer.fill(0)
            ringWriteIndex = 0
            ringFilled = false
        }
    }

    /**
     * Local verification hook to exercise chime playback, mute window, and HUD handoff
     * before a production `.ppn` / `.onnx` model file is plugged in.
     */
    fun triggerTestDetection(keyword: String = WakeWordKeywords.HEY_JARVIS, confidence: Float = 0.99f) {
        val resolved = if (WakeWordKeywords.isKeywordAllowed(keyword, allowShortRef.get())) {
            keyword
        } else {
            WakeWordKeywords.HEY_JARVIS
        }
        _events.tryEmit(WakeWordEvent.Detected(keyword = resolved, confidence = confidence))
    }

    companion object {
        private const val RING_BUFFER_CAPACITY = 24_000 // 1.5s at 16 kHz mono
    }
}
