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
}
