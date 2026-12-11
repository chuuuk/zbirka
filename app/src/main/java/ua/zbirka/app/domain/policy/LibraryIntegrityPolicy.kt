package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.Recipe

data class LibraryIntegrityReport(
    val recipeCount: Int,
    val menuCount: Int,
    val duplicateRecipeIds: Int,
    val duplicateMenuIds: Int,
    val recipesMissingFields: Int,
    val brokenMenuRecipeRefs: Int,
) {
    val isHealthy: Boolean
        get() = duplicateRecipeIds == 0 &&
            duplicateMenuIds == 0 &&
            recipesMissingFields == 0 &&
            brokenMenuRecipeRefs == 0

    fun toConciseSummary(): String = if (isHealthy) {
        "OK: $recipeCount recipes, $menuCount menus — 0 broken refs, 0 missing fields, 0 duplicates."
    } else {
        "Issues found: dupRecipes=$duplicateRecipeIds, dupMenus=$duplicateMenuIds, missingFields=$recipesMissingFields, brokenMenuRefs=$brokenMenuRecipeRefs."
    }
}

/**
 * Pure Kotlin integrity scanner for local recipes and menus (JVM unit-testable).
 */
object LibraryIntegrityPolicy : DomainPolicy {

    fun inspect(recipes: List<Recipe>, menus: List<Menu>): LibraryIntegrityReport {
        val recipeIds = recipes.map { it.id.value }
        val menuIds = menus.map { it.id.value }
        val recipeIdSet = recipeIds.toSet()

        val duplicateRecipeIds = recipeIds.size - recipeIdSet.size
        val duplicateMenuIds = menuIds.size - menuIds.toSet().size

        val recipesMissingFields = recipes.count { recipe ->
            recipe.title.isBlank() || (recipe.allIngredients.isEmpty() && recipe.steps.isEmpty())
        }

        val brokenMenuRecipeRefs = menus.sumOf { menu ->
            menu.allDishes.count { dish ->
                !MenuDishLinkPolicy.isUnlinkedId(dish.recipeId) && dish.recipeId.value !in recipeIdSet
            }
        }

        return LibraryIntegrityReport(
            recipeCount = recipes.size,
            menuCount = menus.size,
            duplicateRecipeIds = duplicateRecipeIds,
            duplicateMenuIds = duplicateMenuIds,
            recipesMissingFields = recipesMissingFields,
            brokenMenuRecipeRefs = brokenMenuRecipeRefs,
        )
    }
}
