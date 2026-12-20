package com.jarvis.assistant.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisChatEngineTest {
    @Test
    fun deriveThreadTitleTrimsAndTruncatesLongPrompts() {
        assertEquals("New Chat", JarvisChatEngine.deriveThreadTitle("   "))
        assertEquals("Hello Jarvis", JarvisChatEngine.deriveThreadTitle("  Hello   Jarvis  "))
        val longTitle = JarvisChatEngine.deriveThreadTitle("A".repeat(60), maxChars = 20)
        assertEquals(20, longTitle.length)
        assertTrue(longTitle.endsWith("…"))
    }

    @Test
    fun deriveThreadTitleIntelligentlyStripsPrefixesAndSummarizes() {
        assertEquals(
            "Plan a day in Kyoto",
            JarvisChatEngine.deriveThreadTitle("Hey Jarvis, can you please plan a day in Kyoto?"),
        )
        assertEquals(
            "Summarize quarterly milestones",
            JarvisChatEngine.deriveThreadTitle("Please help me summarize quarterly milestones."),
        )
        assertEquals(
            "Draft a calm reply declining",
            JarvisChatEngine.deriveThreadTitle("Could you write me draft a calm reply declining the meeting on Friday morning?"),
        )
    }

    @Test
    fun appendUserMessageAutoTitlesNewChatAndAddsMessage() {
        val base = JarvisConversationReducer.createNewThread(JarvisConversationState())
        val updated = JarvisConversationReducer.appendUserMessage(
            state = base,
            threadId = base.activeThreadId,
            messageId = "u-1",
            text = "Check Tab S9 Ultra layout",
            timestamp = "15:10",
        )
        assertEquals("Check Tab S9 Ultra layout", updated.activeThread.title)
        assertEquals(1, updated.activeThread.messages.size)
        assertEquals(MessageRole.USER, updated.activeThread.messages.first().role)
    }

    @Test
    fun mockStreamingLifecycleUpdatesAndCompletesMessage() {
        val base = JarvisConversationReducer.createNewThread(JarvisConversationState())
        val withAssistant = JarvisConversationReducer.startAssistantMessage(
            state = base,
            threadId = base.activeThreadId,
            messageId = "a-1",
            timestamp = "15:11",
        )
        assertTrue(withAssistant.activeThread.messages.last().isStreaming)

        val finished = JarvisConversationReducer.updateMessage(
            state = withAssistant,
            threadId = base.activeThreadId,
            messageId = "a-1",
            text = "Complete mock reply",
            isStreaming = false,
        )
        assertFalse(finished.activeThread.messages.last().isStreaming)
        assertEquals("Complete mock reply", finished.activeThread.messages.last().text)
    }

    @Test
    fun generateMockReplyAndChunksAlwaysReturnContent() {
        val reply = JarvisChatEngine.generateMockReply("Test streaming reply")
        assertTrue(reply.isNotBlank())
        val chunks = JarvisChatEngine.splitIntoStreamChunks(reply)
        assertTrue(chunks.size > 1)
        assertEquals(reply, chunks.joinToString("").trimEnd())
    }
}
