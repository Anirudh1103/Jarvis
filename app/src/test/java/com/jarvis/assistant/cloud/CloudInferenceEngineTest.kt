package com.jarvis.assistant.cloud

import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import com.jarvis.assistant.security.CloudProviderConfig
import com.jarvis.assistant.security.CloudProviderKind
import com.jarvis.assistant.security.KeyValueStore
import com.jarvis.assistant.security.SecretCipher
import com.jarvis.assistant.security.SecureKeyStore
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudInferenceEngineTest {
    private class MapStore : KeyValueStore {
        val map = mutableMapOf<String, String>()
        override fun getString(key: String): String? = map[key]
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
    }

    private class PassthroughTagCipher : SecretCipher {
        override fun encrypt(plaintext: String): String = "TAG:$plaintext"
        override fun decrypt(encoded: String): String? = encoded.removePrefix("TAG:")
    }

    private fun storeWithKey(provider: CloudProviderKind, key: String?): SecureKeyStore {
        val store = SecureKeyStore(MapStore(), PassthroughTagCipher())
        if (key != null) store.saveApiKey(provider, key)
        return store
    }

    @Test
    fun sseParserHandlesGeminiAndOpenAiPayloads() {
        val gemini = """data: {"candidates":[{"content":{"parts":[{"text":"Hello\nworld"}]}}]}"""
        assertEquals("Hello\nworld", SseEventParser.parseDataLine(CloudProviderKind.GEMINI, gemini))

        val openAi = """data: {"choices":[{"delta":{"content":"Streaming token"}}]}"""
        assertEquals("Streaming token", SseEventParser.parseDataLine(CloudProviderKind.OPENAI_COMPATIBLE, openAi))
        assertEquals(null, SseEventParser.parseDataLine(CloudProviderKind.OPENAI_COMPATIBLE, "data: [DONE]"))
    }

    @Test
    fun backoffPolicyUsesExponentialDelayAndRetryAfterHeader() {
        val policy = RetryBackoffPolicy(maxRetries = 3, baseDelayMs = 500L, maxDelayMs = 5_000L)
        assertEquals(500L, policy.computeDelayMs(0))
        assertEquals(1_000L, policy.computeDelayMs(1))
        assertEquals(2_000L, policy.computeDelayMs(2))
        assertEquals(3_000L, policy.computeDelayMs(0, retryAfterHeader = "3"))
        assertEquals(5_000L, policy.computeDelayMs(0, retryAfterHeader = "99"))
    }

    @Test
    fun missingKeyRaisesActionableException() = runBlocking {
        val engine = CloudInferenceEngine(
            keyStore = storeWithKey(CloudProviderKind.GEMINI, null),
            configProvider = { CloudProviderConfig(CloudProviderKind.GEMINI) },
            transport = object : CloudTransport {
                override suspend fun executeStream(request: CloudHttpRequest): CloudHttpResult =
                    throw AssertionError("Transport should not be called without a key")
            },
        )
        var caught = false
        try {
            engine.stream(InferenceRequest("Hi")).toList()
        } catch (_: InferenceException.MissingApiKey) {
            caught = true
        }
        assertTrue(caught)
    }

    @Test
    fun invalidKey401FailsImmediatelyWithoutRetry() = runBlocking {
        var calls = 0
        val engine = CloudInferenceEngine(
            keyStore = storeWithKey(CloudProviderKind.GEMINI, "bad-key"),
            configProvider = { CloudProviderConfig(CloudProviderKind.GEMINI) },
            transport = object : CloudTransport {
                override suspend fun executeStream(request: CloudHttpRequest): CloudHttpResult {
                    calls += 1
                    return CloudHttpResult.HttpError(statusCode = 401)
                }
            },
        )
        var caught = false
        try {
            engine.stream(InferenceRequest("Hi")).toList()
        } catch (_: InferenceException.InvalidApiKey) {
            caught = true
        }
        assertTrue(caught)
        assertEquals(1, calls)
    }

    @Test
    fun rateLimit429RetriesWithBackoffThenSucceeds() = runBlocking {
        var calls = 0
        val delays = mutableListOf<Long>()
        val engine = CloudInferenceEngine(
            keyStore = storeWithKey(CloudProviderKind.OPENAI_COMPATIBLE, "valid-key"),
            configProvider = { CloudProviderConfig(CloudProviderKind.OPENAI_COMPATIBLE) },
            transport = object : CloudTransport {
                override suspend fun executeStream(request: CloudHttpRequest): CloudHttpResult {
                    calls += 1
                    return if (calls == 1) {
                        CloudHttpResult.HttpError(statusCode = 429, retryAfterHeader = "1")
                    } else {
                        CloudHttpResult.SuccessStream(
                            sequenceOf(
                                """data: {"choices":[{"delta":{"content":"Recovered "}}]}""",
                                """data: {"choices":[{"delta":{"content":"OK"}}]}""",
                                "data: [DONE]",
                            ),
                        )
                    }
                }
            },
            delayFn = { delays.add(it) },
        )

        val events = engine.stream(InferenceRequest("Hello")).toList()
        assertEquals(2, calls)
        assertEquals(listOf(1_000L), delays)
        val completed = events.last() as InferenceEvent.Completed
        assertEquals("Recovered OK", completed.fullText)
    }

    @Test
    fun geminiRequestUsesHeaderNotQueryKey() {
        val req = CloudInferenceEngine.buildHttpRequest(
            config = CloudProviderConfig(CloudProviderKind.GEMINI),
            apiKey = "secret-key",
            request = InferenceRequest("Hi"),
        )
        assertFalse(req.url.contains("secret-key"))
        assertEquals("secret-key", req.headers["x-goog-api-key"])
    }

    private fun assertFalse(value: Boolean) = org.junit.Assert.assertFalse(value)
}
