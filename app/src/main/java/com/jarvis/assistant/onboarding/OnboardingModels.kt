package com.jarvis.assistant.onboarding

import androidx.compose.runtime.Immutable

@Immutable
data class UserProfileData(
    val displayName: String = "",
    val preferredAddress: String = "",
    val forceReducedMotion: Boolean = false,
    val largerHudText: Boolean = false,
)

@Immutable
data class HealthContextData(
    val healthGoals: String = "",
    val healthConstraints: String = "",
    val notes: String = "",
    val allowLocalContextSharing: Boolean = true,
    val allowCloudContextSharing: Boolean = false,
) {
    val hasAnyContent: Boolean
        get() = healthGoals.isNotBlank() || healthConstraints.isNotBlank() || notes.isNotBlank()
}

enum class SampleQuality(val label: String, val isUsable: Boolean) {
    GOOD("GOOD", isUsable = true),
    TOO_QUIET("TOO QUIET", isUsable = false),
    CLIPPING("CLIPPING", isUsable = false),
    NOISY("LOW SNR", isUsable = false),
}

@Immutable
data class VoiceSampleMetrics(
    val id: String,
    val snrDb: Float,
    val rmsNormalized: Float,
    val peakNormalized: Float,
    val clippedSamples: Int,
    val quality: SampleQuality,
    val featureVector: List<Float>,
    val isSimulated: Boolean = false,
)

@Immutable
data class VoiceprintEnrollmentData(
    val samples: List<VoiceSampleMetrics> = emptyList(),
    val singleSpeakerLockEnabled: Boolean = false,
    val threshold: Float = DEFAULT_SPEAKER_THRESHOLD,
    val enrolledAtEpochMs: Long? = null,
) {
    val isEnrolled: Boolean
        get() = samples.count { it.quality.isUsable } >= MIN_ENROLLMENT_SAMPLES

    companion object {
        const val MIN_ENROLLMENT_SAMPLES = 3
        const val MAX_ENROLLMENT_SAMPLES = 5
        const val DEFAULT_SPEAKER_THRESHOLD = 0.72f
        const val MIN_SPEAKER_THRESHOLD = 0.50f
        const val MAX_SPEAKER_THRESHOLD = 0.95f
    }
}

@Immutable
data class OnboardingData(
    val completed: Boolean = false,
    val profile: UserProfileData = UserProfileData(),
    val healthContext: HealthContextData = HealthContextData(),
    val voiceprint: VoiceprintEnrollmentData = VoiceprintEnrollmentData(),
) {
    override fun toString(): String =
        "OnboardingData(completed=$completed, hasName=${profile.displayName.isNotBlank()}, " +
            "hasHealthContext=${healthContext.hasAnyContent}, cloudOptIn=${healthContext.allowCloudContextSharing}, " +
            "voiceSamples=${voiceprint.samples.size}, speakerLock=${voiceprint.singleSpeakerLockEnabled})"
}
