package com.jarvis.assistant.local

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.StatFs

enum class ThermalState(val label: String, val isWarning: Boolean, val shouldBlockLocal: Boolean) {
    NOMINAL("NOMINAL", isWarning = false, shouldBlockLocal = false),
    MODERATE("MODERATE", isWarning = false, shouldBlockLocal = false),
    WARM("WARM", isWarning = true, shouldBlockLocal = false),
    SEVERE("SEVERE", isWarning = true, shouldBlockLocal = true),
    CRITICAL("CRITICAL", isWarning = true, shouldBlockLocal = true),
    UNKNOWN("UNKNOWN", isWarning = false, shouldBlockLocal = false),
}

data class DeviceTelemetrySnapshot(
    val freeStorageBytes: Long,
    val isWifiConnected: Boolean,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val thermalState: ThermalState,
) {
    val freeStorageGb: Double
        get() = freeStorageBytes / (1024.0 * 1024.0 * 1024.0)
}

sealed interface GuardrailCheckResult {
    data object Allowed : GuardrailCheckResult
    data class Warning(val message: String) : GuardrailCheckResult
    data class Blocked(val reason: String, val storageInsufficient: Boolean = false, val wifiRequired: Boolean = false) :
        GuardrailCheckResult
}

/**
 * Pure Kotlin guardrail evaluator for Galaxy Tab S9 Ultra and Android phones.
 * Keeps safety margins explicit and unit-testable.
 */
object LocalModelGuardrails {
    const val SAFETY_BUFFER_BYTES: Long = 512L * 1024L * 1024L // 512 MiB headroom
    const val LOW_BATTERY_WARNING_PERCENT: Int = 15

    fun requiredBytesForDownload(modelSizeBytes: Long): Long =
        modelSizeBytes + SAFETY_BUFFER_BYTES

    fun evaluateDownload(
        modelSizeBytes: Long,
        telemetry: DeviceTelemetrySnapshot,
        requireWifi: Boolean = true,
    ): GuardrailCheckResult {
        val required = requiredBytesForDownload(modelSizeBytes)
        if (telemetry.freeStorageBytes < required) {
            return GuardrailCheckResult.Blocked(
                reason = "Need ${formatGb(required)} free (${formatGb(modelSizeBytes)} weights + 0.5 GB buffer), " +
                    "only ${formatGb(telemetry.freeStorageBytes)} available.",
                storageInsufficient = true,
            )
        }
        if (requireWifi && !telemetry.isWifiConnected) {
            return GuardrailCheckResult.Blocked(
                reason = "Wi-Fi is required for downloading quantized model weights. Connect to Wi-Fi or disable the Wi-Fi guardrail in Settings.",
                wifiRequired = true,
            )
        }
        if (telemetry.thermalState.shouldBlockLocal) {
            return GuardrailCheckResult.Blocked(
                reason = "Device thermal state is ${telemetry.thermalState.label}. Wait for cooling before downloading large weights.",
            )
        }
        if (!telemetry.isCharging && telemetry.batteryPercent in 1..LOW_BATTERY_WARNING_PERCENT) {
            return GuardrailCheckResult.Warning(
                message = "Battery is low (${telemetry.batteryPercent}%). Consider plugging in before downloading.",
            )
        }
        return GuardrailCheckResult.Allowed
    }

    fun evaluateInference(telemetry: DeviceTelemetrySnapshot): GuardrailCheckResult {
        if (telemetry.thermalState.shouldBlockLocal) {
            return GuardrailCheckResult.Blocked(
                reason = "Thermal state ${telemetry.thermalState.label}: local inference paused to prevent overheating.",
            )
        }
        if (telemetry.thermalState.isWarning) {
            return GuardrailCheckResult.Warning(
                message = "Device is warm (${telemetry.thermalState.label}). Long local generations may throttle or draw extra battery.",
            )
        }
        if (!telemetry.isCharging && telemetry.batteryPercent in 1..LOW_BATTERY_WARNING_PERCENT) {
            return GuardrailCheckResult.Warning(
                message = "Battery at ${telemetry.batteryPercent}%. Local quantized inference increases battery draw.",
            )
        }
        return GuardrailCheckResult.Allowed
    }

    fun formatGb(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return String.format(java.util.Locale.US, "%.2f GB", gb)
    }
}

interface DeviceTelemetryProvider {
    fun snapshot(): DeviceTelemetrySnapshot
}

class AndroidDeviceTelemetryProvider(
    private val context: Context,
) : DeviceTelemetryProvider {

    override fun snapshot(): DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(
        freeStorageBytes = readFreeStorageBytes(),
        isWifiConnected = isOnWifi(),
        batteryPercent = readBatteryPercent().first,
        isCharging = readBatteryPercent().second,
        thermalState = readThermalState(),
    )

    private fun readFreeStorageBytes(): Long = try {
        val stat = StatFs(context.filesDir.absolutePath)
        stat.availableBlocksLong * stat.blockSizeLong
    } catch (_: Exception) {
        0L
    }

    private fun isOnWifi(): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    } catch (_: Exception) {
        false
    }

    private fun readBatteryPercent(): Pair<Int, Boolean> = try {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        percent to charging
    } catch (_: Exception) {
        100 to false
    }

    private fun readThermalState(): ThermalState {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalState.UNKNOWN
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                ?: return ThermalState.UNKNOWN
            when (pm.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE,
                PowerManager.THERMAL_STATUS_LIGHT -> ThermalState.NOMINAL
                PowerManager.THERMAL_STATUS_MODERATE -> ThermalState.MODERATE
                PowerManager.THERMAL_STATUS_SEVERE -> ThermalState.SEVERE
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN -> ThermalState.CRITICAL
                else -> ThermalState.UNKNOWN
            }
        } catch (_: Exception) {
            ThermalState.UNKNOWN
        }
    }
}
