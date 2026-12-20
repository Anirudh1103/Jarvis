package com.jarvis.assistant.settings

import com.jarvis.assistant.inference.EngineKind
import com.jarvis.assistant.security.CloudProviderKind
import com.jarvis.assistant.security.KeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class JarvisSettingsStoreTest {
    private class PersistentFakeStore : KeyValueStore {
        val backing = mutableMapOf<String, String>()
        override fun getString(key: String): String? = backing[key]
        override fun putString(key: String, value: String) {
            backing[key] = value
        }
        override fun remove(key: String) {
            backing.remove(key)
        }
    }

    @Test
    fun engineSelectionAndEndpointPersistAcrossRestarts() {
        val backingStore = PersistentFakeStore()
        val firstSession = JarvisSettingsStore(backingStore)
        firstSession.setEngineKind(EngineKind.CLOUD)
        firstSession.setCloudProvider(CloudProviderKind.OPENAI_COMPATIBLE)
        firstSession.setCloudEndpoint("https://proxy.example.com", "custom-model")
        firstSession.setWifiOnlyDownloads(false)
        firstSession.setThemeMode(com.jarvis.assistant.ui.theme.JarvisThemeMode.LIGHT)

        // Simulate app restart with a fresh JarvisSettingsStore instance over same prefs
        val restarted = JarvisSettingsStore(backingStore)
        val loaded = restarted.settings.value
        assertEquals(EngineKind.CLOUD, loaded.selectedEngine)
        assertEquals(CloudProviderKind.OPENAI_COMPATIBLE, loaded.cloudProvider)
        assertEquals("https://proxy.example.com", loaded.cloudBaseUrl)
        assertEquals("custom-model", loaded.cloudModelName)
        assertFalse(loaded.wifiOnlyDownloads)
        assertEquals(com.jarvis.assistant.ui.theme.JarvisThemeMode.LIGHT, loaded.themeMode)
    }
}
