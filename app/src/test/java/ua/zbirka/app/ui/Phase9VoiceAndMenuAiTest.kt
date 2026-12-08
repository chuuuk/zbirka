package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.data.ai.MetricUnitNormalizer
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.SourceType

class Phase9VoiceAndMenuAiTest {

    @Test
    fun parserClassifiesDetectedMenusAndFlagsSparseEmptyRecipes() {
        val menuJson = """
            {
              "contentKind": "MENU",
              "title": "Новий рік",
              "detectedMenu": {
                "title": "Новий рік",
                "eventDateIso": "2026-12-31",
                "guestCount": 8,
                "notes": "Шампанське охолодити заздалегідь",
                "courses": [
                  { "title": "Закуски", "dishTitles": ["Тарталетки з лососем"] },
                  { "title": "Основні", "dishTitles": ["Запечена качка з яблуками"] }
                ]
              }
            }
        """.trimIndent()

        val parsedMenu = GeminiResponseParser.parse(menuJson, SourceType.PHOTO).getOrThrow()
        assertTrue(parsedMenu.isDetectedMenu)
        assertFalse(parsedMenu.isSparseEmptyRecipe)
        assertNotNull(parsedMenu.detectedMenuPlan)
        assertEquals("Новий рік", parsedMenu.detectedMenuPlan!!.title)
        assertEquals(2, parsedMenu.detectedMenuPlan!!.totalDishes)

        val emptyRecipeJson = """{"contentKind": "RECIPE", "title": "Unknown", "ingredients": [], "steps": []}"""
        val parsedEmpty = GeminiResponseParser.parse(emptyRecipeJson, SourceType.PHOTO).getOrThrow()
        assertFalse(parsedEmpty.isDetectedMenu)
        assertTrue(parsedEmpty.isSparseEmptyRecipe)
    }

    @Test
    fun parseMenuPlanRejectsEmptyPlansAndAcceptsOccasionMenus() {
        val emptyPlan = """{"title": "Empty", "courses": [{"title": "Основні", "dishTitles": []}]}"""
        assertTrue(GeminiResponseParser.parseMenuPlan(emptyPlan).isFailure)

        val validPlan = """
            {
              "title": "Різдво",
              "eventDateIso": "2026-12-25",
              "guestCount": 6,
              "courses": [
                {"title": "Основні", "dishTitles": ["Кутя", "Борщ з пампушками"]}
              ]
            }
        """.trimIndent()
        val parsed = GeminiResponseParser.parseMenuPlan(validPlan).getOrThrow()
        assertEquals("Різдво", parsed.title)
        assertEquals("2026-12-25", parsed.eventDateIso)
        assertEquals(2, parsed.totalDishes)
    }

    @Test
    fun metricNormalizerConvertsCupsToMetricAndPromptsEnforceNaturalCulinaryTerms() {
        val (mlVal, mlUnit, _) = MetricUnitNormalizer.normalizeMeasurement(1.0, "cup")
        assertEquals(MeasurementUnit.ML, mlUnit)
        assertEquals(240.0, mlVal!!, 0.01)

        val (lVal, lUnit, _) = MetricUnitNormalizer.normalizeMeasurement(5.0, "cups")
        assertEquals(MeasurementUnit.L, lUnit)
        assertEquals(1.2, lVal!!, 0.01)

        val client = GeminiAiImportClient()
        val ukInstruction = client.buildLocalizedSystemInstruction("uk")
        assertTrue(ukInstruction.contains("idiomatic"))
        assertTrue(ukInstruction.contains("бараняча лопатка"))

        val menuPrompt = client.buildMenuGenerationPrompt("Новий рік", listOf("Борщ"), "uk")
        assertTrue(menuPrompt.contains("Закуски, Основні, Десерти, Напої"))
        assertTrue(menuPrompt.contains("Новий рік"))
    }

    @Test
    fun loggerPluralizeAvoidsSingularPluralGrammarMistakes() {
        assertEquals("1 ingredient", AppEventLogger.pluralize(1, "ingredient", "ingredients"))
        assertEquals("0 ingredients", AppEventLogger.pluralize(0, "ingredient", "ingredients"))
        assertEquals("4 ingredients", AppEventLogger.pluralize(4, "ingredient", "ingredients"))
    }
}
