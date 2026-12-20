package com.jarvis.assistant.router

import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.inference.InferenceEngine
import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelRouterTest {
    private class FakeEngine(
        override val kind: EngineKind,
        override val displayName: String,
        private val ready: Boolean,
        private val tokens: List<String> = emptyList(),
        private val failure: InferenceException? = null,
    ) : InferenceEngine {
        override fun isReady(): Boolean = ready
        override fun stream(request: InferenceRequest): Flow<InferenceEvent> = flow {
            if (failure != null) throw failure
            tokens.forEach { emit(InferenceEvent.TokenDelta(it)) }
            emit(InferenceEvent.Completed(tokens.joinToString("")))
        }
    }

    @Test
    fun autoFallsBackToLocalWhenCloudReturnsHttp429() = runBlocking {
        val local = FakeEngine(EngineKind.LOCAL, "Local Engine", ready = true, tokens = listOf("Local ", "fallback"))
        val cloud429 = FakeEngine(
            EngineKind.CLOUD,
            "Cloud Engine",
            ready = true,
            failure = InferenceException.RateLimitExceeded(retryAfterMs = 1_000L, attempts = 2),
        )
        val cloudFirstRouter = ModelRouter(
            localEngine = local,
            cloudEngine = cloud429,
            preferLocalInAuto = false,
        )
        val fbEvents = cloudFirstRouter.routeAndStream(EngineKind.AUTO, InferenceRequest("Hi")).toList()
        assertTrue(fbEvents.any { it is RouterEvent.StatusNotice && it.message.contains("429") })
        val fbDone = fbEvents.last() as RouterEvent.Completed
        assertEquals("Local fallback", fbDone.fullText)
        assertEquals("LOCAL", fbDone.engineLabel)

        val thermalLocal = FakeEngine(
            EngineKind.LOCAL,
            "Local Engine",
            ready = true,
            failure = InferenceException.ThermalThrottled("SEVERE"),
        )
        val router = ModelRouter(
            localEngine = thermalLocal,
            cloudEngine = FakeEngine(EngineKind.CLOUD, "Cloud Engine", ready = true, tokens = listOf("Cloud ", "ok")),
        )
        val events = router.routeAndStream(EngineKind.AUTO, InferenceRequest("Hi")).toList()
        assertTrue(events.any { it is RouterEvent.StatusNotice && it.message.contains("thermal", ignoreCase = true) })
        val completed = events.last() as RouterEvent.Completed
        assertEquals("Cloud ok", completed.fullText)
        assertEquals("CLOUD", completed.engineLabel)
    }

    @Test
    fun autoUsesLocalWhenReadyAndDemoFallbackWhenUnconfigured() = runBlocking {
        val localReady = FakeEngine(EngineKind.LOCAL, "Local Engine", ready = true, tokens = listOf("Offline ", "reply"))
        val cloudOff = FakeEngine(EngineKind.CLOUD, "Cloud Engine", ready = false)
        val localRouter = ModelRouter(localReady, cloudOff)
        val localEvents = localRouter.routeAndStream(EngineKind.AUTO, InferenceRequest("Ping")).toList()
        assertEquals("Offline reply", (localEvents.last() as RouterEvent.Completed).fullText)

        val unconfiguredRouter = ModelRouter(
            FakeEngine(EngineKind.LOCAL, "Local Engine", ready = false),
            cloudOff,
            allowDemoFallbackWhenUnconfigured = true,
        )
        val demoEvents = unconfiguredRouter.routeAndStream(EngineKind.AUTO, InferenceRequest("Ping")).toList()
        assertTrue(demoEvents.any { it is RouterEvent.StatusNotice })
        assertEquals("DEMO", (demoEvents.last() as RouterEvent.Completed).engineLabel)
    }

    @Test
    fun localStrictModePromptsForModelsWhenUnloaded() = runBlocking {
        val router = ModelRouter(
            localEngine = FakeEngine(EngineKind.LOCAL, "Local Engine", ready = false),
            cloudEngine = FakeEngine(EngineKind.CLOUD, "Cloud Engine", ready = true, tokens = listOf("Cloud")),
        )
        val events = router.routeAndStream(EngineKind.LOCAL, InferenceRequest("Hi")).toList()
        val failed = events.last() as RouterEvent.Failed
        assertEquals(RouteActionHint.OPEN_MODELS, failed.actionHint)
    }
}
