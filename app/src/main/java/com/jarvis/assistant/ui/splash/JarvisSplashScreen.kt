package com.jarvis.assistant.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.R
import com.jarvis.assistant.ui.motion.SplashTimings
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

const val SPLASH_ROOT_TEST_TAG = "jarvis_splash_root"
const val SPLASH_WORDMARK_TEST_TAG = "jarvis_splash_wordmark"
const val SPLASH_SKIP_HINT_TEST_TAG = "jarvis_splash_skip_hint"

@Composable
fun JarvisSplashScreen(
    reducedMotion: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    var hasFinished by remember { mutableStateOf(false) }

    val finishOnce = remember {
        {
            if (!hasFinished) {
                hasFinished = true
                currentOnFinished()
            }
        }
    }

    val durationMs = SplashTimings.splashDurationMs(reducedMotion)
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val wordmarkAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(durationMs)
            finishOnce()
        } else {
            wordmarkAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }
    }

    LaunchedEffect(reducedMotion) {
        if (!reducedMotion) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = durationMs.toInt(), easing = FastOutSlowInEasing),
            )
            finishOnce()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "hud_splash_rings")
    val outerAngle by if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 10_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "outer_ring_rotation",
        )
    }

    val innerAngle by if (reducedMotion) {
        remember { mutableStateOf(0f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 360f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 7_500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "inner_ring_rotation",
        )
    }

    val corePulse by if (reducedMotion) {
        remember { mutableStateOf(0.85f) }
    } else {
        infiniteTransition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "core_pulse",
        )
    }

    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val splashDescription = stringResource(R.string.splash_content_description)
    val skipHint = stringResource(R.string.splash_tap_to_skip)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(hudColors.voidBackground)
            .testTag(SPLASH_ROOT_TEST_TAG)
            .semantics {
                contentDescription = splashDescription
                onClick(label = skipHint) {
                    finishOnce()
                    true
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = finishOnce,
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val isLargeScreen = maxWidth >= 600.dp
        val ringSize = if (isLargeScreen) 236.dp else 184.dp

        // Subtle radial ambient glow behind the ring
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            hudColors.cyanAccent.copy(alpha = 0.085f),
                            hudColors.voidBackground,
                        ),
                        radius = if (isLargeScreen) 900f else 620f,
                    ),
                ),
        )

        // Centered ring + wordmark composition
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Canvas(
                modifier = Modifier.size(ringSize),
            ) {
                drawHudRing(
                    outerAngle = outerAngle,
                    innerAngle = innerAngle,
                    progress = progress.value,
                    corePulse = corePulse,
                    hairline = hudColors.hairlineBorder,
                    cyan = hudColors.cyanAccent,
                    iceBlue = hudColors.iceBlue,
                    cyanHairline = hudColors.cyanHairline,
                    amber = hudColors.amberStatus,
                )
            }

            Spacer(modifier = Modifier.height(if (isLargeScreen) 36.dp else 28.dp))

            Text(
                text = stringResource(R.string.splash_wordmark),
                style = hudTypography.wordmark.copy(
                    fontSize = if (isLargeScreen) hudTypography.wordmark.fontSize * 1.15f else hudTypography.wordmark.fontSize,
                ),
                color = hudColors.textPrimary,
                modifier = Modifier
                    .testTag(SPLASH_WORDMARK_TEST_TAG)
                    .graphicsLayer {
                        alpha = wordmarkAlpha.value
                        translationY = if (reducedMotion) 0f else (1f - wordmarkAlpha.value) * 14f
                    },
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer { alpha = wordmarkAlpha.value * 0.92f },
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(color = hudColors.amberStatus, shape = CircleShape),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (reducedMotion) R.string.splash_subtitle_reduced else R.string.splash_subtitle,
                    ),
                    style = hudTypography.eyebrow,
                    color = hudColors.textSecondary,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Hairline progress sweep
            Box(
                modifier = Modifier
                    .width(if (isLargeScreen) 240.dp else 188.dp)
                    .height(2.dp)
                    .background(hudColors.hairlineBorder),
            ) {
                Box(
                    modifier = Modifier
                        .width((if (isLargeScreen) 240.dp else 188.dp) * progress.value)
                        .height(2.dp)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = listOf(hudColors.cyanHairline, hudColors.cyanAccent, hudColors.iceBlue),
                            ),
                        ),
                )
            }
        }

        // Bottom tap-to-skip cue
        Text(
            text = skipHint,
            style = hudTypography.eyebrow,
            color = hudColors.textMuted,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isLargeScreen) 40.dp else 28.dp)
                .testTag(SPLASH_SKIP_HINT_TEST_TAG)
                .graphicsLayer { alpha = 0.72f * wordmarkAlpha.value },
        )
    }
}

private fun DrawScope.drawHudRing(
    outerAngle: Float,
    innerAngle: Float,
    progress: Float,
    corePulse: Float,
    hairline: Color,
    cyan: Color,
    iceBlue: Color,
    cyanHairline: Color,
    amber: Color,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val maxRadius = size.minDimension / 2f
    val outerRadius = maxRadius * 0.90f
    val progressRadius = maxRadius * 0.78f
    val innerRadius = maxRadius * 0.56f
    val tickInner = maxRadius * 0.86f
    val tickOuter = maxRadius * 0.96f

    // Faint base calibration circle
    drawCircle(
        color = hairline,
        radius = outerRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )

    // 24 subtle calibration ticks around perimeter
    val tickCount = 24
    for (i in 0 until tickCount) {
        val angleRad = (i * (360f / tickCount)) * (PI / 180.0)
        val isMajor = i % 6 == 0
        val startR = if (isMajor) tickInner - 4.dp.toPx() else tickInner
        val endR = if (isMajor) tickOuter + 2.dp.toPx() else tickOuter
        val start = Offset(
            x = center.x + (cos(angleRad) * startR).toFloat(),
            y = center.y + (sin(angleRad) * startR).toFloat(),
        )
        val end = Offset(
            x = center.x + (cos(angleRad) * endR).toFloat(),
            y = center.y + (sin(angleRad) * endR).toFloat(),
        )
        drawLine(
            color = if (isMajor) cyan.copy(alpha = 0.72f) else hairline.copy(alpha = 0.85f),
            start = start,
            end = end,
            strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx(),
            cap = StrokeCap.Round,
        )
    }

    // Outer slowly rotating segmented arcs
    rotate(degrees = outerAngle, pivot = center) {
        val arcTopLeft = Offset(center.x - outerRadius, center.y - outerRadius)
        val arcSize = Size(outerRadius * 2f, outerRadius * 2f)
        drawArc(
            color = cyan,
            startAngle = -72f,
            sweepAngle = 104f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = iceBlue.copy(alpha = 0.65f),
            startAngle = 108f,
            sweepAngle = 86f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        // Warm amber status notch mounted on the rotating outer arc
        val notchRad = (-90.0) * (PI / 180.0)
        drawCircle(
            color = amber,
            radius = 3.2.dp.toPx(),
            center = Offset(
                x = center.x + (cos(notchRad) * outerRadius).toFloat(),
                y = center.y + (sin(notchRad) * outerRadius).toFloat(),
            ),
        )
    }

    // Progress arc sweep
    drawCircle(
        color = cyanHairline.copy(alpha = 0.35f),
        radius = progressRadius,
        center = center,
        style = Stroke(width = 1.dp.toPx()),
    )
    drawArc(
        color = iceBlue.copy(alpha = 0.88f),
        startAngle = -90f,
        sweepAngle = 360f * progress.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(center.x - progressRadius, center.y - progressRadius),
        size = Size(progressRadius * 2f, progressRadius * 2f),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
    )

    // Counter-rotating inner telemetry ring
    rotate(degrees = innerAngle, pivot = center) {
        val innerTopLeft = Offset(center.x - innerRadius, center.y - innerRadius)
        val innerSize = Size(innerRadius * 2f, innerRadius * 2f)
        drawCircle(
            color = cyanHairline.copy(alpha = 0.55f),
            radius = innerRadius,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawArc(
            color = cyan.copy(alpha = 0.85f),
            startAngle = 20f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = innerTopLeft,
            size = innerSize,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
            color = cyan.copy(alpha = 0.55f),
            startAngle = 200f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = innerTopLeft,
            size = innerSize,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
        )
    }

    // Subtle pulsing geometric core
    drawCircle(
        color = cyan.copy(alpha = 0.16f * corePulse),
        radius = maxRadius * 0.24f * (0.94f + 0.06f * corePulse),
        center = center,
    )
    drawCircle(
        color = iceBlue.copy(alpha = 0.88f * corePulse),
        radius = maxRadius * 0.14f,
        center = center,
        style = Stroke(width = 1.4.dp.toPx()),
    )
    drawCircle(
        color = cyan.copy(alpha = 0.9f),
        radius = 4.dp.toPx(),
        center = center,
    )
}

@Preview(name = "Splash - Tablet", widthDp = 1280, heightDp = 800, showBackground = true)
@Preview(name = "Splash - Phone", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
private fun JarvisSplashScreenPreview() {
    JarvisTheme {
        JarvisSplashScreen(reducedMotion = false, onFinished = {})
    }
}
