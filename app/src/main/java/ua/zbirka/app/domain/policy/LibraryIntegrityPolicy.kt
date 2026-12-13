package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.Recipe

data class RecipeMissingFieldsIssue(
    val recipeId: String,
    val recipeTitle: String,
    val missingFields: List<String>,
) {
    fun toDisplayString(): String {
        val label = recipeTitle.ifBlank { "#${recipeId.take(8)}" }
        return "$label (${missingFields.joinToString(", ")})"
    }
}

data class LibraryIntegrityReport(
    val recipeCount: Int,
    val menuCount: Int,
    val duplicateRecipeIds: Int,
    val duplicateMenuIds: Int,
    val recipesMissingFields: Int,
    val brokenMenuRecipeRefs: Int,
    val missingFieldDetails: List<RecipeMissingFieldsIssue> = emptyList(),
) {
    val isHealthy: Boolean
        get() = duplicateRecipeIds == 0 &&
            duplicateMenuIds == 0 &&
            recipesMissingFields == 0 &&
            brokenMenuRecipeRefs == 0

    fun toConciseSummary(): String = if (isHealthy) {
        "OK: $recipeCount recipes, $menuCount menus — 0 broken refs, 0 missing fields, 0 duplicates."
    } else {
        val base = "Issues found: dupRecipes=$duplicateRecipeIds, dupMenus=$duplicateMenuIds, missingFields=$recipesMissingFields, brokenMenuRefs=$brokenMenuRecipeRefs."
        if (missingFieldDetails.isNotEmpty()) {
            val details = missingFieldDetails.take(6).joinToString("; ") { it.toDisplayString() }
            val extra = if (missingFieldDetails.size > 6) " (+${missingFieldDetails.size - 6} more)" else ""
            "$base Missing fields: $details$extra"
        } else {
            base
        }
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

        val missingDetails = recipes.mapNotNull { recipe ->
            val missing = buildList {
                if (recipe.title.isBlank()) add("title")
                if (recipe.allIngredients.isEmpty()) add("ingredients")
                if (recipe.steps.isEmpty()) add("steps")
            }
            if (missing.isEmpty()) {
                null
            } else {
                RecipeMissingFieldsIssue(
                    recipeId = recipe.id.value,
                    recipeTitle = recipe.title.trim(),
                    missingFields = missing,
                )
            }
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
            recipesMissingFields = missingDetails.size,
            brokenMenuRecipeRefs = brokenMenuRecipeRefs,
            missingFieldDetails = missingDetails,
        )
    }
}
