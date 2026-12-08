package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.RecipeDraft

enum class DraftValidationError {
    MISSING_TITLE,
    NO_INGREDIENTS_OR_STEPS,
    INVALID_SERVINGS,
    NEGATIVE_TIME,
}

data class DraftValidationResult(
    val isValidToSave: Boolean,
    val shouldAutoSave: Boolean,
    val errors: List<DraftValidationError>,
)

/**
 * Validates recipe drafts for explicit saving into the library vs. background local auto-saving.
 */
object DraftValidationPolicy : DomainPolicy {

    fun validate(draft: RecipeDraft): DraftValidationResult {
        val hasTitle = draft.title.isNotBlank()
        val hasValidIngredient = draft.ingredientGroups
            .flatMap { it.ingredients }
            .any { it.name.isNotBlank() }
        val hasValidStep = draft.steps.any { it.instruction.isNotBlank() }

        val shouldAutoSave = hasTitle ||
            draft.description.isNotBlank() ||
            !draft.rawInputText.isNullOrBlank() ||
            !draft.coverImagePath.isNullOrBlank() ||
            !draft.sourceUrl.isNullOrBlank() ||
            hasValidIngredient ||
            hasValidStep

        val errors = mutableListOf<DraftValidationError>()
        if (!hasTitle) {
            errors += DraftValidationError.MISSING_TITLE
        }
        if (!hasValidIngredient && !hasValidStep) {
            errors += DraftValidationError.NO_INGREDIENTS_OR_STEPS
        }
        if (draft.servings != null && draft.servings <= 0) {
            errors += DraftValidationError.INVALID_SERVINGS
        }
        if ((draft.prepTimeMinutes != null && draft.prepTimeMinutes < 0) ||
            (draft.cookTimeMinutes != null && draft.cookTimeMinutes < 0)
        ) {
            errors += DraftValidationError.NEGATIVE_TIME
        }

        return DraftValidationResult(
            isValidToSave = errors.isEmpty(),
            shouldAutoSave = shouldAutoSave,
            errors = errors,
        )
    }
}
