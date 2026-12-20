# Local Inference Runtime & Tablet Guardrails (Galaxy Tab S9 Ultra)

This document captures thermal, battery, and storage notes for running 4-bit quantized (~1B–4B) local models inside Jarvis on Android.

## Storage Strategy
- Weights are stored strictly in **app-specific internal storage** (`context.filesDir/models/<id>.{task|gguf}`) so no broad storage permissions are needed and uninstall cleanly removes weights.
- Downloads write to a temporary `.part` file and rename atomically on completion; cancelling a download deletes the `.part` file immediately.
- **Safety buffer:** `LocalModelGuardrails.evaluateDownload(...)` requires `estimatedWeightSize + 512 MiB` free before starting a download to prevent OS storage pressure or partial writes.

## Network Policy
- Wi-Fi (or Ethernet) is required by default for downloading 1B–4B quantized weights.

## Thermal & Battery Notes
- Quantized 1.5B models offer the lowest sustained battery draw and fastest time-to-first-token on Snapdragon 8 Gen 2 tablets.
- 3B–4B models increase sustained GPU/NPU/CPU draw and case temperature during long streaming responses; prefer plugged-in charging for extended sessions.
- **Guardrail thresholds (`PowerManager.currentThermalStatus` on API 29+):**
  - `NOMINAL` / `MODERATE`: full local inference allowed.
  - `WARM`: warning surfaced in telemetry UI; long generations may throttle.
  - `SEVERE` / `CRITICAL` / `EMERGENCY`: local inference blocked and surfaced cleanly so `ModelRouter` can fall back to Cloud (if configured).
- **Low battery:** warning shown when unplugged at `<= 15%` battery.

## Plugging In Real Weights Later
Implement `LocalInferenceBackend` (`app/src/main/java/com/jarvis/assistant/local/LocalInferenceEngine.kt`) with:
- **MediaPipe LLM Inference** (`com.google.mediapipe:tasks-genai`) for `.task` bundles, or
- **llama.cpp JNI** for `.gguf` (`Q4_K_M`) weights.

No model weights are bundled in the APK.
