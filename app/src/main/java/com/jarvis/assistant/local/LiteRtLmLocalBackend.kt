package com.jarvis.assistant.local

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Production on-device [LocalInferenceBackend] powered by LiteRT-LM (`litertlm-android:0.20.1`).
 * Runs `.litertlm` models (such as `gemma-4-E2B-it.litertlm`) completely offline on Galaxy Tab S9 Ultra.
 *
 * Initializes the native [Engine] lazily on `Dispatchers.IO` and caches it per model path.
 * Prefers GPU acceleration and falls back automatically to CPU if GPU initialization fails.
 */
class LiteRtLmLocalBackend(
    private val cacheDir: File,
    private val onStatusUpdate: ((String) -> Unit)? = null,
) : LocalInferenceBackend {

    override val runtimeLabel: String = "LiteRT-LM 0.20.1"

    private val engineMutex = Mutex()
    private var activeEngine: Engine? = null
    private var activeModelPath: String? = null
    private var activeBackendLabel: String? = null

    override fun generate(
        modelFile: File?,
        modelSpec: LocalModelSpec,
        request: InferenceRequest,
    ): Flow<InferenceEvent> = flow {
        if (modelFile == null || !modelFile.exists() || modelFile.length() <= 0L) {
            throw InferenceException.LocalModelNotReady(
                "Model file ${modelSpec.fileName} not found in files/models/. Import or push it first.",
            )
        }
        if (modelSpec.runtimeFormat != LocalRuntimeFormat.LITERT_LM) {
            throw InferenceException.LocalModelNotReady(
                "${modelSpec.displayName} uses ${modelSpec.runtimeFormat.label}; LiteRT-LM runtime runs .litertlm models.",
            )
        }

        val engine = getOrInitEngine(modelFile, modelSpec)

        val initialMessages = request.history
            .takeLast(MAX_HISTORY_MESSAGES)
            .mapNotNull { msg ->
                val text = msg.content.trim()
                if (text.isEmpty()) return@mapNotNull null
                if (msg.role == "assistant") Message.model(text) else Message.user(text)
            }

        val conversationConfig = ConversationConfig(
            systemInstruction = Contents.of(request.systemPrompt),
            initialMessages = initialMessages,
            samplerConfig = SamplerConfig(
                topK = 40,
                topP = 0.95,
                temperature = request.temperature.toDouble().coerceIn(0.0, 2.0),
            ),
        )

        val builder = StringBuilder()
        try {
            engine.createConversation(conversationConfig).use { conversation ->
                conversation.sendMessageAsync(request.prompt).collect { message ->
                    currentCoroutineContext().ensureActive()
                    val chunk = message.contents.contents
                        .filterIsInstance<Content.Text>()
                        .joinToString("") { it.text }
                    if (chunk.isNotEmpty()) {
                        builder.append(chunk)
                        emit(InferenceEvent.TokenDelta(chunk))
                    }
                }
            }
            emit(InferenceEvent.Completed(builder.toString().trimEnd()))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Throwable) {
            Log.e(TAG, "LiteRT-LM generation error", e)
            throw InferenceException.LocalModelNotReady(
                "Local inference error (${activeBackendLabel ?: "unknown"}): ${e.message ?: e::class.java.simpleName}",
            )
        }
    }.flowOn(Dispatchers.IO)

    private suspend fun getOrInitEngine(modelFile: File, modelSpec: LocalModelSpec): Engine =
        engineMutex.withLock {
            val targetPath = modelFile.absolutePath
            val existing = activeEngine
            if (existing != null && activeModelPath == targetPath && existing.isInitialized()) {
                return@withLock existing
            }

            closeEngineLocked()
            cacheDir.mkdirs()

            // Try GPU first for Snapdragon 8 Gen 2 (Tab S9 Ultra), then fall back safely to CPU.
            val candidates = listOf(
                "GPU" to Backend.GPU(),
                "CPU" to Backend.CPU(),
            )
            var lastError: Throwable? = null
            for ((label, backend) in candidates) {
                try {
                    onStatusUpdate?.invoke("Loading ${modelSpec.displayName} ($label)…")
                    val config = EngineConfig(
                        modelPath = targetPath,
                        backend = backend,
                        cacheDir = cacheDir.absolutePath,
                        maxNumTokens = DEFAULT_MAX_NUM_TOKENS,
                    )
                    val engine = Engine(config)
                    engine.initialize()
                    activeEngine = engine
                    activeModelPath = targetPath
                    activeBackendLabel = label
                    Log.i(TAG, "Initialized ${modelSpec.fileName} on $label")
                    onStatusUpdate?.invoke("${modelSpec.displayName} ready ($label)")
                    return@withLock engine
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to initialize LiteRT-LM on $label: ${t.message}", t)
                    lastError = t
                }
            }

            throw InferenceException.LocalModelNotReady(
                "Failed to load ${modelSpec.fileName}: ${lastError?.message ?: "unknown native error"}",
            )
        }

    override fun close() {
        try {
            activeEngine?.close()
        } catch (_: Exception) {
        }
        activeEngine = null
        activeModelPath = null
        activeBackendLabel = null
    }

    private fun closeEngineLocked() {
        close()
    }

    companion object {
        private const val TAG = "LiteRtLmLocalBackend"
        private const val DEFAULT_MAX_NUM_TOKENS = 2048
        private const val MAX_HISTORY_MESSAGES = 12

        fun create(
            context: Context,
            onStatusUpdate: ((String) -> Unit)? = null,
        ): LiteRtLmLocalBackend = LiteRtLmLocalBackend(
            cacheDir = File(context.applicationContext.cacheDir, "litertlm_cache"),
            onStatusUpdate = onStatusUpdate,
        )
    }
}
