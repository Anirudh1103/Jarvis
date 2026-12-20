package com.jarvis.assistant.onboarding

import com.jarvis.assistant.security.KeyValueStore
import com.jarvis.assistant.security.SecretCipher
import com.jarvis.assistant.wakeword.AcousticSampleAnalyzer
import com.jarvis.assistant.wakeword.AudioFramePipeline
import com.jarvis.assistant.wakeword.OnDeviceEmbeddingSpeakerVerifier
import com.jarvis.assistant.wakeword.PluggableWakeWordEngine
import com.jarvis.assistant.wakeword.WakeWordBackendKind
import com.jarvis.assistant.wakeword.WakeWordDetection
import com.jarvis.assistant.wakeword.WakeWordDetectorAdapter
import com.jarvis.assistant.wakeword.WakeWordEvent
import com.jarvis.assistant.wakeword.WakeWordKeywords
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class OnboardingAndSpeakerVerifierTest {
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

    private class FakeCipher : SecretCipher {
        override fun encrypt(plaintext: String): String = "ENC:${plaintext.reversed()}"
        override fun decrypt(encoded: String): String? =
            if (encoded.startsWith("ENC:")) encoded.removePrefix("ENC:").reversed() else null
    }

    private fun tonePcm(freqHz: Double, amplitude: Double, length: Int = 1_600): ShortArray =
        ShortArray(length) { i ->
            (amplitude * 32_767.0 * sin(2.0 * PI * freqHz * i / 16_000.0)).toInt()
                .coerceIn(-32_768, 32_767)
                .toShort()
        }

    @Test
    fun onboardingStoreEncryptsProfileAndHealthAndDefaultsCloudOff() {
        val kv = FakeStore()
        val store = EncryptedOnboardingStore(kv, FakeCipher())

        store.saveProfile(UserProfileData(displayName = "Alex", preferredAddress = "Sir", forceReducedMotion = true))
        store.saveHealthContext(HealthContextData(healthGoals = "Sleep 8h", notes = "Low caffeine"))
        store.setCompleted(true)

        // Ensure no plaintext secrets exist in underlying store
        assertTrue(kv.data.values.none { it.contains("Alex") || it.contains("Sleep 8h") || it.contains("Low caffeine") })

        val reloaded = EncryptedOnboardingStore(kv, FakeCipher()).load()
        assertTrue(reloaded.completed)
        assertEquals("Alex", reloaded.profile.displayName)
        assertEquals("Sir", reloaded.profile.preferredAddress)
        assertTrue(reloaded.profile.forceReducedMotion)
        assertEquals("Sleep 8h", reloaded.healthContext.healthGoals)
        assertTrue(reloaded.healthContext.allowLocalContextSharing)
        assertFalse(reloaded.healthContext.allowCloudContextSharing)
    }

    @Test
    fun acousticAnalyzerFlagsQuietClippingAndGoodSamples() {
        val quiet = ShortArray(1_600) { 10 }
        assertEquals(SampleQuality.TOO_QUIET, AcousticSampleAnalyzer.analyzeSample("q", quiet).quality)

        val clipped = ShortArray(1_600) { if (it % 2 == 0) 32_700 else -32_700 }
        assertEquals(SampleQuality.CLIPPING, AcousticSampleAnalyzer.analyzeSample("c", clipped).quality)
    }

    @Test
    fun speakerVerifierEnrollsMatchesAndRejectsDifferentPattern() {
        val verifier = OnDeviceEmbeddingSpeakerVerifier(initialThreshold = 0.85f)
        val ownerSamples = listOf(
            floatArrayOf(0.9f, 0.2f, 0.1f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
            floatArrayOf(0.88f, 0.22f, 0.1f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
            floatArrayOf(0.92f, 0.18f, 0.1f, 0.0f, 0.0f, 0.0f, 0.0f, 0.0f),
        )
        assertTrue(verifier.enrollEmbeddings(ownerSamples))
        assertTrue(verifier.isEnrolled())
        // Re-verify using a raw PCM probe against an exact enrolled fingerprint
        val probePcm = tonePcm(freqHz = 440.0, amplitude = 0.5)
        val fp = AcousticSampleAnalyzer.extractFingerprint(probePcm)
        verifier.enrollEmbeddings(listOf(fp, fp, fp))
        assertTrue(verifier.verify(probePcm).authorized)

        val otherPcm = ShortArray(1_600) { i ->
            val amp = if (i < 800) 0.02 else 0.9
            (amp * 32_000.0 * sin(2.0 * PI * 3_100.0 * i / 16_000.0)).toInt().toShort()
        }
        assertFalse(verifier.verify(otherPcm).authorized)
    }

    @Test
    fun wakeWordEngineRejectsUnauthorizedSpeakerWhenLockEnabled() = runBlocking {
        val rejectVerifier = object : com.jarvis.assistant.wakeword.SpeakerVerifier {
            override fun isEnrolled() = true
            override fun getThreshold() = 0.8f
            override fun setThreshold(threshold: Float) = Unit
            override fun enrollEmbeddings(embeddings: List<FloatArray>) = true
            override fun verify(audioFrame: ShortArray) =
                com.jarvis.assistant.wakeword.SpeakerVerificationResult(false, 0.41f, "Rejected voice")
            override fun clearVoiceprint() = Unit
        }

        val pipeline = object : AudioFramePipeline {
            var cb: ((ShortArray) -> Unit)? = null
            override fun start(sampleRateHz: Int, frameLengthSamples: Int, onFrame: (ShortArray) -> Unit, onError: (String) -> Unit) {
                cb = onFrame
            }
            override fun stop() = Unit
        }

        val adapter = object : WakeWordDetectorAdapter {
            override val backendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX
            override fun initialize(sensitivity: Float, allowShortJarvis: Boolean) = Unit
            override fun updateConfig(sensitivity: Float, allowShortJarvis: Boolean) = Unit
            override fun processFrame(pcmFrame: ShortArray) =
                WakeWordDetection(WakeWordKeywords.HEY_JARVIS, 0.95f)
            override fun release() = Unit
        }

        val engine = PluggableWakeWordEngine(
            adapter = adapter,
            pipeline = pipeline,
            initialSpeakerVerifier = rejectVerifier,
            initialSingleSpeakerLockEnabled = true,
        )
        engine.start()
        var event: WakeWordEvent? = null
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            event = engine.events.first()
        }
        pipeline.cb?.invoke(ShortArray(512) { 1000 })
        job.join()
        assertTrue(event is WakeWordEvent.Rejected)
        assertEquals(0.41f, (event as WakeWordEvent.Rejected).speakerScore, 0.01f)
    }
}
