package com.jarvis.assistant.wakeword

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class WakeWordServiceStatus(
    val state: WakeWordState = WakeWordState.STOPPED,
    val backendKind: WakeWordBackendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX,
    val isMutedForAudio: Boolean = false,
    val singleSpeakerLockEnabled: Boolean = false,
    val acceptedCount: Int = 0,
    val rejectedCount: Int = 0,
    val lastGateOutcome: String? = null,
    val lastError: String? = null,
    val lastKeyword: String? = null,
)

data class WakeWordTrigger(
    val keyword: String,
    val confidence: Float,
    val timestampMs: Long = System.currentTimeMillis(),
    val isSimulated: Boolean = false,
)

/**
 * In-process event bus linking [WakeWordForegroundService], [WakeWordTileService],
 * `MainActivity`, and `JarvisChatViewModel`.
 *
 * Uses both a [SharedFlow] for live UI listeners and a [pendingTrigger] slot so triggers
 * delivered during cold-start `onCreate` are never dropped before Compose subscribes.
 */
object WakeWordEventBus {
    private val _status = MutableStateFlow(WakeWordServiceStatus())
    val status: StateFlow<WakeWordServiceStatus> = _status.asStateFlow()

    private val _pendingTrigger = MutableStateFlow<WakeWordTrigger?>(null)
    val pendingTrigger: StateFlow<WakeWordTrigger?> = _pendingTrigger.asStateFlow()

    private val _triggers = MutableSharedFlow<WakeWordTrigger>(extraBufferCapacity = 8)
    val triggers: SharedFlow<WakeWordTrigger> = _triggers.asSharedFlow()

    fun updateStatus(transform: (WakeWordServiceStatus) -> WakeWordServiceStatus) {
        _status.value = transform(_status.value)
    }

    fun emitTrigger(trigger: WakeWordTrigger) {
        _status.value = _status.value.copy(lastKeyword = trigger.keyword, lastError = null)
        _pendingTrigger.value = trigger
        _triggers.tryEmit(trigger)
    }

    fun consumePendingTrigger(): WakeWordTrigger? {
        val current = _pendingTrigger.value
        _pendingTrigger.value = null
        return current
    }
}
