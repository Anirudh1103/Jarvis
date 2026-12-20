package com.jarvis.assistant.ui.workspace

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.ui.components.JarvisStatusPill
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface

@Composable
fun JarvisModulePlaceholderScreen(
    eyebrow: String,
    title: String,
    description: String,
    isTablet: Boolean,
    icon: @Composable (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .padding(horizontal = if (isTablet) 48.dp else 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
                .padding(horizontal = 28.dp, vertical = 34.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(JarvisChipShape)
                    .background(colors.accentTint),
                contentAlignment = Alignment.Center,
            ) {
                icon(colors.accent)
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(text = eyebrow, style = type.mono, color = colors.accent)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = if (isTablet) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.muted,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(20.dp))
            JarvisStatusPill(text = "WORKSPACE READY", dotColor = colors.gold)
        }
    }
}
