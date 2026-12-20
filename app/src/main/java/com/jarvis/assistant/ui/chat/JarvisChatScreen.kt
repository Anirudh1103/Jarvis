package com.jarvis.assistant.ui.chat

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.router.RouteActionHint
import com.jarvis.assistant.state.ChatMessage
import com.jarvis.assistant.state.ConversationThread
import com.jarvis.assistant.state.JarvisChatEngine
import com.jarvis.assistant.state.MessageRole
import com.jarvis.assistant.state.StarterPrompt
import com.jarvis.assistant.ui.icons.HudAttachIcon
import com.jarvis.assistant.ui.icons.HudCheckIcon
import com.jarvis.assistant.ui.icons.HudCopyIcon
import com.jarvis.assistant.ui.icons.HudEmblemMark
import com.jarvis.assistant.ui.icons.HudMenuIcon
import com.jarvis.assistant.ui.icons.HudMicIcon
import com.jarvis.assistant.ui.icons.HudPlusIcon
import com.jarvis.assistant.ui.icons.HudSendIcon
import com.jarvis.assistant.ui.icons.HudStopIcon
import com.jarvis.assistant.ui.theme.JarvisMaterialShapes
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.hudPanel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val CHAT_FEED_TEST_TAG = "jarvis_chat_feed"
const val CHAT_COMPOSER_INPUT_TEST_TAG = "jarvis_chat_composer_input"
const val CHAT_SEND_BUTTON_TEST_TAG = "jarvis_chat_send_button"
const val CHAT_STOP_BUTTON_TEST_TAG = "jarvis_chat_stop_button"
const val CHAT_WELCOME_TEST_TAG = "jarvis_chat_welcome"
const val TOP_BAR_MENU_BUTTON_TEST_TAG = "jarvis_top_bar_menu_button"

private val MaxReadingWidth = 860.dp

@Composable
fun JarvisChatScreen(
    thread: ConversationThread,
    isStreaming: Boolean,
    reducedMotion: Boolean,
    activeRouteLabel: String = "AUTO",
    statusBanner: ChatStatusBanner? = null,
    onBannerAction: (RouteActionHint) -> Unit = {},
    onDismissBanner: () -> Unit = {},
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var draft by remember(thread.id) { mutableStateOf("") }
    var lastCopiedMessageId by remember { mutableStateOf<String?>(null) }

    val sendDraft = {
        val trimmed = draft.trim()
        if (trimmed.isNotEmpty() && !isStreaming) {
            draft = ""
            onSendMessage(trimmed)
        }
    }

    val lastMessageLength = thread.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(thread.id, thread.messages.size, lastMessageLength) {
        if (thread.messages.isNotEmpty()) {
            listState.animateScrollToItem(thread.messages.lastIndex)
        }
    }

    LaunchedEffect(lastCopiedMessageId) {
        if (lastCopiedMessageId != null) {
            delay(1_800L)
            lastCopiedMessageId = null
        }
    }

    val copyMessage: (ChatMessage) -> Unit = { message ->
        scope.launch {
            clipboard.setClipEntry(
                ClipEntry(ClipData.newPlainText("Jarvis message", message.text)),
            )
            lastCopiedMessageId = message.id
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Message copied to clipboard")
        }
    }

    val showPlaceholderNotice: (String) -> Unit = { label ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("$label arrives in Phase 2")
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(hudColors.voidBackground),
        containerColor = hudColors.voidBackground,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                        .hudPanel(
                            backgroundColor = hudColors.surfaceContainer,
                            borderColor = hudColors.cyanHairline,
                            shape = JarvisMaterialShapes.small,
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = hudColors.iceBlue,
                    )
                }
            }
        },
        topBar = {
            Column {
                JarvisChatTopBar(
                    title = thread.title,
                    messageCount = thread.messages.size,
                    isStreaming = isStreaming,
                    activeRouteLabel = activeRouteLabel,
                    reducedMotion = reducedMotion,
                    onOpenDrawer = onOpenDrawer,
                    onNewChat = onNewChat,
                )
                AnimatedVisibility(visible = statusBanner != null) {
                    statusBanner?.let { banner ->
                        RouterStatusBanner(
                            banner = banner,
                            onActionClick = { onBannerAction(banner.actionHint) },
                            onDismiss = onDismissBanner,
                        )
                    }
                }
            }
        },
        bottomBar = {
            JarvisComposerBar(
                draft = draft,
                isStreaming = isStreaming,
                onDraftChange = { draft = it },
                onSend = sendDraft,
                onStop = onStopStreaming,
                onAttachClick = { showPlaceholderNotice("Attachments") },
                onMicClick = { showPlaceholderNotice("Voice input") },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 14.dp

            if (thread.messages.isEmpty()) {
                WelcomeStarterState(
                    starters = JarvisChatEngine.starterPrompts,
                    onStarterClick = { starter ->
                        if (!isStreaming) onSendMessage(starter.prompt)
                    },
                    maxWidth = MaxReadingWidth,
                    horizontalPadding = horizontalPadding,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(CHAT_FEED_TEST_TAG),
                    contentPadding = PaddingValues(
                        horizontal = horizontalPadding,
                        vertical = 20.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    items(items = thread.messages, key = { it.id }) { message ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = MaxReadingWidth),
                        ) {
                            ChatMessageBubble(
                                message = message,
                                isCopied = lastCopiedMessageId == message.id,
                                reducedMotion = reducedMotion,
                                onCopyClick = { copyMessage(message) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JarvisChatTopBar(
    title: String,
    messageCount: Int,
    isStreaming: Boolean,
    activeRouteLabel: String,
    reducedMotion: Boolean,
    onOpenDrawer: () -> Unit,
    onNewChat: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(hudColors.surfaceElevated.copy(alpha = 0.88f))
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier
                    .testTag(TOP_BAR_MENU_BUTTON_TEST_TAG)
                    .semantics { contentDescription = "Open navigation menu" },
            ) {
                HudMenuIcon(tint = hudColors.textPrimary)
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = hudColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isStreaming) "GENERATING MOCK RESPONSE…" else "$messageCount messages · local session",
                    style = hudTypography.eyebrow,
                    color = if (isStreaming) hudColors.amberStatus else hudColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Phase 1 / Streaming status badge
            val badgeAlpha = if (isStreaming && !reducedMotion) rememberPulseAlpha() else 1f
            Row(
                modifier = Modifier
                    .hudPanel(
                        backgroundColor = if (isStreaming) hudColors.amberContainer else hudColors.surfaceContainer,
                        borderColor = if (isStreaming) hudColors.amberHairline else hudColors.hairlineBorder,
                        shape = JarvisMaterialShapes.extraSmall,
                    )
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(badgeAlpha)
                        .background(
                            color = if (isStreaming) hudColors.amberStatus else hudColors.cyanAccent,
                            shape = CircleShape,
                        ),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isStreaming) "STREAMING" else activeRouteLabel,
                    style = hudTypography.eyebrow,
                    color = if (isStreaming) hudColors.amberStatus else hudColors.iceBlue,
                )
            }

            IconButton(
                onClick = onNewChat,
                modifier = Modifier.semantics { contentDescription = "Start new chat" },
            ) {
                HudPlusIcon(tint = hudColors.textSecondary, size = 18.dp)
            }
        }
        HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WelcomeStarterState(
    starters: List<StarterPrompt>,
    onStarterClick: (StarterPrompt) -> Unit,
    maxWidth: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography

    Box(
        modifier = modifier
            .padding(horizontal = horizontalPadding, vertical = 24.dp)
            .testTag(CHAT_WELCOME_TEST_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            HudEmblemMark(
                cyan = hudColors.cyanAccent,
                iceBlue = hudColors.iceBlue,
                amber = hudColors.amberStatus,
                hairline = hudColors.hairlineBorder,
                size = 54.dp,
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "J.A.R.V.I.S.",
                style = hudTypography.wordmark,
                color = hudColors.textPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "How can I assist today? Responses are simulated locally in Phase 1.",
                style = MaterialTheme.typography.bodyMedium,
                color = hudColors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 460.dp),
            )
            Spacer(modifier = Modifier.height(26.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.widthIn(max = 680.dp),
            ) {
                starters.forEach { starter ->
                    Box(
                        modifier = Modifier
                            .testTag("starter_chip_${starter.id}")
                            .hudPanel(
                                backgroundColor = hudColors.surfaceElevated,
                                borderColor = hudColors.hairlineBorderStrong,
                                shape = JarvisMaterialShapes.small,
                            )
                            .clickable(role = Role.Button) { onStarterClick(starter) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = starter.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = hudColors.iceBlue,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    isCopied: Boolean,
    reducedMotion: Boolean,
    onCopyClick: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val isUser = message.role == MessageRole.USER

    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    } else {
        RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_message_${message.id}"),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isUser) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                HudEmblemMark(
                    cyan = hudColors.cyanAccent,
                    iceBlue = hudColors.iceBlue,
                    amber = hudColors.amberStatus,
                    hairline = hudColors.hairlineBorder,
                    size = 26.dp,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = if (isUser) 560.dp else 680.dp)
                .hudPanel(
                    backgroundColor = if (isUser) hudColors.surfaceContainer else hudColors.surfaceElevated,
                    borderColor = when {
                        message.isStreaming -> hudColors.amberHairline
                        isUser -> hudColors.hairlineBorderStrong
                        else -> hudColors.cyanHairline.copy(alpha = 0.65f)
                    },
                    shape = bubbleShape,
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            // Header micro-telemetry row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isUser) "YOU" else "J.A.R.V.I.S.",
                        style = hudTypography.eyebrow,
                        color = if (isUser) hudColors.textSecondary else hudColors.cyanAccent,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = message.timestamp,
                        style = hudTypography.eyebrow,
                        color = hudColors.textMuted,
                    )
                }

                if (!isUser && message.text.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .testTag("copy_message_${message.id}")
                            .clip(JarvisMaterialShapes.extraSmall)
                            .clickable(role = Role.Button, onClick = onCopyClick)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCopied) {
                            HudCheckIcon(tint = hudColors.cyanAccent, size = 13.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "COPIED",
                                style = hudTypography.eyebrow,
                                color = hudColors.cyanAccent,
                            )
                        } else {
                            HudCopyIcon(tint = hudColors.textMuted, size = 13.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "COPY",
                                style = hudTypography.eyebrow,
                                color = hudColors.textMuted,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            val displayText = when {
                message.text.isEmpty() && message.isStreaming -> "Thinking…"
                message.isStreaming -> "${message.text}▍"
                else -> message.text
            }
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (message.text.isEmpty() && message.isStreaming) {
                    hudColors.textSecondary
                } else {
                    hudColors.textPrimary
                },
            )

            AnimatedVisibility(
                visible = message.isStreaming,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
            ) {
                val dotAlpha = if (reducedMotion) 1f else rememberPulseAlpha()
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .alpha(dotAlpha)
                            .background(hudColors.amberStatus, CircleShape),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MOCK STREAM",
                        style = hudTypography.eyebrow,
                        color = hudColors.amberStatus,
                    )
                }
            }
        }
    }
}

@Composable
private fun JarvisComposerBar(
    draft: String,
    isStreaming: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onAttachClick: () -> Unit,
    onMicClick: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val canSend = draft.trim().isNotEmpty() && !isStreaming

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(hudColors.voidBackground.copy(alpha = 0.96f))
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(thickness = 1.dp, color = hudColors.hairlineBorder)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val horizontalPadding = if (maxWidth >= 600.dp) 28.dp else 12.dp
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = MaxReadingWidth)
                    .padding(horizontal = horizontalPadding),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hudPanel(
                            backgroundColor = hudColors.surfaceElevated,
                            borderColor = if (canSend) hudColors.cyanHairline else hudColors.hairlineBorderStrong,
                            shape = JarvisMaterialShapes.large,
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // Placeholder Attach button (Phase 2+)
                    IconButton(
                        onClick = onAttachClick,
                        modifier = Modifier
                            .alpha(0.65f)
                            .semantics { contentDescription = "Attach file (Phase 2 placeholder)" },
                    ) {
                        HudAttachIcon(tint = hudColors.textSecondary, size = 18.dp)
                    }

                    // Multi-line HUD input
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "Ask J.A.R.V.I.S. (Phase 1 mock)…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = hudColors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = onDraftChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = hudColors.textPrimary),
                            cursorBrush = SolidColor(hudColors.cyanAccent),
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send,
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = { if (canSend) onSend() },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(CHAT_COMPOSER_INPUT_TEST_TAG),
                        )
                    }

                    // Placeholder Mic button (Phase 2+)
                    IconButton(
                        onClick = onMicClick,
                        modifier = Modifier
                            .alpha(0.65f)
                            .semantics { contentDescription = "Voice input (Phase 2 placeholder)" },
                    ) {
                        HudMicIcon(tint = hudColors.textSecondary, size = 18.dp)
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    // Send / Stop action button
                    if (isStreaming) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp, end = 2.dp)
                                .size(40.dp)
                                .testTag(CHAT_STOP_BUTTON_TEST_TAG)
                                .clip(JarvisMaterialShapes.small)
                                .background(hudColors.amberContainer)
                                .border(1.dp, hudColors.amberHairline, JarvisMaterialShapes.small)
                                .clickable(role = Role.Button, onClick = onStop)
                                .semantics { contentDescription = "Stop streaming" },
                            contentAlignment = Alignment.Center,
                        ) {
                            HudStopIcon(tint = hudColors.amberStatus, size = 16.dp)
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 4.dp, end = 2.dp)
                                .size(40.dp)
                                .testTag(CHAT_SEND_BUTTON_TEST_TAG)
                                .clip(JarvisMaterialShapes.small)
                                .background(if (canSend) hudColors.cyanContainer else hudColors.surfaceContainer)
                                .border(
                                    width = 1.dp,
                                    color = if (canSend) hudColors.cyanAccent else hudColors.hairlineBorder,
                                    shape = JarvisMaterialShapes.small,
                                )
                                .clickable(enabled = canSend, role = Role.Button, onClick = onSend)
                                .semantics { contentDescription = "Send message" },
                            contentAlignment = Alignment.Center,
                        ) {
                            HudSendIcon(
                                tint = if (canSend) hudColors.iceBlue else hudColors.textMuted,
                                size = 18.dp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MOCK RESPONSES ONLY · NO NETWORK OR LLM SDKS ACTIVE",
                    style = hudTypography.eyebrow,
                    color = hudColors.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun RouterStatusBanner(
    banner: ChatStatusBanner,
    onActionClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hudColors = JarvisTheme.hudColors
    val hudTypography = JarvisTheme.hudTypography
    val accent = if (banner.isWarning) hudColors.amberStatus else hudColors.cyanAccent
    val container = if (banner.isWarning) hudColors.amberContainer else hudColors.cyanContainer
    val border = if (banner.isWarning) hudColors.amberHairline else hudColors.cyanHairline

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(container.copy(alpha = 0.92f))
            .border(width = 1.dp, color = border)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, CircleShape),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = banner.message,
            style = MaterialTheme.typography.bodySmall,
            color = hudColors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (banner.actionHint != RouteActionHint.NONE) {
            Spacer(modifier = Modifier.width(8.dp))
            val actionLabel = if (banner.actionHint == RouteActionHint.OPEN_MODELS) "MODELS" else "SETTINGS"
            Text(
                text = actionLabel,
                style = hudTypography.eyebrow,
                color = accent,
                modifier = Modifier
                    .clip(JarvisMaterialShapes.extraSmall)
                    .clickable(role = Role.Button, onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "DISMISS",
            style = hudTypography.eyebrow,
            color = hudColors.textMuted,
            modifier = Modifier
                .clip(JarvisMaterialShapes.extraSmall)
                .clickable(role = Role.Button, onClick = onDismiss)
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun rememberPulseAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "streaming_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    return alpha
}
