package com.jarvis.assistant.wakeword

import com.jarvis.assistant.security.KeyValueStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordEngineTest {
    private class FakeStore : KeyValueStore {
        val data = mutableMapOf<String, String>()
        override fun getString(key: String): String? = data[key]
        override fun putString(key: String, value: String) {
            data[key] = value
        }
        override fun remove(key: String) {
            data.remove(key)
        }
    }

    private class FakePipeline : AudioFramePipeline {
        var onFrameCallback: ((ShortArray) -> Unit)? = null
        var active = false

        override fun start(
            sampleRateHz: Int,
            frameLengthSamples: Int,
            onFrame: (ShortArray) -> Unit,
            onError: (String) -> Unit,
        ) {
            active = true
            onFrameCallback = onFrame
        }

        override fun stop() {
            active = false
            onFrameCallback = null
        }

        fun pushFrame() {
            onFrameCallback?.invoke(ShortArray(512))
        }
    }

    private class TriggerOnFrameAdapter(
        private val keywordToEmit: String,
    ) : WakeWordDetectorAdapter {
        override val backendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX
        var lastSensitivity: Float = 0f
        var lastAllowShort: Boolean = false

        override fun initialize(sensitivity: Float, allowShortJarvis: Boolean) {
            updateConfig(sensitivity, allowShortJarvis)
        }

        override fun updateConfig(sensitivity: Float, allowShortJarvis: Boolean) {
            lastSensitivity = sensitivity
            lastAllowShort = allowShortJarvis
        }

        override fun processFrame(pcmFrame: ShortArray): WakeWordDetection =
            WakeWordDetection(keyword = keywordToEmit, confidence = 0.91f)

        override fun release() = Unit
    }

    @Test
    fun keywordFilteringRespectsOptionalShortJarvisToggle() {
        assertTrue(WakeWordKeywords.isKeywordAllowed(WakeWordKeywords.HEY_JARVIS, allowShortJarvis = false))
        assertFalse(WakeWordKeywords.isKeywordAllowed(WakeWordKeywords.JARVIS, allowShortJarvis = false))
        assertTrue(WakeWordKeywords.isKeywordAllowed(WakeWordKeywords.JARVIS, allowShortJarvis = true))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun pauseForAudioMutesPipelineAndResumeRestoresDetection() = runBlocking {
        val adapter = TriggerOnFrameAdapter(WakeWordKeywords.HEY_JARVIS)
        val pipeline = FakePipeline()
        val engine = PluggableWakeWordEngine(adapter, pipeline, initialSensitivity = 0.7f)

        val received = mutableListOf<WakeWordEvent>()
        val job = launch {
            engine.events.collect { received.add(it) }
        }
        engine.start()
        assertTrue(pipeline.active)

        engine.pauseForAudio()
        assertFalse(pipeline.active)

        engine.resumeAfterAudio()
        assertTrue(pipeline.active)

        engine.setSensitivity(1.5f)
        assertEquals(1.0f, adapter.lastSensitivity, 0.001f)

        engine.stop()
        assertFalse(pipeline.active)
        job.cancel()
    }

    @Test
    fun preferencesPersistAndClampSensitivityAndMuteWindow() {
        val store = FakeStore()
        val prefs = WakeWordPreferencesStore(store)
        prefs.setEnabled(true)
        prefs.setSensitivity(0.01f)
        prefs.setAllowShortJarvis(true)
        prefs.setBackendKind(WakeWordBackendKind.PORCUPINE)

        val reloaded = WakeWordPreferencesStore(store).load()
        assertTrue(reloaded.enabled)
        assertEquals(0.1f, reloaded.sensitivity, 0.001f)
        assertTrue(reloaded.allowShortJarvisKeyword)
        assertEquals(WakeWordBackendKind.PORCUPINE, reloaded.backendKind)
        assertTrue(reloaded.chimeMuteWindowMs in 300L..400L)
    }

    @Test
    fun testDetectionEmitsDetectedEvent() = runBlocking {
        val engine = PluggableWakeWordEngine(
            OpenWakeWordOnnxAdapterPlaceholder(),
            FakePipeline(),
        )
        var captured: WakeWordEvent? = null
        val collector = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
            captured = engine.events.first()
        }
        engine.triggerTestDetection(WakeWordKeywords.HEY_JARVIS, 0.99f)
        collector.join()
        assertTrue(captured is WakeWordEvent.Detected)
        assertEquals(WakeWordKeywords.HEY_JARVIS, (captured as WakeWordEvent.Detected).keyword)
    }

    @Test
    fun eventBusRetainsPendingTriggerForColdStartHandoff() {
        WakeWordEventBus.consumePendingTrigger()
        WakeWordEventBus.emitTrigger(WakeWordTrigger(WakeWordKeywords.HEY_JARVIS, 0.94f))
        val consumed = WakeWordEventBus.consumePendingTrigger()
        assertEquals(WakeWordKeywords.HEY_JARVIS, consumed?.keyword)
        assertEquals(null, WakeWordEventBus.consumePendingTrigger())
    }
}
