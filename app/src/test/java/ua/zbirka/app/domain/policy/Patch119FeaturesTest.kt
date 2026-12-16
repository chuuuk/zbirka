package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.CookingChatFormatter
import ua.zbirka.app.data.ai.MetricUnitNormalizer
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.ui.components.IngredientTooltipPhrasePicker
import kotlin.random.Random

class Patch119FeaturesTest {

    @Test
    fun cookingChatRecipePolicy_rejectsGeneralAdviceAndQnA() {
        val riceAdviceUk = """
            Для суші найкраще підходить короткозерний японський рис (наприклад, Нішикі або Фушигон).
            Він містить більше крохмалю, тому добре тримає форму після заправки оцтом.
            1. Ретельно промийте рис у холодній воді 4–5 разів.
            2. Залиште його на 20 хвилин перед варінням.
        """.trimIndent()

        val ovenTempEn = "Bake chicken thighs at 190 °C for 35–40 minutes until the internal temperature reaches 75 °C."

        assertFalse(CookingChatRecipePolicy.hasRecipeStructure(riceAdviceUk))
        assertFalse(CookingChatRecipePolicy.shouldShowSaveAction(riceAdviceUk, modelIsRecipe = true))
        assertFalse(CookingChatRecipePolicy.hasRecipeStructure(ovenTempEn))
        assertFalse(CookingChatRecipePolicy.shouldShowSaveAction(ovenTempEn, modelIsRecipe = false))
    }

    @Test
    fun cookingChatRecipePolicy_acceptsGenuineRecipeWithIngredientsAndSteps() {
        val syrnykyRecipeUk = """
            Домашні сирники
            Інгредієнти:
            • Сир кисломолочний — 400 г
            • Яйце — 1 шт
            • Цукор — 2 ст. л.
            • Борошно — 3 ст. л.
            • Сіль — за смаком

            Приготування:
            1. Змішайте сир, яйце, цукор, сіль та борошно до однорідної маси.
            2. Сформуйте сирники та обсмажте на середньому вогні по 3 хвилини з кожного боку до золотистої скоринки.
        """.trimIndent()

        assertTrue(CookingChatRecipePolicy.hasRecipeStructure(syrnykyRecipeUk))
        assertTrue(CookingChatRecipePolicy.shouldShowSaveAction(syrnykyRecipeUk, modelIsRecipe = true))
        // v1.3.7: Genuine recipe replies always show "+ Save to Zbirka" even if model omitted isRecipe=true
        assertTrue(CookingChatRecipePolicy.shouldShowSaveAction(syrnykyRecipeUk, modelIsRecipe = false))
    }

    @Test
    fun cookingChatFormatter_parsesStructuredJsonAndEnforcesStructuralCheck() {
        val adviceJson = """{"reply": "Для плову обирайте довгозерний рис басматі або лазер. Промийте його до прозорої води.", "isRecipe": true}"""
        val adviceParsed = CookingChatFormatter.parseAnswer(adviceJson, isFollowUp = false)
        assertFalse(adviceParsed.isRecipe)
        assertTrue(adviceParsed.text.contains("басматі"))

        val recipeJson = """{"reply": "Pasta Aglio e Olio\nIngredients:\n• Spaghetti — 200 g\n• Garlic — 3 cloves\n• Olive oil — 3 tbsp\n• Salt — to taste\n\nSteps:\n1. Boil spaghetti in salted water for 8 minutes and drain.\n2. Heat olive oil, fry sliced garlic gently, and mix with the pasta before serving.", "isRecipe": true}"""
        val recipeParsed = CookingChatFormatter.parseAnswer(recipeJson, isFollowUp = false)
        assertTrue(recipeParsed.isRecipe)
    }

    @Test
    fun unitTokenNormalizer_mapsRawToTasteAndAdjacentInternalTokens() {
        assertEquals(MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken("to_taste"))
        assertEquals(MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken("TO_TASTE"))
        assertEquals(MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken("to-taste."))
        assertEquals(MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken("as_needed"))
        assertEquals(MeasurementUnit.TO_TASTE, UnitTokenNormalizer.resolveUnitToken("за смаком"))
        assertEquals(MeasurementUnit.PCS, UnitTokenNormalizer.resolveUnitToken("PCS"))
        assertEquals(MeasurementUnit.TBSP, UnitTokenNormalizer.resolveUnitToken("tbsp"))
        assertEquals(MeasurementUnit.PINCH, UnitTokenNormalizer.resolveUnitToken("pinch"))
        assertNull(UnitTokenNormalizer.resolveUnitToken("зубчик"))

        val dirtySalt = Ingredient(
            id = "1",
            name = "Сіль",
            amount = 1.0,
            unit = MeasurementUnit.CUSTOM,
            customUnit = "to_taste",
        )
        val cleanSalt = UnitTokenNormalizer.sanitizeIngredient(dirtySalt)
        assertEquals(MeasurementUnit.TO_TASTE, cleanSalt.unit)
        assertNull(cleanSalt.amount)
        assertNull(cleanSalt.customUnit)

        val dirtyPepper = Ingredient(
            id = "2",
            name = "Перець чорний to_taste",
            unit = null,
            note = "to_taste",
        )
        val cleanPepper = UnitTokenNormalizer.sanitizeIngredient(dirtyPepper)
        assertEquals("Перець чорний", cleanPepper.name)
        assertEquals(MeasurementUnit.TO_TASTE, cleanPepper.unit)
        assertNull(cleanPepper.note)
    }

    @Test
    fun ingredientParserAndFormatter_neverLeakRawToTasteToken() {
        val parsed = IngredientParser.parse("Сіль — to_taste")
        assertEquals("Сіль", parsed.name)
        assertEquals(MeasurementUnit.TO_TASTE, parsed.unit)
        assertNull(parsed.customUnit)

        val normalized = MetricUnitNormalizer.normalizeMeasurement(1.0, "to_taste")
        assertNull(normalized.first)
        assertEquals(MeasurementUnit.TO_TASTE, normalized.second)
        assertNull(normalized.third)

        val recipe = Recipe(
            id = RecipeId("r1"),
            title = "Тест",
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(
                            name = "Сіль",
                            unit = MeasurementUnit.CUSTOM,
                            customUnit = "to_taste",
                        ),
                    ),
                ),
            ),
        )
        val formattedUk = RecipeTextFormatter.formatForSharing(
            recipe = recipe,
            unitLabels = mapOf(MeasurementUnit.TO_TASTE to "за смаком"),
            timeLabel = "10 хв",
            servingsLabel = "2 порції",
            ingredientsHeader = "Інгредієнти",
            stepsHeader = "Приготування",
        )
        assertTrue(formattedUk.contains("за смаком"))
        assertFalse(formattedUk.contains("to_taste"))
    }

    @Test
    fun ingredientTooltipPhrasePicker_picksValidPhraseFromPool() {
        val ukPool = listOf(
            "Шукаю, що це за інгредієнт…",
            "Зараз підкажу, що це…",
            "Дивлюсь, що це за продукт…",
        )
        val picked = IngredientTooltipPhrasePicker.pickPhrase(ukPool, Random(42))
        assertTrue(picked in ukPool)
    }
}
