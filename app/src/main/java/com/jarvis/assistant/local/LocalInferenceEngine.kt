package com.jarvis.assistant.local

import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.inference.InferenceEngine
import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

/**
 * Runtime adapter for MediaPipe LLM Inference (.task) or llama.cpp JNI (.gguf).
 * Replace [StubLocalInferenceBackend] with the concrete native runtime once weights are bundled or downloaded.
 */
interface LocalInferenceBackend {
    val runtimeLabel: String
    fun generate(modelFile: File?, modelSpec: LocalModelSpec, request: InferenceRequest): Flow<InferenceEvent>
    fun close() = Unit
}

class StubLocalInferenceBackend : LocalInferenceBackend {
    override val runtimeLabel: String = "Local Runtime Stub (awaiting weights)"

    override fun generate(
        modelFile: File?,
        modelSpec: LocalModelSpec,
        request: InferenceRequest,
    ): Flow<InferenceEvent> = flow {
        val statusPrefix = if (modelFile != null && modelFile.exists()) {
            "[Local · ${modelSpec.displayName} · weight file detected (${LocalModelGuardrails.formatGb(modelFile.length())})]"
        } else {
            "[Local Dry-Run · ${modelSpec.displayName} · awaiting ${modelSpec.runtimeFormat.fileExtension} weights]"
        }
        val reply = "$statusPrefix\n\nOffline request received locally: \"${request.prompt.trim()}\". " +
            "Attach a MediaPipe LLM Inference or llama.cpp JNI backend in `LocalInferenceBackend` when your weights are ready."
        val chunks = Regex("\\S+\\s*").findAll(reply).map { it.value }.toList()
        val builder = StringBuilder()
        for (chunk in chunks) {
            builder.append(chunk)
            emit(InferenceEvent.TokenDelta(chunk))
            delay(28L)
        }
        emit(InferenceEvent.Completed(builder.toString().trimEnd()))
    }
}

class LocalInferenceEngine(
    private val modelManager: LocalModelManager,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val backend: LocalInferenceBackend = StubLocalInferenceBackend(),
) : InferenceEngine {
    override val kind: EngineKind = EngineKind.LOCAL
    override val displayName: String = "Local Engine"

    override fun isReady(): Boolean = modelManager.state.value.loadedModelId != null

    override fun stream(request: InferenceRequest): Flow<InferenceEvent> = flow {
        val snapshot = modelManager.state.value
        val loadedId = snapshot.loadedModelId
            ?: throw InferenceException.LocalModelNotReady()
        val spec = snapshot.models.firstOrNull { it.id == loadedId }
            ?: throw InferenceException.LocalModelNotReady("Loaded model descriptor '$loadedId' not found.")

        val telemetry = telemetryProvider.snapshot()
        val guardrail = LocalModelGuardrails.evaluateInference(telemetry)
        if (guardrail is GuardrailCheckResult.Blocked) {
            throw InferenceException.ThermalThrottled(telemetry.thermalState.label, guardrail.reason)
        }

        val file = modelManager.modelFile(spec).takeIf { it.exists() && it.length() > 0L }
        backend.generate(file, spec, request).collect { emit(it) }
    }
}
