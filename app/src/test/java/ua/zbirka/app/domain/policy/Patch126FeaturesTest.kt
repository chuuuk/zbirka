package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiKeyValidator
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.GeminiHttpException
import ua.zbirka.app.data.ai.ImportErrorKind
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.data.ai.KeyFormatValidation
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.domain.model.AiProvider
import ua.zbirka.app.domain.model.AiProviderProfile
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.ui.components.CoverCropMath
import java.io.File

class Patch126FeaturesTest {

    @Test
    fun `JsonLdRecipeParser uses ICU-safe non-lookbehind regex and splits inline ingredients`() {
        val source = File("src/main/java/ua/zbirka/app/data/remote/WebRecipeExtractor.kt").readText()
        assertFalse("Must not use variable-length lookbehind in WebRecipeExtractor", source.contains("(?<="))

        val block = "Борошно 200 г Яйця 2 шт. Молоко 300 мл Сіль за смаком"
        val split = JsonLdRecipeParser.splitContinuousIngredientBlock(block)
        assertEquals(4, split.size)
        assertEquals("Борошно 200 г", split[0])
        assertEquals("Яйця 2 шт", split[1])
    }

    @Test
    fun `OpenRouter defaults to gemma-4-31b-it free, handles reasoning responses, and maps HTTP 402`() {
        assertEquals("google/gemma-4-31b-it:free", AiProvider.OPENROUTER.defaultPrimaryModel)

        val client = GeminiAiImportClient()
        val reasoningResponse = """
            {
              "choices": [
                {
                  "finish_reason": "length",
                  "message": {
                    "role": "assistant",
                    "content": "",
                    "reasoning": "The user wants me to reply with OK."
                  }
                }
              ]
            }
        """.trimIndent()
        val extracted = client.extractOpenAiCompatibleText(reasoningResponse)
        assertTrue(extracted.contains("OK"))

        val err402 = GeminiHttpException(402, "Insufficient credits")
        assertEquals(ImportErrorKind.PAYMENT_REQUIRED, ImportErrorMapper.classify(err402))
        assertTrue(AiModelConfig.isKeyOrRequestLevelError(err402))
    }

    @Test
    fun `independent provider profiles stay isolated and dynamic key validation allows new key formats`() {
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.GEMINI, "new-provider-key-2026"))
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.OPENROUTER, "custom-or-token"))
        assertEquals(KeyFormatValidation.EMPTY, AiKeyValidator.validateKeyFormat(AiProvider.OPENAI, "   "))
        assertEquals(KeyFormatValidation.INVALID_FORMAT, AiKeyValidator.validateKeyFormat(AiProvider.OPENAI, "has space"))

        val settings = AppSettings(
            aiProvider = AiProvider.GEMINI,
            aiProviderProfiles = mapOf(
                AiProvider.GEMINI to AiProviderProfile(
                    primaryModel = "gemini-3.5-flash-lite",
                    isVerified = true,
                ),
                AiProvider.OPENROUTER to AiProviderProfile(
                    primaryModel = "google/gemma-4-31b-it:free",
                    fallbackModels = listOf("nvidia/nemotron-3.5-super-vl:free"),
                    isVerified = true,
                ),
            ),
        )
        assertEquals("gemini-3.5-flash-lite", settings.profileFor(AiProvider.GEMINI).primaryModel)
        assertEquals("google/gemma-4-31b-it:free", settings.profileFor(AiProvider.OPENROUTER).primaryModel)
        assertTrue(settings.profileFor(AiProvider.OPENROUTER).isVerified)
        assertFalse(settings.profileFor(AiProvider.GROQ).isVerified)
    }

    @Test
    fun `cover crop clamp strictly prevents white gaps on tall portrait screenshot`() {
        // 900x1800 portrait screenshot inside 800x500 16:10 crop viewport
        val (clampedX, clampedY) = CoverCropMath.clampOffset(
            offsetX = 5000f,
            offsetY = 5000f,
            scale = 1f,
            imageWidth = 900,
            imageHeight = 1800,
            viewportWidth = 800f,
            viewportHeight = 500f,
        )
        // baseScale = max(800/900, 500/1800) = 0.8889 -> dispW = 800 (maxX = 0), dispH = 1600 (maxY = 550)
        assertEquals(0f, clampedX, 0.5f)
        assertEquals(550f, clampedY, 0.5f)
    }

    @Test
    fun `ukrainian prompt enforces hyphenated gender agreement and brand transliteration`() {
        val prompt = GeminiAiImportClient().buildLocalizedSystemInstruction("uk")
        assertTrue(prompt.contains("Корейська попкорн-курка"))
        assertTrue(prompt.contains("МакЧікен"))
    }
}
