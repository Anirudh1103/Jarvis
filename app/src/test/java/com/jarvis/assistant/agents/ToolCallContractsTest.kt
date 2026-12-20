package com.jarvis.assistant.agents

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolCallContractsTest {
    @Test
    fun noMutatingOrExternalToolsExecuteInPhase2() = runBlocking {
        val executor = NoOpToolExecutor()
        val tools = executor.registeredTools()
        assertTrue(tools.isNotEmpty())
        tools.forEach { tool ->
            assertFalse("Tool ${tool.id} must stay disabled in Phase 2", tool.enabled)
            val result = executor.execute(ToolCallRequest(callId = "c-1", toolId = tool.id))
            assertTrue(result is ToolCallResult.StubDisabled)
        }
    }

    @Test
    fun unknownToolReturnsNotFound() = runBlocking {
        val result = NoOpToolExecutor().execute(ToolCallRequest(callId = "c-2", toolId = "unknown.tool"))
        assertTrue(result is ToolCallResult.NotFound)
    }
}
