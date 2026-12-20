package com.jarvis.assistant.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JarvisConversationStoreTest {
    @Test
    fun selectThreadSwitchesActiveThread() {
        val initial = JarvisConversationState()
        val target = initial.threads[1]
        val updated = JarvisConversationReducer.selectThread(initial, target.id)
        assertEquals(target.id, updated.activeThreadId)
        assertEquals(target.title, updated.activeThread.title)
    }

    @Test
    fun selectUnknownThreadKeepsStateUnchanged() {
        val initial = JarvisConversationState()
        val updated = JarvisConversationReducer.selectThread(initial, "does-not-exist")
        assertEquals(initial, updated)
    }

    @Test
    fun createNewThreadPrependsAndActivatesEmptyThread() {
        val initial = JarvisConversationState()
        val updated = JarvisConversationReducer.createNewThread(initial)
        assertEquals(initial.threads.size + 1, updated.threads.size)
        assertEquals(updated.threads.first().id, updated.activeThreadId)
        assertTrue(updated.activeThread.messages.isEmpty())
        assertEquals("New Chat", updated.activeThread.title)
    }

    @Test
    fun phaseTwoAndThreePlaceholdersAreDisabledAndLabeled() {
        val placeholders = MockConversationSeed.phasePlaceholders
        assertTrue(placeholders.any { it.label == "Models" && it.enabled })
        assertTrue(placeholders.any { it.label == "Settings" && it.enabled })
        val agents = placeholders.first { it.label == "Connected Agents" }
        assertFalse(agents.enabled)
        assertTrue(agents.phaseBadge.startsWith("PHASE"))
    }

    @Test
    fun renameThreadUpdatesTitleAndIgnoresBlank() {
        val initial = JarvisConversationState()
        val targetId = initial.threads.first().id
        val renamed = JarvisConversationReducer.renameThread(initial, targetId, "  Tokyo   Trip Plan  ")
        assertEquals("Tokyo Trip Plan", renamed.threads.first { it.id == targetId }.title)

        val unchanged = JarvisConversationReducer.renameThread(renamed, targetId, "   ")
        assertEquals("Tokyo Trip Plan", unchanged.threads.first { it.id == targetId }.title)
    }

    @Test
    fun deleteThreadSwitchesActiveOrCreatesFallbackWhenLastDeleted() {
        val initial = JarvisConversationState()
        val firstId = initial.threads[0].id
        val secondId = initial.threads[1].id

        val afterDeleteActive = JarvisConversationReducer.deleteThread(initial, firstId)
        assertEquals(initial.threads.size - 1, afterDeleteActive.threads.size)
        assertEquals(secondId, afterDeleteActive.activeThreadId)

        var single = afterDeleteActive
        while (single.threads.size > 1) {
            single = JarvisConversationReducer.deleteThread(single, single.threads.first().id)
        }
        val lastId = single.threads.first().id
        val afterDeleteLast = JarvisConversationReducer.deleteThread(single, lastId)
        assertEquals(1, afterDeleteLast.threads.size)
        assertEquals("New Chat", afterDeleteLast.activeThread.title)
        assertTrue(afterDeleteLast.activeThread.messages.isEmpty())
    }
}
