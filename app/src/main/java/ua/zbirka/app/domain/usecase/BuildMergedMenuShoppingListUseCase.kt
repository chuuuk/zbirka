package ua.zbirka.app.domain.usecase

import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.policy.ShoppingListMerger

/**
 * Builds a merged, unit-converted shopping list for a [Menu], scaling each dish
 * according to its per-dish servings override or the menu's guest count, and
 * incorporating custom/AI-generated dish-level ingredients.
 */
class BuildMergedMenuShoppingListUseCase : DomainUseCase {

    operator fun invoke(
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
    ): List<ShoppingItem> {
        val contributions = menu.allDishes.mapNotNull { dish ->
            val targetServings = (dish.servingsOverride ?: menu.guestCount).coerceAtLeast(1)
            if (dish.ingredients.isNotEmpty()) {
                val syntheticRecipe = Recipe(
                    id = dish.recipeId,
                    title = dish.note.orEmpty(),
                    servings = targetServings,
                    ingredientGroups = listOf(IngredientGroup(title = null, ingredients = dish.ingredients)),
                )
                ShoppingListMerger.RecipeContribution(
                    recipe = syntheticRecipe,
                    targetServings = targetServings,
                )
            } else {
                val recipe = recipesById[dish.recipeId] ?: return@mapNotNull null
                ShoppingListMerger.RecipeContribution(
                    recipe = recipe,
                    targetServings = targetServings,
                )
            }
        }

        return ShoppingListMerger.merge(
            contributions = contributions,
            scope = ShoppingScope.MENU,
            scopeId = menu.id.value,
        )
    }
}
