package com.jarvis.assistant.local

import androidx.compose.runtime.Immutable

enum class LocalRuntimeFormat(val label: String, val fileExtension: String) {
    LITERT_LM(label = "LiteRT-LM (.litertlm)", fileExtension = "litertlm"),
    MEDIAPIPE_TASK(label = "MediaPipe LLM (.task)", fileExtension = "task"),
    LLAMA_CPP_GGUF(label = "llama.cpp (.gguf)", fileExtension = "gguf"),
}

@Immutable
data class LocalModelSpec(
    val id: String,
    val displayName: String,
    val parameterLabel: String,
    val quantizationLabel: String,
    val estimatedSizeBytes: Long,
    val recommendedRamGb: Int,
    val runtimeFormat: LocalRuntimeFormat,
    val summary: String,
    val downloadUrl: String? = null,
) {
    val fileName: String
        get() = "${id}.${runtimeFormat.fileExtension}"
}

/**
 * Curated Phase 2 descriptor catalog for ~1B–4B local models stored strictly
 * in app-specific internal storage (`context.filesDir/models/<fileName>`).
 */
object LocalModelCatalog {
    private const val GB = 1024L * 1024L * 1024L
    private const val MB = 1024L * 1024L

    val GEMMA_4_E2B_IT_FILE_NAME = "gemma-4-E2B-it.litertlm"
    const val GEMMA_4_E2B_IT_SIZE_BYTES = 2_481_831_936L

    val curatedModels: List<LocalModelSpec> = listOf(
        LocalModelSpec(
            id = "gemma-4-E2B-it",
            displayName = "Gemma 4 E2B IT",
            parameterLabel = "E2B params",
            quantizationLabel = "LiteRT-LM",
            estimatedSizeBytes = GEMMA_4_E2B_IT_SIZE_BYTES,
            recommendedRamGb = 6,
            runtimeFormat = LocalRuntimeFormat.LITERT_LM,
            summary = "Recommended local model imported via SAF or adb into app-private internal storage.",
        ),
        LocalModelSpec(
            id = "jarvis-compact-1b-q4",
            displayName = "Compact Assistant 1.5B",
            parameterLabel = "1.5B params",
            quantizationLabel = "INT4 / Q4_K_M",
            estimatedSizeBytes = 1_100L * MB,
            recommendedRamGb = 4,
            runtimeFormat = LocalRuntimeFormat.LLAMA_CPP_GGUF,
            summary = "Lowest battery draw and fastest token rate for offline quick replies.",
        ),
        LocalModelSpec(
            id = "jarvis-balanced-3b-q4",
            displayName = "Balanced Assistant 3B",
            parameterLabel = "3B params",
            quantizationLabel = "4-bit quantized",
            estimatedSizeBytes = 2L * GB,
            recommendedRamGb = 6,
            runtimeFormat = LocalRuntimeFormat.MEDIAPIPE_TASK,
            summary = "Alternative MediaPipe bundle slot for Galaxy Tab S9 Ultra offline reasoning.",
        ),
        LocalModelSpec(
            id = "jarvis-reasoning-4b-q4",
            displayName = "Reasoning Assistant 4B",
            parameterLabel = "4B params",
            quantizationLabel = "INT4 / Q4_K_M",
            estimatedSizeBytes = (2_750L) * MB,
            recommendedRamGb = 8,
            runtimeFormat = LocalRuntimeFormat.LLAMA_CPP_GGUF,
            summary = "Stronger multi-step coding/planning quality; higher sustained thermal load.",
        ),
    )
}
