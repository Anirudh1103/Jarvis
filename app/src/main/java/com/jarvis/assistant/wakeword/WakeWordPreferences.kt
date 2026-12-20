package com.jarvis.assistant.wakeword

import android.content.Context
import com.jarvis.assistant.security.KeyValueStore
import com.jarvis.assistant.security.SharedPreferencesKeyValueStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class WakeWordSettings(
    val enabled: Boolean = false,
    val sensitivity: Float = DEFAULT_SENSITIVITY,
    val allowShortJarvisKeyword: Boolean = false,
    val backendKind: WakeWordBackendKind = WakeWordBackendKind.OPEN_WAKE_WORD_ONNX,
    val chimeMuteWindowMs: Long = DEFAULT_CHIME_MUTE_WINDOW_MS,
) {
    companion object {
        const val DEFAULT_SENSITIVITY = 0.60f
        const val DEFAULT_CHIME_MUTE_WINDOW_MS = 380L
        const val MIN_MUTE_WINDOW_MS = 300L
        const val MAX_MUTE_WINDOW_MS = 400L
    }
}

class WakeWordPreferencesStore(
    private val store: KeyValueStore,
) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<WakeWordSettings> = _settings.asStateFlow()

    fun load(): WakeWordSettings {
        val enabled = store.getString(KEY_ENABLED)?.toBooleanStrictOrNull() ?: false
        val sensitivity = store.getString(KEY_SENSITIVITY)?.toFloatOrNull()?.coerceIn(0.1f, 1.0f)
            ?: WakeWordSettings.DEFAULT_SENSITIVITY
        val shortJarvis = store.getString(KEY_ALLOW_SHORT_JARVIS)?.toBooleanStrictOrNull() ?: false
        val backend = WakeWordBackendKind.fromId(store.getString(KEY_BACKEND))
        return WakeWordSettings(
            enabled = enabled,
            sensitivity = sensitivity,
            allowShortJarvisKeyword = shortJarvis,
            backendKind = backend,
        )
    }

    fun setEnabled(enabled: Boolean) {
        store.putString(KEY_ENABLED, enabled.toString())
        _settings.value = _settings.value.copy(enabled = enabled)
    }

    fun setSensitivity(value: Float) {
        val clamped = value.coerceIn(0.1f, 1.0f)
        store.putString(KEY_SENSITIVITY, clamped.toString())
        _settings.value = _settings.value.copy(sensitivity = clamped)
    }

    fun setAllowShortJarvis(enabled: Boolean) {
        store.putString(KEY_ALLOW_SHORT_JARVIS, enabled.toString())
        _settings.value = _settings.value.copy(allowShortJarvisKeyword = enabled)
    }

    fun setBackendKind(kind: WakeWordBackendKind) {
        store.putString(KEY_BACKEND, kind.id)
        _settings.value = _settings.value.copy(backendKind = kind)
    }

    companion object {
        private const val PREFS_NAME = "jarvis_wake_word_prefs"
        const val KEY_ENABLED = "wake_word_enabled"
        const val KEY_SENSITIVITY = "wake_word_sensitivity"
        const val KEY_ALLOW_SHORT_JARVIS = "wake_word_allow_short_jarvis"
        const val KEY_BACKEND = "wake_word_backend_kind"

        fun create(context: Context): WakeWordPreferencesStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return WakeWordPreferencesStore(SharedPreferencesKeyValueStore(prefs))
        }
    }
}
