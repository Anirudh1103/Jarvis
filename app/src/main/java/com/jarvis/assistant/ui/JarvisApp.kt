package com.jarvis.assistant.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.motion.rememberReducedMotionEnabled
import com.jarvis.assistant.ui.splash.JarvisSplashScreen
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel

const val CHAT_HOST_TEST_TAG = "jarvis_chat_host"

@Composable
fun JarvisApp(
    reducedMotionOverride: Boolean? = null,
) {
    val reducedMotion = reducedMotionOverride ?: rememberReducedMotionEnabled()
    var showSplash by rememberSaveable { mutableStateOf(true) }
    val transitionMs = SplashTimings.exitTransitionMs(reducedMotion)

    AnimatedContent(
        targetState = showSplash,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(transitionMs)) togetherWith fadeOut(tween(transitionMs))
            } else {
                (fadeIn(tween(transitionMs)) + scaleIn(initialScale = 0.985f, animationSpec = tween(transitionMs))) togetherWith
                    fadeOut(tween(transitionMs))
            }
        },
        label = "jarvis_root_transition",
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisTheme.hudColors.voidBackground),
    ) { isSplashVisible ->
        if (isSplashVisible) {
            JarvisSplashScreen(
                reducedMotion = reducedMotion,
                onFinished = { showSplash = false },
            )
        } else {
            ChatDestinationPlaceholder()
        }
    }
}

@Composable
private fun ChatDestinationPlaceholder() {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(hudColors.voidBackground)
            .statusBarsPadding()
            .padding(24.dp)
            .testTag(CHAT_HOST_TEST_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .hudPanel(
                    backgroundColor = hudColors.surfaceElevated,
                    borderColor = hudColors.hairlineBorder,
                )
                .padding(horizontal = 32.dp, vertical = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(hudColors.cyanAccent, CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SYSTEM ONLINE · PHASE 1",
                    style = hudTypography.eyebrow,
                    color = hudColors.cyanAccent,
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "J.A.R.V.I.S.",
                style = hudTypography.wordmark,
                color = hudColors.textPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "HUD theme & splash handoff complete. Chat shell arrives in JARVIS-21 / JARVIS-22.",
                style = MaterialTheme.typography.bodyMedium,
                color = hudColors.textSecondary,
            )
        }
    }
}
