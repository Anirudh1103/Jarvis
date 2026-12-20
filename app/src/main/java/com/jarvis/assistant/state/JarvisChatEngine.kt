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
            label = "Plan a day in Kyoto",
            prompt = "Plan a relaxed day in Kyoto with a few neighborhood stops and time to rest.",
        ),
        StarterPrompt(
            id = "starter-tablet",
            label = "Draft a thoughtful reply",
            prompt = "Help me draft a thoughtful, warm reply to a friend.",
        ),
        StarterPrompt(
            id = "starter-guardrails",
            label = "Make a weekly plan",
            prompt = "Help me make a balanced plan for the week ahead.",
        ),
        StarterPrompt(
            id = "starter-stream",
            label = "Test mock streaming",
            prompt = "Run a quick mock streaming response check.",
        ),
    )

    fun currentTimestamp(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(nowMillis))

    private val conversationalPrefixes = listOf(
        Regex("^(hey|hi|hello|yo)\\s+jarvis[,!.:\\s]*", RegexOption.IGNORE_CASE),
        Regex("^(jarvis)[,!.:\\s]+", RegexOption.IGNORE_CASE),
        Regex("^(please|pls|kindly)\\s+", RegexOption.IGNORE_CASE),
        Regex("^(can|could|would|will)\\s+you\\s+(please\\s+)?", RegexOption.IGNORE_CASE),
        Regex("^(help\\s+me\\s+(to\\s+)?|i\\s+want\\s+you\\s+to\\s+|i\\s+need\\s+(you\\s+to\\s+|to\\s+)?)", RegexOption.IGNORE_CASE),
        Regex("^(tell\\s+me\\s+(about\\s+)?|explain\\s+(to\\s+me\\s+)?|give\\s+me\\s+|show\\s+me\\s+|write\\s+me\\s+)", RegexOption.IGNORE_CASE),
    )

    private val trailingStopWords = setOf(
        "a", "an", "the", "to", "for", "of", "in", "on", "with", "and", "or", "at", "my", "me", "is", "are",
    )

    /**
     * Intelligently condenses a user prompt into a clean, readable sidebar thread title:
     * strips conversational wake/politeness prefixes, removes trailing punctuation,
     * keeps up to ~6 meaningful words within `maxChars`, and capitalizes cleanly.
     */
    fun deriveThreadTitle(prompt: String, maxChars: Int = 34): String {
        var cleaned = prompt.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return "New Chat"

        // Iteratively strip conversational lead-ins (e.g. "Hey Jarvis, can you please ...").
        var changed = true
        while (changed) {
            changed = false
            for (prefix in conversationalPrefixes) {
                val stripped = cleaned.replaceFirst(prefix, "")
                if (stripped != cleaned && stripped.isNotBlank()) {
                    cleaned = stripped.trim()
                    changed = true
                }
            }
        }

        // Keep only the first sentence/clause if the prompt has multiple lines or sentences.
        cleaned = cleaned
            .split(Regex("[\\n\\r]+|(?<=[.?!])\\s+"))
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
            .trim()
            .trimEnd('.', '?', '!', ',', ';', ':')

        if (cleaned.isEmpty()) return "New Chat"

        // Condense overly wordy prompts to 6 concise words, trimming dangling articles/prepositions.
        val words = cleaned.split(" ").filter { it.isNotBlank() }
        val condensedWords = if (words.size > 6) {
            val slice = words.take(6).toMutableList()
            while (slice.size > 2 && slice.last().lowercase(Locale.ROOT) in trailingStopWords) {
                slice.removeAt(slice.lastIndex)
            }
            slice
        } else {
            words
        }

        val sentence = condensedWords.joinToString(" ").replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }

        return if (sentence.length <= maxChars) {
            sentence
        } else {
            val cut = sentence.take(maxChars - 1)
            val lastSpace = cut.lastIndexOf(' ')
            val cleanCut = if (lastSpace > maxChars / 2) cut.take(lastSpace) else cut
            cleanCut.trimEnd(' ', ',', ';', ':', '-', '—') + "…"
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
