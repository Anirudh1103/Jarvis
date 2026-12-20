package com.jarvis.assistant.state

import androidx.compose.runtime.Immutable

enum class MessageRole {
    USER,
    ASSISTANT,
}

@Immutable
data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestamp: String,
    val isStreaming: Boolean = false,
)

@Immutable
data class ConversationThread(
    val id: String,
    val title: String,
    val updatedAtLabel: String,
    val messages: List<ChatMessage>,
) {
    val preview: String
        get() = messages.lastOrNull()?.text?.replace('\n', ' ')?.trim().orEmpty()
            .ifEmpty { "Ready for prompt" }
}

enum class PlaceholderDestinationKind {
    MODELS,
    SETTINGS,
    AGENTS,
}

@Immutable
data class DrawerPlaceholderItem(
    val id: String,
    val label: String,
    val subtitle: String,
    val phaseBadge: String,
    val kind: PlaceholderDestinationKind,
    val enabled: Boolean = false,
)

object MockConversationSeed {
    val phasePlaceholders: List<DrawerPlaceholderItem> = listOf(
        DrawerPlaceholderItem(
            id = "models",
            label = "Models",
            subtitle = "Local 1B–4B runtime & storage",
            phaseBadge = "LOCAL",
            kind = PlaceholderDestinationKind.MODELS,
            enabled = true,
        ),
        DrawerPlaceholderItem(
            id = "settings",
            label = "Settings",
            subtitle = "Engine mode, BYOK & guardrails",
            phaseBadge = "CONFIG",
            kind = PlaceholderDestinationKind.SETTINGS,
            enabled = true,
        ),
        DrawerPlaceholderItem(
            id = "agents",
            label = "Connected Agents",
            subtitle = "Linear & app workflows",
            phaseBadge = "PHASE 3",
            kind = PlaceholderDestinationKind.AGENTS,
            enabled = false,
        ),
    )

    fun initialThreads(): List<ConversationThread> = listOf(
        ConversationThread(
            id = "thread-briefing",
            title = "A calm visit to Kyoto",
            updatedAtLabel = "09:12",
            messages = emptyList(),
        ),
        ConversationThread(
            id = "thread-health",
            title = "Quarterly planning notes",
            updatedAtLabel = "Yesterday",
            messages = listOf(
                ChatMessage(
                    id = "m-4",
                    role = MessageRole.USER,
                    text = "Summarize the key milestones for this quarter.",
                    timestamp = "13:12",
                ),
                ChatMessage(
                    id = "m-5",
                    role = MessageRole.ASSISTANT,
                    text = "1. Local LiteRT-LM runtime (Gemma 4 E2B IT) ready on Galaxy Tab S9 Ultra.\n2. Cloud BYOK client encrypted with Android Keystore AES-256-GCM.\n3. Always-on wake word and dual-mode Obsidian/Alabaster UI wired.",
                    timestamp = "13:12",
                ),
            ),
        ),
        ConversationThread(
            id = "thread-model-test",
            title = "A clearer project update",
            updatedAtLabel = "Dec 18",
            messages = listOf(
                ChatMessage(
                    id = "m-6",
                    role = MessageRole.USER,
                    text = "Draft a crisp status update for the team.",
                    timestamp = "20:41",
                ),
                ChatMessage(
                    id = "m-7",
                    role = MessageRole.ASSISTANT,
                    text = "The fresh dual-mode UI is live with full Tablet rail and Mobile navigation, real on-device Gemma 4 inference, and keyboard-safe capsule composer.",
                    timestamp = "20:42",
                ),
            ),
        ),
    )
}
