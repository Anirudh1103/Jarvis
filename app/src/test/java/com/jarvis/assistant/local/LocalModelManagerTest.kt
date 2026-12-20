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
}
