package ua.zbirka.app.domain.usecase

import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeFilter
import ua.zbirka.app.domain.model.RecipeSortOption
import ua.zbirka.app.domain.policy.DishMetadataPolicy
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer

/**
 * Filters and sorts recipes offline using Ukrainian-aware search normalization.
 */
class FilterAndSortRecipesUseCase : DomainUseCase {

    operator fun invoke(recipes: List<Recipe>, filter: RecipeFilter): List<Recipe> {
        val normalizedSelectedTag = filter.selectedTag
            ?.takeIf { it.isNotBlank() }
            ?.let { UkrainianSearchNormalizer.normalize(it) }

        val filtered = recipes.filter { recipe ->
            if (filter.favoritesOnly && !recipe.isFavorite) return@filter false
            if (filter.recipeType != null && recipe.type != filter.recipeType) return@filter false

            if (normalizedSelectedTag != null) {
                val hasTag = recipe.tags.any { tag ->
                    val normalizedTag = tag.normalizedName.ifBlank {
                        UkrainianSearchNormalizer.normalize(tag.name)
                    }
                    normalizedTag == normalizedSelectedTag
                }
                if (!hasTag) return@filter false
            }

            if (filter.query.isNotBlank()) {
                val resolvedCore = DishMetadataPolicy.resolveDishCore(recipe.title, recipe.dishCore)
                val resolvedType = DishMetadataPolicy.resolveDishType(recipe.title, recipe.description, recipe.dishType)
                val searchableFields = buildList {
                    add(recipe.title)
                    add(recipe.description)
                    if (resolvedCore.isNotBlank()) add(resolvedCore)
                    if (!resolvedType.isNullOrBlank()) add(resolvedType)
                    recipe.tags.forEach { add(it.name) }
                    recipe.allIngredients.forEach { add(it.name) }
                }.toTypedArray()

                val standardMatch = UkrainianSearchNormalizer.matchesAllTerms(filter.query, *searchableFields)
                val spellingMatch = DishMetadataPolicy.matchesSpellingQuery(filter.query, *searchableFields)
                if (!standardMatch && !spellingMatch) {
                    return@filter false
                }
            }

            true
        }

        return when (filter.sortOption) {
            RecipeSortOption.RECENT -> filtered.sortedWith(
                compareByDescending<Recipe> { if (it.createdAtEpochMs > 0L) it.createdAtEpochMs else it.updatedAtEpochMs }
                    .thenByDescending { it.updatedAtEpochMs }
                    .thenBy { UkrainianSearchNormalizer.normalize(it.title) },
            )
            RecipeSortOption.ALPHABETICAL -> filtered.sortedBy {
                UkrainianSearchNormalizer.normalize(it.title)
            }
            RecipeSortOption.TIME -> filtered.sortedWith(
                compareBy<Recipe> { if (it.totalTimeMinutes <= 0) Int.MAX_VALUE else it.totalTimeMinutes }
                    .thenBy { UkrainianSearchNormalizer.normalize(it.title) },
            )
            RecipeSortOption.FAVORITES_FIRST -> filtered.sortedWith(
                compareByDescending<Recipe> { it.isFavorite }
                    .thenByDescending { it.updatedAtEpochMs }
                    .thenBy { UkrainianSearchNormalizer.normalize(it.title) },
            )
        }
    }
}
