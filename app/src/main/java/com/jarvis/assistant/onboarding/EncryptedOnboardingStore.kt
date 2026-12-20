package com.jarvis.assistant.onboarding

import android.content.Context
import com.jarvis.assistant.security.AndroidKeystoreAesGcmCipher
import com.jarvis.assistant.security.KeyValueStore
import com.jarvis.assistant.security.SecretCipher
import com.jarvis.assistant.security.SharedPreferencesKeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Base64

/**
 * Encrypts profile, optional health context, and voiceprint metadata at rest using
 * the existing Android Keystore AES-256-GCM [SecretCipher].
 *
 * Raw profile/health strings are NEVER persisted in plaintext or sent to cloud APIs
 * unless [HealthContextData.allowCloudContextSharing] is explicitly enabled by the user.
 */
class EncryptedOnboardingStore(
    private val store: KeyValueStore,
    private val cipher: SecretCipher,
) {
    private val _data = MutableStateFlow(load())
    val data: StateFlow<OnboardingData> = _data.asStateFlow()

    fun load(): OnboardingData {
        val completed = store.getString(KEY_COMPLETED)?.toBooleanStrictOrNull() ?: false
        val profile = UserProfileData(
            displayName = readSecret(KEY_PROFILE_NAME),
            preferredAddress = readSecret(KEY_PREFERRED_ADDRESS),
            forceReducedMotion = store.getString(KEY_FORCE_REDUCED_MOTION)?.toBooleanStrictOrNull() ?: false,
            largerHudText = store.getString(KEY_LARGER_HUD_TEXT)?.toBooleanStrictOrNull() ?: false,
        )
        val health = HealthContextData(
            healthGoals = readSecret(KEY_HEALTH_GOALS),
            healthConstraints = readSecret(KEY_HEALTH_CONSTRAINTS),
            notes = readSecret(KEY_HEALTH_NOTES),
            allowLocalContextSharing = store.getString(KEY_ALLOW_LOCAL_CTX)?.toBooleanStrictOrNull() ?: true,
            allowCloudContextSharing = store.getString(KEY_ALLOW_CLOUD_CTX)?.toBooleanStrictOrNull() ?: false,
        )
        val lockEnabled = store.getString(KEY_SPEAKER_LOCK)?.toBooleanStrictOrNull() ?: false
        val threshold = store.getString(KEY_SPEAKER_THRESHOLD)?.toFloatOrNull()
            ?.coerceIn(
                VoiceprintEnrollmentData.MIN_SPEAKER_THRESHOLD,
                VoiceprintEnrollmentData.MAX_SPEAKER_THRESHOLD,
            )
            ?: VoiceprintEnrollmentData.DEFAULT_SPEAKER_THRESHOLD
        val enrolledAt = store.getString(KEY_ENROLLED_AT)?.toLongOrNull()
        val samples = decodeSamples(readSecret(KEY_VOICEPRINT_SAMPLES))

        return OnboardingData(
            completed = completed,
            profile = profile,
            healthContext = health,
            voiceprint = VoiceprintEnrollmentData(
                samples = samples,
                singleSpeakerLockEnabled = lockEnabled,
                threshold = threshold,
                enrolledAtEpochMs = enrolledAt,
            ),
        )
    }

    fun saveProfile(profile: UserProfileData) {
        writeSecret(KEY_PROFILE_NAME, profile.displayName.trim())
        writeSecret(KEY_PREFERRED_ADDRESS, profile.preferredAddress.trim())
        store.putString(KEY_FORCE_REDUCED_MOTION, profile.forceReducedMotion.toString())
        store.putString(KEY_LARGER_HUD_TEXT, profile.largerHudText.toString())
        _data.value = _data.value.copy(profile = profile.copy(
            displayName = profile.displayName.trim(),
            preferredAddress = profile.preferredAddress.trim(),
        ))
    }

    fun saveHealthContext(health: HealthContextData) {
        writeSecret(KEY_HEALTH_GOALS, health.healthGoals.trim())
        writeSecret(KEY_HEALTH_CONSTRAINTS, health.healthConstraints.trim())
        writeSecret(KEY_HEALTH_NOTES, health.notes.trim())
        store.putString(KEY_ALLOW_LOCAL_CTX, health.allowLocalContextSharing.toString())
        store.putString(KEY_ALLOW_CLOUD_CTX, health.allowCloudContextSharing.toString())
        _data.value = _data.value.copy(
            healthContext = health.copy(
                healthGoals = health.healthGoals.trim(),
                healthConstraints = health.healthConstraints.trim(),
                notes = health.notes.trim(),
            ),
        )
    }

    fun saveVoiceprint(voiceprint: VoiceprintEnrollmentData) {
        val clampedThreshold = voiceprint.threshold.coerceIn(
            VoiceprintEnrollmentData.MIN_SPEAKER_THRESHOLD,
            VoiceprintEnrollmentData.MAX_SPEAKER_THRESHOLD,
        )
        val normalized = voiceprint.copy(
            threshold = clampedThreshold,
            enrolledAtEpochMs = if (voiceprint.isEnrolled) {
                voiceprint.enrolledAtEpochMs ?: System.currentTimeMillis()
            } else {
                null
            },
        )
        writeSecret(KEY_VOICEPRINT_SAMPLES, encodeSamples(normalized.samples))
        store.putString(KEY_SPEAKER_LOCK, normalized.singleSpeakerLockEnabled.toString())
        store.putString(KEY_SPEAKER_THRESHOLD, clampedThreshold.toString())
        val ts = normalized.enrolledAtEpochMs
        if (ts != null) {
            store.putString(KEY_ENROLLED_AT, ts.toString())
        } else {
            store.remove(KEY_ENROLLED_AT)
        }
        _data.value = _data.value.copy(voiceprint = normalized)
    }

    fun setCompleted(completed: Boolean) {
        store.putString(KEY_COMPLETED, completed.toString())
        _data.value = _data.value.copy(completed = completed)
    }

    fun clearVoiceprint() {
        store.remove(KEY_VOICEPRINT_SAMPLES)
        store.remove(KEY_ENROLLED_AT)
        store.putString(KEY_SPEAKER_LOCK, "false")
        _data.value = _data.value.copy(
            voiceprint = VoiceprintEnrollmentData(
                threshold = _data.value.voiceprint.threshold,
            ),
        )
    }

    private fun writeSecret(key: String, value: String) {
        if (value.isEmpty()) {
            store.remove(key)
        } else {
            store.putString(key, cipher.encrypt(value))
        }
    }

    private fun readSecret(key: String): String {
        val raw = store.getString(key) ?: return ""
        return cipher.decrypt(raw).orEmpty()
    }

    private fun encodeSamples(samples: List<VoiceSampleMetrics>): String {
        if (samples.isEmpty()) return ""
        val enc = Base64.getEncoder()
        return samples.joinToString("\n") { s ->
            val idEnc = enc.encodeToString(s.id.toByteArray(Charsets.UTF_8))
            val vecEnc = s.featureVector.joinToString(",") { it.toString() }
            listOf(idEnc, s.snrDb, s.rmsNormalized, s.peakNormalized, s.clippedSamples, s.quality.name, s.isSimulated, vecEnc)
                .joinToString("|")
        }
    }

    private fun decodeSamples(encoded: String): List<VoiceSampleMetrics> {
        if (encoded.isBlank()) return emptyList()
        val dec = Base64.getDecoder()
        return encoded.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 8) return@mapNotNull null
            try {
                val id = String(dec.decode(parts[0]), Charsets.UTF_8)
                val quality = SampleQuality.entries.firstOrNull { it.name == parts[5] } ?: SampleQuality.GOOD
                val vec = parts[7].split(",").mapNotNull { it.toFloatOrNull() }
                VoiceSampleMetrics(
                    id = id,
                    snrDb = parts[1].toFloat(),
                    rmsNormalized = parts[2].toFloat(),
                    peakNormalized = parts[3].toFloat(),
                    clippedSamples = parts[4].toInt(),
                    quality = quality,
                    isSimulated = parts[6].toBooleanStrictOrNull() ?: false,
                    featureVector = vec,
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "jarvis_onboarding_encrypted"
        const val KEY_COMPLETED = "onboarding_completed"
        const val KEY_PROFILE_NAME = "enc_profile_name"
        const val KEY_PREFERRED_ADDRESS = "enc_preferred_address"
        const val KEY_FORCE_REDUCED_MOTION = "force_reduced_motion"
        const val KEY_LARGER_HUD_TEXT = "larger_hud_text"
        const val KEY_HEALTH_GOALS = "enc_health_goals"
        const val KEY_HEALTH_CONSTRAINTS = "enc_health_constraints"
        const val KEY_HEALTH_NOTES = "enc_health_notes"
        const val KEY_ALLOW_LOCAL_CTX = "allow_local_context_sharing"
        const val KEY_ALLOW_CLOUD_CTX = "allow_cloud_context_sharing"
        const val KEY_VOICEPRINT_SAMPLES = "enc_voiceprint_samples"
        const val KEY_SPEAKER_LOCK = "single_speaker_lock_enabled"
        const val KEY_SPEAKER_THRESHOLD = "speaker_verify_threshold"
        const val KEY_ENROLLED_AT = "voiceprint_enrolled_at"

        fun create(context: Context): EncryptedOnboardingStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return EncryptedOnboardingStore(
                store = SharedPreferencesKeyValueStore(prefs),
                cipher = AndroidKeystoreAesGcmCipher(),
            )
        }
    }
}
