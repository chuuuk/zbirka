package ua.zbirka.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import ua.zbirka.app.domain.model.AiProvider
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface SecretCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherPayload: String): String?
}

interface SecretStorageBackend {
    fun putString(key: String, value: String)
    fun getString(key: String): String?
    fun remove(key: String)
}

/**
 * Android Keystore AES/GCM cipher wrapper for encrypting local secrets on device.
 * Never logs key material or plaintext secrets.
 */
class AndroidKeystoreCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : SecretCipher {

    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val dataB64 = Base64.getEncoder().encodeToString(encrypted)
        return "$ivB64:$dataB64"
    }

    override fun decrypt(cipherPayload: String): String? {
        val parts = cipherPayload.split(':')
        if (parts.size != 2) return null
        return runCatching {
            val iv = Base64.getDecoder().decode(parts[0])
            val encrypted = Base64.getDecoder().decode(parts[1])
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        const val DEFAULT_KEY_ALIAS = "zbirka_gemini_api_key_v1"
    }
}

private class SharedPrefsSecretBackend(
    private val prefs: SharedPreferences,
) : SecretStorageBackend {
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
}

/**
 * Encrypted local store for the user's AI provider API keys.
 * Keys are stored strictly in encrypted app-private storage and excluded from all backups and logs.
 * Never overwrites an existing key with an empty or invalid value unless explicitly cleared.
 */
class KeystoreSecretStore(
    private val backend: SecretStorageBackend,
    private val cipher: SecretCipher,
) {
    private fun storageKeyFor(provider: AiProvider): String = when (provider) {
        AiProvider.GEMINI -> KEY_GEMINI_API_KEY
        else -> "enc_ai_api_key_${provider.id}"
    }

    /**
     * Safely saves an API key for [provider]. Blank values are ignored so re-saving settings
     * or importing a partial JSON config never wipes an existing encrypted key.
     * Use [clearApiKey] to explicitly remove a stored key.
     */
    fun saveApiKey(provider: AiProvider, apiKey: String): Boolean {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return false
        val encrypted = cipher.encrypt(trimmed)
        backend.putString(storageKeyFor(provider), encrypted)
        return true
    }

    fun readApiKey(provider: AiProvider): String? {
        val encrypted = backend.getString(storageKeyFor(provider)) ?: return null
        return cipher.decrypt(encrypted)?.takeIf { it.isNotBlank() }
    }

    fun hasApiKey(provider: AiProvider): Boolean = readApiKey(provider) != null

    fun clearApiKey(provider: AiProvider) {
        backend.remove(storageKeyFor(provider))
    }

    fun readMaskedApiKeyHint(provider: AiProvider): String? {
        val raw = readApiKey(provider) ?: return null
        return if (raw.length <= 8) {
            "••••${raw.takeLast(2)}"
        } else {
            "${raw.take(4)}••••${raw.takeLast(4)}"
        }
    }

    // Backwards-compatible Gemini helpers
    fun saveGeminiApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            clearGeminiApiKey()
            return
        }
        saveApiKey(AiProvider.GEMINI, trimmed)
    }

    fun readGeminiApiKey(): String? = readApiKey(AiProvider.GEMINI)

    fun hasGeminiApiKey(): Boolean = hasApiKey(AiProvider.GEMINI)

    fun clearGeminiApiKey() = clearApiKey(AiProvider.GEMINI)

    companion object {
        private const val PREFS_NAME = "zbirka_encrypted_secrets"
        private const val KEY_GEMINI_API_KEY = "enc_gemini_api_key"

        fun create(context: Context): KeystoreSecretStore {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return KeystoreSecretStore(
                backend = SharedPrefsSecretBackend(prefs),
                cipher = AndroidKeystoreCipher(),
            )
        }
    }
}
