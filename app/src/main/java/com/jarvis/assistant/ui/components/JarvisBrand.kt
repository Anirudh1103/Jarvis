package com.jarvis.assistant.ui.components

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The signature 4-point JARVIS orbital star glyph seen across every Figma screen.
 */
@Composable
fun JarvisStarGlyph(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension * 0.44f
        val k = r * 0.24f
        val path = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + k * 0.4f, cy - k * 0.4f, cx + r, cy)
            quadraticTo(cx + k * 0.4f, cy + k * 0.4f, cx, cy + r)
            quadraticTo(cx - k * 0.4f, cy + k * 0.4f, cx - r, cy)
            quadraticTo(cx - k * 0.4f, cy - k * 0.4f, cx, cy - r)
            close()
        }
        drawPath(path, tint, style = Stroke(width = (this.size.minDimension * 0.085f).coerceAtLeast(1.3.dp.toPx()), join = StrokeJoin.Round))
    }
}

/**
 * Signature orbital ring identity from Figma (`01 · Splash`, `02 · Onboarding`, `03 · Setup`, `04 · Chat`, `05 · Voice`).
 * Features 72 crisp calibration ticks, gold orbital sweep with terminal dot, cyan inner arcs,
 * subtle concentric depth rings, and the central 4-point star.
 */
@Composable
fun JarvisOrbitalIdentity(
    size: Dp,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    animatePulse: Boolean = true,
    rotationEnabled: Boolean = true,
) {
    val colors = JarvisTheme.hudColors
    val infinite = rememberInfiniteTransition(label = "jarvis_orbital")

    val scale by if (reducedMotion || !animatePulse) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(1f) }
    } else {
        infinite.animateFloat(
            initialValue = 1.00f,
            targetValue = 1.055f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ring_pulse",
        )
    }

    val arcRotation by if (reducedMotion || !rotationEnabled) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ring_rotate",
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseR = (this.size.minDimension / 2f) * 0.94f * (if (reducedMotion) 1f else (0.97f + (scale - 1f) * 0.55f))

        // Outermost hairline frame ring
        drawCircle(
            color = colors.lineStrong,
            radius = baseR,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // 72 calibration tick marks
        val ticks = 72
        for (i in 0 until ticks) {
            val isMajor = i % 18 == 0
            val isMid = i % 6 == 0
            val angleRad = (i * (360.0 / ticks)) * (PI / 180.0)
            val innerR = baseR * when {
                isMajor -> 0.875f
                isMid -> 0.905f
                else -> 0.925f
            }
            val outerR = baseR * 0.97f
            drawLine(
                color = when {
                    isMajor -> colors.accent.copy(alpha = 0.85f)
                    isMid -> colors.accent.copy(alpha = 0.55f)
                    else -> colors.accent.copy(alpha = 0.30f)
                },
                start = Offset(center.x + (cos(angleRad) * innerR).toFloat(), center.y + (sin(angleRad) * innerR).toFloat()),
                end = Offset(center.x + (cos(angleRad) * outerR).toFloat(), center.y + (sin(angleRad) * outerR).toFloat()),
                strokeWidth = if (isMajor) 1.4.dp.toPx() else 0.9.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Subtle gold arc segment on top-right perimeter + terminal dot
        rotate(degrees = arcRotation, pivot = center) {
            val arcStart = -62f
            val arcSweep = 38f
            val goldTopLeft = Offset(center.x - baseR, center.y - baseR)
            val goldSize = Size(baseR * 2f, baseR * 2f)
            drawArc(
                color = colors.gold,
                startAngle = arcStart,
                sweepAngle = arcSweep,
                useCenter = false,
                topLeft = goldTopLeft,
                size = goldSize,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
            )
            val endRad = (arcStart + arcSweep) * (PI / 180.0)
            drawCircle(
                color = colors.gold,
                radius = 2.6.dp.toPx(),
                center = Offset(
                    center.x + (cos(endRad) * baseR).toFloat(),
                    center.y + (sin(endRad) * baseR).toFloat(),
                ),
            )
        }

        // Inner orbital cyan circle
        val rInner1 = baseR * 0.76f
        drawCircle(
            color = colors.accent.copy(alpha = 0.65f),
            radius = rInner1,
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
        )
        rotate(degrees = -arcRotation * 0.7f, pivot = center) {
            drawArc(
                color = colors.accent,
                startAngle = 160f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(center.x - rInner1, center.y - rInner1),
                size = Size(rInner1 * 2f, rInner1 * 2f),
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
            )
        }

        // Mid faint concentric fill
        val rMid = baseR * 0.56f
        drawCircle(
            color = colors.accent.copy(alpha = if (colors.isDark) 0.045f else 0.04f),
            radius = rMid,
            center = center,
        )
        drawCircle(
            color = colors.lineStrong,
            radius = rMid,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // Core cyan ring
        val rCore = baseR * 0.34f
        drawCircle(
            color = colors.accent.copy(alpha = if (colors.isDark) 0.08f else 0.06f),
            radius = rCore,
            center = center,
        )
        drawCircle(
            color = colors.accent,
            radius = rCore,
            center = center,
            style = Stroke(width = 1.4.dp.toPx()),
        )

        // Central 4-point star
        val starR = rCore * 0.42f
        val k = starR * 0.24f
        val star = Path().apply {
            moveTo(center.x, center.y - starR)
            quadraticTo(center.x + k * 0.4f, center.y - k * 0.4f, center.x + starR, center.y)
            quadraticTo(center.x + k * 0.4f, center.y + k * 0.4f, center.x, center.y + starR)
            quadraticTo(center.x - k * 0.4f, center.y + k * 0.4f, center.x - starR, center.y)
            quadraticTo(center.x - k * 0.4f, center.y - k * 0.4f, center.x, center.y - starR)
            close()
        }
        drawPath(star, colors.accent, style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round))
    }
}

/**
 * Animated waveform used in `05 · Voice`, `09 · Chat · Streaming`, and static dot meter in `11 · Voice · Reduced motion`.
 */
@Composable
fun JarvisWaveform(
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 21,
    active: Boolean = true,
) {
    val colors = JarvisTheme.hudColors
    val infinite = rememberInfiniteTransition(label = "jarvis_waveform")
    val phase by if (reducedMotion || !active) {
        androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wave_phase",
        )
    }

    Canvas(modifier = modifier) {
        val spacing = size.width / barCount
        val barWidth = (spacing * 0.42f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        val midY = size.height / 2f
        val midIdx = barCount / 2

        for (i in 0 until barCount) {
            val distFromCenter = abs(i - midIdx).toFloat() / midIdx.coerceAtLeast(1)
            val envelope = (1f - distFromCenter * 0.85f).coerceIn(0.14f, 1f)
            val barHeight = if (reducedMotion) {
                barWidth * 1.1f // Static calm dots matching `11 · Voice · Reduced motion`
            } else {
                val wave = 0.48f + 0.52f * abs(sin(phase + i * 0.55f))
                (size.height * envelope * wave).coerceAtLeast(barWidth)
            }
            val barColor = if (i == midIdx) colors.gold else colors.accent.copy(alpha = (0.45f + envelope * 0.55f))
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * spacing + (spacing - barWidth) / 2f, midY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

/**
 * Shared pill chip (`● CORE READY`, `● SYSTEM ONLINE`, `● LIVE SESSION`).
 */
@Composable
fun JarvisStatusPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    Row(
        modifier = modifier
            .height(32.dp)
            .jarvisSurface(colors.elevated, colors.lineStrong, JarvisPillShape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(6.dp).background(dotColor, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text, style = type.mono, color = colors.muted)
    }
}

/**
 * Primary ice-white (dark mode) / slate-ink (light mode) capsule CTA (`Get started →`, `Open JARVIS →`, `× End session`).
 */
@Composable
fun JarvisPrimaryPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable (Color) -> Unit)? = null,
    trailing: (@Composable (Color) -> Unit)? = null,
) {
    val colors = JarvisTheme.hudColors
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(JarvisPillShape)
            .background(colors.ctaBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            leading(colors.ctaInk)
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelLarge, color = colors.ctaInk)
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing(colors.ctaInk)
        }
    }
}

@Composable
fun JarvisBrandLockup(modifier: Modifier = Modifier) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        JarvisStarGlyph(tint = colors.accent, size = 18.dp)
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = "JARVIS", style = type.brandTop, color = colors.ink)
    }
}
