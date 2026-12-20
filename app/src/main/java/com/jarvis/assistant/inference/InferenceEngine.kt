package com.jarvis.assistant.inference

import kotlinx.coroutines.flow.Flow

/**
 * Execution backend for inference requests.
 */
enum class EngineKind(val displayName: String, val badgeLabel: String) {
    LOCAL(displayName = "Local On-Device", badgeLabel = "LOCAL"),
    CLOUD(displayName = "Cloud BYOK", badgeLabel = "CLOUD"),
    AUTO(displayName = "Auto (Local + Cloud)", badgeLabel = "AUTO"),
}

data class InferenceMessage(
    val role: String,
    val content: String,
)

data class InferenceRequest(
    val prompt: String,
    val history: List<InferenceMessage> = emptyList(),
    val systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    val maxTokens: Int = 1024,
    val temperature: Float = 0.7f,
) {
    companion object {
        const val DEFAULT_SYSTEM_PROMPT =
            "You are J.A.R.V.I.S., a concise, helpful tablet-first AI assistant."
    }
}

sealed interface InferenceEvent {
    data class TokenDelta(val delta: String) : InferenceEvent
    data class Completed(val fullText: String) : InferenceEvent
}

sealed class InferenceException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    class LocalModelNotReady(message: String = "No local model is downloaded and loaded yet.") :
        InferenceException(message)

    class StorageInsufficient(
        val requiredBytes: Long,
        val availableBytes: Long,
        message: String = "Insufficient app-specific storage for local model weights.",
    ) : InferenceException(message)

    class WifiRequired(
        message: String = "Connect to Wi-Fi to download large quantized model weights.",
    ) : InferenceException(message)

    class ThermalThrottled(
        val thermalLevel: String,
        message: String = "Device thermal state ($thermalLevel) is too high for local inference.",
    ) : InferenceException(message)

    class MissingApiKey(
        val providerLabel: String,
        message: String = "No API key configured for $providerLabel. Add your key in Settings.",
    ) : InferenceException(message)

    class InvalidApiKey(
        val statusCode: Int,
        val providerLabel: String,
        message: String = "API key rejected by $providerLabel (HTTP $statusCode). Verify it in Settings.",
    ) : InferenceException(message)

    class RateLimitExceeded(
        val retryAfterMs: Long? = null,
        val attempts: Int = 1,
        message: String = "Cloud provider rate-limited the request (HTTP 429).",
    ) : InferenceException(message)

    class NetworkUnavailable(
        message: String = "Network request failed. Check connectivity and endpoint URL.",
        cause: Throwable? = null,
    ) : InferenceException(message, cause)

    class ServerError(
        val statusCode: Int,
        message: String = "Endpoint returned HTTP $statusCode.",
    ) : InferenceException(message)
}

/**
 * Common streaming contract implemented by LocalInferenceEngine and CloudInferenceEngine.
 */
interface InferenceEngine {
    val kind: EngineKind
    val displayName: String

    fun isReady(): Boolean

    fun stream(request: InferenceRequest): Flow<InferenceEvent>
}
