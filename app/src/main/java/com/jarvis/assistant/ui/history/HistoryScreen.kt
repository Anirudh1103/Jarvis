package com.jarvis.assistant.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.state.ConversationThread
import com.jarvis.assistant.ui.components.JarvisStarGlyph
import com.jarvis.assistant.ui.icons.HudArrowRightIcon
import com.jarvis.assistant.ui.icons.HudChatIcon
import com.jarvis.assistant.ui.icons.HudDocIcon
import com.jarvis.assistant.ui.icons.HudGlobeIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface

/**
 * Exact `06 · History` screen from Figma (Dark Obsidian & Light Alabaster).
 */
@Composable
fun JarvisHistoryScreen(
    threads: List<ConversationThread>,
    activeThreadId: String,
    isTablet: Boolean,
    onSelectThread: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    val hPad = if (isTablet) 48.dp else 20.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = hPad, vertical = if (isTablet) 42.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Column {
                    Text(text = "YOUR WORKSPACE", style = type.mono, color = colors.accent)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "History",
                        style = if (isTablet) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displayMedium,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Pick up where you left off.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                    )
                    Spacer(modifier = Modifier.height(26.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(text = "RECENT THREADS", style = type.mono, color = colors.accent)
                        Text(
                            text = "${threads.size.toString().padStart(2, '0')} TOTAL",
                            style = type.mono,
                            color = colors.muted,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(thickness = 1.dp, color = colors.line)
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            itemsIndexed(items = threads, key = { _, t -> t.id }) { idx, thread ->
                val isActive = thread.id == activeThreadId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .jarvisSurface(
                            backgroundColor = colors.elevated,
                            borderColor = if (isActive) colors.accent.copy(alpha = 0.45f) else colors.line,
                            shape = JarvisCardShape,
                        )
                        .clickable(role = Role.Button) { onSelectThread(thread.id) }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(JarvisChipShape)
                            .background(colors.card),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (idx % 4) {
                            0 -> HudGlobeIcon(tint = colors.accent, size = 18.dp)
                            1 -> HudDocIcon(tint = colors.accent, size = 18.dp)
                            2 -> HudChatIcon(tint = colors.accent, size = 18.dp)
                            else -> JarvisStarGlyph(tint = colors.accent, size = 18.dp)
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = thread.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${thread.messages.size} messages  ·  Local",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = thread.updatedAtLabel,
                        style = type.monoMedium,
                        color = colors.accent,
                    )
                    if (isActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        HudArrowRightIcon(tint = colors.accent, size = 15.dp)
                    }
                }
            }
        }
    }
}
