package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.NotARecipeException
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.ui.screens.ThinkingWordPicker
import kotlin.random.Random

class UncommonIngredientPolicyTest {

    @Test
    fun selectsAtMostThreeUncommonIngredientsAndSkipsStaples() {
        val ingredients = listOf(
            Ingredient(name = "Вода"),
            Ingredient(name = "Сіль"),
            Ingredient(name = "Паста місо"),
            Ingredient(name = "Цибуля"),
            Ingredient(name = "Шафран"),
            Ingredient(name = "Кардамон"),
            Ingredient(name = "Тахіні"),
        )
        val selected = UncommonIngredientPolicy.selectHighlightableIngredients(ingredients, maxCount = 3)
        assertEquals(listOf("Паста місо", "Шафран", "Кардамон"), selected)
        assertFalse(UncommonIngredientPolicy.isUncommonIngredient("Сіль"))
        assertFalse(UncommonIngredientPolicy.isUncommonIngredient("Water"))
    }

    @Test
    fun findsInlineMatchesInStepInstructions() {
        val matches = UncommonIngredientPolicy.findInlineMatches(
            stepText = "Додайте пасту місо та дрібку шафрану в теплий бульйон.",
            highlightedNames = listOf("Місо", "Шафран"),
        )
        assertEquals(2, matches.size)
        assertEquals("Місо", matches[0].ingredientName)
        assertEquals("Шафран", matches[1].ingredientName)
    }

    @Test
    fun thinkingWordPickerNeverRepeatsImmediatelyPreviousWord() {
        val rng = Random(42)
        var previous = -1
        repeat(30) {
            val next = ThinkingWordPicker.pickNextIndex(poolSize = 10, previousIndex = previous, random = rng)
            assertTrue(next in 0 until 10)
            assertNotEquals(previous, next)
            previous = next
        }
    }

    @Test
    fun geminiResponseParserRejectsNonRecipePayloadWithNotARecipeException() {
        val raw = """{"contentKind":"NOT_A_RECIPE","title":"","ingredients":[],"steps":[]}"""
        val result = GeminiResponseParser.parse(rawModelText = raw, sourceType = SourceType.PHOTO)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is NotARecipeException)
    }

    @Test
    fun recipeTextFormatterProducesReadablePlainText() {
        val recipe = Recipe(
            id = RecipeId("r1"),
            title = "Сирники",
            servings = 2,
            prepTimeMinutes = 10,
            cookTimeMinutes = 15,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Сир кисломолочний", amount = 300.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Сіль", amount = 1.0, unit = MeasurementUnit.PINCH),
                    ),
                ),
            ),
            steps = listOf(Step(order = 1, instruction = "Змішайте сир і обсмажте.")),
        )
        val formatted = RecipeTextFormatter.formatForSharing(
            recipe = recipe,
            unitLabels = mapOf(MeasurementUnit.G to "г", MeasurementUnit.PINCH to "дрібка"),
            timeLabel = "25 хв",
            servingsLabel = "Порцій: 2",
            ingredientsHeader = "Інгредієнти",
            stepsHeader = "Приготування",
        )
        assertTrue(formatted.contains("Сирники"))
        assertTrue(formatted.contains("• Сир кисломолочний — 300 г"))
        assertTrue(formatted.contains("• Сіль — 1 дрібка"))
        assertTrue(formatted.contains("1. Змішайте сир і обсмажте."))
    }
}
