package ua.zbirka.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiConfigBundle
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.AiProviderConfigEntry
import ua.zbirka.app.data.ai.FullAiConfigBundle
import ua.zbirka.app.domain.model.AiProvider

class MultiProviderAiConfigTest {

    @Test
    fun fullMultiProviderJsonRoundTripPreservesAllProvidersModelsKeysAndPreferences() {
        val original = FullAiConfigBundle(
            schemaVersion = 2,
            activeProvider = AiProvider.GEMINI.id,
            providerFallbackOrder = listOf(AiProvider.GEMINI.id, AiProvider.OPENROUTER.id, AiProvider.GROQ.id),
            providers = listOf(
                AiProviderConfigEntry(
                    provider = AiProvider.GEMINI.id,
                    apiKey = "AIzaSyGeminiTestKey123456",
                    primaryModel = "gemini-3.5-flash-lite",
                    fallbackModels = listOf("gemini-3.5-flash", "gemini-3.0-flash"),
                    customBaseUrl = null,
                    enabled = true,
                ),
                AiProviderConfigEntry(
                    provider = AiProvider.OPENROUTER.id,
                    apiKey = "sk-or-v1-testkey999",
                    primaryModel = "google/gemma-4-31b-it:free",
                    fallbackModels = listOf("meta-llama/llama-3.3-70b-instruct:free"),
                    customBaseUrl = "https://openrouter.ai/api/v1",
                    enabled = true,
                ),
                AiProviderConfigEntry(
                    provider = AiProvider.GROQ.id,
                    apiKey = "gsk_testgroqkey888",
                    primaryModel = "llama-3.3-70b-versatile",
                    fallbackModels = listOf("llama-3.1-8b-instant"),
                    customBaseUrl = null,
                    enabled = true,
                ),
            ),
            alwaysShowReview = false,
        )

        val exportedJson = AiModelConfig.exportFullConfigJson(original)
        assertTrue(exportedJson.contains("\"schemaVersion\": 2"))
        assertTrue(exportedJson.contains("AIzaSyGeminiTestKey123456"))
        assertTrue(exportedJson.contains("sk-or-v1-testkey999"))
        assertTrue(exportedJson.contains("gsk_testgroqkey888"))

        val parsed = AiModelConfig.parseFullOrLegacyConfigJson(exportedJson).getOrThrow()
        assertEquals(2, parsed.schemaVersion)
        assertEquals(AiProvider.GEMINI, parsed.resolvedActiveProvider())
        assertEquals(listOf("gemini", "openrouter", "groq"), parsed.providerFallbackOrder)
        assertEquals(3, parsed.providers.size)
        assertEquals(false, parsed.alwaysShowReview)

        val openRouter = parsed.providers.first { it.resolvedProvider() == AiProvider.OPENROUTER }
        assertEquals("sk-or-v1-testkey999", openRouter.resolvedValidApiKey())
        assertEquals("google/gemma-4-31b-it:free", openRouter.primaryModel)

        val groq = parsed.providers.first { it.resolvedProvider() == AiProvider.GROQ }
        assertEquals("gsk_testgroqkey888", groq.resolvedValidApiKey())
        assertEquals("llama-3.3-70b-versatile", groq.primaryModel)
    }

    @Test
    fun legacyV1SingleProviderJsonImportsCleanlyIntoFullBundle() {
        val legacyJson = AiModelConfig.exportConfigJson(
            AiConfigBundle(
                provider = AiProvider.GROQ.id,
                primaryModel = "llama-3.3-70b-versatile",
                fallbackModels = listOf("llama-3.1-8b-instant"),
                apiKey = "gsk_legacy_key_777",
            ),
        )

        val parsed = AiModelConfig.parseFullOrLegacyConfigJson(legacyJson).getOrThrow()
        assertEquals(1, parsed.schemaVersion)
        assertEquals(AiProvider.GROQ, parsed.resolvedActiveProvider())
        assertEquals(1, parsed.providers.size)
        assertEquals("gsk_legacy_key_777", parsed.providers.first().resolvedValidApiKey())
        assertEquals("llama-3.3-70b-versatile", parsed.providers.first().primaryModel)
    }
}
