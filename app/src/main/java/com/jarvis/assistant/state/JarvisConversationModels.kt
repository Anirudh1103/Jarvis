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
            subtitle = "Hybrid local + cloud routing",
            phaseBadge = "PHASE 2",
            kind = PlaceholderDestinationKind.MODELS,
            enabled = false,
        ),
        DrawerPlaceholderItem(
            id = "settings",
            label = "Settings",
            subtitle = "API keys, theme & telemetry",
            phaseBadge = "PHASE 2",
            kind = PlaceholderDestinationKind.SETTINGS,
            enabled = false,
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
            title = "Morning Systems Briefing",
            updatedAtLabel = "NOW",
            messages = listOf(
                ChatMessage(
                    id = "m-1",
                    role = MessageRole.ASSISTANT,
                    text = "Good afternoon. Phase 1 mock shell is online on your Galaxy Tab S9 Ultra layout.\n\nNo network calls or model SDKs are active—every reply is simulated locally so you can inspect motion, drawer ergonomics, and IME composer behavior.",
                    timestamp = "15:04",
                ),
                ChatMessage(
                    id = "m-2",
                    role = MessageRole.USER,
                    text = "Give me a quick overview of the Phase 2 hybrid router plan.",
                    timestamp = "15:05",
                ),
                ChatMessage(
                    id = "m-3",
                    role = MessageRole.ASSISTANT,
                    text = "Phase 2 introduces a ModelRouter that prefers on-device quantized models for low-latency offline prompts and falls back to free-tier cloud APIs with Keystore-backed BYOK keys and HTTP 429 retry handling.\n\nBoth Models and Settings stay locked in the side menu until Phase 2 lands.",
                    timestamp = "15:05",
                ),
            ),
        ),
        ConversationThread(
            id = "thread-s9-ultra",
            title = "Tab S9 Ultra Ergonomics",
            updatedAtLabel = "2H",
            messages = listOf(
                ChatMessage(
                    id = "m-4",
                    role = MessageRole.USER,
                    text = "How should the reading column scale in landscape on a 14.6-inch tablet?",
                    timestamp = "13:12",
                ),
                ChatMessage(
                    id = "m-5",
                    role = MessageRole.ASSISTANT,
                    text = "Constrained reading width (~860 dp max) keeps line lengths comfortable while letting the obsidian margins breathe. Both the message stream and composer stay centered on wide viewports and fill cleanly on phones.",
                    timestamp = "13:12",
                ),
            ),
        ),
        ConversationThread(
            id = "thread-roadmap",
            title = "Jarvis Architecture Notes",
            updatedAtLabel = "YDAY",
            messages = listOf(
                ChatMessage(
                    id = "m-6",
                    role = MessageRole.USER,
                    text = "List the guardrails we want before public release.",
                    timestamp = "20:41",
                ),
                ChatMessage(
                    id = "m-7",
                    role = MessageRole.ASSISTANT,
                    text = "1. Keep all API keys and tokens out of the APK (Android Keystore / EncryptedSharedPreferences).\n2. Guard local model downloads behind thermal, battery, and free-storage checks.\n3. Avoid copyrighted logos and run a trademark check before any public release.",
                    timestamp = "20:42",
                ),
            ),
        ),
    )
}
