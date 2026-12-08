package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.ui.screens.ManualRecipeAiMerger

class Phase24NaturalTextRecipeBuilderTest {

    @Test
    fun mergePopulatesAllEmptyFieldsAndTimersFromGeneratedDraft() {
        val current = RecipeDraft(
            id = DraftId("draft_1"),
            title = "",
            description = "",
            prepTimeMinutes = null,
            cookTimeMinutes = null,
            servings = null,
            rawInputText = "Борошно 200 г, яйця 2 шт, молоко 300 мл. Смажити по 2 хв з кожного боку.",
        )
        val generated = RecipeDraft(
            id = DraftId("ai_1"),
            title = "Тонкі млинці",
            description = "Ніжні домашні млинці на молоці",
            difficulty = Difficulty.EASY,
            prepTimeMinutes = 10,
            cookTimeMinutes = 20,
            servings = 4,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(
                        Ingredient("i1", "Борошно", "борошно", 200.0, null, MeasurementUnit.G),
                        Ingredient("i2", "Молоко", "молоко", 300.0, null, MeasurementUnit.ML),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, instruction = "Змішайте борошно з яйцями та молоком"),
                Step(order = 2, instruction = "Смажте по 2 хв з кожного боку", timerSeconds = 120),
            ),
            tags = listOf(Tag("t1", "Сніданок", "сніданок")),
        )

        val merged = ManualRecipeAiMerger.merge(current, generated)

        assertEquals("Тонкі млинці", merged.title)
        assertEquals("Ніжні домашні млинці на молоці", merged.description)
        assertEquals(Difficulty.EASY, merged.difficulty)
        assertEquals(10, merged.prepTimeMinutes)
        assertEquals(20, merged.cookTimeMinutes)
        assertEquals(4, merged.servings)
        assertEquals(2, merged.ingredientGroups.flatMap { it.ingredients }.size)
        assertEquals(2, merged.steps.size)
        assertEquals(120, merged.steps[1].timerSeconds)
        assertEquals(listOf("Сніданок"), merged.tags.map { it.name })
    }

    @Test
    fun mergePreservesUserTypedMetadataAndDeduplicatesIngredientsAndSteps() {
        val current = RecipeDraft(
            id = DraftId("draft_2"),
            title = "Мої фірмові сирники",
            description = "Бабусин рецепт",
            difficulty = Difficulty.HARD,
            prepTimeMinutes = 15,
            cookTimeMinutes = null,
            servings = 3,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(
                        Ingredient("u1", "Сир кисломолочний", "сир кисломолочний", 400.0, null, MeasurementUnit.G),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, instruction = "Розімніть сир виделкою"),
            ),
            tags = listOf(Tag("t0", "Домашнє", "домашнє")),
        )
        val generated = RecipeDraft(
            id = DraftId("ai_2"),
            title = "Сирники класичні",
            description = "Інший опис",
            difficulty = Difficulty.EASY,
            prepTimeMinutes = 5,
            cookTimeMinutes = 12,
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(
                        Ingredient("g1", "Сир кисломолочний", "сир кисломолочний", 500.0, null, MeasurementUnit.G),
                        Ingredient("g2", "Борошно", "борошно", 60.0, null, MeasurementUnit.G),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, instruction = "Розімніть сир виделкою"),
                Step(order = 2, instruction = "Обсмажте до золотистої скоринки 6 хв", timerSeconds = 360),
            ),
            tags = listOf(
                Tag("t1", "Домашнє", "домашнє"),
                Tag("t2", "Сніданок", "сніданок"),
            ),
        )

        val merged = ManualRecipeAiMerger.merge(current, generated)

        assertEquals("Мої фірмові сирники", merged.title)
        assertEquals("Бабусин рецепт", merged.description)
        assertEquals(Difficulty.HARD, merged.difficulty)
        assertEquals(15, merged.prepTimeMinutes)
        assertEquals(12, merged.cookTimeMinutes)
        assertEquals(3, merged.servings)
        assertEquals(
            listOf("Сир кисломолочний", "Борошно"),
            merged.ingredientGroups.flatMap { it.ingredients }.map { it.name },
        )
        assertEquals(2, merged.steps.size)
        assertEquals(1, merged.steps[0].order)
        assertEquals(2, merged.steps[1].order)
        assertEquals(360, merged.steps[1].timerSeconds)
        assertEquals(listOf("Домашнє", "Сніданок"), merged.tags.map { it.name })
    }
}
