package ua.zbirka.app.data

import androidx.datastore.preferences.core.mutablePreferencesOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.KeystoreSecretStore
import ua.zbirka.app.data.ai.SecretCipher
import ua.zbirka.app.data.ai.SecretStorageBackend
import ua.zbirka.app.data.local.SettingsPreferencesCodec
import ua.zbirka.app.data.media.ImageGeometry
import ua.zbirka.app.data.media.NormalizedCropBox
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.ListDensity
import ua.zbirka.app.domain.model.RecipeViewMode
import ua.zbirka.app.domain.model.ThemeModePreference

class SecurityMediaAndSettingsTest {

    @Test
    fun aiModelConfigDefaultsToGemini35FlashLiteAndRejectsLegacyModels() {
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.DEFAULT_GEMINI_MODEL)
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.sanitizeModelName(null))
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.sanitizeModelName("gemini-2.5-flash"))
        assertEquals("gemini-3.5-flash-lite", AiModelConfig.sanitizeModelName("gemini-1.5-pro"))
        assertEquals("gemini-3.5-flash", AiModelConfig.sanitizeModelName("gemini-3.5-flash"))
    }

    @Test
    fun keystoreSecretStoreEncryptsReadsAndClearsApiKey() {
        val rawStorage = mutableMapOf<String, String>()
        val backend = object : SecretStorageBackend {
            override fun putString(key: String, value: String) { rawStorage[key] = value }
            override fun getString(key: String): String? = rawStorage[key]
            override fun remove(key: String) { rawStorage.remove(key) }
        }
        val testCipher = object : SecretCipher {
            override fun encrypt(plainText: String): String = "ENC:${plainText.reversed()}"
            override fun decrypt(cipherPayload: String): String? =
                cipherPayload.removePrefix("ENC:").takeIf { cipherPayload.startsWith("ENC:") }?.reversed()
        }

        val store = KeystoreSecretStore(backend, testCipher)
        assertFalse(store.hasGeminiApiKey())

        store.saveGeminiApiKey("AIza-test-secret-key")
        assertTrue(store.hasGeminiApiKey())
        assertEquals("AIza-test-secret-key", store.readGeminiApiKey())
        // Underlying storage must not contain plaintext key
        assertNotEquals("AIza-test-secret-key", rawStorage.values.first())

        store.clearGeminiApiKey()
        assertFalse(store.hasGeminiApiKey())
        assertNull(store.readGeminiApiKey())
    }

    @Test
    fun settingsPreferencesCodecRoundTripsAllPreferences() {
        val expected = AppSettings(
            themeMode = ThemeModePreference.DARK,
            accent = AccentPreference.MINT,
            viewMode = RecipeViewMode.LIST,
            gridColumns = 3,
            listDensity = ListDensity.COMPACT,
            language = AppLocale.Ukrainian,
            dailyRecipeEnabled = false,
            alwaysShowReview = true,
            aiModelName = AiModelConfig.DEFAULT_GEMINI_MODEL,
            recognitionLanguage = AppLocale.English,
        )

        val prefs = mutablePreferencesOf()
        SettingsPreferencesCodec.encode(expected, prefs)
        val decoded = SettingsPreferencesCodec.decode(prefs)

        assertEquals(expected, decoded)
    }

    @Test
    fun imageGeometryCropsOnFullResolutionBeforeDownscalingTo1600Px() {
        // Original 4000x3000 full-res photo, crop middle 50% -> 2000x1500
        val cropBox = NormalizedCropBox(yMin = 250, xMin = 250, yMax = 750, xMax = 750)
        val rect = ImageGeometry.computePixelCropRect(
            sourceWidth = 4000,
            sourceHeight = 3000,
            cropBox = cropBox,
        )
        assertEquals(1000, rect.left)
        assertEquals(750, rect.top)
        assertEquals(2000, rect.width)
        assertEquals(1500, rect.height)

        // Then downscale cropped 2000x1500 -> 1600x1200
        val scaled = ImageGeometry.computeScaledDimensions(rect.width, rect.height)
        assertEquals(1600, scaled.width)
        assertEquals(1200, scaled.height)

        // Small image should never upscale
        val small = ImageGeometry.computeScaledDimensions(800, 600)
        assertEquals(800, small.width)
        assertEquals(600, small.height)
    }
}
