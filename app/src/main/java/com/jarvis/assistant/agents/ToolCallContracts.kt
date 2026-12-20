package com.jarvis.assistant.agents

/**
 * Clean Phase 3 tool-call contracts kept strictly non-executing during Phase 2.
 * No external app mutations or Linear GraphQL writes run in this phase.
 */
data class ToolDefinition(
    val id: String,
    val displayName: String,
    val description: String,
    val mutating: Boolean,
    val phaseLabel: String = "PHASE 3",
    val enabled: Boolean = false,
)

data class ToolCallRequest(
    val callId: String,
    val toolId: String,
    val arguments: Map<String, String> = emptyMap(),
)

sealed interface ToolCallResult {
    data class StubDisabled(
        val toolId: String,
        val mutating: Boolean,
        val reason: String,
    ) : ToolCallResult

    data class NotFound(val toolId: String) : ToolCallResult
}

interface ToolExecutor {
    fun registeredTools(): List<ToolDefinition>
    suspend fun execute(request: ToolCallRequest): ToolCallResult
}

object DefaultToolRegistry {
    val phase3Stubs: List<ToolDefinition> = listOf(
        ToolDefinition(
            id = "linear.read_issues",
            displayName = "Linear Issues (Read)",
            description = "Inspect assigned Linear issues and project status.",
            mutating = false,
            phaseLabel = "PHASE 3",
            enabled = false,
        ),
        ToolDefinition(
            id = "linear.update_issue",
            displayName = "Linear Issues (Write)",
            description = "Create/update issues and post status comments.",
            mutating = true,
            phaseLabel = "PHASE 3",
            enabled = false,
        ),
        ToolDefinition(
            id = "device.app_action",
            displayName = "Connected App Action",
            description = "Launch or mutate connected Android app workflows.",
            mutating = true,
            phaseLabel = "PHASE 3",
            enabled = false,
        ),
    )
}

/**
 * Safe Phase 2 implementation guaranteeing zero mutating or external side effects execute.
 */
class NoOpToolExecutor(
    private val tools: List<ToolDefinition> = DefaultToolRegistry.phase3Stubs,
) : ToolExecutor {
    override fun registeredTools(): List<ToolDefinition> = tools

    override suspend fun execute(request: ToolCallRequest): ToolCallResult {
        val tool = tools.firstOrNull { it.id == request.toolId }
            ?: return ToolCallResult.NotFound(request.toolId)
        val kind = if (tool.mutating) "mutating" else "read-only"
        return ToolCallResult.StubDisabled(
            toolId = tool.id,
            mutating = tool.mutating,
            reason = "${tool.displayName} ($kind) is a non-executing ${tool.phaseLabel} stub.",
        )
    }
}
