package com.jarvis.assistant.ui.voice

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.components.JarvisOrbitalIdentity
import com.jarvis.assistant.ui.components.JarvisPrimaryPill
import com.jarvis.assistant.ui.components.JarvisStatusPill
import com.jarvis.assistant.ui.components.JarvisWaveform
import com.jarvis.assistant.ui.icons.HudCloseIcon
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import kotlinx.coroutines.delay

/**
 * Exact `05 · Voice` and `11 · Voice · Reduced motion` screens from Figma.
 * Automatically swaps the animated waveform for a calm static dot meter when `reducedMotion` is true.
 */
@Composable
fun JarvisVoiceScreen(
    isTablet: Boolean,
    reducedMotion: Boolean,
    detectedKeyword: String? = null,
    onToggleReducedMotion: () -> Unit,
    onEndSession: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    var elapsedSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            elapsedSec += 1
        }
    }

    val mm = (elapsedSec / 60).toString().padStart(2, '0')
    val ss = (elapsedSec % 60).toString().padStart(2, '0')

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        JarvisStatusPill(text = "LIVE SESSION", dotColor = colors.gold)
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Listening",
            style = if (isTablet) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
            color = colors.ink,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                reducedMotion -> "Motion is reduced. Your mic is still active."
                !detectedKeyword.isNullOrBlank() -> "Wake word “$detectedKeyword” detected. Ready."
                else -> "Speak naturally. JARVIS is ready."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(if (isTablet) 30.dp else 26.dp))

        JarvisOrbitalIdentity(
            size = if (isTablet) 248.dp else 210.dp,
            reducedMotion = reducedMotion,
        )

        Spacer(modifier = Modifier.height(28.dp))

        JarvisWaveform(
            reducedMotion = reducedMotion,
            barCount = 21,
            modifier = Modifier.width(if (isTablet) 220.dp else 196.dp).height(42.dp),
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "MIC ACTIVE  /  $mm:$ss",
            style = type.mono,
            color = colors.accent,
        )

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JarvisPrimaryPill(
                label = "End session",
                onClick = onEndSession,
                leading = { tint -> HudCloseIcon(tint = tint, size = 14.dp) },
            )
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(JarvisPillShape)
                    .background(colors.elevated)
                    .border(1.dp, colors.lineStrong, JarvisPillShape)
                    .clickable(role = Role.Button, onClick = onToggleReducedMotion)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (reducedMotion) "Full motion" else "Reduce motion",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.ink,
                )
            }
        }
    }
}
