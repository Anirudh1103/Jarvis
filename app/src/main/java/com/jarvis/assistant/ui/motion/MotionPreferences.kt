package com.jarvis.assistant.ui.motion

import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

object SplashTimings {
    const val ANIMATED_DURATION_MS = 1_500L
    const val REDUCED_MOTION_DURATION_MS = 550L
    const val EXIT_TRANSITION_MS = 320
    const val REDUCED_EXIT_TRANSITION_MS = 150

    fun splashDurationMs(reducedMotion: Boolean): Long =
        if (reducedMotion) REDUCED_MOTION_DURATION_MS else ANIMATED_DURATION_MS

    fun exitTransitionMs(reducedMotion: Boolean): Int =
        if (reducedMotion) REDUCED_EXIT_TRANSITION_MS else EXIT_TRANSITION_MS
}

object MotionPreferences {
    fun isReducedMotionScale(animatorDurationScale: Float): Boolean =
        animatorDurationScale <= 0f

    fun isReducedMotionEnabled(context: Context): Boolean {
        val scale = try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            )
        } catch (_: SecurityException) {
            1f
        }
        return isReducedMotionScale(scale)
    }
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        MotionPreferences.isReducedMotionEnabled(context)
    }
}
