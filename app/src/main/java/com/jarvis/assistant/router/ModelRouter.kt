package com.jarvis.assistant.router

import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.inference.InferenceEngine
import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import com.jarvis.assistant.state.JarvisChatEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

enum class RouteActionHint {
    NONE,
    OPEN_MODELS,
    OPEN_SETTINGS,
}

sealed interface RouterEvent {
    data class RouteSelected(val engineLabel: String, val kind: EngineKind, val isFallback: Boolean = false) :
        RouterEvent

    data class StatusNotice(
        val message: String,
        val isWarning: Boolean = false,
        val actionHint: RouteActionHint = RouteActionHint.NONE,
    ) : RouterEvent

    data class TokenDelta(val delta: String) : RouterEvent
    data class Completed(val fullText: String, val engineLabel: String) : RouterEvent
    data class Failed(
        val message: String,
        val actionHint: RouteActionHint = RouteActionHint.NONE,
    ) : RouterEvent
}

/**
 * Unified Phase 2 router combining LocalEngine, CloudEngine, and Auto fallback on HTTP 429 / thermals.
 */
class ModelRouter(
    private val localEngine: InferenceEngine,
    private val cloudEngine: InferenceEngine,
    private val allowDemoFallbackWhenUnconfigured: Boolean = true,
    private val preferLocalInAuto: Boolean = true,
) {
    fun routeAndStream(
        mode: EngineKind,
        request: InferenceRequest,
    ): Flow<RouterEvent> = flow {
        when (mode) {
            EngineKind.LOCAL -> streamStrict(
                engine = localEngine,
                request = request,
                missingAction = RouteActionHint.OPEN_MODELS,
            )

            EngineKind.CLOUD -> streamStrict(
                engine = cloudEngine,
                request = request,
                missingAction = RouteActionHint.OPEN_SETTINGS,
            )

            EngineKind.AUTO -> streamAuto(request)
        }
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<RouterEvent>.streamStrict(
        engine: InferenceEngine,
        request: InferenceRequest,
        missingAction: RouteActionHint,
    ) {
        if (!engine.isReady()) {
            val message = if (engine.kind == EngineKind.LOCAL) {
                "No local model loaded. Open Models to download weights or mount a dry-run profile."
            } else {
                "No Cloud API key configured. Open Settings to add a key encrypted via Android Keystore."
            }
            emit(RouterEvent.Failed(message = message, actionHint = missingAction))
            return
        }
        emit(RouterEvent.RouteSelected(engine.displayName, engine.kind, isFallback = false))
        try {
            collectEngineStream(engine, request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: InferenceException) {
            val hint = when (e) {
                is InferenceException.LocalModelNotReady,
                is InferenceException.ThermalThrottled,
                is InferenceException.StorageInsufficient,
                is InferenceException.WifiRequired -> RouteActionHint.OPEN_MODELS
                else -> RouteActionHint.OPEN_SETTINGS
            }
            emit(RouterEvent.Failed(message = e.message ?: "Inference failed.", actionHint = hint))
        }
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<RouterEvent>.streamAuto(
        request: InferenceRequest,
    ) {
        val localReady = localEngine.isReady()
        val cloudReady = cloudEngine.isReady()

        if (!localReady && !cloudReady) {
            if (!allowDemoFallbackWhenUnconfigured) {
                emit(
                    RouterEvent.Failed(
                        message = "No local model or cloud API key configured yet. Configure either in Models or Settings.",
                        actionHint = RouteActionHint.OPEN_SETTINGS,
                    ),
                )
                return
            }
            emit(RouterEvent.RouteSelected("DEMO", EngineKind.AUTO, isFallback = true))
            emit(
                RouterEvent.StatusNotice(
                    message = "No local weights or cloud API key configured yet — showing simulated response.",
                    isWarning = true,
                    actionHint = RouteActionHint.OPEN_MODELS,
                ),
            )
            emitDemoFallback(request)
            return
        }

        val primary = when {
            preferLocalInAuto && localReady -> localEngine
            !preferLocalInAuto && cloudReady -> cloudEngine
            localReady -> localEngine
            else -> cloudEngine
        }
        val secondary = if (primary === localEngine && cloudReady) {
            cloudEngine
        } else if (primary === cloudEngine && localReady) {
            localEngine
        } else {
            null
        }

        emit(RouterEvent.RouteSelected(primary.kind.badgeLabel, primary.kind, isFallback = false))

        var emittedAnyToken = false
        try {
            emittedAnyToken = collectEngineStream(primary, request)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: InferenceException) {
            if (secondary != null && !emittedAnyToken) {
                val reason = when (e) {
                    is InferenceException.RateLimitExceeded ->
                        "Cloud rate-limited (HTTP 429) — falling back to ${secondary.displayName}."
                    is InferenceException.ThermalThrottled ->
                        "Local thermal limit reached (${e.thermalLevel}) — falling back to ${secondary.displayName}."
                    else ->
                        "${primary.displayName} unavailable (${e.message}) — falling back to ${secondary.displayName}."
                }
                emit(
                    RouterEvent.StatusNotice(
                        message = reason,
                        isWarning = true,
                        actionHint = if (secondary.kind == EngineKind.LOCAL) {
                            RouteActionHint.OPEN_MODELS
                        } else {
                            RouteActionHint.OPEN_SETTINGS
                        },
                    ),
                )
                emit(RouterEvent.RouteSelected("${secondary.kind.badgeLabel} (FB)", secondary.kind, isFallback = true))
                try {
                    collectEngineStream(secondary, request)
                } catch (ce2: CancellationException) {
                    throw ce2
                } catch (e2: InferenceException) {
                    emit(
                        RouterEvent.Failed(
                            message = e2.message ?: "Fallback engine failed.",
                            actionHint = if (secondary.kind == EngineKind.LOCAL) {
                                RouteActionHint.OPEN_MODELS
                            } else {
                                RouteActionHint.OPEN_SETTINGS
                            },
                        ),
                    )
                }
            } else {
                val hint = if (primary.kind == EngineKind.LOCAL) {
                    RouteActionHint.OPEN_MODELS
                } else {
                    RouteActionHint.OPEN_SETTINGS
                }
                emit(RouterEvent.Failed(message = e.message ?: "Inference failed.", actionHint = hint))
            }
        }
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<RouterEvent>.collectEngineStream(
        engine: InferenceEngine,
        request: InferenceRequest,
    ): Boolean {
        var emittedToken = false
        val buffer = StringBuilder()
        var completedText: String? = null
        engine.stream(request).collect { event ->
            when (event) {
                is InferenceEvent.TokenDelta -> {
                    emittedToken = true
                    buffer.append(event.delta)
                    emit(RouterEvent.TokenDelta(event.delta))
                }

                is InferenceEvent.Completed -> {
                    completedText = event.fullText
                }
            }
        }
        emit(RouterEvent.Completed(completedText ?: buffer.toString(), engine.kind.badgeLabel))
        return emittedToken
    }

    private suspend fun kotlinx.coroutines.flow.FlowCollector<RouterEvent>.emitDemoFallback(
        request: InferenceRequest,
    ) {
        val reply = JarvisChatEngine.generateMockReply(request.prompt)
        val chunks = JarvisChatEngine.splitIntoStreamChunks(reply)
        val builder = StringBuilder()
        delay(120L)
        for (chunk in chunks) {
            builder.append(chunk)
            emit(RouterEvent.TokenDelta(chunk))
            delay(28L)
        }
        emit(RouterEvent.Completed(builder.toString().trimEnd(), "DEMO"))
    }
}
