package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.policy.ShoppingListMerger
import ua.zbirka.app.domain.usecase.BuildMergedMenuShoppingListUseCase

class ShoppingListMergerTest {

    @Test
    fun mergesAndConvertsCompatibleWeightVolumeAndSpoonUnits() {
        val r1 = Recipe(
            id = RecipeId("r1"),
            title = "Dish 1",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Борошно", amount = 600.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Молоко", amount = 750.0, unit = MeasurementUnit.ML),
                        Ingredient(name = "Цукор", amount = 2.0, unit = MeasurementUnit.TBSP),
                    ),
                ),
            ),
        )
        val r2 = Recipe(
            id = RecipeId("r2"),
            title = "Dish 2",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "борошно", amount = 0.5, unit = MeasurementUnit.KG),
                        Ingredient(name = "молоко", amount = 0.5, unit = MeasurementUnit.L),
                        Ingredient(name = "цукор", amount = 3.0, unit = MeasurementUnit.TSP),
                    ),
                ),
            ),
        )

        val merged = ShoppingListMerger.merge(
            contributions = listOf(
                ShoppingListMerger.RecipeContribution(r1, targetServings = 2),
                ShoppingListMerger.RecipeContribution(r2, targetServings = 2),
            ),
            scope = ShoppingScope.MENU,
            scopeId = "menu-1",
        )

        assertEquals(3, merged.size)

        val flour = merged.first { it.normalizedName == "борошно" }
        assertEquals(MeasurementUnit.KG, flour.unit)
        assertEquals(1.1, flour.amount!!, 0.001)
        assertEquals(setOf(RecipeId("r1"), RecipeId("r2")), flour.sourceRecipeIds)

        val milk = merged.first { it.normalizedName == "молоко" }
        assertEquals(MeasurementUnit.L, milk.unit)
        assertEquals(1.25, milk.amount!!, 0.001)

        val sugar = merged.first { it.normalizedName == "цукор" }
        // 2 tbsp (6 tsp) + 3 tsp = 9 tsp = 3 tbsp
        assertEquals(MeasurementUnit.TBSP, sugar.unit)
        assertEquals(3.0, sugar.amount!!, 0.001)
    }

    @Test
    fun keepsIncompatibleUnitsAsSeparateLines() {
        val r1 = Recipe(
            id = RecipeId("r1"),
            title = "Omelette",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Яйця", amount = 2.0, unit = MeasurementUnit.PCS),
                    ),
                ),
            ),
        )
        val r2 = Recipe(
            id = RecipeId("r2"),
            title = "Brioche",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Яйце", amount = 100.0, unit = MeasurementUnit.G),
                    ),
                ),
            ),
        )

        val merged = ShoppingListMerger.merge(
            contributions = listOf(
                ShoppingListMerger.RecipeContribution(r1, 2),
                ShoppingListMerger.RecipeContribution(r2, 2),
            ),
            scope = ShoppingScope.MENU,
            scopeId = "menu-2",
        )

        assertEquals(2, merged.size)
        assertTrue(merged.any { it.unit == MeasurementUnit.PCS && it.amount == 2.0 })
        assertTrue(merged.any { it.unit == MeasurementUnit.G && it.amount == 100.0 })
    }

    @Test
    fun buildMergedMenuShoppingListUseCaseAppliesGuestCountAndOverrides() {
        val soup = Recipe(
            id = RecipeId("soup"),
            title = "Борщ",
            servings = 4,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Буряк", amount = 300.0, unit = MeasurementUnit.G),
                    ),
                ),
            ),
        )
        val salad = Recipe(
            id = RecipeId("salad"),
            title = "Салат",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Буряк", amount = 200.0, unit = MeasurementUnit.G),
                    ),
                ),
            ),
        )

        val menu = Menu(
            id = MenuId("fest-1"),
            title = "Святкова вечеря",
            guestCount = 8,
            courses = listOf(
                MenuCourse(
                    id = "c1",
                    title = "Mains",
                    order = 1,
                    dishes = listOf(
                        // Scales soup from 4 -> 8 (x2 => 600g)
                        MenuDish(recipeId = soup.id, order = 1, servingsOverride = null),
                        // Overrides salad to 4 servings (x2 => 400g)
                        MenuDish(recipeId = salad.id, order = 2, servingsOverride = 4),
                    ),
                ),
            ),
        )

        val useCase = BuildMergedMenuShoppingListUseCase()
        val items = useCase(menu, mapOf(soup.id to soup, salad.id to salad))

        assertEquals(1, items.size)
        // 600g + 400g = 1000g -> 1 kg
        assertEquals(MeasurementUnit.KG, items[0].unit)
        assertEquals(1.0, items[0].amount!!, 0.001)
    }
}
