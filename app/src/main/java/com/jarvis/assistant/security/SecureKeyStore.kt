package com.jarvis.assistant.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class CloudProviderKind(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini API",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultModel = "gemini-2.0-flash",
    ),
    OPENAI_COMPATIBLE(
        id = "openai_compatible",
        displayName = "OpenAI-Compatible",
        defaultBaseUrl = "https://api.openai.com",
        defaultModel = "gpt-4o-mini",
    ),
    ;

    companion object {
        fun fromId(id: String?): CloudProviderKind =
            entries.firstOrNull { it.id == id } ?: GEMINI
    }
}

/**
 * Non-secret cloud configuration safe to log and persist in standard preferences.
 * Raw API keys live strictly in [SecureKeyStore] encrypted via Android Keystore AES-GCM.
 */
data class CloudProviderConfig(
    val provider: CloudProviderKind = CloudProviderKind.GEMINI,
    val baseUrl: String = provider.defaultBaseUrl,
    val modelName: String = provider.defaultModel,
    val hasApiKey: Boolean = false,
) {
    override fun toString(): String =
        "CloudProviderConfig(provider=${provider.id}, baseUrl=$baseUrl, model=$modelName, hasApiKey=$hasApiKey)"
}

interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

class SharedPreferencesKeyValueStore(
    private val prefs: SharedPreferences,
) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

interface SecretCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(encoded: String): String?
}

/**
 * Hardware-backed (where available) Android Keystore AES-256-GCM cipher.
 * Produces `base64(iv):base64(ciphertext+tag)` with a fresh random IV per write.
 */
class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretCipher {

    override fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val encoder = Base64.getEncoder()
        return "${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }

    override fun decrypt(encoded: String): String? = try {
        val parts = encoded.split(':')
        if (parts.size != 2) return null
        val decoder = Base64.getDecoder()
        val iv = decoder.decode(parts[0])
        val ciphertext = decoder.decode(parts[1])
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
    } catch (_: Exception) {
        null
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "jarvis_byok_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}

/**
 * Encrypted BYOK API key store. Never persists plaintext secrets or logs raw key values.
 */
class SecureKeyStore(
    private val store: KeyValueStore,
    private val cipher: SecretCipher,
) {
    fun saveApiKey(provider: CloudProviderKind, rawKey: String) {
        val trimmed = rawKey.trim()
        val prefKey = keyName(provider)
        if (trimmed.isEmpty()) {
            store.remove(prefKey)
        } else {
            store.putString(prefKey, cipher.encrypt(trimmed))
        }
    }

    fun getApiKey(provider: CloudProviderKind): String? {
        val encrypted = store.getString(keyName(provider)) ?: return null
        return cipher.decrypt(encrypted)?.takeIf { it.isNotBlank() }
    }

    fun hasApiKey(provider: CloudProviderKind): Boolean = !getApiKey(provider).isNullOrBlank()

    fun clearApiKey(provider: CloudProviderKind) {
        store.remove(keyName(provider))
    }

    fun clearAll() {
        CloudProviderKind.entries.forEach(::clearApiKey)
    }

    private fun keyName(provider: CloudProviderKind): String = "enc_api_key_${provider.id}"

    companion object {
        private const val PREFS_NAME = "jarvis_encrypted_keys"

        fun create(context: Context): SecureKeyStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return SecureKeyStore(
                store = SharedPreferencesKeyValueStore(prefs),
                cipher = AndroidKeystoreAesGcmCipher(),
            )
        }

        fun redactKeyHint(hasKey: Boolean): String =
            if (hasKey) "•••••• (encrypted in Keystore)" else "Not configured"
    }
}
