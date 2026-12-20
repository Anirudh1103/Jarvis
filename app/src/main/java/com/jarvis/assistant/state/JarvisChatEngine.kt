package com.jarvis.assistant.state

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class StarterPrompt(
    val id: String,
    val label: String,
    val prompt: String,
)

object JarvisChatEngine {
    val starterPrompts: List<StarterPrompt> = listOf(
        StarterPrompt(
            id = "starter-router",
            label = "Phase 2 routing plan",
            prompt = "Summarize the Phase 2 hybrid local and cloud routing plan.",
        ),
        StarterPrompt(
            id = "starter-tablet",
            label = "Tab S9 Ultra ergonomics",
            prompt = "How is this HUD tuned for the Galaxy Tab S9 Ultra?",
        ),
        StarterPrompt(
            id = "starter-guardrails",
            label = "Security guardrails",
            prompt = "What guardrails should we enforce before public release?",
        ),
        StarterPrompt(
            id = "starter-stream",
            label = "Test mock streaming",
            prompt = "Run a quick mock streaming response check.",
        ),
    )

    fun currentTimestamp(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))

    fun deriveThreadTitle(prompt: String, maxChars: Int = 34): String {
        val cleaned = prompt.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return "New Chat"
        return if (cleaned.length <= maxChars) {
            cleaned
        } else {
            cleaned.take(maxChars - 1).trimEnd() + "…"
        }
    }

    fun generateMockReply(prompt: String): String {
        val normalized = prompt.lowercase(Locale.ROOT)
        return when {
            "rout" in normalized || "phase 2" in normalized || "model" in normalized ->
                "Mock Telemetry — Phase 2 ModelRouter will route lightweight/offline requests to a quantized on-device model and escalate complex prompts to free-tier cloud APIs using Keystore-backed BYOK keys with HTTP 429 backoff and fallback."

            "tab" in normalized || "ergonomic" in normalized || "layout" in normalized || "s9" in normalized ->
                "Mock Telemetry — On the Galaxy Tab S9 Ultra, the message feed and IME-aware composer are constrained to a comfortable ~860 dp centered column, preserving obsidian side margins while staying full-width on phones."

            "guardrail" in normalized || "security" in normalized || "key" in normalized || "release" in normalized ->
                "Mock Telemetry — Key guardrails:\n1. Zero API keys inside the APK; store BYOK secrets in Android Keystore / EncryptedSharedPreferences.\n2. Gate local model downloads behind battery, thermal, and free-storage checks.\n3. Avoid copyrighted logos and run trademark review prior to public release."

            "stream" in normalized || "test" in normalized || "check" in normalized ->
                "Mock streaming nominal. Tokens are emitted locally from an in-memory coroutine with zero networking, allowing you to verify bubble alignment, timestamp rendering, copy feedback, and the Stop control mid-response."

            else ->
                "Acknowledged (Phase 1 mock): \"${prompt.trim()}\"\n\nThis reply was generated locally without an LLM SDK or network call. Use the Copy action on this bubble to verify clipboard feedback, or open the top-left menu to switch threads."
        }
    }

    fun splitIntoStreamChunks(text: String): List<String> =
        Regex("\\S+\\s*").findAll(text).map { it.value }.toList()
}

fun JarvisConversationReducer.appendUserMessage(
    state: JarvisConversationState,
    threadId: String,
    messageId: String,
    text: String,
    timestamp: String,
): JarvisConversationState {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return state

    val userMessage = ChatMessage(
        id = messageId,
        role = MessageRole.USER,
        text = trimmed,
        timestamp = timestamp,
    )
    return state.copy(
        threads = state.threads.map { thread ->
            if (thread.id != threadId) {
                thread
            } else {
                val shouldRetitle = thread.title == "New Chat" && thread.messages.isEmpty()
                thread.copy(
                    title = if (shouldRetitle) JarvisChatEngine.deriveThreadTitle(trimmed) else thread.title,
                    updatedAtLabel = "NOW",
                    messages = thread.messages + userMessage,
                )
            }
        },
    )
}

fun JarvisConversationReducer.startAssistantMessage(
    state: JarvisConversationState,
    threadId: String,
    messageId: String,
    timestamp: String,
    initialText: String = "",
    isStreaming: Boolean = true,
): JarvisConversationState {
    val placeholder = ChatMessage(
        id = messageId,
        role = MessageRole.ASSISTANT,
        text = initialText,
        timestamp = timestamp,
        isStreaming = isStreaming,
    )
    return state.copy(
        threads = state.threads.map { thread ->
            if (thread.id != threadId) thread else thread.copy(
                updatedAtLabel = "NOW",
                messages = thread.messages + placeholder,
            )
        },
    )
}

fun JarvisConversationReducer.updateMessage(
    state: JarvisConversationState,
    threadId: String,
    messageId: String,
    text: String,
    isStreaming: Boolean,
): JarvisConversationState = state.copy(
    threads = state.threads.map { thread ->
        if (thread.id != threadId) {
            thread
        } else {
            thread.copy(
                messages = thread.messages.map { msg ->
                    if (msg.id == messageId) msg.copy(text = text, isStreaming = isStreaming) else msg
                },
            )
        }
    },
)
