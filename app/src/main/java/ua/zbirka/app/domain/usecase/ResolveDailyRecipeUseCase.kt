package ua.zbirka.app.domain.usecase

import kotlinx.coroutines.flow.first
import ua.zbirka.app.domain.model.DailyRecipeSelection
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.policy.DailyRecipeRotationPolicy
import ua.zbirka.app.domain.repository.RecipeRepository
import ua.zbirka.app.domain.repository.SettingsRepository

data class ResolvedDailyRecipe(
    val selection: DailyRecipeSelection,
    val recipe: Recipe,
)

/**
 * Resolves the daily recipe for [dateIso] from the local recipe library without repeating
 * the previous day's pick, persisting the selection when it changes.
 */
class ResolveDailyRecipeUseCase(
    private val recipeRepository: RecipeRepository,
    private val settingsRepository: SettingsRepository,
) : DomainUseCase {

    suspend operator fun invoke(dateIso: String): ResolvedDailyRecipe? {
        val settings = settingsRepository.observeSettings().first()
        if (!settings.dailyRecipeEnabled) return null

        val recipes = recipeRepository.observeRecipes().first()
        if (recipes.isEmpty()) return null

        val previousSelection = settingsRepository.observeDailyRecipeSelection().first()
        val resolvedSelection = DailyRecipeRotationPolicy.selectDailyRecipe(
            recipes = recipes,
            dateIso = dateIso,
            previousSelection = previousSelection,
        ) ?: return null

        if (resolvedSelection != previousSelection) {
            settingsRepository.saveDailyRecipeSelection(resolvedSelection)
        }

        val recipe = recipes.firstOrNull { it.id == resolvedSelection.recipeId } ?: return null
        return ResolvedDailyRecipe(selection = resolvedSelection, recipe = recipe)
    }
}
