package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.Step
import java.io.File

class Patch121FeaturesTest {

    @Test
    fun stepIngredientMatcherFindsStepSpecificIngredientsAndRespectsScaling() {
        val ingredients = listOf(
            Ingredient(name = "Цибуля", amount = 2.0, unit = MeasurementUnit.PCS),
            Ingredient(name = "Вершки", amount = 200.0, unit = MeasurementUnit.ML),
            Ingredient(name = "Сіль", amount = null, unit = MeasurementUnit.TO_TASTE),
        )
        val step1 = Step(order = 1, title = "Обсмаження", instruction = "Обсмажте нарізану цибулю на пательні.")
        val step2 = Step(order = 2, title = "Соус", instruction = "Влийте вершки та додайте сіль.")

        val matched1 = StepIngredientMatcher.matchForStep(step1, ingredients, totalSteps = 2)
        val matched2 = StepIngredientMatcher.matchForStep(step2, ingredients, totalSteps = 2)

        assertEquals(listOf("Цибуля"), matched1.map { it.name })
        assertEquals(listOf("Вершки", "Сіль"), matched2.map { it.name })
    }

    @Test
    fun shortChatChipsAvoidMidPhraseTruncationAndDuplicateDishes() {
        val pool = ContextualChatChipPolicy.buildPromptPool(
            recentRecipeTitles = listOf("Борщ український", "Сирники ніжні"),
            hourOfDay = 9,
            month = 12,
            dayOfMonth = 25,
            isUkrainian = true,
        )
        val batch = ContextualChatChipPolicy.sliceForPage(pool, page = 0, batchSize = 6)
        assertEquals(6, batch.size)
        assertEquals(batch.size, batch.distinct().size)
        assertTrue(batch.all { it.length <= 24 })
        assertTrue(batch.none { it.contains("...") || it.contains("…") })
        assertEquals(1, pool.count { it.contains("борщ", ignoreCase = true) })
    }

    @Test
    fun unitTokenNormalizerCatchesToTasteAndEnglishQuantityVariants() {
        val variants = listOf("to taste", "as needed", "as desired", "for serving", "(optional)", "to_taste")
        for (raw in variants) {
            assertEquals("Expected TO_TASTE for '$raw'", MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken(raw))
        }
        val sanitized = UnitTokenNormalizer.sanitizeIngredient(
            Ingredient(name = "Black pepper (to taste)", amount = null, unit = null),
        )
        assertEquals("Black pepper", sanitized.name)
        assertEquals(MeasurementUnit.TO_TASTE, sanitized.unit)
    }

    @Test
    fun emptyDraftWithoutTitleIngredientsOrStepsIsNeverAutoSaved() {
        val emptyDraft = RecipeDraft(
            id = DraftId("empty-1"),
            title = "   ",
            description = "Some stray note",
            coverImagePath = "covers/temp.jpg",
            sourceUrl = "https://example.com",
            rawInputText = "random text",
            ingredientGroups = emptyList(),
            steps = emptyList(),
            updatedAtEpochMs = 1L,
        )
        val result = DraftValidationPolicy.validate(emptyDraft)
        assertFalse(result.shouldAutoSave)
        assertFalse(result.isValidToSave)
    }

    @Test
    fun uiContractsHoldForFramelessProcessingAndStepCardClipping() {
        val overlaySrc = File("src/main/java/ua/zbirka/app/ui/components/AiAssistantProcessingOverlay.kt").readText()
        assertTrue(overlaySrc.contains("showHalo = false"))
        assertFalse(overlaySrc.contains(".border("))

        val cookSrc = File("src/main/java/ua/zbirka/app/ui/screens/CookModeScreen.kt").readText()
        assertTrue(cookSrc.contains("StepIngredientMatcher.matchForStep"))
        assertTrue(cookSrc.contains("shape = shapes.card"))
        assertTrue(cookSrc.contains("clip = true"))
        assertFalse(cookSrc.contains("cook_mode_ingredients_chip"))
    }
}
