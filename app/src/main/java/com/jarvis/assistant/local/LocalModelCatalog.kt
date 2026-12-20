package com.jarvis.assistant.local

import androidx.compose.runtime.Immutable

enum class LocalRuntimeFormat(val label: String, val fileExtension: String) {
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
 * Curated Phase 2 descriptor catalog for 4-bit quantized ~1B–4B local models.
 * Deliberately omits hardcoded weight URLs so the user can plug in verified
 * MediaPipe `.task` or llama.cpp `.gguf` sources later.
 */
object LocalModelCatalog {
    private const val GB = 1024L * 1024L * 1024L
    private const val MB = 1024L * 1024L

    val curatedModels: List<LocalModelSpec> = listOf(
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
            summary = "Recommended tablet default for Galaxy Tab S9 Ultra offline reasoning.",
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
