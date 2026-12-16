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

    private val excludedDailyTags = setOf(
        "тісто", "заготовка", "соус", "маринад", "основа",
        "dough", "prep", "sauce", "marinade", "base",
    )

    private val excludedTitlePrefixes = listOf(
        "тісто", "маринад", "заготовка", "основа", "соус",
        "dough", "marinade", "base",
    )

    fun isFullDishForDaily(recipe: Recipe): Boolean {
        val normTitle = UkrainianSearchNormalizer.normalize(recipe.title)
        if (excludedTitlePrefixes.any { normTitle.startsWith(UkrainianSearchNormalizer.normalize(it)) }) {
            return false
        }
        val hasExcludedTag = recipe.tags.any { tag ->
            UkrainianSearchNormalizer.normalize(tag.name) in excludedDailyTags
        }
        return !hasExcludedTag
    }

    fun isEligibleForDailyRecipe(recipe: Recipe): Boolean = recipe.isCompleteForDailyRecipe

    fun selectDailyRecipe(
        recipes: List<Recipe>,
        dateIso: String,
        previousSelection: DailyRecipeSelection? = null,
    ): DailyRecipeSelection? {
        val allComplete = recipes
            .filter(::isEligibleForDailyRecipe)
            .sortedBy { it.id.value }

        if (allComplete.size < MIN_COMPLETE_RECIPES_FOR_DAILY) return null

        // Prefer full dishes (exclude doughs, bases, marinades, sauces); fall back only if no full dishes exist.
        val fullDishes = allComplete.filter(::isFullDishForDaily)
        val eligibleRecipes = if (fullDishes.isNotEmpty()) fullDishes else allComplete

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
