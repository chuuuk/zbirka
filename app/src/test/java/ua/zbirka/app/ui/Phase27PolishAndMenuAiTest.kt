package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.GeminiHttpException
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.data.ai.ImportErrorKind
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.data.ai.SparseExtractionException
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.MenuDishTextNormalizer
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class Phase27PolishAndMenuAiTest {

    @Test
    fun recipeEmptyStubAndDailyCompletenessFlagsWorkAccurately() {
        val menuStub = Recipe(id = RecipeId("stub"), title = "Олів'є", servings = 4)
        assertTrue(menuStub.isEmptyStub)
        assertFalse(menuStub.isCompleteForDailyRecipe)

        val ingredientsWithoutSteps = Recipe(
            id = RecipeId("partial"),
            title = "Омлет",
            ingredientGroups = listOf(IngredientGroup(ingredients = listOf(Ingredient(name = "Яйця")))),
            description = "Ніжний сніданковий омлет за 10 хвилин.",
        )
        assertFalse(ingredientsWithoutSteps.isEmptyStub)
        assertFalse(ingredientsWithoutSteps.isCompleteForDailyRecipe)

        val complete = ingredientsWithoutSteps.copy(
            steps = listOf(Step(order = 1, instruction = "Збити та підсмажити")),
        )
        assertFalse(complete.isEmptyStub)
        assertTrue(complete.isCompleteForDailyRecipe)
    }

    @Test
    fun menuDishTextNormalizerHandlesQualifiersShorthandAndTypos() {
        val olivierSmall = MenuDishTextNormalizer.normalize("Олів'є трошки")
        assertEquals("Олів'є", olivierSmall.title)
        assertEquals("трошки", olivierSmall.portionHint)
        assertEquals(0.5, olivierSmall.portionMultiplier, 0.001)
        assertEquals(3, olivierSmall.resolveServings(6))

        val bakedChicken = MenuDishTextNormalizer.normalize("Курка запеч")
        assertEquals("Курка запечена", bakedChicken.title)
        assertNull(bakedChicken.portionHint)
        assertEquals(1.0, bakedChicken.portionMultiplier, 0.001)

        val caesarTypo = MenuDishTextNormalizer.normalize("Цезарь")
        assertEquals("Цезар", caesarTypo.title)

        val bakedVeggies = MenuDishTextNormalizer.normalize("Овочі запеч.")
        assertEquals("Овочі запечені", bakedVeggies.title)
    }

    @Test
    fun geminiMenuParserNormalizesDishTitlesAndPreservesPortionHints() {
        val json = """
            {
              "title": "Різдво",
              "guestCount": 6,
              "courses": [
                {
                  "title": "Салати",
                  "dishTitles": ["Олів'є трошки", "Цезарь"]
                },
                {
                  "title": "Основні",
                  "dishTitles": ["Курка запеч"]
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiResponseParser.parseMenuPlan(json).getOrThrow()
        assertEquals(3, parsed.totalDishes)
        assertEquals(listOf("Олів'є", "Цезар"), parsed.courses[0].dishTitles)
        assertEquals("трошки", parsed.courses[0].dishes[0].portionHint)
        assertEquals(0.5, parsed.courses[0].dishes[0].portionMultiplier ?: 1.0, 0.001)
        assertEquals(listOf("Курка запечена"), parsed.courses[1].dishTitles)
    }

    @Test
    fun menuGenerationPromptIncludesContextAwareNormalizationRules() {
        val client = GeminiAiImportClient()
        val prompt = client.buildMenuGenerationPrompt("Олів'є трошки, Курка запеч, Цезарь", listOf("Олів'є"), "uk")
        assertTrue(prompt.contains("CONTEXT-AWARE DISH NORMALIZATION"))
        assertTrue(prompt.contains("Олів'є трошки"))
        assertTrue(prompt.contains("Курка запечена"))
        assertTrue(prompt.contains("Цезар"))
    }

    @Test
    fun importErrorMapperClassifiesTechnicalErrorsForHumanFriendlyDisplay() {
        assertEquals(ImportErrorKind.TIMEOUT, ImportErrorMapper.classify(SocketTimeoutException("timeout")))
        assertEquals(ImportErrorKind.SERVICE_UNAVAILABLE, ImportErrorMapper.classify(GeminiHttpException(503)))
        assertEquals(ImportErrorKind.RATE_LIMITED, ImportErrorMapper.classify(GeminiHttpException(429)))
        assertEquals(ImportErrorKind.AUTH_INVALID, ImportErrorMapper.classify(GeminiHttpException(401)))
        assertEquals(ImportErrorKind.OFFLINE, ImportErrorMapper.classify(UnknownHostException("generativelanguage.googleapis.com")))
        assertEquals(ImportErrorKind.SPARSE_EXTRACTION, ImportErrorMapper.classify(SparseExtractionException("empty")))
        assertEquals(ImportErrorKind.SERVICE_UNAVAILABLE, ImportErrorMapper.classify(IllegalStateException("Gemini API error (503).")))
    }

    @Test
    fun appEventLoggerKeepsNormalExceptionLogsReadableWithoutNoisyStacktraceDumps() {
        val err = SocketTimeoutException("timeout")
        val normalSummary = AppEventLogger.formatThrowableSummary("AI import failed", err, includeStackTrace = false)
        assertTrue(normalSummary.contains("SocketTimeoutException"))
        assertFalse("Normal log should not dump raw stacktrace arrows", normalSummary.contains(" <- "))

        val crashSummary = AppEventLogger.formatThrowableSummary("Uncaught", err, includeStackTrace = true)
        assertTrue("Crash summary should include stacktrace frames", crashSummary.contains("["))
    }
}
