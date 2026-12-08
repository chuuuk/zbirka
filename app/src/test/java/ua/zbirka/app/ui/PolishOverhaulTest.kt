package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.data.ai.MetricUnitNormalizer
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.ui.components.AiEdgeGlowSpec
import ua.zbirka.app.ui.screens.EngineeringTapDetector
import ua.zbirka.app.ui.screens.MenuCourseDeduplicator

class PolishOverhaulTest {

    @Test
    fun engineeringTapDetectorTriggersOnThreeRapidTapsOnly() {
        val detector = EngineeringTapDetector(requiredTaps = 3, windowMs = 1500L)
        assertFalse(detector.registerTap(1000L))
        assertFalse(detector.registerTap(1400L))
        assertTrue(detector.registerTap(1800L))

        // Slow taps outside window should not trigger
        assertFalse(detector.registerTap(5000L))
        assertFalse(detector.registerTap(7000L))
        assertFalse(detector.registerTap(9000L))
    }

    @Test
    fun appEventLoggerRecordsFormatsAndClearsEvents() {
        AppEventLogger.clear()
        AppEventLogger.log("TIMER", "Started Broth (600s)")
        assertEquals(1, AppEventLogger.entries.value.size)
        assertTrue(AppEventLogger.formatAll().contains("[TIMER] Started Broth (600s)"))
        AppEventLogger.clear()
        assertTrue(AppEventLogger.entries.value.isEmpty())
    }

    @Test
    fun metricUnitNormalizerConvertsImperialUnitsAndFahrenheitToMetric() {
        val (gVal, gUnit, _) = MetricUnitNormalizer.normalizeMeasurement(8.0, "oz")
        assertEquals(MeasurementUnit.G, gUnit)
        assertEquals(225.0, gVal!!, 0.01)

        val (kgVal, kgUnit, _) = MetricUnitNormalizer.normalizeMeasurement(2.5, "lb")
        assertEquals(MeasurementUnit.KG, kgUnit)
        assertEquals(1.13, kgVal!!, 0.01)

        val (mlVal, mlUnit, _) = MetricUnitNormalizer.normalizeMeasurement(4.0, "fl oz")
        assertEquals(MeasurementUnit.ML, mlUnit)
        assertEquals(120.0, mlVal!!, 0.01)

        val tempText = MetricUnitNormalizer.normalizeTemperaturesInText("Bake at 350°F for 25 min")
        assertEquals("Bake at 175 °C for 25 min", tempText)
    }

    @Test
    fun geminiPromptRespectsActiveAppLanguageAndMenuPlanParserWorks() {
        val client = GeminiAiImportClient()
        val ukPrompt = client.buildLocalizedSystemInstruction("uk")
        assertTrue(ukPrompt.contains("Ukrainian (uk)"))
        assertTrue(ukPrompt.contains("metric"))

        val enPrompt = client.buildLocalizedSystemInstruction("en")
        assertTrue(enPrompt.contains("English (en)"))

        val menuJson = """
            {"title": "Святвечір", "guestCount": 6, "courses": [{"title": "Основні", "dishTitles": ["Борщ"]}]}
        """.trimIndent()
        val parsed = GeminiResponseParser.parseMenuPlan(menuJson).getOrThrow()
        assertEquals("Святвечір", parsed.title)
        assertEquals(6, parsed.guestCount)
        assertEquals(1, parsed.courses.size)
    }

    @Test
    fun menuCourseDeduplicatorMergesDuplicateDefaultCoursesCleanly() {
        val courses = listOf(
            MenuCourse(id = "c1", title = "Основні", order = 1, dishes = listOf(MenuDish(RecipeId("r1"), 1))),
            MenuCourse(id = "c2", title = "Десерти", order = 2),
            MenuCourse(id = "c3", title = "основні", order = 3, dishes = listOf(MenuDish(RecipeId("r2"), 1))),
            MenuCourse(id = "c4", title = "Десерти", order = 4),
        )

        val deduped = MenuCourseDeduplicator.deduplicate(courses)
        assertEquals(2, deduped.size)
        assertEquals(2, deduped[0].dishes.size)
        assertEquals(listOf(RecipeId("r1"), RecipeId("r2")), deduped[0].dishes.map { it.recipeId })
    }

    @Test
    fun edgeGlowSpecEnforcesSoftFeatheredStrokeOnly() {
        assertTrue(AiEdgeGlowSpec.USES_STROKE_ONLY)
        assertTrue(AiEdgeGlowSpec.INTERIOR_IS_TRANSPARENT)
        assertTrue(AiEdgeGlowSpec.USES_SOFT_FEATHER_BLUR)
    }
}
