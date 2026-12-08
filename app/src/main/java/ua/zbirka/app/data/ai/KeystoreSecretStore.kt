package ua.zbirka.app.data.ai

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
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
 * Encrypted local store for the user's Gemini API key.
 * Keys are stored strictly in encrypted app-private storage and excluded from all backups and logs.
 */
class KeystoreSecretStore(
    private val backend: SecretStorageBackend,
    private val cipher: SecretCipher,
) {
    fun saveGeminiApiKey(apiKey: String) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) {
            clearGeminiApiKey()
            return
        }
        val encrypted = cipher.encrypt(trimmed)
        backend.putString(KEY_GEMINI_API_KEY, encrypted)
    }

    fun readGeminiApiKey(): String? {
        val encrypted = backend.getString(KEY_GEMINI_API_KEY) ?: return null
        return cipher.decrypt(encrypted)?.takeIf { it.isNotBlank() }
    }

    fun hasGeminiApiKey(): Boolean = readGeminiApiKey() != null

    fun clearGeminiApiKey() {
        backend.remove(KEY_GEMINI_API_KEY)
    }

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
