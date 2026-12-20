package com.jarvis.assistant.settings

import android.content.Context
import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.security.CloudProviderConfig
import com.jarvis.assistant.security.CloudProviderKind
import com.jarvis.assistant.security.KeyValueStore
import com.jarvis.assistant.security.SharedPreferencesKeyValueStore
import com.jarvis.assistant.ui.theme.JarvisThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Non-secret user preferences persisted across restarts.
 * API keys are NEVER stored here; they live exclusively in [com.jarvis.assistant.security.SecureKeyStore].
 */
data class JarvisSettings(
    val selectedEngine: EngineKind = EngineKind.AUTO,
    val cloudProvider: CloudProviderKind = CloudProviderKind.GEMINI,
    val cloudBaseUrl: String = CloudProviderKind.GEMINI.defaultBaseUrl,
    val cloudModelName: String = CloudProviderKind.GEMINI.defaultModel,
    val wifiOnlyDownloads: Boolean = true,
    val themeMode: JarvisThemeMode = JarvisThemeMode.DARK,
) {
    fun toCloudConfig(hasApiKey: Boolean): CloudProviderConfig = CloudProviderConfig(
        provider = cloudProvider,
        baseUrl = cloudBaseUrl.ifBlank { cloudProvider.defaultBaseUrl },
        modelName = cloudModelName.ifBlank { cloudProvider.defaultModel },
        hasApiKey = hasApiKey,
    )
}

class JarvisSettingsStore(
    private val store: KeyValueStore,
) {
    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<JarvisSettings> = _settings.asStateFlow()

    fun load(): JarvisSettings {
        val engineName = store.getString(KEY_ENGINE_KIND)
        val engine = EngineKind.entries.firstOrNull { it.name == engineName } ?: EngineKind.AUTO
        val provider = CloudProviderKind.fromId(store.getString(KEY_CLOUD_PROVIDER))
        val baseUrl = store.getString(KEY_CLOUD_BASE_URL)?.takeIf { it.isNotBlank() }
            ?: provider.defaultBaseUrl
        val modelName = store.getString(KEY_CLOUD_MODEL)?.takeIf { it.isNotBlank() }
            ?: provider.defaultModel
        val wifiOnly = store.getString(KEY_WIFI_ONLY)?.toBooleanStrictOrNull() ?: true
        val themeMode = JarvisThemeMode.fromId(store.getString(KEY_THEME_MODE))

        return JarvisSettings(
            selectedEngine = engine,
            cloudProvider = provider,
            cloudBaseUrl = baseUrl,
            cloudModelName = modelName,
            wifiOnlyDownloads = wifiOnly,
            themeMode = themeMode,
        )
    }

    fun setEngineKind(kind: EngineKind) {
        store.putString(KEY_ENGINE_KIND, kind.name)
        _settings.value = _settings.value.copy(selectedEngine = kind)
    }

    fun setCloudProvider(provider: CloudProviderKind) {
        store.putString(KEY_CLOUD_PROVIDER, provider.id)
        store.putString(KEY_CLOUD_BASE_URL, provider.defaultBaseUrl)
        store.putString(KEY_CLOUD_MODEL, provider.defaultModel)
        _settings.value = _settings.value.copy(
            cloudProvider = provider,
            cloudBaseUrl = provider.defaultBaseUrl,
            cloudModelName = provider.defaultModel,
        )
    }

    fun setCloudEndpoint(baseUrl: String, modelName: String) {
        val current = _settings.value
        val cleanUrl = baseUrl.trim().ifBlank { current.cloudProvider.defaultBaseUrl }
        val cleanModel = modelName.trim().ifBlank { current.cloudProvider.defaultModel }
        store.putString(KEY_CLOUD_BASE_URL, cleanUrl)
        store.putString(KEY_CLOUD_MODEL, cleanModel)
        _settings.value = current.copy(cloudBaseUrl = cleanUrl, cloudModelName = cleanModel)
    }

    fun setWifiOnlyDownloads(enabled: Boolean) {
        store.putString(KEY_WIFI_ONLY, enabled.toString())
        _settings.value = _settings.value.copy(wifiOnlyDownloads = enabled)
    }

    fun setThemeMode(mode: JarvisThemeMode) {
        store.putString(KEY_THEME_MODE, mode.id)
        _settings.value = _settings.value.copy(themeMode = mode)
    }

    companion object {
        private const val PREFS_NAME = "jarvis_settings"
        const val KEY_ENGINE_KIND = "selected_engine_kind"
        const val KEY_CLOUD_PROVIDER = "cloud_provider"
        const val KEY_CLOUD_BASE_URL = "cloud_base_url"
        const val KEY_CLOUD_MODEL = "cloud_model_name"
        const val KEY_WIFI_ONLY = "wifi_only_downloads"
        const val KEY_THEME_MODE = "theme_mode"

        fun create(context: Context): JarvisSettingsStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return JarvisSettingsStore(SharedPreferencesKeyValueStore(prefs))
        }
    }
}
