package com.jarvis.assistant.ui.chat

import android.content.ClipData
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jarvis.assistant.router.RouteActionHint
import com.jarvis.assistant.state.ChatMessage
import com.jarvis.assistant.state.ConversationThread
import com.jarvis.assistant.state.MessageRole
import com.jarvis.assistant.tts.TtsPlaybackState
import com.jarvis.assistant.ui.components.JarvisOrbitalIdentity
import com.jarvis.assistant.ui.components.JarvisStarGlyph
import com.jarvis.assistant.ui.components.JarvisStatusPill
import com.jarvis.assistant.ui.components.JarvisWaveform
import com.jarvis.assistant.ui.icons.HudArrowRightIcon
import com.jarvis.assistant.ui.icons.HudCheckIcon
import com.jarvis.assistant.ui.icons.HudCopyIcon
import com.jarvis.assistant.ui.icons.HudDocIcon
import com.jarvis.assistant.ui.icons.HudGlobeIcon
import com.jarvis.assistant.ui.icons.HudPlayIcon
import com.jarvis.assistant.ui.icons.HudPlusIcon
import com.jarvis.assistant.ui.icons.HudStopIcon
import com.jarvis.assistant.ui.icons.HudUpArrowIcon
import com.jarvis.assistant.ui.icons.HudVoiceBarsIcon
import com.jarvis.assistant.ui.theme.JarvisCapsuleShape
import com.jarvis.assistant.ui.theme.JarvisCardShape
import com.jarvis.assistant.ui.theme.JarvisChipShape
import com.jarvis.assistant.ui.theme.JarvisPillShape
import com.jarvis.assistant.ui.theme.JarvisTheme
import com.jarvis.assistant.ui.theme.jarvisSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val CHAT_FEED_TEST_TAG = "jarvis_chat_feed"
const val CHAT_COMPOSER_INPUT_TEST_TAG = "jarvis_chat_composer_input"
const val CHAT_SEND_BUTTON_TEST_TAG = "jarvis_chat_send_button"
const val CHAT_STOP_BUTTON_TEST_TAG = "jarvis_chat_stop_button"

private val MaxChatWidth = 760.dp

private data class FigmaStarter(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val iconIndex: Int,
)

private val FigmaStarters = listOf(
    FigmaStarter("Plan a day in Kyoto", "Build an easy itinerary", "Plan a slow day in Kyoto with one great coffee stop and time outdoors.", 0),
    FigmaStarter("Draft a thoughtful reply", "Find the right words", "Help me draft a calm, clear reply declining a meeting politely.", 1),
    FigmaStarter("Make a weekly plan", "Turn a list into next steps", "Create a focused weekly plan with morning deep work blocks.", 2),
)

/**
 * Exact `04 · Chat`, `09 · Chat · Streaming`, and `10 · Chat · Response` screens from Figma.
 * Placed directly inside `JarvisWorkspaceShell` so the `28.dp` capsule composer always rides
 * flush above the soft keyboard on both Galaxy Tab S9 Ultra and phones.
 */
@Composable
fun JarvisChatScreen(
    thread: ConversationThread,
    isStreaming: Boolean,
    isTablet: Boolean,
    reducedMotion: Boolean,
    activeRouteLabel: String,
    statusBanner: ChatStatusBanner?,
    onBannerAction: (RouteActionHint) -> Unit,
    onDismissBanner: () -> Unit,
    onOpenVoice: () -> Unit,
    onNewChat: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    ttsState: TtsPlaybackState = TtsPlaybackState(),
    onToggleSpeakMessage: (messageId: String, text: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var draft by remember(thread.id) { mutableStateOf("") }
    var copiedId by remember { mutableStateOf<String?>(null) }
    val isImeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    val sendDraft = {
        val text = draft.trim()
        if (text.isNotEmpty() && !isStreaming) {
            draft = ""
            onSendMessage(text)
        }
    }

    val lastLen = thread.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(thread.id, thread.messages.size, lastLen, isImeOpen) {
        if (thread.messages.isNotEmpty()) {
            listState.animateScrollToItem(thread.messages.lastIndex)
        }
    }

    LaunchedEffect(copiedId) {
        if (copiedId != null) {
            delay(1_800L)
            copiedId = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(visible = statusBanner != null) {
            statusBanner?.let { banner ->
                StatusBannerRow(
                    banner = banner,
                    onAction = { onBannerAction(banner.actionHint) },
                    onDismiss = onDismissBanner,
                )
            }
        }

        // Scrollable message area OR centered empty welcome state (`04 · Chat`)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val hPad = if (isTablet) 32.dp else 20.dp
            if (thread.messages.isEmpty()) {
                EmptyChatWelcome(
                    isTablet = isTablet,
                    reducedMotion = reducedMotion,
                    hideOrbital = isImeOpen && !isTablet,
                    onStarterClick = { if (!isStreaming) onSendMessage(it.prompt) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = MaxChatWidth)
                        .padding(horizontal = hPad),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(CHAT_FEED_TEST_TAG),
                    contentPadding = PaddingValues(horizontal = hPad, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    item(key = "header-timestamp") {
                        Text(
                            text = "TODAY  /  ${thread.messages.firstOrNull()?.timestamp ?: "NOW"}",
                            style = JarvisTheme.hudTypography.mono,
                            color = colors.muted,
                            modifier = Modifier.fillMaxWidth().widthIn(max = MaxChatWidth),
                        )
                    }
                    items(items = thread.messages, key = { it.id }) { msg ->
                        val isThisSpeaking = ttsState.activeMessageId == msg.id && ttsState.isSpeaking
                        val isThisLoadingTts = ttsState.activeMessageId == msg.id && ttsState.isLoading
                        ChatMessageItem(
                            message = msg,
                            routeLabel = activeRouteLabel,
                            reducedMotion = reducedMotion,
                            isCopied = copiedId == msg.id,
                            isSpeaking = isThisSpeaking,
                            isLoadingTts = isThisLoadingTts,
                            onToggleSpeak = { onToggleSpeakMessage(msg.id, msg.text) },
                            onCopy = {
                                scope.launch {
                                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("JARVIS", msg.text)))
                                    copiedId = msg.id
                                }
                            },
                            modifier = Modifier.fillMaxWidth().widthIn(max = MaxChatWidth),
                        )
                    }
                }
            }
        }

        // Always-visible `28.dp` capsule composer (`Ask JARVIS anything` / `Ask a follow-up`)
        val hPad = if (isTablet) 32.dp else 18.dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = MaxChatWidth)
                .padding(horizontal = hPad, vertical = if (isTablet) 16.dp else 12.dp)
                .jarvisSurface(colors.elevated, colors.lineStrong, JarvisCapsuleShape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = if (thread.messages.isEmpty()) "Ask JARVIS anything" else "Ask a follow-up",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.muted,
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send,
                    ),
                    keyboardActions = KeyboardActions(onSend = { sendDraft() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(CHAT_COMPOSER_INPUT_TEST_TAG),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // `+` circular button (New Chat)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.card)
                        .clickable(role = Role.Button, onClick = onNewChat)
                        .semantics { contentDescription = "New chat" },
                    contentAlignment = Alignment.Center,
                ) {
                    HudPlusIcon(tint = colors.ink, size = 18.dp)
                }

                Spacer(modifier = Modifier.weight(1f))

                // `Voice` pill button
                Row(
                    modifier = Modifier
                        .height(44.dp)
                        .clip(JarvisPillShape)
                        .background(colors.card)
                        .clickable(role = Role.Button, onClick = onOpenVoice)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HudVoiceBarsIcon(tint = colors.ink, size = 16.dp)
                    if (isTablet) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Voice", style = MaterialTheme.typography.labelLarge, color = colors.ink)
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Circular `↑` Send OR `■` Stop button
                if (isStreaming) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag(CHAT_STOP_BUTTON_TEST_TAG)
                            .clip(CircleShape)
                            .background(colors.ctaBg)
                            .clickable(role = Role.Button, onClick = onStopStreaming)
                            .semantics { contentDescription = "Stop streaming" },
                        contentAlignment = Alignment.Center,
                    ) {
                        HudStopIcon(tint = colors.ctaInk, size = 15.dp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .testTag(CHAT_SEND_BUTTON_TEST_TAG)
                            .clip(CircleShape)
                            .background(colors.ctaBg)
                            .clickable(enabled = draft.trim().isNotEmpty(), role = Role.Button, onClick = sendDraft)
                            .semantics { contentDescription = "Send message" },
                        contentAlignment = Alignment.Center,
                    ) {
                        HudUpArrowIcon(tint = colors.ctaInk, size = 18.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatWelcome(
    isTablet: Boolean,
    reducedMotion: Boolean,
    hideOrbital: Boolean,
    onStarterClick: (FigmaStarter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (!hideOrbital) {
            JarvisOrbitalIdentity(
                size = if (isTablet) 168.dp else 138.dp,
                reducedMotion = reducedMotion,
            )
            Spacer(modifier = Modifier.height(18.dp))
            JarvisStatusPill(text = "CORE READY", dotColor = colors.accent)
            Spacer(modifier = Modifier.height(18.dp))
        }
        Text(
            text = "What’s on your mind?",
            style = if (isTablet) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineMedium,
            color = colors.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Think it through, make something, or just ask.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(if (isTablet) 32.dp else 22.dp))

        if (isTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FigmaStarters.forEach { starter ->
                    StarterCardTablet(
                        starter = starter,
                        onClick = { onStarterClick(starter) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FigmaStarters.forEach { starter ->
                    StarterRowMobile(starter = starter, onClick = { onStarterClick(starter) })
                }
            }
        }
    }
}

@Composable
private fun StarterCardTablet(
    starter: FigmaStarter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    Column(
        modifier = modifier
            .height(112.dp)
            .jarvisSurface(colors.elevated, colors.line, JarvisCardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        StarterIcon(starter.iconIndex, colors.accent)
        Column {
            Text(
                text = starter.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = starter.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StarterRowMobile(
    starter: FigmaStarter,
    onClick: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .jarvisSurface(colors.elevated, colors.line, JarvisChipShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarterIcon(starter.iconIndex, colors.accent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = starter.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        HudArrowRightIcon(tint = colors.muted, size = 15.dp)
    }
}

@Composable
private fun StarterIcon(index: Int, tint: androidx.compose.ui.graphics.Color) {
    when (index) {
        0 -> HudGlobeIcon(tint = tint, size = 18.dp)
        1 -> HudDocIcon(tint = tint, size = 18.dp)
        else -> JarvisStarGlyph(tint = tint, size = 18.dp)
    }
}

@Composable
private fun ChatMessageItem(
    message: ChatMessage,
    routeLabel: String,
    reducedMotion: Boolean,
    isCopied: Boolean,
    isSpeaking: Boolean,
    isLoadingTts: Boolean,
    onToggleSpeak: () -> Unit,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography

    if (message.role == MessageRole.USER) {
        // Full-width elevated user prompt card matching `09 · Streaming` & `10 · Response`
        Box(
            modifier = modifier
                .jarvisSurface(colors.card, colors.line, JarvisCardShape)
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
            )
        }
    } else {
        Column(modifier = modifier) {
            // `✦ JARVIS  STREAMING / CORE`
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JarvisStarGlyph(tint = colors.accent, size = 16.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("JARVIS", style = type.monoMedium, color = colors.ink)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (message.isStreaming) "STREAMING" else routeLabel,
                        style = type.mono,
                        color = if (message.isStreaming) colors.accent else colors.muted,
                    )
                }
            }

            // Streaming card gets crisp cyan aura border (`09 · Chat · Streaming`)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .jarvisSurface(
                        backgroundColor = colors.elevated,
                        borderColor = when {
                            message.isStreaming || isSpeaking -> colors.accent
                            else -> colors.line
                        },
                        shape = JarvisCardShape,
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = if (message.text.isEmpty() && message.isStreaming) {
                        "I'm working on your request…"
                    } else {
                        message.text
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.ink,
                )
                if (message.isStreaming) {
                    Spacer(modifier = Modifier.height(14.dp))
                    JarvisWaveform(
                        reducedMotion = reducedMotion,
                        barCount = 23,
                        modifier = Modifier.width(168.dp).height(34.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "BUILDING YOUR RESPONSE…",
                        style = type.mono,
                        color = colors.accent,
                    )
                } else if (message.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(thickness = 1.dp, color = colors.line)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${message.timestamp}  /  $routeLabel",
                            style = type.mono,
                            color = colors.accent,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Play / Stop TTS audio button
                            val ttsActive = isSpeaking || isLoadingTts
                            Row(
                                modifier = Modifier
                                    .clip(JarvisChipShape)
                                    .background(if (ttsActive) colors.accentTint else colors.card)
                                    .border(
                                        1.dp,
                                        if (ttsActive) colors.accent.copy(alpha = 0.6f) else colors.line,
                                        JarvisChipShape,
                                    )
                                    .clickable(role = Role.Button, onClick = onToggleSpeak)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .semantics {
                                        contentDescription = if (ttsActive) "Stop audio response" else "Play audio response"
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (ttsActive) {
                                    HudStopIcon(tint = colors.accent, size = 12.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (isLoadingTts) "VOICE…" else "STOP",
                                        style = type.mono,
                                        color = colors.accent,
                                    )
                                } else {
                                    HudPlayIcon(tint = colors.accent, size = 12.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "PLAY",
                                        style = type.mono,
                                        color = colors.ink,
                                    )
                                }
                            }

                            // Copy response button
                            Row(
                                modifier = Modifier
                                    .clip(JarvisChipShape)
                                    .background(if (isCopied) colors.accentTint else colors.card)
                                    .border(
                                        1.dp,
                                        if (isCopied) colors.accent.copy(alpha = 0.6f) else colors.line,
                                        JarvisChipShape,
                                    )
                                    .clickable(role = Role.Button, onClick = onCopy)
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                                    .semantics { contentDescription = "Copy response" },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (isCopied) {
                                    HudCheckIcon(tint = colors.accent, size = 12.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("COPIED", style = type.mono, color = colors.accent)
                                } else {
                                    HudCopyIcon(tint = colors.muted, size = 12.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("COPY", style = type.mono, color = colors.ink)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusBannerRow(
    banner: ChatStatusBanner,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = JarvisTheme.hudColors
    val type = JarvisTheme.hudTypography
    val tint = if (banner.isWarning) colors.gold else colors.accent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (banner.isWarning) colors.goldTint else colors.accentTint)
            .border(1.dp, tint.copy(alpha = 0.35f))
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(6.dp).background(tint, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = banner.message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        if (banner.actionHint != RouteActionHint.NONE) {
            Text(
                text = if (banner.actionHint == RouteActionHint.OPEN_MODELS) "MODELS" else "SETTINGS",
                style = type.mono,
                color = tint,
                modifier = Modifier
                    .clip(JarvisChipShape)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Text(
            text = "×",
            style = MaterialTheme.typography.titleMedium,
            color = colors.muted,
            modifier = Modifier.clickable(role = Role.Button, onClick = onDismiss).padding(horizontal = 6.dp),
        )
    }
}
