package com.jarvis.assistant.ui.shell

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.state.ConversationThread
import com.jarvis.assistant.ui.components.JarvisBrandLockup
import com.jarvis.assistant.ui.icons.HudCalendarIcon
import com.jarvis.assistant.ui.icons.HudChatIcon
import com.jarvis.assistant.ui.icons.HudChevronDownIcon
import com.jarvis.assistant.ui.icons.HudDashboardIcon
import com.jarvis.assistant.ui.icons.HudEditIcon
import com.jarvis.assistant.ui.icons.HudFinanceIcon
import com.jarvis.assistant.ui.icons.HudHealthIcon
import com.jarvis.assistant.ui.icons.HudHistoryIcon
import com.jarvis.assistant.ui.icons.HudMenuIcon
import com.jarvis.assistant.ui.icons.HudMoreVertIcon
import com.jarvis.assistant.ui.icons.HudPlusIcon
import com.jarvis.assistant.ui.icons.HudSettingsIcon
import com.jarvis.assistant.ui.icons.HudTodoIcon
import com.jarvis.assistant.ui.icons.HudTrashIcon
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface
import kotlinx.coroutines.launch

enum class WorkspaceTab(val label: String) {
    DASHBOARD("Dashboard"),
    CHAT("Chat"),
    TODO("Todo"),
    CALENDAR("Calendar"),
    HEALTH("Health"),
    FINANCE("Finance"),
    SETTINGS("Settings"),
    VOICE("Voice"), // Secondary destination opened from Chat/Wake Word, not listed in main rail
}

private val PrimarySidebarTabs = listOf(
    WorkspaceTab.DASHBOARD,
    WorkspaceTab.CHAT,
    WorkspaceTab.TODO,
    WorkspaceTab.CALENDAR,
    WorkspaceTab.HEALTH,
    WorkspaceTab.FINANCE,
    WorkspaceTab.SETTINGS,
)

/**
 * Adaptive workspace shell matching the Figma Dark Obsidian / Light Alabaster system:
 *  - Tablet (>= 700 dp): full-width top bar + persistent 260 dp styled left rail + content
 *  - Mobile (< 700 dp): top bar with menu trigger + slide-over navigation drawer + content
 *
 * Sidebar contains the exact requested order:
 *   Dashboard · Chat · Todo · Calendar · Health · Finance · Settings · Divider · Chat History (dropdown)
 * Each chat entry under Chat History shows a 3-dot overflow menu (`Rename` / `Delete`).
 *
 * Keeps `WindowInsets.navigationBars.union(WindowInsets.ime)` on the root Column so the Chat
 * capsule composer always sits flush above the soft keyboard.
 */
@Composable
fun JarvisWorkspaceShell(
    activeTab: WorkspaceTab,
    threads: List<ConversationThread>,
    activeThreadId: String,
    reducedMotion: Boolean,
    onSelectTab: (WorkspaceTab) -> Unit,
    onSelectThread: (String) -> Unit,
    onNewChat: () -> Unit,
    onRenameThread: (threadId: String, newTitle: String) -> Unit,
    onDeleteThread: (threadId: String) -> Unit,
    topRightAction: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isTablet: Boolean) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var renameTarget by remember { mutableStateOf<ConversationThread?>(null) }

    renameTarget?.let { target ->
        RenameChatDialog(
            currentTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { updatedTitle ->
                onRenameThread(target.id, updatedTitle)
                renameTarget = null
            },
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        val isTablet = maxWidth >= 700.dp

        val sidebarContent: @Composable (closeDrawer: () -> Unit) -> Unit = { closeDrawer ->
            JarvisSidebarContent(
                activeTab = activeTab,
                threads = threads,
                activeThreadId = activeThreadId,
                reducedMotion = reducedMotion,
                onSelectTab = { tab ->
                    onSelectTab(tab)
                    closeDrawer()
                },
                onSelectThread = { id ->
                    onSelectThread(id)
                    closeDrawer()
                },
                onNewChat = {
                    onNewChat()
                    closeDrawer()
                },
                onRequestRename = { thread -> renameTarget = thread },
                onDeleteThread = onDeleteThread,
            )
        }

        if (isTablet) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            ) {
                // Top bar (`✦ JARVIS` left · dynamic pill right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(colors.canvas)
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    JarvisBrandLockup(
                        modifier = Modifier
                            .clip(JarvisChipShape)
                            .clickable(role = Role.Button) { onSelectTab(WorkspaceTab.DASHBOARD) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    )
                    topRightAction()
                }
                HorizontalDivider(thickness = 1.dp, color = colors.line)

                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Persistent 260 dp refined left rail with live Dark/Light surface
                    Box(
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                            .background(colors.elevated),
                    ) {
                        sidebarContent {}
                    }
                    // Subtle hairline separator between rail and workspace canvas
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(colors.line),
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(colors.canvas),
                    ) {
                        content(true)
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                scrimColor = Color.Black.copy(alpha = 0.55f),
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = colors.elevated,
                        drawerContentColor = colors.ink,
                        modifier = Modifier
                            .width(292.dp)
                            .fillMaxHeight()
                            .statusBarsPadding(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            JarvisBrandLockup()
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.line)
                        Box(modifier = Modifier.weight(1f)) {
                            sidebarContent { scope.launch { drawerState.close() } }
                        }
                    }
                },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .background(colors.canvas)
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(JarvisChipShape)
                                    .background(colors.elevated)
                                    .border(1.dp, colors.line, JarvisChipShape)
                                    .clickable(role = Role.Button) {
                                        scope.launch { drawerState.open() }
                                    }
                                    .semantics { contentDescription = "Open menu" },
                                contentAlignment = Alignment.Center,
                            ) {
                                HudMenuIcon(tint = colors.ink, size = 18.dp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            JarvisBrandLockup(
                                modifier = Modifier
                                    .clip(JarvisChipShape)
                                    .clickable(role = Role.Button) { onSelectTab(WorkspaceTab.DASHBOARD) }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                            )
                        }
                        topRightAction()
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.line)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(colors.canvas),
                    ) {
                        content(false)
                    }
                }
            }
        }
    }
}

@Composable
private fun JarvisSidebarContent(
    activeTab: WorkspaceTab,
    threads: List<ConversationThread>,
    activeThreadId: String,
    reducedMotion: Boolean,
    onSelectTab: (WorkspaceTab) -> Unit,
    onSelectThread: (String) -> Unit,
    onNewChat: () -> Unit,
    onRequestRename: (ConversationThread) -> Unit,
    onDeleteThread: (String) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    var historyExpanded by remember { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (historyExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        label = "history_chevron_rotation",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 18.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "NAVIGATION",
                style = type.mono,
                color = colors.muted,
                modifier = Modifier.padding(horizontal = 10.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Exact requested menu items: Dashboard, Chat, Todo, Calendar, Health, Finance, Settings
            PrimarySidebarTabs.forEach { tab ->
                val selected = activeTab == tab
                SidebarMenuRow(
                    tab = tab,
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                )
                Spacer(modifier = Modifier.height(5.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(thickness = 1.dp, color = colors.line)
            Spacer(modifier = Modifier.height(12.dp))

            // Expandable Chat History Dropdown Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(JarvisChipShape)
                    .clickable(role = Role.Button) { historyExpanded = !historyExpanded }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HudHistoryIcon(tint = colors.accent, size = 16.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Chat History",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.ink,
                    modifier = Modifier.weight(1f),
                )
                // Thread count chip
                Box(
                    modifier = Modifier
                        .clip(JarvisPillShape)
                        .background(colors.card)
                        .border(1.dp, colors.line, JarvisPillShape)
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = threads.size.toString(),
                        style = type.mono,
                        color = colors.muted,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                // Quick `+` New Chat button
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.accentTint)
                        .clickable(role = Role.Button, onClick = onNewChat)
                        .semantics { contentDescription = "New chat" },
                    contentAlignment = Alignment.Center,
                ) {
                    HudPlusIcon(tint = colors.accent, size = 13.dp)
                }
                Spacer(modifier = Modifier.width(4.dp))
                HudChevronDownIcon(
                    tint = colors.muted,
                    size = 13.dp,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = historyExpanded,
                enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120)),
            ) {
                Column(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    threads.forEach { thread ->
                        val isThreadActive = activeTab == WorkspaceTab.CHAT && thread.id == activeThreadId
                        ChatHistoryRow(
                            thread = thread,
                            isActive = isThreadActive,
                            onSelect = { onSelectThread(thread.id) },
                            onRename = { onRequestRename(thread) },
                            onDelete = { onDeleteThread(thread.id) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(thickness = 1.dp, color = colors.line)
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Box(modifier = Modifier.size(6.dp).background(colors.accent, CircleShape))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "SYSTEMS ONLINE", style = type.mono, color = colors.accent)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "JARVIS  /  v1.0",
            style = type.mono,
            color = colors.muted,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun SidebarMenuRow(
    tab: WorkspaceTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val shape = RoundedCornerShape(14.dp)

    val rowBackground = if (selected) {
        Modifier
            .background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        colors.accentTint,
                        colors.card.copy(alpha = 0.85f),
                    ),
                ),
                shape = shape,
            )
            .border(1.dp, colors.accent.copy(alpha = 0.35f), shape)
    } else {
        Modifier
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .then(rowBackground)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(start = 6.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Active vertical accent rail pip
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (selected) 22.dp else 0.dp)
                .clip(JarvisPillShape)
                .background(if (selected) colors.accent else Color.Transparent),
        )
        Spacer(modifier = Modifier.width(8.dp))
        // Elevated icon well
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) colors.accent.copy(alpha = 0.16f) else colors.card.copy(alpha = 0.65f)),
            contentAlignment = Alignment.Center,
        ) {
            TabIcon(
                tab = tab,
                tint = if (selected) colors.accent else colors.muted,
                size = 17.dp,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = tab.label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) colors.ink else colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ChatHistoryRow(
    thread: ConversationThread,
    isActive: Boolean,
    onSelect: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (isActive) colors.card else Color.Transparent)
            .then(
                if (isActive) Modifier.border(1.dp, colors.accent.copy(alpha = 0.30f), RoundedCornerShape(11.dp))
                else Modifier,
            )
            .clickable(role = Role.Button, onClick = onSelect)
            .padding(start = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(if (isActive) colors.accent else colors.lineStrong, CircleShape),
        )
        Spacer(modifier = Modifier.width(9.dp))
        Text(
            text = thread.title,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = if (isActive) colors.ink else colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        Box {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { menuExpanded = true }
                    .semantics { contentDescription = "Options for ${thread.title}" },
                contentAlignment = Alignment.Center,
            ) {
                HudMoreVertIcon(
                    tint = if (isActive) colors.ink else colors.muted,
                    size = 15.dp,
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = colors.elevated,
            ) {
                DropdownMenuItem(
                    text = {
                        Text("Rename", style = MaterialTheme.typography.bodyMedium, color = colors.ink)
                    },
                    leadingIcon = {
                        HudEditIcon(tint = colors.accent, size = 15.dp)
                    },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = {
                        Text("Delete", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFEF4444))
                    },
                    leadingIcon = {
                        HudTrashIcon(tint = Color(0xFFEF4444), size = 15.dp)
                    },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun RenameChatDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = JarvisTheme.hudColors
    var draft by remember(currentTitle) { mutableStateOf(currentTitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        shape = JarvisCardShape,
        title = {
            Text(
                text = "Rename chat",
                style = MaterialTheme.typography.titleLarge,
                color = colors.ink,
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .jarvisSurface(colors.card, colors.lineStrong, JarvisChipShape)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                if (draft.isEmpty()) {
                    Text("Chat title", style = MaterialTheme.typography.bodyMedium, color = colors.muted)
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = draft.trim().isNotEmpty(),
                onClick = { onConfirm(draft.trim()) },
            ) {
                Text("Save", color = if (draft.trim().isNotEmpty()) colors.accent else colors.muted)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.muted)
            }
        },
    )
}

@Composable
private fun TabIcon(tab: WorkspaceTab, tint: Color, size: Dp) {
    when (tab) {
        WorkspaceTab.DASHBOARD -> HudDashboardIcon(tint = tint, size = size)
        WorkspaceTab.CHAT -> HudChatIcon(tint = tint, size = size)
        WorkspaceTab.TODO -> HudTodoIcon(tint = tint, size = size)
        WorkspaceTab.CALENDAR -> HudCalendarIcon(tint = tint, size = size)
        WorkspaceTab.HEALTH -> HudHealthIcon(tint = tint, size = size)
        WorkspaceTab.FINANCE -> HudFinanceIcon(tint = tint, size = size)
        WorkspaceTab.SETTINGS -> HudSettingsIcon(tint = tint, size = size)
        WorkspaceTab.VOICE -> HudChatIcon(tint = tint, size = size)
    }
}
