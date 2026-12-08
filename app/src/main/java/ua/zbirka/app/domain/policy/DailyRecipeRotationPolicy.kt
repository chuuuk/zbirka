package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.DailyRecipeSelection
import ua.zbirka.app.domain.model.Recipe
import kotlin.math.abs

/**
 * Deterministic daily recipe rotation policy.
 * Requires at least [MIN_COMPLETE_RECIPES_FOR_DAILY] complete recipes (with both ingredients and
 * a general description), excludes empty/incomplete menu-only stubs, keeps the pick stable for
 * the same calendar date, and guarantees no consecutive-day repeat.
 */
object DailyRecipeRotationPolicy : DomainPolicy {

    const val MIN_COMPLETE_RECIPES_FOR_DAILY = 5

    fun isEligibleForDailyRecipe(recipe: Recipe): Boolean = recipe.isCompleteForDailyRecipe

    fun selectDailyRecipe(
        recipes: List<Recipe>,
        dateIso: String,
        previousSelection: DailyRecipeSelection? = null,
    ): DailyRecipeSelection? {
        val eligibleRecipes = recipes
            .filter(::isEligibleForDailyRecipe)
            .sortedBy { it.id.value }

        if (eligibleRecipes.size < MIN_COMPLETE_RECIPES_FOR_DAILY) return null

        // Reuse today's selection if it is still present and eligible in the library.
        if (previousSelection != null && previousSelection.dateIso == dateIso) {
            val stillEligible = eligibleRecipes.any { it.id == previousSelection.recipeId }
            if (stillEligible) return previousSelection
        }

        // Exclude yesterday's / previous selection when alternatives exist.
        val candidates = if (previousSelection != null && eligibleRecipes.size > 1) {
            eligibleRecipes.filterNot { it.id == previousSelection.recipeId }
        } else {
            eligibleRecipes
        }

        val index = abs(dateIso.hashCode()) % candidates.size
        val chosen = candidates[index]

        return DailyRecipeSelection(
            dateIso = dateIso,
            recipeId = chosen.id,
            reason = null,
            isAiPicked = false,
        )
    }
}
