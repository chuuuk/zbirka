package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.Tag

enum class DuplicateMatchReason {
    SOURCE_URL,
    TITLE,
    INGREDIENTS,
}

data class DuplicateRecipeMatch(
    val existingRecipe: Recipe,
    val reason: DuplicateMatchReason,
)

/**
 * Pure Kotlin policy for detecting likely duplicate recipes (by normalized source URL,
 * normalized title, or identical/overlapping core ingredient sets), as well as duplicate
 * tags and shopping list items.
 */
object DuplicateDetectionPolicy : DomainPolicy {

    private const val MIN_INGREDIENTS_FOR_SET_MATCH = 3
    private const val INGREDIENT_JACCARD_THRESHOLD = 0.80

    fun normalizeUrlForComparison(rawUrl: String?): String? {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val withoutScheme = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        val withoutQuery = withoutScheme
            .substringBefore('?')
            .substringBefore('#')
            .trimEnd('/')
            .lowercase()
        return withoutQuery.takeIf { it.length >= 6 }
    }

    fun findDuplicateRecipe(
        draft: RecipeDraft,
        existingRecipes: List<Recipe>,
        excludeRecipeId: RecipeId? = null,
    ): DuplicateRecipeMatch? {
        val candidates = existingRecipes.filterNot { it.isEmptyStub || it.id == excludeRecipeId }
        if (candidates.isEmpty()) return null

        val draftUrl = normalizeUrlForComparison(draft.sourceUrl)
        if (draftUrl != null) {
            val urlMatch = candidates.firstOrNull { normalizeUrlForComparison(it.sourceUrl) == draftUrl }
            if (urlMatch != null) {
                return DuplicateRecipeMatch(urlMatch, DuplicateMatchReason.SOURCE_URL)
            }
        }

        val draftTitle = UkrainianSearchNormalizer.normalize(draft.title)
        if (draftTitle.length >= 3) {
            val titleMatch = candidates.firstOrNull {
                UkrainianSearchNormalizer.normalize(it.title) == draftTitle
            }
            if (titleMatch != null) {
                return DuplicateRecipeMatch(titleMatch, DuplicateMatchReason.TITLE)
            }
        }

        val draftIngredients = draft.ingredientGroups
            .flatMap { it.ingredients }
            .map { UkrainianSearchNormalizer.normalize(it.name) }
            .filter { it.length >= 2 }
            .toSet()

        if (draftIngredients.size >= MIN_INGREDIENTS_FOR_SET_MATCH) {
            val ingredientMatch = candidates.firstOrNull { existing ->
                val existingSet = existing.allIngredients
                    .map { UkrainianSearchNormalizer.normalize(it.name) }
                    .filter { it.length >= 2 }
                    .toSet()
                if (existingSet.size < MIN_INGREDIENTS_FOR_SET_MATCH) return@firstOrNull false
                val intersection = draftIngredients.intersect(existingSet).size
                val union = draftIngredients.union(existingSet).size
                union > 0 && (intersection.toDouble() / union.toDouble()) >= INGREDIENT_JACCARD_THRESHOLD
            }
            if (ingredientMatch != null) {
                return DuplicateRecipeMatch(ingredientMatch, DuplicateMatchReason.INGREDIENTS)
            }
        }

        return null
    }

    fun findDuplicateTag(candidateName: String, existingTags: List<Tag>): Tag? {
        val normalized = UkrainianSearchNormalizer.normalize(candidateName)
        if (normalized.isEmpty()) return null
        return existingTags.firstOrNull { UkrainianSearchNormalizer.normalize(it.name) == normalized }
    }

    fun isDuplicateShoppingItem(candidateName: String, existingItems: List<ShoppingItem>): Boolean {
        val normalized = UkrainianSearchNormalizer.normalize(candidateName)
        if (normalized.isEmpty()) return false
        return existingItems.any { UkrainianSearchNormalizer.normalize(it.name) == normalized }
    }
}
