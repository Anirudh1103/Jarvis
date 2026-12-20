package com.jarvis.assistant.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jarvis.assistant.ui.components.JarvisOrbitalIdentity
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.delay

const val SPLASH_ROOT_TEST_TAG = "jarvis_splash_root"

/**
 * Exact `01 · Splash` screen from Figma (Dark Obsidian & Light Alabaster).
 * Tap anywhere to skip; respects reduced motion.
 */
@Composable
fun JarvisSplashScreen(
    reducedMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    var done by remember { mutableStateOf(false) }
    val finishOnce = remember {
        {
            if (!done) {
                done = true
                currentOnFinished()
            }
        }
    }

    val durationMs = SplashTimings.splashDurationMs(reducedMotion)
    val fade = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            fade.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
        delay((durationMs - if (reducedMotion) 0L else 480L).coerceAtLeast(100L))
        finishOnce()
    }

    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .testTag(SPLASH_ROOT_TEST_TAG)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = finishOnce,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 22.dp),
    ) {
        val wide = maxWidth >= 700.dp

        // Top telemetry row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "J / SYSTEM BOOT", style = type.mono, color = colors.muted)
            Text(text = "01 / 07", style = type.mono, color = colors.muted)
        }

        // Centered Orbital Identity + Wordmark + Gold initializing dot
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { alpha = fade.value },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            JarvisOrbitalIdentity(
                size = if (wide) 268.dp else 210.dp,
                reducedMotion = reducedMotion,
            )
            Spacer(modifier = Modifier.height(if (wide) 42.dp else 30.dp))
            Text(
                text = "JARVIS",
                style = type.wordmark.copy(
                    fontSize = if (wide) 54.sp else 40.sp,
                    letterSpacing = if (wide) 18.sp else 12.sp,
                ),
                color = colors.ink,
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).background(colors.gold, CircleShape))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "INITIALIZING PERSONAL SYSTEM",
                    style = type.mono,
                    color = colors.gold,
                )
            }
        }

        // Bottom telemetry row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = "CORE / 01", style = type.mono, color = colors.muted)
            Text(text = "BUILD 1.0.0", style = type.mono, color = colors.muted)
        }
    }
}
