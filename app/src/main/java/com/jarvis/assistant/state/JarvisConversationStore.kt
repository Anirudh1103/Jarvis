package com.jarvis.assistant.state

import androidx.compose.runtime.Immutable

@Immutable
data class JarvisConversationState(
    val threads: List<ConversationThread> = MockConversationSeed.initialThreads(),
    val activeThreadId: String = MockConversationSeed.initialThreads().first().id,
    val placeholders: List<DrawerPlaceholderItem> = MockConversationSeed.phasePlaceholders,
    val nextThreadNumber: Int = 1,
) {
    val activeThread: ConversationThread
        get() = threads.firstOrNull { it.id == activeThreadId } ?: threads.first()
}

object JarvisConversationReducer {
    fun selectThread(state: JarvisConversationState, threadId: String): JarvisConversationState {
        if (state.threads.none { it.id == threadId }) return state
        return state.copy(activeThreadId = threadId)
    }

    fun createNewThread(state: JarvisConversationState): JarvisConversationState {
        val id = "thread-new-${state.nextThreadNumber}"
        val newThread = ConversationThread(
            id = id,
            title = "New Chat",
            updatedAtLabel = "NOW",
            messages = emptyList(),
        )
        return state.copy(
            threads = listOf(newThread) + state.threads,
            activeThreadId = id,
            nextThreadNumber = state.nextThreadNumber + 1,
        )
    }

    fun renameThread(
        state: JarvisConversationState,
        threadId: String,
        newTitle: String,
    ): JarvisConversationState {
        val cleaned = newTitle.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return state
        if (state.threads.none { it.id == threadId }) return state
        return state.copy(
            threads = state.threads.map { thread ->
                if (thread.id == threadId) thread.copy(title = cleaned.take(64)) else thread
            },
        )
    }

    fun deleteThread(
        state: JarvisConversationState,
        threadId: String,
    ): JarvisConversationState {
        if (state.threads.none { it.id == threadId }) return state
        val remaining = state.threads.filterNot { it.id == threadId }
        if (remaining.isEmpty()) {
            val fallbackId = "thread-new-${state.nextThreadNumber}"
            val fallback = ConversationThread(
                id = fallbackId,
                title = "New Chat",
                updatedAtLabel = "NOW",
                messages = emptyList(),
            )
            return state.copy(
                threads = listOf(fallback),
                activeThreadId = fallbackId,
                nextThreadNumber = state.nextThreadNumber + 1,
            )
        }
        val nextActive = if (state.activeThreadId == threadId) remaining.first().id else state.activeThreadId
        return state.copy(
            threads = remaining,
            activeThreadId = nextActive,
        )
    }
}
