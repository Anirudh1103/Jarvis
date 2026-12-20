package com.jarvis.assistant.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DrawerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.state.ConversationThread
import com.jarvis.assistant.state.DrawerPlaceholderItem
import com.jarvis.assistant.state.PlaceholderDestinationKind
import com.jarvis.assistant.ui.icons.HudAgentsIcon
import com.jarvis.assistant.ui.icons.HudCloseIcon
import com.jarvis.assistant.ui.icons.HudEmblemMark
import com.jarvis.assistant.ui.icons.HudModelsIcon
import com.jarvis.assistant.ui.icons.HudPlusIcon
import com.jarvis.assistant.ui.icons.HudSettingsIcon
import com.jarvis.assistant.ui.icons.HudThreadIcon
import com.jarvis.assistant.ui.theme.JarvisMaterialShapes
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel

const val DRAWER_SHEET_TEST_TAG = "jarvis_drawer_sheet"
const val DRAWER_NEW_CHAT_TEST_TAG = "jarvis_drawer_new_chat"

@Composable
fun JarvisNavigationDrawer(
    drawerState: DrawerState,
    threads: List<ConversationThread>,
    activeThreadId: String,
    placeholders: List<DrawerPlaceholderItem>,
    activeDestination: PlaceholderDestinationKind? = null,
    onNewChat: () -> Unit,
    onSelectThread: (String) -> Unit,
    onSelectModule: (PlaceholderDestinationKind) -> Unit = {},
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val targetDrawerWidth = if (maxWidth >= 600.dp) {
            344.dp
        } else {
            minOf(304.dp, maxWidth * 0.86f)
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            gesturesEnabled = true,
            scrimColor = hudColors.voidBackground.copy(alpha = 0.72f),
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier
                        .width(targetDrawerWidth)
                        .fillMaxHeight()
                        .testTag(DRAWER_SHEET_TEST_TAG),
                    drawerContainerColor = hudColors.surfaceElevated,
                    drawerContentColor = hudColors.textPrimary,
                    drawerShape = JarvisMaterialShapes.extraSmall,
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        JarvisDrawerContent(
                            threads = threads,
                            activeThreadId = activeThreadId,
                            placeholders = placeholders,
                            activeDestination = activeDestination,
                            onNewChat = onNewChat,
                            onSelectThread = onSelectThread,
                            onSelectModule = onSelectModule,
                            onCloseDrawer = onCloseDrawer,
                            modifier = Modifier.weight(1f),
                        )
                        // Subtle right-edge hairline separator
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(hudColors.hairlineBorder),
                        )
                    }
                }
            },
            content = content,
        )
    }
}

@Composable
private fun JarvisDrawerContent(
    threads: List<ConversationThread>,
    activeThreadId: String,
    placeholders: List<DrawerPlaceholderItem>,
    activeDestination: PlaceholderDestinationKind? = null,
    onNewChat: () -> Unit,
    onSelectThread: (String) -> Unit,
    onSelectModule: (PlaceholderDestinationKind) -> Unit = {},
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography

    Column(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudEmblemMark(
                cyan = hudColors.cyanAccent,
                iceBlue = hudColors.iceBlue,
                amber = hudColors.amberStatus,
                hairline = hudColors.hairlineBorder,
                size = 30.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "J.A.R.V.I.S.",
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = hudTypography.eyebrow.letterSpacing * 2.2f,
                    ),
                    color = hudColors.textPrimary,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .background(hudColors.amberStatus, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PHASE 1 · MOCK",
                        style = hudTypography.eyebrow,
                        color = hudColors.amberStatus,
                    )
                }
            }
            IconButton(onClick = onCloseDrawer) {
                HudCloseIcon(tint = hudColors.textSecondary)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // New Chat CTA
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(DRAWER_NEW_CHAT_TEST_TAG)
                .hudPanel(
                    backgroundColor = hudColors.cyanContainer,
                    borderColor = hudColors.cyanHairline,
                    shape = JarvisMaterialShapes.small,
                )
                .clickable(role = Role.Button, onClick = onNewChat)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudPlusIcon(tint = hudColors.iceBlue, size = 18.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "New Chat",
                style = MaterialTheme.typography.labelLarge,
                color = hudColors.iceBlue,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "CTRL+N",
                style = hudTypography.eyebrow,
                color = hudColors.cyanAccent.copy(alpha = 0.72f),
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "CONVERSATIONS",
            style = hudTypography.eyebrow,
            color = hudColors.textMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Scrollable mock conversation list
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(items = threads, key = { it.id }) { thread ->
                DrawerThreadRow(
                    thread = thread,
                    isActive = thread.id == activeThreadId,
                    onClick = { onSelectThread(thread.id) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "MODULES",
            style = hudTypography.eyebrow,
            color = hudColors.textMuted,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            placeholders.forEach { item ->
                DrawerPlaceholderRow(
                    item = item,
                    isActive = activeDestination == item.kind,
                    onClick = { if (item.enabled) onSelectModule(item.kind) },
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "LOCAL MOCK STATE",
                style = hudTypography.eyebrow,
                color = hudColors.textMuted,
            )
            Text(
                text = "v0.1.0",
                style = hudTypography.eyebrow,
                color = hudColors.textMuted,
            )
        }
    }
}

@Composable
private fun DrawerThreadRow(
    thread: ConversationThread,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val background = if (isActive) hudColors.cyanContainer.copy(alpha = 0.72f) else Color.Transparent
    val border = if (isActive) hudColors.cyanHairline else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drawer_thread_${thread.id}")
            .semantics { selected = isActive }
            .clip(JarvisMaterialShapes.small)
            .background(background, JarvisMaterialShapes.small)
            .border(1.dp, border, JarvisMaterialShapes.small)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active left indicator bar
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(28.dp)
                .clip(CircleShape)
                .background(if (isActive) hudColors.cyanAccent else Color.Transparent),
        )
        Spacer(modifier = Modifier.width(8.dp))
        HudThreadIcon(
            tint = if (isActive) hudColors.iceBlue else hudColors.textSecondary,
            size = 15.dp,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isActive) hudColors.iceBlue else hudColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = thread.updatedAtLabel,
                    style = hudTypography.eyebrow,
                    color = if (isActive) hudColors.cyanAccent else hudColors.textMuted,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = thread.preview,
                style = MaterialTheme.typography.bodySmall,
                color = hudColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DrawerPlaceholderRow(
    item: DrawerPlaceholderItem,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val isPhase2 = item.phaseBadge.contains("2")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("drawer_placeholder_${item.id}")
            .then(
                if (item.enabled) {
                    Modifier.semantics { selected = isActive }
                } else {
                    Modifier.semantics { disabled() }.alpha(0.62f)
                },
            )
            .hudPanel(
                backgroundColor = if (isActive) {
                    hudColors.cyanContainer.copy(alpha = 0.72f)
                } else if (item.enabled) {
                    hudColors.surfaceContainer.copy(alpha = 0.8f)
                } else {
                    hudColors.surfaceContainer.copy(alpha = 0.45f)
                },
                borderColor = if (isActive) hudColors.cyanHairline else hudColors.hairlineBorder,
                shape = JarvisMaterialShapes.small,
            )
            .then(
                if (item.enabled) Modifier.clickable(role = Role.Tab, onClick = onClick) else Modifier,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconTint = when {
            isActive -> hudColors.iceBlue
            item.enabled -> hudColors.textSecondary
            else -> hudColors.textMuted
        }
        when (item.kind) {
            PlaceholderDestinationKind.MODELS -> HudModelsIcon(tint = iconTint, size = 18.dp)
            PlaceholderDestinationKind.SETTINGS -> HudSettingsIcon(tint = iconTint, size = 18.dp)
            PlaceholderDestinationKind.AGENTS -> HudAgentsIcon(tint = iconTint, size = 18.dp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isActive) hudColors.iceBlue else if (item.enabled) hudColors.textPrimary else hudColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = if (item.enabled) hudColors.textSecondary else hudColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .hudPanel(
                    backgroundColor = when {
                        item.enabled -> hudColors.cyanContainer
                        isPhase2 -> hudColors.amberContainer
                        else -> hudColors.surfaceContainer
                    },
                    borderColor = when {
                        item.enabled -> hudColors.cyanHairline
                        isPhase2 -> hudColors.amberHairline
                        else -> hudColors.hairlineBorder
                    },
                    shape = JarvisMaterialShapes.extraSmall,
                )
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(
                text = item.phaseBadge,
                style = hudTypography.eyebrow,
                color = when {
                    item.enabled -> hudColors.iceBlue
                    isPhase2 -> hudColors.amberStatus
                    else -> hudColors.textMuted
                },
            )
        }
    }
}
