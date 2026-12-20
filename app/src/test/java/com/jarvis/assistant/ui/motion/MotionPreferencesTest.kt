package com.jarvis.assistant.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionPreferencesTest {
    @Test
    fun animatedSplashDurationIsWithinSpecWindow() {
        val duration = SplashTimings.splashDurationMs(reducedMotion = false)
        assertTrue("Expected splash duration within 1200..1800ms, got $duration", duration in 1_200L..1_800L)
    }

    @Test
    fun reducedMotionUsesShorterDurationAndExit() {
        assertTrue(
            SplashTimings.splashDurationMs(reducedMotion = true) <
                SplashTimings.splashDurationMs(reducedMotion = false),
        )
        assertTrue(
            SplashTimings.exitTransitionMs(reducedMotion = true) <
                SplashTimings.exitTransitionMs(reducedMotion = false),
        )
    }

    @Test
    fun animatorScaleZeroEnablesReducedMotion() {
        assertTrue(MotionPreferences.isReducedMotionScale(0f))
        assertFalse(MotionPreferences.isReducedMotionScale(0.5f))
        assertFalse(MotionPreferences.isReducedMotionScale(1f))
        assertEquals(SplashTimings.REDUCED_MOTION_DURATION_MS, SplashTimings.splashDurationMs(true))
    }
}
