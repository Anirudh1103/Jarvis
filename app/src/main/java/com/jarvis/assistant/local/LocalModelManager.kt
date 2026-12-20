package com.jarvis.assistant.local

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

sealed interface ModelDownloadState {
    data object Idle : ModelDownloadState
    data object CheckingGuardrails : ModelDownloadState
    data class Downloading(val progress: Float, val bytesDownloaded: Long, val totalBytes: Long) :
        ModelDownloadState
    data object Ready : ModelDownloadState
    data object Loaded : ModelDownloadState
    data object Cancelled : ModelDownloadState
    data class Error(val message: String, val isStorageIssue: Boolean = false) : ModelDownloadState
}

data class ModelManagerSnapshot(
    val models: List<LocalModelSpec> = LocalModelCatalog.curatedModels,
    val states: Map<String, ModelDownloadState> = emptyMap(),
    val loadedModelId: String? = null,
    val telemetry: DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
        freeStorageBytes = 0L,
        isWifiConnected = false,
        batteryPercent = 100,
        isCharging = false,
        thermalState = ThermalState.UNKNOWN,
    ),
    val customUrls: Map<String, String> = emptyMap(),
    val lastNotice: String? = null,
)

sealed interface DownloadChunk {
    data class Progress(val bytesRead: Long, val totalBytes: Long) : DownloadChunk
    data class Completed(val file: File) : DownloadChunk
}

interface LocalModelDownloader {
    fun download(url: String, destination: File, expectedSizeBytes: Long): Flow<DownloadChunk>
}

/**
 * Streaming HTTP downloader writing directly into app-specific storage via a `.part` temp file.
 * Supports cooperative coroutine cancellation and cleans up incomplete temp files on abort.
 */
class HttpModelDownloader : LocalModelDownloader {
    override fun download(
        url: String,
        destination: File,
        expectedSizeBytes: Long,
    ): Flow<DownloadChunk> = flow {
        destination.parentFile?.mkdirs()
        val tempFile = File(destination.parentFile, "${destination.name}.part")
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                instanceFollowRedirects = true
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("Download failed with HTTP $code")
            }
            val totalBytes = connection.contentLengthLong.takeIf { it > 0 } ?: expectedSizeBytes
            var downloaded = 0L
            val buffer = ByteArray(64 * 1024)
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count <= 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        emit(DownloadChunk.Progress(downloaded, totalBytes))
                    }
                }
            }
            if (!tempFile.renameTo(destination)) {
                tempFile.copyTo(destination, overwrite = true)
                tempFile.delete()
            }
            emit(DownloadChunk.Completed(destination))
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (e: Exception) {
            tempFile.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }.flowOn(Dispatchers.IO)
}

/**
 * Manages app-specific local model weights, guardrail checks, download/load states, and cleanup.
 */
class LocalModelManager(
    private val modelsDir: File,
    private val telemetryProvider: DeviceTelemetryProvider,
    private val downloader: LocalModelDownloader = HttpModelDownloader(),
    private val catalog: List<LocalModelSpec> = LocalModelCatalog.curatedModels,
) {
    private val _state = MutableStateFlow(initialSnapshot())
    val state: StateFlow<ModelManagerSnapshot> = _state.asStateFlow()

    private fun initialSnapshot(): ModelManagerSnapshot {
        val initialStates = catalog.associate { spec ->
            val target = modelFile(spec)
            spec.id to if (target.exists() && target.length() > 0L) {
                ModelDownloadState.Ready
            } else {
                ModelDownloadState.Idle
            }
        }
        return ModelManagerSnapshot(
            models = catalog,
            states = initialStates,
            telemetry = telemetryProvider.snapshot(),
        )
    }

    fun refreshTelemetry() {
        _state.update { it.copy(telemetry = telemetryProvider.snapshot()) }
    }

    fun modelFile(spec: LocalModelSpec): File = File(modelsDir, spec.fileName)

    fun modelFileById(modelId: String): File? =
        catalog.firstOrNull { it.id == modelId }?.let(::modelFile)

    fun setCustomDownloadUrl(modelId: String, url: String) {
        val trimmed = url.trim()
        _state.update { snap ->
            val updated = snap.customUrls.toMutableMap().apply {
                if (trimmed.isEmpty()) remove(modelId) else put(modelId, trimmed)
            }
            snap.copy(customUrls = updated)
        }
    }

    fun resolveDownloadUrl(spec: LocalModelSpec): String? =
        _state.value.customUrls[spec.id]?.takeIf { it.isNotBlank() } ?: spec.downloadUrl

    suspend fun downloadModel(
        modelId: String,
        requireWifi: Boolean = true,
    ) {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        val telemetry = telemetryProvider.snapshot()
        _state.update {
            it.copy(
                telemetry = telemetry,
                states = it.states + (modelId to ModelDownloadState.CheckingGuardrails),
                lastNotice = null,
            )
        }

        when (val check = LocalModelGuardrails.evaluateDownload(spec.estimatedSizeBytes, telemetry, requireWifi)) {
            is GuardrailCheckResult.Blocked -> {
                _state.update {
                    it.copy(
                        states = it.states + (
                            modelId to ModelDownloadState.Error(
                                message = check.reason,
                                isStorageIssue = check.storageInsufficient,
                            )
                        ),
                        lastNotice = check.reason,
                    )
                }
                return
            }

            is GuardrailCheckResult.Warning -> {
                _state.update { it.copy(lastNotice = check.message) }
            }

            GuardrailCheckResult.Allowed -> Unit
        }

        val url = resolveDownloadUrl(spec)
        if (url.isNullOrBlank()) {
            val msg = "No weight URL configured yet. Paste a direct MediaPipe (.task) or llama.cpp (.gguf) URL to download over Wi-Fi."
            _state.update {
                it.copy(
                    states = it.states + (modelId to ModelDownloadState.Error(message = msg)),
                    lastNotice = msg,
                )
            }
            return
        }

        try {
            downloader.download(url, modelFile(spec), spec.estimatedSizeBytes).collect { chunk ->
                when (chunk) {
                    is DownloadChunk.Progress -> {
                        val fraction = if (chunk.totalBytes > 0L) {
                            (chunk.bytesRead.toFloat() / chunk.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            0f
                        }
                        _state.update {
                            it.copy(
                                states = it.states + (
                                    modelId to ModelDownloadState.Downloading(
                                        progress = fraction,
                                        bytesDownloaded = chunk.bytesRead,
                                        totalBytes = chunk.totalBytes,
                                    )
                                ),
                            )
                        }
                    }

                    is DownloadChunk.Completed -> {
                        _state.update {
                            it.copy(
                                telemetry = telemetryProvider.snapshot(),
                                states = it.states + (modelId to ModelDownloadState.Ready),
                                lastNotice = "${spec.displayName} saved to app-specific storage.",
                            )
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            _state.update {
                it.copy(
                    states = it.states + (modelId to ModelDownloadState.Cancelled),
                    lastNotice = "Download cancelled for ${spec.displayName}.",
                )
            }
            throw ce
        } catch (e: Exception) {
            _state.update {
                it.copy(
                    states = it.states + (
                        modelId to ModelDownloadState.Error(
                            message = e.message ?: "Download failed.",
                        )
                    ),
                    lastNotice = e.message ?: "Download failed.",
                )
            }
        }
    }

    /**
     * Marks a downloaded (or runtime-ready) model as loaded for LocalInferenceEngine.
     * In dev/demo testing, [allowUnbackedPreviewLoad] lets developers test the loaded state
     * before placing real weights on disk.
     */
    fun loadModel(modelId: String, allowUnbackedPreviewLoad: Boolean = false): Boolean {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return false
        val fileExists = modelFile(spec).let { it.exists() && it.length() > 0L }
        if (!fileExists && !allowUnbackedPreviewLoad) {
            _state.update {
                it.copy(lastNotice = "Download ${spec.displayName} before loading into memory.")
            }
            return false
        }

        val previous = _state.value.loadedModelId
        _state.update { snap ->
            val nextStates = snap.states.toMutableMap()
            if (previous != null && previous != modelId && nextStates[previous] == ModelDownloadState.Loaded) {
                nextStates[previous] = ModelDownloadState.Ready
            }
            nextStates[modelId] = ModelDownloadState.Loaded
            snap.copy(
                states = nextStates,
                loadedModelId = modelId,
                lastNotice = if (fileExists) {
                    "${spec.displayName} loaded for offline inference."
                } else {
                    "${spec.displayName} mounted in dry-run stub mode (no weight file yet)."
                },
            )
        }
        return true
    }

    fun unloadModel() {
        val previous = _state.value.loadedModelId ?: return
        _state.update { snap ->
            val hasFile = modelFileById(previous)?.let { it.exists() && it.length() > 0L } == true
            snap.copy(
                loadedModelId = null,
                states = snap.states + (
                    previous to if (hasFile) ModelDownloadState.Ready else ModelDownloadState.Idle
                ),
                lastNotice = "Local model unloaded from memory.",
            )
        }
    }

    fun deleteModel(modelId: String) {
        val spec = catalog.firstOrNull { it.id == modelId } ?: return
        val target = modelFile(spec)
        val part = File(target.parentFile, "${target.name}.part")
        if (target.exists()) target.delete()
        if (part.exists()) part.delete()
        _state.update { snap ->
            snap.copy(
                telemetry = telemetryProvider.snapshot(),
                loadedModelId = if (snap.loadedModelId == modelId) null else snap.loadedModelId,
                states = snap.states + (modelId to ModelDownloadState.Idle),
                lastNotice = "Removed ${spec.displayName} weights from app storage.",
            )
        }
    }

    fun clearNotice() {
        _state.update { it.copy(lastNotice = null) }
    }

    companion object {
        fun create(context: Context): LocalModelManager = LocalModelManager(
            modelsDir = File(context.filesDir, "models"),
            telemetryProvider = AndroidDeviceTelemetryProvider(context.applicationContext),
        )
    }
}
