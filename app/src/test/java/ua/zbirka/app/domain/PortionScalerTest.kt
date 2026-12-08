package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.usecase.RescaleRecipeUseCase

class PortionScalerTest {

    @Test
    fun scalesWeightsAndVolumesSensibly() {
        val cheese = Ingredient(name = "Сир", amount = 400.0, unit = MeasurementUnit.G)
        val scaledCheese = PortionScaler.scaleIngredient(cheese, baseServings = 3, targetServings = 4)
        // 400 * 4 / 3 = 533.33 -> rounds to nearest 5g = 535g
        assertEquals(535.0, scaledCheese.amount!!, 0.001)
        assertEquals("535", PortionScaler.formatAmount(scaledCheese.amount, unit = scaledCheese.unit))

        val flour = Ingredient(name = "Борошно", amount = 1.0, unit = MeasurementUnit.CUP)
        val scaledFlour = PortionScaler.scaleIngredient(flour, baseServings = 2, targetServings = 3)
        assertEquals(1.5, scaledFlour.amount!!, 0.001)
        assertEquals("1 ½", PortionScaler.formatAmount(scaledFlour.amount, unit = scaledFlour.unit))
    }

    @Test
    fun keepsWholeCountsForPieces() {
        val eggs = Ingredient(name = "Яйце", amount = 2.0, unit = MeasurementUnit.PCS)
        val scaled = PortionScaler.scaleIngredient(eggs, baseServings = 3, targetServings = 4)
        // 2 * 4 / 3 = 2.66 -> rounds to whole count 3
        assertEquals(3.0, scaled.amount!!, 0.001)
        assertEquals("3", PortionScaler.formatAmount(scaled.amount, unit = scaled.unit))
    }

    @Test
    fun formatsFriendlyFractionsAndRanges() {
        assertEquals("½", PortionScaler.formatAmount(0.5, unit = MeasurementUnit.TSP))
        assertEquals("¼", PortionScaler.formatAmount(0.25, unit = MeasurementUnit.CUP))
        assertEquals("⅓", PortionScaler.formatAmount(1.0 / 3.0, unit = MeasurementUnit.TBSP))
        assertEquals("⅔", PortionScaler.formatAmount(2.0 / 3.0, unit = MeasurementUnit.CUP))
        assertEquals("2 ¾", PortionScaler.formatAmount(2.75, unit = MeasurementUnit.TBSP))
        assertEquals("2–3", PortionScaler.formatAmount(2.0, 3.0, unit = MeasurementUnit.PCS))
    }

    @Test
    fun leavesToTasteAndNullAmountsUntouched() {
        val salt = Ingredient(name = "Сіль", amount = null, unit = MeasurementUnit.TO_TASTE)
        val scaled = PortionScaler.scaleIngredient(salt, baseServings = 2, targetServings = 8)
        assertNull(scaled.amount)
        assertEquals(MeasurementUnit.TO_TASTE, scaled.unit)
    }

    @Test
    fun rescaleRecipeUseCaseUpdatesServingsAndIngredients() {
        val recipe = Recipe(
            id = RecipeId("syrnyky"),
            title = "Сирники",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Сир", amount = 200.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Яйце", amount = 1.0, unit = MeasurementUnit.PCS),
                    ),
                ),
            ),
        )

        val useCase = RescaleRecipeUseCase()
        val rescaled = useCase(recipe, targetServings = 6)

        assertEquals(6, rescaled.servings)
        assertEquals(600.0, rescaled.allIngredients[0].amount!!, 0.001)
        assertEquals(3.0, rescaled.allIngredients[1].amount!!, 0.001)
    }
}
