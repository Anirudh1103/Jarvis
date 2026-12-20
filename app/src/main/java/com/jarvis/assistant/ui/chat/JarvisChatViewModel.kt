package com.jarvis.assistant.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.inference.InferenceMessage
import com.jarvis.assistant.inference.InferenceRequest
import com.jarvis.assistant.router.ModelRouter
import com.jarvis.assistant.router.RouteActionHint
import com.jarvis.assistant.router.RouterEvent
import com.jarvis.assistant.state.JarvisChatEngine
import com.jarvis.assistant.state.JarvisConversationReducer
import com.jarvis.assistant.state.JarvisConversationState
import com.jarvis.assistant.state.MessageRole
import com.jarvis.assistant.state.appendUserMessage
import com.jarvis.assistant.state.startAssistantMessage
import com.jarvis.assistant.state.updateMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatStatusBanner(
    val message: String,
    val isWarning: Boolean = false,
    val actionHint: RouteActionHint = RouteActionHint.NONE,
)

data class JarvisChatUiState(
    val conversations: JarvisConversationState = JarvisConversationState(),
    val isStreaming: Boolean = false,
    val activeRouteLabel: String = "AUTO",
    val statusBanner: ChatStatusBanner? = null,
)

class JarvisChatViewModel(
    private val modelRouter: ModelRouter,
    private val selectedEngineProvider: () -> EngineKind,
) : ViewModel() {
    private val _uiState = MutableStateFlow(JarvisChatUiState())
    val uiState: StateFlow<JarvisChatUiState> = _uiState.asStateFlow()

    private var nextMessageSeq = 100
    private var streamingJob: Job? = null
    private var streamingTarget: Pair<String, String>? = null

    fun showRetryBackoffNotice(attempt: Int, delayMs: Long, statusCode: Int) {
        val label = if (statusCode == 429) "rate-limited (HTTP 429)" else "HTTP $statusCode"
        _uiState.update {
            it.copy(
                statusBanner = ChatStatusBanner(
                    message = "Cloud $label — retry #$attempt in ${delayMs}ms…",
                    isWarning = true,
                    actionHint = RouteActionHint.OPEN_SETTINGS,
                ),
            )
        }
    }

    fun showStatusNotice(message: String, isWarning: Boolean = false) {
        _uiState.update {
            it.copy(
                statusBanner = ChatStatusBanner(
                    message = message,
                    isWarning = isWarning,
                    actionHint = RouteActionHint.NONE,
                ),
            )
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun selectThread(threadId: String) {
        if (threadId != _uiState.value.conversations.activeThreadId) {
            stopStreaming()
            _uiState.update {
                it.copy(
                    conversations = JarvisConversationReducer.selectThread(it.conversations, threadId),
                    statusBanner = null,
                )
            }
        }
    }

    fun createNewThread() {
        stopStreaming()
        _uiState.update {
            it.copy(
                conversations = JarvisConversationReducer.createNewThread(it.conversations),
                statusBanner = null,
            )
        }
    }

    fun renameThread(threadId: String, newTitle: String) {
        _uiState.update {
            it.copy(
                conversations = JarvisConversationReducer.renameThread(it.conversations, threadId, newTitle),
            )
        }
    }

    fun deleteThread(threadId: String) {
        if (threadId == _uiState.value.conversations.activeThreadId) {
            stopStreaming()
        }
        _uiState.update {
            it.copy(
                conversations = JarvisConversationReducer.deleteThread(it.conversations, threadId),
                statusBanner = null,
            )
        }
    }

    fun stopStreaming() {
        streamingJob?.cancel()
        streamingJob = null
        streamingTarget?.let { (threadId, messageId) ->
            _uiState.update { current ->
                val text = current.conversations.threads
                    .firstOrNull { it.id == threadId }
                    ?.messages
                    ?.firstOrNull { it.id == messageId }
                    ?.text
                    .orEmpty()
                    .ifEmpty { "Generation stopped." }
                current.copy(
                    isStreaming = false,
                    conversations = JarvisConversationReducer.updateMessage(
                        state = current.conversations,
                        threadId = threadId,
                        messageId = messageId,
                        text = text,
                        isStreaming = false,
                    ),
                )
            }
        }
        streamingTarget = null
    }

    fun sendMessage(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        stopStreaming()

        val activeThread = _uiState.value.conversations.activeThread
        val threadId = activeThread.id
        val userMsgId = "msg-user-${nextMessageSeq++}"
        val assistantMsgId = "msg-assistant-${nextMessageSeq++}"
        val timestamp = JarvisChatEngine.currentTimestamp()

        val history = activeThread.messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .map { msg ->
                InferenceMessage(
                    role = if (msg.role == MessageRole.USER) "user" else "assistant",
                    content = msg.text,
                )
            }

        val request = InferenceRequest(prompt = trimmed, history = history)
        val engineMode = selectedEngineProvider()

        _uiState.update { current ->
            val withUser = JarvisConversationReducer.appendUserMessage(
                state = current.conversations,
                threadId = threadId,
                messageId = userMsgId,
                text = trimmed,
                timestamp = timestamp,
            )
            val withAssistant = JarvisConversationReducer.startAssistantMessage(
                state = withUser,
                threadId = threadId,
                messageId = assistantMsgId,
                timestamp = timestamp,
                initialText = "",
                isStreaming = true,
            )
            current.copy(
                conversations = withAssistant,
                isStreaming = true,
                activeRouteLabel = engineMode.badgeLabel,
                statusBanner = null,
            )
        }

        streamingTarget = threadId to assistantMsgId
        streamingJob = viewModelScope.launch {
            val accumulator = StringBuilder()
            try {
                modelRouter.routeAndStream(engineMode, request).collect { event ->
                    when (event) {
                        is RouterEvent.RouteSelected -> {
                            _uiState.update { it.copy(activeRouteLabel = event.engineLabel) }
                        }

                        is RouterEvent.StatusNotice -> {
                            _uiState.update {
                                it.copy(
                                    statusBanner = ChatStatusBanner(
                                        message = event.message,
                                        isWarning = event.isWarning,
                                        actionHint = event.actionHint,
                                    ),
                                )
                            }
                        }

                        is RouterEvent.TokenDelta -> {
                            accumulator.append(event.delta)
                            val partial = accumulator.toString()
                            _uiState.update { current ->
                                current.copy(
                                    conversations = JarvisConversationReducer.updateMessage(
                                        state = current.conversations,
                                        threadId = threadId,
                                        messageId = assistantMsgId,
                                        text = partial,
                                        isStreaming = true,
                                    ),
                                )
                            }
                        }

                        is RouterEvent.Completed -> {
                            val finalText = event.fullText.ifBlank { accumulator.toString() }
                            _uiState.update { current ->
                                current.copy(
                                    isStreaming = false,
                                    activeRouteLabel = event.engineLabel,
                                    conversations = JarvisConversationReducer.updateMessage(
                                        state = current.conversations,
                                        threadId = threadId,
                                        messageId = assistantMsgId,
                                        text = finalText,
                                        isStreaming = false,
                                    ),
                                )
                            }
                            streamingTarget = null
                            streamingJob = null
                        }

                        is RouterEvent.Failed -> {
                            val errorBody = accumulator.toString().ifBlank { event.message }
                            _uiState.update { current ->
                                current.copy(
                                    isStreaming = false,
                                    statusBanner = ChatStatusBanner(
                                        message = event.message,
                                        isWarning = true,
                                        actionHint = event.actionHint,
                                    ),
                                    conversations = JarvisConversationReducer.updateMessage(
                                        state = current.conversations,
                                        threadId = threadId,
                                        messageId = assistantMsgId,
                                        text = errorBody,
                                        isStreaming = false,
                                    ),
                                )
                            }
                            streamingTarget = null
                            streamingJob = null
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Handled by stopStreaming()
            }
        }
    }

    override fun onCleared() {
        streamingJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val modelRouter: ModelRouter,
        private val selectedEngineProvider: () -> EngineKind,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JarvisChatViewModel(modelRouter, selectedEngineProvider) as T
    }
}
