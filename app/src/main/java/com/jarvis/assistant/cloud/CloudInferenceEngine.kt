package com.jarvis.assistant.cloud

import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.inference.InferenceEngine
import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import com.jarvis.assistant.security.CloudProviderConfig
import com.jarvis.assistant.security.CloudProviderKind
import com.jarvis.assistant.security.SecureKeyStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class CloudQuotaSnapshot(
    val lastStatusCode: Int? = null,
    val lastStatusMessage: String = "Idle",
    val rateLimitedUntilEpochMs: Long? = null,
    val lastAttemptCount: Int = 0,
) {
    fun isRateLimited(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        rateLimitedUntilEpochMs != null && rateLimitedUntilEpochMs > nowEpochMs
}

data class CloudHttpRequest(
    val url: String,
    val headers: Map<String, String>,
    val bodyJson: String,
)

sealed interface CloudHttpResult {
    data class SuccessStream(val lines: Sequence<String>, val close: () -> Unit = {}) : CloudHttpResult
    data class HttpError(val statusCode: Int, val retryAfterHeader: String? = null, val bodySnippet: String = "") :
        CloudHttpResult
}

interface CloudTransport {
    suspend fun executeStream(request: CloudHttpRequest): CloudHttpResult
}

/**
 * Dependency-free HTTPS streaming transport using [HttpURLConnection].
 * API keys are transmitted strictly via headers (`x-goog-api-key` or `Authorization: Bearer`).
 */
class HttpUrlConnectionCloudTransport : CloudTransport {
    override suspend fun executeStream(request: CloudHttpRequest): CloudHttpResult {
        val connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            request.headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val payload = request.bodyJson.toByteArray(StandardCharsets.UTF_8)
            connection.outputStream.use { it.write(payload) }
            val code = connection.responseCode
            if (code in 200..299) {
                val reader = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8))
                val sequence = generateSequence { reader.readLine() }
                CloudHttpResult.SuccessStream(
                    lines = sequence,
                    close = {
                        try {
                            reader.close()
                        } catch (_: Exception) {
                        }
                        connection.disconnect()
                    },
                )
            } else {
                val retryAfter = connection.getHeaderField("Retry-After")
                val errSnippet = try {
                    connection.errorStream?.bufferedReader(StandardCharsets.UTF_8)?.use {
                        it.readText().take(240)
                    }.orEmpty()
                } catch (_: Exception) {
                    ""
                }
                connection.disconnect()
                CloudHttpResult.HttpError(statusCode = code, retryAfterHeader = retryAfter, bodySnippet = errSnippet)
            }
        } catch (ce: CancellationException) {
            connection.disconnect()
            throw ce
        } catch (io: IOException) {
            connection.disconnect()
            throw io
        }
    }
}

class CloudInferenceEngine(
    private val keyStore: SecureKeyStore,
    private val configProvider: () -> CloudProviderConfig,
    private val transport: CloudTransport = HttpUrlConnectionCloudTransport(),
    private val backoffPolicy: RetryBackoffPolicy = RetryBackoffPolicy(),
    private val delayFn: suspend (Long) -> Unit = { delay(it) },
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onRetryNotice: ((attempt: Int, delayMs: Long, statusCode: Int) -> Unit)? = null,
) : InferenceEngine {
    override val kind: EngineKind = EngineKind.CLOUD
    override val displayName: String = "Cloud BYOK Engine"

    private val _quotaState = MutableStateFlow(CloudQuotaSnapshot())
    val quotaState: StateFlow<CloudQuotaSnapshot> = _quotaState.asStateFlow()

    override fun isReady(): Boolean = keyStore.hasApiKey(configProvider().provider)

    override fun stream(request: InferenceRequest): Flow<InferenceEvent> = flow {
        val config = configProvider()
        val apiKey = keyStore.getApiKey(config.provider)
            ?: throw InferenceException.MissingApiKey(config.provider.displayName)

        val httpRequest = buildHttpRequest(config, apiKey, request)
        var attempt = 0

        while (true) {
            currentCoroutineContext().ensureActive()
            val result = try {
                transport.executeStream(httpRequest)
            } catch (ce: CancellationException) {
                throw ce
            } catch (io: IOException) {
                _quotaState.value = CloudQuotaSnapshot(
                    lastStatusCode = null,
                    lastStatusMessage = "Network unavailable",
                    lastAttemptCount = attempt + 1,
                )
                throw InferenceException.NetworkUnavailable(cause = io)
            }

            when (result) {
                is CloudHttpResult.SuccessStream -> {
                    val builder = StringBuilder()
                    try {
                        for (line in result.lines) {
                            currentCoroutineContext().ensureActive()
                            val delta = SseEventParser.parseDataLine(config.provider, line)
                            if (delta != null) {
                                builder.append(delta)
                                emit(InferenceEvent.TokenDelta(delta))
                            }
                        }
                    } finally {
                        result.close()
                    }
                    _quotaState.value = CloudQuotaSnapshot(
                        lastStatusCode = 200,
                        lastStatusMessage = "OK · ${config.provider.displayName}",
                        lastAttemptCount = attempt + 1,
                    )
                    emit(InferenceEvent.Completed(builder.toString()))
                    return@flow
                }

                is CloudHttpResult.HttpError -> {
                    val code = result.statusCode
                    if (code == 401 || code == 403) {
                        _quotaState.value = CloudQuotaSnapshot(
                            lastStatusCode = code,
                            lastStatusMessage = "Invalid API key (HTTP $code)",
                            lastAttemptCount = attempt + 1,
                        )
                        throw InferenceException.InvalidApiKey(code, config.provider.displayName)
                    }

                    if (backoffPolicy.shouldRetryStatus(code, attempt)) {
                        val waitMs = backoffPolicy.computeDelayMs(attempt, result.retryAfterHeader)
                        _quotaState.value = CloudQuotaSnapshot(
                            lastStatusCode = code,
                            lastStatusMessage = "HTTP $code · backing off (${waitMs}ms)",
                            rateLimitedUntilEpochMs = if (code == 429) clockMs() + waitMs else null,
                            lastAttemptCount = attempt + 1,
                        )
                        onRetryNotice?.invoke(attempt + 1, waitMs, code)
                        delayFn(waitMs)
                        attempt += 1
                        continue
                    }

                    if (code == 429) {
                        val retryMs = RetryBackoffPolicy.parseRetryAfterMs(result.retryAfterHeader)
                        _quotaState.value = CloudQuotaSnapshot(
                            lastStatusCode = 429,
                            lastStatusMessage = "Rate limit exceeded (HTTP 429)",
                            rateLimitedUntilEpochMs = clockMs() + (retryMs ?: backoffPolicy.maxDelayMs),
                            lastAttemptCount = attempt + 1,
                        )
                        throw InferenceException.RateLimitExceeded(
                            retryAfterMs = retryMs,
                            attempts = attempt + 1,
                        )
                    }

                    _quotaState.value = CloudQuotaSnapshot(
                        lastStatusCode = code,
                        lastStatusMessage = "Endpoint error (HTTP $code)",
                        lastAttemptCount = attempt + 1,
                    )
                    throw InferenceException.ServerError(
                        statusCode = code,
                        message = "Cloud endpoint returned HTTP $code.",
                    )
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    companion object {
        fun buildHttpRequest(
            config: CloudProviderConfig,
            apiKey: String,
            request: InferenceRequest,
        ): CloudHttpRequest {
            val base = config.baseUrl.trimEnd('/')
            return when (config.provider) {
                CloudProviderKind.GEMINI -> {
                    val url = "$base/v1beta/models/${config.modelName}:streamGenerateContent?alt=sse"
                    val body = buildGeminiPayload(request)
                    CloudHttpRequest(
                        url = url,
                        headers = mapOf("x-goog-api-key" to apiKey),
                        bodyJson = body,
                    )
                }

                CloudProviderKind.OPENAI_COMPATIBLE -> {
                    val url = if (base.endsWith("/v1")) {
                        "$base/chat/completions"
                    } else {
                        "$base/v1/chat/completions"
                    }
                    val body = buildOpenAiPayload(config.modelName, request)
                    CloudHttpRequest(
                        url = url,
                        headers = mapOf("Authorization" to "Bearer $apiKey"),
                        bodyJson = body,
                    )
                }
            }
        }

        private fun buildGeminiPayload(request: InferenceRequest): String {
            val contents = buildString {
                request.history.forEach { msg ->
                    val role = if (msg.role == "assistant") "model" else "user"
                    append("""{"role":"$role","parts":[{"text":"${SseEventParser.escapeJsonString(msg.content)}"}]},""")
                }
                append("""{"role":"user","parts":[{"text":"${SseEventParser.escapeJsonString(request.prompt)}"}]}""")
            }
            return """{"systemInstruction":{"parts":[{"text":"${SseEventParser.escapeJsonString(request.systemPrompt)}"}]},"contents":[$contents],"generationConfig":{"maxOutputTokens":${request.maxTokens},"temperature":${request.temperature}}}"""
        }

        private fun buildOpenAiPayload(model: String, request: InferenceRequest): String {
            val messages = buildString {
                append("""{"role":"system","content":"${SseEventParser.escapeJsonString(request.systemPrompt)}"},""")
                request.history.forEach { msg ->
                    val role = if (msg.role == "assistant") "assistant" else "user"
                    append("""{"role":"$role","content":"${SseEventParser.escapeJsonString(msg.content)}"},""")
                }
                append("""{"role":"user","content":"${SseEventParser.escapeJsonString(request.prompt)}"}""")
            }
            return """{"model":"${SseEventParser.escapeJsonString(model)}","stream":true,"max_tokens":${request.maxTokens},"temperature":${request.temperature},"messages":[$messages]}"""
        }
    }
}
