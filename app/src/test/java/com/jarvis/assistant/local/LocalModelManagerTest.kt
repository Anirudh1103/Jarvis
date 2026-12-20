package com.jarvis.assistant.local

import com.jarvis.assistant.inference.InferenceEvent
import com.jarvis.assistant.inference.InferenceException
import com.jarvis.assistant.inference.InferenceRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalModelManagerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun telemetry(
        freeBytes: Long = 10L * 1024L * 1024L * 1024L,
        wifi: Boolean = true,
        battery: Int = 80,
        charging: Boolean = false,
        thermal: ThermalState = ThermalState.NOMINAL,
    ) = DeviceTelemetrySnapshot(
        freeStorageBytes = freeBytes,
        isWifiConnected = wifi,
        batteryPercent = battery,
        isCharging = charging,
        thermalState = thermal,
    )

    @Test
    fun downloadGuardrailBlocksInsufficientStorageAndNonWifi() {
        val modelBytes = 2L * 1024L * 1024L * 1024L
        val lowSpace = LocalModelGuardrails.evaluateDownload(
            modelSizeBytes = modelBytes,
            telemetry = telemetry(freeBytes = modelBytes + 100L),
        )
        assertTrue(lowSpace is GuardrailCheckResult.Blocked)
        assertTrue((lowSpace as GuardrailCheckResult.Blocked).storageInsufficient)

        val cellular = LocalModelGuardrails.evaluateDownload(
            modelSizeBytes = modelBytes,
            telemetry = telemetry(wifi = false),
            requireWifi = true,
        )
        assertTrue(cellular is GuardrailCheckResult.Blocked)
        assertTrue((cellular as GuardrailCheckResult.Blocked).wifiRequired)
    }

    @Test
    fun inferenceGuardrailBlocksSevereThermalAndWarnsOnLowBattery() {
        val severe = LocalModelGuardrails.evaluateInference(telemetry(thermal = ThermalState.SEVERE))
        assertTrue(severe is GuardrailCheckResult.Blocked)

        val lowBattery = LocalModelGuardrails.evaluateInference(telemetry(battery = 10, charging = false))
        assertTrue(lowBattery is GuardrailCheckResult.Warning)
    }

    @Test
    fun managerDownloadsSavesAndLoadsModelIntoAppSpecificStorage() = runBlocking {
        val modelsDir = tempFolder.newFolder("models")
        val fakeDownloader = object : LocalModelDownloader {
            override fun download(url: String, destination: File, expectedSizeBytes: Long): Flow<DownloadChunk> =
                flow {
                    emit(DownloadChunk.Progress(500L, 1_000L))
                    destination.parentFile?.mkdirs()
                    destination.writeText("fake-weights")
                    emit(DownloadChunk.Completed(destination))
                }
        }
        val manager = LocalModelManager(
            modelsDir = modelsDir,
            telemetryProvider = object : DeviceTelemetryProvider {
                override fun snapshot() = telemetry()
            },
            downloader = fakeDownloader,
        )
        val modelId = LocalModelCatalog.curatedModels.first().id
        manager.setCustomDownloadUrl(modelId, "https://example.invalid/model.gguf")
        manager.downloadModel(modelId)

        assertEquals(ModelDownloadState.Ready, manager.state.value.states[modelId])
        assertTrue(manager.loadModel(modelId))
        assertEquals(modelId, manager.state.value.loadedModelId)

        manager.deleteModel(modelId)
        assertEquals(ModelDownloadState.Idle, manager.state.value.states[modelId])
        assertEquals(null, manager.state.value.loadedModelId)
    }

    @Test
    fun localEngineStreamsWhenLoadedAndFailsWhenNotReady() = runBlocking {
        val modelsDir = tempFolder.newFolder("models-engine")
        val telemetryProvider = object : DeviceTelemetryProvider {
            override fun snapshot() = telemetry()
        }
        val manager = LocalModelManager(modelsDir, telemetryProvider)
        val engine = LocalInferenceEngine(manager, telemetryProvider)

        assertFalse(engine.isReady())
        var sawNotReady = false
        try {
            engine.stream(InferenceRequest("Hello")).toList()
        } catch (_: InferenceException.LocalModelNotReady) {
            sawNotReady = true
        }
        assertTrue(sawNotReady)

        val modelId = LocalModelCatalog.curatedModels.first().id
        manager.loadModel(modelId, allowUnbackedPreviewLoad = true)
        assertTrue(engine.isReady())

        val events = engine.stream(InferenceRequest("Offline test")).toList()
        assertTrue(events.any { it is InferenceEvent.TokenDelta })
        assertTrue(events.last() is InferenceEvent.Completed)
    }

    @Test
    fun catalogIncludesGemma4E2BItLiteRtLmEntry() {
        val gemma = LocalModelCatalog.curatedModels.firstOrNull { it.id == "gemma-4-E2B-it" }
        assertTrue(gemma != null)
        assertEquals("gemma-4-E2B-it.litertlm", gemma!!.fileName)
        assertEquals(LocalRuntimeFormat.LITERT_LM, gemma.runtimeFormat)
        assertEquals(LocalModelCatalog.GEMMA_4_E2B_IT_SIZE_BYTES, gemma.estimatedSizeBytes)
    }

    @Test
    fun importValidatesLiteRtLmHeaderDiskSpaceAndEmptyFile() = runBlocking {
        val modelsDir = tempFolder.newFolder("models-import")
        val manager = LocalModelManager(
            modelsDir = modelsDir,
            telemetryProvider = object : DeviceTelemetryProvider {
                override fun snapshot() = telemetry(freeBytes = 10L * 1024L * 1024L * 1024L, wifi = false)
            },
        )
        val modelId = "gemma-4-E2B-it"

        // Empty file rejected
        manager.importFromStream(modelId, reportedSizeBytes = 0L) { "".byteInputStream() }
        assertTrue(manager.state.value.states[modelId] is ModelDownloadState.Error)

        // Wrong magic header rejected and .part file removed
        val badBytes = "NOT_A_MODEL_FILE_HEADER".toByteArray()
        manager.importFromStream(modelId, reportedSizeBytes = badBytes.size.toLong()) { badBytes.inputStream() }
        assertTrue(manager.state.value.states[modelId] is ModelDownloadState.Error)
        assertFalse(File(modelsDir, "gemma-4-E2B-it.litertlm.part").exists())

        // Valid LITERTLM header imports into app-specific storage even without Wi-Fi
        val goodBytes = byteArrayOf(0x4C, 0x49, 0x54, 0x45, 0x52, 0x54, 0x4C, 0x4D, 1, 0, 0, 0, 9, 0, 0, 0)
        manager.importFromStream(modelId, reportedSizeBytes = goodBytes.size.toLong()) { goodBytes.inputStream() }
        assertEquals(ModelDownloadState.Ready, manager.state.value.states[modelId])
        assertTrue(File(modelsDir, "gemma-4-E2B-it.litertlm").exists())

        // Rescan detects externally pushed file
        val compact = LocalModelCatalog.curatedModels.first { it.id == "jarvis-compact-1b-q4" }
        File(modelsDir, compact.fileName).writeText("pushed-via-adb")
        manager.rescanLocalModels()
        assertEquals(ModelDownloadState.Ready, manager.state.value.states[compact.id])
    }
}
