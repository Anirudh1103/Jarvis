package com.jarvis.assistant.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsHelpersTest {
    @Test
    fun cleanForSpeechStripsMarkdownAndCodeBlocks() {
        val raw = """
            ## Summary
            - **Local model**: `gemma-4` ready
            - Check [docs](https://example.com) now
            ```kotlin
            val x = 1
            ```
        """.trimIndent()
        val cleaned = SpeechTextSanitizer.cleanForSpeech(raw)
        assertFalse(cleaned.contains("##"))
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("```"))
        assertFalse(cleaned.contains("https://example.com"))
        assertTrue(cleaned.contains("Local model"))
        assertTrue(cleaned.contains("docs"))
    }

    @Test
    fun splitIntoSentencesMergesTinyFragments() {
        val sentences = SpeechTextSanitizer.splitIntoSentences("1. Hello there sir. All systems are online and ready to help.")
        assertEquals(2, sentences.size)
        assertTrue(sentences.first().startsWith("1. Hello"))
    }

    @Test
    fun audioProcessorPreventsClippingAndAppliesHeadroom() {
        val hotSignal = FloatArray(1024) { i ->
            if (i % 2 == 0) 1.65f else -1.55f
        }
        val (pcm16, stats) = TtsAudioProcessor.processToPcm16(
            samples = hotSignal,
            sampleRate = 24000,
            outputGain = 0.90f,
            softLimiter = true,
        )
        assertEquals(1024, pcm16.size)
        assertTrue(stats.clippedBeforeLimit > 0)
        assertTrue(stats.rawPeak > 1.5f)
        assertEquals(0, pcm16.first().toInt())
        val maxAbs = pcm16.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Expected headroom below 30000, got $maxAbs", maxAbs < 30_000)
    }

    @Test
    fun audioProcessorBoostsQuietOutputWithoutClipping() {
        val quietSignal = FloatArray(1024) { i ->
            if (i % 2 == 0) 0.20f else -0.20f
        }
        val (pcm16, stats) = TtsAudioProcessor.processToPcm16(
            samples = quietSignal,
            sampleRate = 24000,
            outputGain = 0.90f,
            softLimiter = true,
        )
        assertEquals(0, stats.clippedBeforeLimit)
        val maxAbs = pcm16.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue("Expected boosted clean level > 15000, got $maxAbs", maxAbs > 15_000)
        assertTrue("Expected safe headroom < 30000, got $maxAbs", maxAbs < 30_000)
    }

    @Test
    fun ttsVoiceSettingsSanitizesAndDefaultsBalanced() {
        val defaults = TtsVoiceSettings()
        assertEquals(0.98f, defaults.speed, 0.001f)
        assertEquals(6, defaults.numSteps)
        assertTrue(defaults.softLimiterEnabled)
        assertTrue(defaults.warmthFilterEnabled)
        val clamped = TtsVoiceSettings(speed = 5f, numSteps = 99, guidanceScale = 0.1f, outputGain = 2f).sanitized
        assertEquals(1.40f, clamped.speed, 0.001f)
        assertEquals(10, clamped.numSteps)
        assertEquals(1.0f, clamped.guidanceScale, 0.001f)
        assertEquals(1.0f, clamped.outputGain, 0.001f)
    }

    @Test
    fun linearResamplerProducesExpectedLength() {
        val src = FloatArray(48_000) { 0.5f }
        val dst = ReferenceAudioDecoder.resampleLinear(src, 48_000, 24_000)
        assertEquals(24_000, dst.size)
        assertEquals(0.5f, dst[100], 0.001f)
    }
}
