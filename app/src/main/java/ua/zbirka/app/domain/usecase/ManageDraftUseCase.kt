package ua.zbirka.app.domain.usecase

import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeLink
import ua.zbirka.app.domain.policy.DraftValidationError
import ua.zbirka.app.domain.policy.DraftValidationPolicy
import ua.zbirka.app.domain.policy.DraftValidationResult
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.repository.DraftRepository
import ua.zbirka.app.domain.repository.RecipeRepository

sealed interface CommitDraftResult {
    data class Saved(val recipe: Recipe) : CommitDraftResult
    data class Invalid(val errors: List<DraftValidationError>) : CommitDraftResult
}

/**
 * Manages draft validation, local auto-saving, and committing valid drafts into the recipe library.
 */
class ManageDraftUseCase(
    private val draftRepository: DraftRepository,
    private val recipeRepository: RecipeRepository,
) : DomainUseCase {

    fun validate(draft: RecipeDraft): DraftValidationResult {
        return DraftValidationPolicy.validate(draft)
    }

    suspend fun autoSaveIfMeaningful(draft: RecipeDraft): Boolean {
        val validation = DraftValidationPolicy.validate(draft)
        if (!validation.shouldAutoSave) return false
        draftRepository.saveDraft(draft)
        return true
    }

    suspend fun commitDraft(
        draft: RecipeDraft,
        recipeId: RecipeId,
        nowEpochMs: Long,
    ): CommitDraftResult {
        val validation = DraftValidationPolicy.validate(draft)
        if (!validation.isValidToSave) {
            return CommitDraftResult.Invalid(validation.errors)
        }

        val normalizedGroups = draft.ingredientGroups.map { group ->
            group.copy(
                ingredients = group.ingredients
                    .filter { it.name.isNotBlank() }
                    .map { ingredient ->
                        ingredient.copy(
                            name = ingredient.name.trim(),
                            normalizedName = ingredient.normalizedName.ifBlank {
                                IngredientParser.normalizeIngredientName(ingredient.name)
                            },
                        )
                    },
            )
        }.filter { it.ingredients.isNotEmpty() }

        val normalizedSteps = draft.steps
            .filter { it.instruction.isNotBlank() }
            .mapIndexed { idx, step ->
                step.copy(order = idx + 1, instruction = step.instruction.trim())
            }

        val normalizedTags = draft.tags
            .filter { it.name.isNotBlank() }
            .map { tag ->
                tag.copy(
                    name = tag.name.trim(),
                    normalizedName = tag.normalizedName.ifBlank {
                        UkrainianSearchNormalizer.normalize(tag.name)
                    },
                )
            }

        val existingRecipe = recipeRepository.getRecipe(recipeId)
        val createdEpoch = existingRecipe?.createdAtEpochMs?.takeIf { it > 0L } ?: nowEpochMs

        val recipe = Recipe(
            id = recipeId,
            title = draft.title.trim(),
            description = draft.description.trim(),
            type = draft.type,
            difficulty = draft.difficulty,
            prepTimeMinutes = (draft.prepTimeMinutes ?: 0).coerceAtLeast(0),
            cookTimeMinutes = (draft.cookTimeMinutes ?: 0).coerceAtLeast(0),
            servings = (draft.servings ?: 2).coerceAtLeast(1),
            coverImagePath = draft.coverImagePath,
            sourceType = draft.sourceType,
            sourceUrl = draft.sourceUrl,
            ingredientGroups = normalizedGroups,
            steps = normalizedSteps,
            tags = normalizedTags,
            linkedRecipes = draft.linkedRecipeIds.map { linkedId ->
                RecipeLink(parentRecipeId = recipeId, linkedRecipeId = linkedId)
            },
            createdAtEpochMs = createdEpoch,
            updatedAtEpochMs = nowEpochMs,
        )

        recipeRepository.upsertRecipe(recipe)
        draftRepository.deleteDraft(draft.id)
        return CommitDraftResult.Saved(recipe)
    }
}
