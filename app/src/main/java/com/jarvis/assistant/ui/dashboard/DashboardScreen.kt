package com.jarvis.assistant.ui.dashboard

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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.components.JarvisOrbitalIdentity
import com.jarvis.assistant.ui.components.JarvisStatusPill
import com.jarvis.assistant.ui.icons.HudArrowRightIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dashboard screen with an exclusive, silky-smooth ambient animated backdrop:
 * layered slowly drifting obsidian/cyan/champagne-gold aurora orbs, fine radial
 * orbital rings, and delicate flowing wave ribbons. Automatically settles into a
 * calm static composition when `reducedMotion` is enabled.
 *
 * Content slots are intentionally clean and minimal until the user specifies
 * which dashboard modules to surface.
 */
@Composable
fun JarvisDashboardScreen(
    operatorName: String,
    isTablet: Boolean,
    reducedMotion: Boolean,
    onOpenChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    val isDark = colors.canvas.red < 0.2f

    val greeting = if (operatorName.isNotBlank()) "Welcome back, $operatorName." else "Good day."

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        DashboardAnimatedBackdrop(
            accent = colors.accent,
            gold = colors.gold,
            line = colors.line,
            isDark = isDark,
            reducedMotion = reducedMotion,
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (isTablet) 48.dp else 22.dp, vertical = if (isTablet) 36.dp else 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                JarvisOrbitalIdentity(
                    size = if (isTablet) 148.dp else 118.dp,
                    reducedMotion = reducedMotion,
                )
                Spacer(modifier = Modifier.height(18.dp))
                JarvisStatusPill(text = "DASHBOARD  ·  STANDBY", dotColor = colors.accent)
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = greeting,
                    style = if (isTablet) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Your command surface is ready for custom widgets and daily briefings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 520.dp),
                )
                Spacer(modifier = Modifier.height(28.dp))

                // Minimal glassmorphic placeholder frame keeping the ambient animation visible
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .jarvisSurface(
                            backgroundColor = colors.elevated.copy(alpha = if (isDark) 0.58f else 0.72f),
                            borderColor = colors.lineStrong.copy(alpha = 0.75f),
                            shape = JarvisCardShape,
                        )
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("AMBIENT OVERVIEW", style = type.mono, color = colors.accent)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Ready to add your Todo, Calendar, Health & Finance cards here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Row(
                        modifier = Modifier
                            .clip(JarvisPillShape)
                            .background(colors.ctaBg)
                            .clickable(role = Role.Button, onClick = onOpenChat)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Open Chat", style = MaterialTheme.typography.labelLarge, color = colors.ctaInk)
                        Spacer(modifier = Modifier.width(6.dp))
                        HudArrowRightIcon(tint = colors.ctaInk, size = 14.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardAnimatedBackdrop(
    accent: Color,
    gold: Color,
    line: Color,
    isDark: Boolean,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val phase = if (reducedMotion) {
        0.18f
    } else {
        val transition = rememberInfiniteTransition(label = "dashboard_ambient_bg")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "dashboard_phase",
        )
        animated
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = phase * (2f * PI.toFloat())
        val minDim = minOf(w, h)

        // 1. Subtle architectural dot/line grid
        val step = 56.dp.toPx()
        val gridAlpha = if (isDark) 0.22f else 0.35f
        val gridColor = line.copy(alpha = gridAlpha)
        var x = step
        while (x < w) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 0.7f)
            x += step
        }
        var y = step
        while (y < h) {
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 0.7f)
            y += step
        }

        // 2. Three slowly drifting ambient aurora blooms (cyan, champagne gold, deep slate-blue)
        val orb1Center = Offset(
            x = w * (0.28f + 0.14f * cos(t)),
            y = h * (0.30f + 0.10f * sin(t)),
        )
        val orb2Center = Offset(
            x = w * (0.74f + 0.12f * sin(t * 0.9f + 1.2f)),
            y = h * (0.64f + 0.12f * cos(t * 0.8f)),
        )
        val orb3Center = Offset(
            x = w * (0.52f + 0.18f * cos(t + 2.6f)),
            y = h * (0.18f + 0.08f * sin(t * 1.4f)),
        )

        val primaryAlpha = if (isDark) 0.20f else 0.16f
        val goldAlpha = if (isDark) 0.14f else 0.13f
        val tertiaryAlpha = if (isDark) 0.12f else 0.10f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = primaryAlpha), Color.Transparent),
                center = orb1Center,
                radius = minDim * 0.62f,
            ),
            radius = minDim * 0.62f,
            center = orb1Center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gold.copy(alpha = goldAlpha), Color.Transparent),
                center = orb2Center,
                radius = minDim * 0.56f,
            ),
            radius = minDim * 0.56f,
            center = orb2Center,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = tertiaryAlpha), Color.Transparent),
                center = orb3Center,
                radius = minDim * 0.44f,
            ),
            radius = minDim * 0.44f,
            center = orb3Center,
        )

        // 3. Flowing silk-like harmonic wave ribbons across the lower canvas
        drawRibbonWave(
            color = accent.copy(alpha = if (isDark) 0.24f else 0.22f),
            baseY = h * 0.72f,
            amp = h * 0.045f,
            phase = t,
            freq = 1.6f,
            strokePx = 1.6.dp.toPx(),
        )
        drawRibbonWave(
            color = gold.copy(alpha = if (isDark) 0.18f else 0.18f),
            baseY = h * 0.76f,
            amp = h * 0.036f,
            phase = -t * 1.15f + 1.4f,
            freq = 2.1f,
            strokePx = 1.2.dp.toPx(),
        )
        drawRibbonWave(
            color = accent.copy(alpha = if (isDark) 0.12f else 0.12f),
            baseY = h * 0.80f,
            amp = h * 0.028f,
            phase = t * 0.85f + 3.0f,
            freq = 1.25f,
            strokePx = 1.0.dp.toPx(),
        )

        // 4. Delicate concentric HUD horizon rings with subtle orbiting star nodes
        val center = Offset(w * 0.5f, h * 0.44f)
        val rOuter = minDim * 0.46f
        val rInner = minDim * 0.34f
        drawCircle(
            color = line.copy(alpha = if (isDark) 0.42f else 0.50f),
            radius = rOuter,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = accent.copy(alpha = if (isDark) 0.14f else 0.18f),
            radius = rInner,
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )

        // Two serene orbiting beacon points along the rings
        val p1 = Offset(
            x = center.x + rOuter * cos(t),
            y = center.y + rOuter * sin(t),
        )
        val p2 = Offset(
            x = center.x + rInner * cos(-t + PI.toFloat() * 0.6f),
            y = center.y + rInner * sin(-t + PI.toFloat() * 0.6f),
        )
        drawCircle(
            color = accent.copy(alpha = if (isDark) 0.45f else 0.55f),
            radius = 3.5.dp.toPx(),
            center = p1,
        )
        drawCircle(
            color = gold.copy(alpha = if (isDark) 0.55f else 0.60f),
            radius = 3.dp.toPx(),
            center = p2,
        )
    }
}

private fun DrawScope.drawRibbonWave(
    color: Color,
    baseY: Float,
    amp: Float,
    phase: Float,
    freq: Float,
    strokePx: Float,
) {
    val path = Path()
    val segments = 64
    val w = size.width
    for (i in 0..segments) {
        val fx = i.toFloat() / segments
        val x = w * fx
        val y = baseY +
            amp * sin(fx * freq * 2f * PI.toFloat() + phase) +
            (amp * 0.38f) * cos(fx * (freq * 1.8f) * 2f * PI.toFloat() - phase * 0.7f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
    )
}
