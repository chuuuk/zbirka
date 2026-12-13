package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiConfigBundle
import ua.zbirka.app.data.ai.AiKeyValidator
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.GeminiHttpException
import ua.zbirka.app.data.ai.ImportErrorKind
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.data.ai.KeyFormatValidation
import ua.zbirka.app.data.ai.KeystoreSecretStore
import ua.zbirka.app.data.ai.SecretCipher
import ua.zbirka.app.data.ai.SecretStorageBackend
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.domain.model.AiProvider
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.ui.components.CoverCropMath

class Patch125FeaturesTest {

    private class FakeBackend : SecretStorageBackend {
        val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    private class PassThroughCipher : SecretCipher {
        override fun encrypt(plainText: String): String = "enc:$plainText"
        override fun decrypt(cipherPayload: String): String? = cipherPayload.removePrefix("enc:")
    }

    @Test
    fun `api key protection never wipes stored key on empty save`() {
        val store = KeystoreSecretStore(FakeBackend(), PassThroughCipher())
        assertTrue(store.saveApiKey(AiProvider.GEMINI, "AIzaSyTestKey1234567890"))
        assertFalse(store.saveApiKey(AiProvider.GEMINI, "   "))
        assertEquals("AIzaSyTestKey1234567890", store.readApiKey(AiProvider.GEMINI))
        assertTrue(store.hasApiKey(AiProvider.GEMINI))
    }

    @Test
    fun `multi-provider key format validation and json config parsing`() {
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.GEMINI, "AIzaSyD1234567890abcdef"))
        assertEquals(KeyFormatValidation.INVALID_FORMAT, AiKeyValidator.validateKeyFormat(AiProvider.GEMINI, "bad key with spaces"))
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.OPENROUTER, "sk-or-v1-1234567890abcdef"))
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.GROQ, "gsk_1234567890abcdefghij"))
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.OPENAI, "sk-proj-1234567890abcdef"))
        assertEquals(KeyFormatValidation.VALID, AiKeyValidator.validateKeyFormat(AiProvider.ANTHROPIC, "sk-ant-api03-1234567890"))
        assertTrue(AiKeyValidator.isValidBaseUrl("https://api.example.com/v1"))
        assertFalse(AiKeyValidator.isValidBaseUrl("not-a-url"))

        val bundle = AiConfigBundle(
            provider = "groq",
            primaryModel = "llama-3.3-70b-versatile",
            fallbackModels = listOf("meta-llama/llama-4-scout-17b-16e-instruct"),
            apiKey = "  ",
        )
        val json = AiModelConfig.exportConfigJson(bundle)
        val parsed = AiModelConfig.parseConfigJson(json).getOrThrow()
        assertEquals(AiProvider.GROQ, parsed.resolvedProvider())
        assertEquals("llama-3.3-70b-versatile", parsed.primaryModel)
        assertNull(parsed.resolvedValidApiKey())
    }

    @Test
    fun `smarter error classification stops fallback on key-level errors`() {
        val authErr = GeminiHttpException(401, "API key not valid")
        val badKey400 = GeminiHttpException(400, "INVALID_ARGUMENT: API_KEY_INVALID")
        val modelNotFound = GeminiHttpException(404, "models/foo is not found")

        assertTrue(AiModelConfig.isKeyOrRequestLevelError(authErr))
        assertTrue(AiModelConfig.isKeyOrRequestLevelError(badKey400))
        assertFalse(AiModelConfig.isModelUnavailableError(badKey400))
        assertTrue(AiModelConfig.isModelUnavailableError(modelNotFound))
        assertEquals(ImportErrorKind.AUTH_INVALID, ImportErrorMapper.classify(badKey400))
        assertEquals(ImportErrorKind.MODEL_UNAVAILABLE, ImportErrorMapper.classify(modelNotFound))
    }

    @Test
    fun `web recipe parser splits continuous ingredient blocks and strips clutter steps`() {
        val block = "Борошно 200 г Яйця 2 шт. Молоко 300 мл Сіль за смаком"
        val split = JsonLdRecipeParser.splitContinuousIngredientBlock(block)
        assertEquals(4, split.size)

        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@type": "Recipe",
              "name": "Млинці",
              "recipeIngredient": ["Борошно 200 г; Яйця 2 шт.; Сіль to_taste"],
              "recipeInstructions": [
                {"@type": "HowToStep", "text": "Порада"},
                {"@type": "HowToStep", "text": "Крок 1"},
                {"@type": "HowToStep", "text": "Змішайте борошно, яйця та молоко до однорідного тіста без грудочок."},
                {"@type": "HowToStep", "text": "Змішайте борошно, яйця та молоко до однорідного тіста без грудочок."},
                {"@type": "HowToStep", "text": "Читайте також наші інші рецепти на сайті!"},
                {"@type": "HowToStep", "text": "Смажте тонкі млинці на розігрітій пательні по 1 хвилині з кожного боку."}
              ]
            }
            </script>
            </head><body></body></html>
        """.trimIndent()
        val draft = JsonLdRecipeParser.extractFromHtml(html, "https://example.ua/mlyntsi")
        assertNotNull(draft)
        val ings = draft!!.ingredientGroups.flatMap { it.ingredients }
        assertEquals(3, ings.size)
        assertEquals(MeasurementUnit.TO_TASTE, ings.last().unit)
        assertEquals(2, draft.steps.size)
    }

    @Test
    fun `dishCore avoids leading adjectives like good and гарбузовий`() {
        assertEquals("pancakes", DishMetadataPolicy.resolveDishCore("Good Old-Fashioned Pancakes"))
        assertEquals("крем-суп", DishMetadataPolicy.resolveDishCore("Гарбузовий крем-суп"))
        assertEquals("грудка", DishMetadataPolicy.resolveDishCore("Куряча грудка з овочами"))
    }

    @Test
    fun `ukrainian case inflection fixes chat and cook mode suggestion chips`() {
        val chatPool = ContextualChatChipPolicy.buildPromptPool(
            recentRecipeTitles = listOf("Гарбузовий крем-суп", "Куряча грудка з овочами"),
            hourOfDay = 18,
            month = 11,
            dayOfMonth = 10,
            isUkrainian = true,
        )
        assertTrue(chatPool.any { it == "Гарнір до крем-супу" })
        assertTrue(chatPool.any { it == "Соус до грудки" })
        assertFalse(chatPool.any { it.contains("гарбузовий", ignoreCase = true) })
        assertFalse(chatPool.any { it.contains("куряча", ignoreCase = true) })

        val stepPrompts = CookStepChipPolicy.buildStepPrompts(
            step = Step(order = 1, instruction = "Наріжте картоплю кубиками та додайте сметану."),
            stepIndex = 0,
            totalSteps = 3,
            ingredients = listOf(
                Ingredient(id = "1", name = "картопля", normalizedName = "картопля"),
                Ingredient(id = "2", name = "сметана", normalizedName = "сметана"),
            ),
            isUkrainian = true,
        )
        assertTrue(stepPrompts.contains("Чим замінити картоплю?"))
        assertTrue(stepPrompts.contains("Чим замінити сметану?"))
    }

    @Test
    fun `to_taste is never scaled numerically by PortionScaler`() {
        val ing = Ingredient(
            id = "salt",
            name = "Сіль",
            normalizedName = "сіль",
            amount = 1.0,
            unit = MeasurementUnit.CUSTOM,
            customUnit = "to_taste",
        )
        val scaled = PortionScaler.scaleIngredient(ing, baseServings = 2, targetServings = 6)
        assertEquals(MeasurementUnit.TO_TASTE, scaled.unit)
        assertNull(scaled.amount)
        assertNull(scaled.customUnit)
    }

    @Test
    fun `integrity diagnostics report exact missingFields per recipe`() {
        val broken = Recipe(
            id = RecipeId("r1"),
            title = "Тестовий суп",
            ingredientGroups = listOf(IngredientGroup(title = null, ingredients = emptyList())),
            steps = emptyList(),
        )
        val report = LibraryIntegrityPolicy.inspect(listOf(broken), emptyList())
        assertFalse(report.isHealthy)
        assertEquals(1, report.recipesMissingFields)
        assertEquals(listOf("ingredients", "steps"), report.missingFieldDetails.first().missingFields)
        assertTrue(report.toConciseSummary().contains("ingredients, steps"))
    }

    @Test
    fun `ukrainian system instruction includes grammar verification pass`() {
        val instruction = GeminiAiImportClient().buildLocalizedSystemInstruction("uk")
        assertTrue(instruction.contains("UKRAINIAN LINGUISTIC & GRAMMAR VERIFICATION PASS"))
        assertTrue(instruction.contains("тонкою хрусткою картоплею фрі"))
    }

    @Test
    fun `cover crop math computes valid normalized crop box`() {
        val box = CoverCropMath.computeNormalizedCropBox(
            offsetX = 0f,
            offsetY = 0f,
            scale = 2f,
            imageWidth = 1600,
            imageHeight = 1000,
            viewportWidth = 800f,
            viewportHeight = 500f,
        )
        assertEquals(250, box.xMin)
        assertEquals(750, box.xMax)
        assertEquals(250, box.yMin)
        assertEquals(750, box.yMax)
    }
}
