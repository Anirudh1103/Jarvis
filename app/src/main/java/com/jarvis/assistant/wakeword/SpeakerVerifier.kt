package com.jarvis.assistant.wakeword

import com.jarvis.assistant.onboarding.SampleQuality
import com.jarvis.assistant.onboarding.VoiceSampleMetrics
import com.jarvis.assistant.onboarding.VoiceprintEnrollmentData
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class SpeakerVerificationResult(
    val authorized: Boolean,
    val score: Float,
    val reason: String,
)

/**
 * Clean pluggable interface for on-device single-speaker voiceprint verification.
 * Swap [OnDeviceEmbeddingSpeakerVerifier] with a TFLite/ONNX speaker-ID model
 * (e.g., ECAPA-TDNN / Resemblyzer) without changing [WakeWordForegroundService] or UI.
 */
interface SpeakerVerifier {
    fun isEnrolled(): Boolean
    fun getThreshold(): Float
    fun setThreshold(threshold: Float)
    fun enrollEmbeddings(embeddings: List<FloatArray>): Boolean
    fun verify(audioFrame: ShortArray): SpeakerVerificationResult
    fun isAuthorizedUser(audioFrame: ShortArray): Boolean = verify(audioFrame).authorized
    fun clearVoiceprint()
}

/**
 * Lightweight, dependency-free pure-Kotlin acoustic analyzer computing SNR, RMS,
 * clipping count, and a normalized 8-band energy/zero-crossing fingerprint vector.
 * Runs 100% locally in memory.
 */
object AcousticSampleAnalyzer {
    private const val CLIP_THRESHOLD = 32_000
    private const val FEATURE_BANDS = 8
    const val MIN_GOOD_SNR_DB = 10.0f
    const val MIN_GOOD_RMS = 0.025f

    fun analyzeSample(
        id: String,
        pcm: ShortArray,
        isSimulated: Boolean = false,
    ): VoiceSampleMetrics {
        if (pcm.isEmpty()) {
            return VoiceSampleMetrics(
                id = id,
                snrDb = 0f,
                rmsNormalized = 0f,
                peakNormalized = 0f,
                clippedSamples = 0,
                quality = SampleQuality.TOO_QUIET,
                featureVector = List(FEATURE_BANDS) { 0f },
                isSimulated = isSimulated,
            )
        }

        var sumSq = 0.0
        var peak = 0
        var clipped = 0
        for (sample in pcm) {
            val v = sample.toInt()
            val absV = abs(v)
            if (absV > peak) peak = absV
            if (absV >= CLIP_THRESHOLD) clipped += 1
            val norm = v / 32768.0
            sumSq += norm * norm
        }
        val rms = sqrt(sumSq / pcm.size).toFloat()
        val peakNorm = (peak / 32768.0f).coerceIn(0f, 1f)

        // Estimate noise floor from quietest 20% of chunks
        val chunkSize = (pcm.size / 10).coerceAtLeast(1)
        val chunkRms = mutableListOf<Double>()
        var idx = 0
        while (idx < pcm.size) {
            val end = minOf(idx + chunkSize, pcm.size)
            var cSq = 0.0
            for (j in idx until end) {
                val n = pcm[j] / 32768.0
                cSq += n * n
            }
            chunkRms.add(sqrt(cSq / (end - idx)))
            idx = end
        }
        chunkRms.sort()
        val noiseFloor = chunkRms.take((chunkRms.size / 5).coerceAtLeast(1)).average().coerceAtLeast(0.0005)
        val snrDb = (20.0 * log10((rms.toDouble().coerceAtLeast(0.0005)) / noiseFloor)).toFloat()
            .coerceIn(0f, 60f)

        val quality = when {
            clipped > (pcm.size * 0.01f).coerceAtLeast(4f) -> SampleQuality.CLIPPING
            rms < MIN_GOOD_RMS -> SampleQuality.TOO_QUIET
            snrDb < MIN_GOOD_SNR_DB -> SampleQuality.NOISY
            else -> SampleQuality.GOOD
        }

        return VoiceSampleMetrics(
            id = id,
            snrDb = snrDb,
            rmsNormalized = rms,
            peakNormalized = peakNorm,
            clippedSamples = clipped,
            quality = quality,
            featureVector = extractFingerprint(pcm).toList(),
            isSimulated = isSimulated,
        )
    }

    fun extractFingerprint(pcm: ShortArray): FloatArray {
        if (pcm.isEmpty()) return FloatArray(FEATURE_BANDS)
        val vec = FloatArray(FEATURE_BANDS)
        val segLen = (pcm.size / FEATURE_BANDS).coerceAtLeast(1)
        var normSq = 0.0
        for (b in 0 until FEATURE_BANDS) {
            val start = b * segLen
            val end = if (b == FEATURE_BANDS - 1) pcm.size else minOf(start + segLen, pcm.size)
            if (start >= end) continue
            var sq = 0.0
            var zeroCrossings = 0
            for (i in start until end) {
                val n = pcm[i] / 32768.0
                sq += n * n
                if (i > start && ((pcm[i] >= 0 && pcm[i - 1] < 0) || (pcm[i] < 0 && pcm[i - 1] >= 0))) {
                    zeroCrossings += 1
                }
            }
            val segRms = sqrt(sq / (end - start))
            val zcr = zeroCrossings.toDouble() / (end - start).coerceAtLeast(1)
            val combined = (segRms * 0.75 + zcr * 0.25).toFloat()
            vec[b] = combined
            normSq += (combined * combined).toDouble()
        }
        val norm = sqrt(normSq).toFloat()
        if (norm > 1e-6f) {
            for (i in vec.indices) vec[i] /= norm
        }
        return vec
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.isEmpty() || b.isEmpty() || a.size != b.size) return 0f
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }
        val denom = sqrt(normA) * sqrt(normB)
        return if (denom <= 1e-8) 0f else (dot / denom).toFloat().coerceIn(0f, 1f)
    }

    fun createSimulatedSample(index: Int): VoiceSampleMetrics {
        val vec = FloatArray(FEATURE_BANDS) { i ->
            val base = 0.35f + (i % 4) * 0.14f + (index * 0.015f)
            base
        }
        val norm = sqrt(vec.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-5f)
        for (i in vec.indices) vec[i] /= norm
        return VoiceSampleMetrics(
            id = "sample-sim-$index-${System.currentTimeMillis()}",
            snrDb = 22.4f + (index % 3) * 1.3f,
            rmsNormalized = 0.16f,
            peakNormalized = 0.58f,
            clippedSamples = 0,
            quality = SampleQuality.GOOD,
            featureVector = vec.toList(),
            isSimulated = true,
        )
    }
}

/**
 * Default on-device [SpeakerVerifier] comparing cosine similarity of local audio
 * fingerprints against the enrolled centroid. Designed as a clean placeholder slot
 * for a full neural voiceprint model (e.g., ECAPA-TDNN ONNX/TFLite) later.
 */
class OnDeviceEmbeddingSpeakerVerifier(
    initialThreshold: Float = VoiceprintEnrollmentData.DEFAULT_SPEAKER_THRESHOLD,
) : SpeakerVerifier {
    @Volatile
    private var centroid: FloatArray? = null

    @Volatile
    private var threshold: Float = initialThreshold.coerceIn(
        VoiceprintEnrollmentData.MIN_SPEAKER_THRESHOLD,
        VoiceprintEnrollmentData.MAX_SPEAKER_THRESHOLD,
    )

    override fun isEnrolled(): Boolean = centroid != null

    override fun getThreshold(): Float = threshold

    override fun setThreshold(threshold: Float) {
        this.threshold = threshold.coerceIn(
            VoiceprintEnrollmentData.MIN_SPEAKER_THRESHOLD,
            VoiceprintEnrollmentData.MAX_SPEAKER_THRESHOLD,
        )
    }

    override fun enrollEmbeddings(embeddings: List<FloatArray>): Boolean {
        val valid = embeddings.filter { it.isNotEmpty() }
        if (valid.size < VoiceprintEnrollmentData.MIN_ENROLLMENT_SAMPLES) {
            centroid = null
            return false
        }
        val dim = valid.first().size
        if (valid.any { it.size != dim }) return false
        val avg = FloatArray(dim)
        valid.forEach { vec ->
            for (i in 0 until dim) avg[i] += vec[i]
        }
        var normSq = 0.0
        for (i in 0 until dim) {
            avg[i] /= valid.size.toFloat()
            normSq += avg[i] * avg[i]
        }
        val norm = sqrt(normSq).toFloat()
        if (norm > 1e-6f) {
            for (i in 0 until dim) avg[i] /= norm
        }
        centroid = avg
        return true
    }

    override fun verify(audioFrame: ShortArray): SpeakerVerificationResult {
        val ref = centroid ?: return SpeakerVerificationResult(
            authorized = false,
            score = 0f,
            reason = "No enrolled voiceprint found.",
        )
        val probe = AcousticSampleAnalyzer.extractFingerprint(audioFrame)
        val score = AcousticSampleAnalyzer.cosineSimilarity(ref, probe)
        val pass = score >= threshold
        return SpeakerVerificationResult(
            authorized = pass,
            score = score,
            reason = if (pass) {
                "Authorized speaker (${(score * 100).toInt()}% ≥ ${(threshold * 100).toInt()}%)"
            } else {
                "Rejected voice (${(score * 100).toInt()}% < ${(threshold * 100).toInt()}%)"
            },
        )
    }

    override fun clearVoiceprint() {
        centroid = null
    }
}

/**
 * Process-wide holder sharing the live [SpeakerVerifier] instance between Onboarding,
 * Settings, and [WakeWordForegroundService].
 */
object ActiveSpeakerVerifierHolder {
    val verifier: SpeakerVerifier = OnDeviceEmbeddingSpeakerVerifier()

    fun syncFromEnrollment(enrollment: VoiceprintEnrollmentData) {
        verifier.setThreshold(enrollment.threshold)
        val embeddings = enrollment.samples
            .filter { it.quality.isUsable && it.featureVector.isNotEmpty() }
            .map { it.featureVector.toFloatArray() }
        if (embeddings.size >= VoiceprintEnrollmentData.MIN_ENROLLMENT_SAMPLES) {
            verifier.enrollEmbeddings(embeddings)
        } else {
            verifier.clearVoiceprint()
        }
    }
}
