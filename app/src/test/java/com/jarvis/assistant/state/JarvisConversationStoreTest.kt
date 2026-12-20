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
        assertTrue(placeholders.any { it.label == "Models" })
        assertTrue(placeholders.any { it.label == "Settings" })
        val settings = placeholders.first { it.label == "Settings" }
        val agents = placeholders.first { it.label == "Connected Agents" }
        assertFalse(settings.enabled)
        assertFalse(agents.enabled)
        assertTrue(settings.phaseBadge.startsWith("PHASE"))
        assertTrue(agents.phaseBadge.startsWith("PHASE"))
    }
}
