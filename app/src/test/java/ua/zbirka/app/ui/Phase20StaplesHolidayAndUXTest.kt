package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.policy.ShoppingListMerger
import ua.zbirka.app.ui.screens.HolidayMenuSeason
import ua.zbirka.app.ui.screens.HolidayMenuSuggestionPolicy

class Phase20StaplesHolidayAndUXTest {

    @Test
    fun `shopping list merger skips plain water staples while keeping specialty ingredients`() {
        assertTrue(ShoppingListMerger.isHouseholdStapleToSkip("вода"))
        assertTrue(ShoppingListMerger.isHouseholdStapleToSkip("Питна вода"))
        assertTrue(ShoppingListMerger.isHouseholdStapleToSkip("окріп"))
        assertTrue(ShoppingListMerger.isHouseholdStapleToSkip("boiling water"))
        assertFalse(ShoppingListMerger.isHouseholdStapleToSkip("кокосова вода"))
        assertFalse(ShoppingListMerger.isHouseholdStapleToSkip("молоко"))

        val recipe = Recipe(
            id = RecipeId("r-tea"),
            title = "Вівсянка",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(
                        Ingredient(
                            id = "w1",
                            name = "Вода",
                            normalizedName = "вода",
                            amount = 300.0,
                            unit = MeasurementUnit.ML,
                        ),
                        Ingredient(
                            id = "o1",
                            name = "Вівсяні пластівці",
                            normalizedName = "вівсяні пластівці",
                            amount = 100.0,
                            unit = MeasurementUnit.G,
                        ),
                    ),
                ),
            ),
        )

        val merged = ShoppingListMerger.merge(
            contributions = listOf(ShoppingListMerger.RecipeContribution(recipe, targetServings = 2)),
            scope = ShoppingScope.RECIPE,
            scopeId = "global",
        )
        assertEquals(1, merged.size)
        assertEquals("Вівсяні пластівці", merged.first().name)
    }

    @Test
    fun `holiday menu suggestion policy resolves seasonal placeholders across the year`() {
        assertEquals(HolidayMenuSeason.CHRISTMAS, HolidayMenuSuggestionPolicy.resolveSeason(12, 24))
        assertEquals(HolidayMenuSeason.NEW_YEAR, HolidayMenuSuggestionPolicy.resolveSeason(12, 31))
        assertEquals(HolidayMenuSeason.NEW_YEAR, HolidayMenuSuggestionPolicy.resolveSeason(1, 5))
        assertEquals(HolidayMenuSeason.WINTER, HolidayMenuSuggestionPolicy.resolveSeason(2, 10))
        assertEquals(HolidayMenuSeason.EASTER, HolidayMenuSuggestionPolicy.resolveSeason(4, 20))
        assertEquals(HolidayMenuSeason.SUMMER, HolidayMenuSuggestionPolicy.resolveSeason(7, 15))
        assertEquals(HolidayMenuSeason.AUTUMN, HolidayMenuSuggestionPolicy.resolveSeason(10, 12))
    }
}
