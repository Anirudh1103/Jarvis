package com.jarvis.assistant.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecureKeyStoreTest {
    private class InMemoryKvStore : KeyValueStore {
        val data = mutableMapOf<String, String>()
        override fun getString(key: String): String? = data[key]
        override fun putString(key: String, value: String) {
            data[key] = value
        }
        override fun remove(key: String) {
            data.remove(key)
        }
    }

    private class FakeCipher : SecretCipher {
        override fun encrypt(plaintext: String): String =
            "ENC:${plaintext.reversed()}"

        override fun decrypt(encoded: String): String? =
            if (encoded.startsWith("ENC:")) encoded.removePrefix("ENC:").reversed() else null
    }

    @Test
    fun apiKeyIsNeverStoredInPlaintextAndRoundTripsCleanly() {
        val kv = InMemoryKvStore()
        val keyStore = SecureKeyStore(kv, FakeCipher())
        val secret = "sk-test-super-secret-value"

        keyStore.saveApiKey(CloudProviderKind.GEMINI, secret)

        assertTrue(kv.data.values.none { it.contains(secret) })
        assertNotEquals(secret, kv.data.values.first())
        assertTrue(keyStore.hasApiKey(CloudProviderKind.GEMINI))
        assertEquals(secret, keyStore.getApiKey(CloudProviderKind.GEMINI))

        keyStore.clearApiKey(CloudProviderKind.GEMINI)
        assertFalse(keyStore.hasApiKey(CloudProviderKind.GEMINI))
        assertNull(keyStore.getApiKey(CloudProviderKind.GEMINI))
    }

    @Test
    fun corruptedCiphertextReturnsNullInsteadOfCrashing() {
        val kv = InMemoryKvStore()
        kv.putString("enc_api_key_gemini", "corrupted-payload")
        val keyStore = SecureKeyStore(kv, FakeCipher())
        assertNull(keyStore.getApiKey(CloudProviderKind.GEMINI))
        assertFalse(keyStore.hasApiKey(CloudProviderKind.GEMINI))
    }

    @Test
    fun providerConfigToStringNeverLeaksSecret() {
        val config = CloudProviderConfig(
            provider = CloudProviderKind.OPENAI_COMPATIBLE,
            baseUrl = "https://api.example.com",
            modelName = "gpt-4o-mini",
            hasApiKey = true,
        )
        assertTrue(config.toString().contains("hasApiKey=true"))
        assertEquals("•••••• (encrypted in Keystore)", SecureKeyStore.redactKeyHint(true))
    }
}
