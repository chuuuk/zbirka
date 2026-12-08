package ua.zbirka.app.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.DailyRecipeSelection
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.DailyRecipeRotationPolicy
import ua.zbirka.app.domain.policy.DraftValidationError
import ua.zbirka.app.domain.policy.DraftValidationPolicy
import ua.zbirka.app.domain.repository.DraftRepository
import ua.zbirka.app.domain.repository.RecipeRepository
import ua.zbirka.app.domain.repository.SettingsRepository
import ua.zbirka.app.domain.usecase.CommitDraftResult
import ua.zbirka.app.domain.usecase.ManageDraftUseCase
import ua.zbirka.app.domain.usecase.ResolveDailyRecipeUseCase

class DailyRecipeRotationAndDraftTest {

    private fun completeRecipe(id: String, title: String): Recipe = Recipe(
        id = RecipeId(id),
        title = title,
        description = "Домашній рецепт $title",
        ingredientGroups = listOf(
            IngredientGroup(ingredients = listOf(Ingredient(name = "Основний продукт"))),
        ),
        steps = listOf(Step(order = 1, instruction = "Приготувати страву")),
    )

    @Test
    fun dailyRecipeRotationNeverRepeatsConsecutiveDays() {
        val recipes = listOf(
            completeRecipe("r1", "Борщ"),
            completeRecipe("r2", "Сирники"),
            completeRecipe("r3", "Вареники"),
            completeRecipe("r4", "Деруни"),
            completeRecipe("r5", "Голубці"),
        )

        var previous: DailyRecipeSelection? = null
        val dates = listOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04", "2026-12-05")
        for (date in dates) {
            val pick = DailyRecipeRotationPolicy.selectDailyRecipe(recipes, date, previous)
            assertNotNull(pick)
            if (previous != null) {
                assertNotEquals("Repeated consecutive recipe on $date", previous.recipeId, pick!!.recipeId)
            }
            // Same-day stability check
            val sameDayRepeat = DailyRecipeRotationPolicy.selectDailyRecipe(recipes, date, pick)
            assertEquals(pick, sameDayRepeat)
            previous = pick
        }
    }

    @Test
    fun dailyRecipeRotationRequiresAtLeastFiveCompleteRecipesAndExcludesStubs() {
        assertNull(DailyRecipeRotationPolicy.selectDailyRecipe(emptyList(), "2026-12-06", null))

        val fourCompleteAndTwoStubs = listOf(
            completeRecipe("r1", "Борщ"),
            completeRecipe("r2", "Сирники"),
            completeRecipe("r3", "Вареники"),
            completeRecipe("r4", "Деруни"),
            Recipe(id = RecipeId("stub1"), title = "Олів'є"),
            Recipe(
                id = RecipeId("no-desc"),
                title = "Омлет",
                ingredientGroups = listOf(IngredientGroup(ingredients = listOf(Ingredient(name = "Яйця")))),
            ),
        )
        assertNull(DailyRecipeRotationPolicy.selectDailyRecipe(fourCompleteAndTwoStubs, "2026-12-06", null))

        val fiveCompleteAndStub = fourCompleteAndTwoStubs + completeRecipe("r5", "Голубці")
        val pick = DailyRecipeRotationPolicy.selectDailyRecipe(fiveCompleteAndStub, "2026-12-06", null)
        assertNotNull(pick)
        assertNotEquals(RecipeId("stub1"), pick!!.recipeId)
        assertNotEquals(RecipeId("no-desc"), pick.recipeId)
    }

    @Test
    fun resolveDailyRecipeUseCaseRespectsSettingAndPersistsPick() = runTest {
        val recipes = listOf(
            completeRecipe("r1", "Борщ"),
            completeRecipe("r2", "Сирники"),
            completeRecipe("r3", "Вареники"),
            completeRecipe("r4", "Деруни"),
            completeRecipe("r5", "Голубці"),
        )
        val recipeRepo = InMemoryRecipeRepository(recipes)
        val settingsRepo = InMemorySettingsRepository(AppSettings(dailyRecipeEnabled = true))
        val useCase = ResolveDailyRecipeUseCase(recipeRepo, settingsRepo)

        val resolved = useCase("2026-12-06")
        assertNotNull(resolved)
        assertEquals(resolved!!.selection, settingsRepo.dailySelection.value)

        settingsRepo.updateSettings { it.copy(dailyRecipeEnabled = false) }
        assertNull(useCase("2026-12-07"))
    }

    @Test
    fun draftValidationSeparatesAutoSaveFromCommitValidation() {
        val emptyDraft = RecipeDraft(id = DraftId("d0"))
        val emptyResult = DraftValidationPolicy.validate(emptyDraft)
        assertFalse(emptyResult.shouldAutoSave)
        assertFalse(emptyResult.isValidToSave)

        val titleOnlyDraft = RecipeDraft(id = DraftId("d1"), title = "Домашній хліб")
        val titleOnlyResult = DraftValidationPolicy.validate(titleOnlyDraft)
        assertTrue(titleOnlyResult.shouldAutoSave)
        assertFalse(titleOnlyResult.isValidToSave)
        assertTrue(DraftValidationError.NO_INGREDIENTS_OR_STEPS in titleOnlyResult.errors)

        val invalidNumbersDraft = RecipeDraft(
            id = DraftId("d2"),
            title = "Суп",
            servings = 0,
            prepTimeMinutes = -5,
            steps = listOf(Step(order = 1, instruction = "Зварити бульйон")),
        )
        val invalidNumbersResult = DraftValidationPolicy.validate(invalidNumbersDraft)
        assertFalse(invalidNumbersResult.isValidToSave)
        assertTrue(DraftValidationError.INVALID_SERVINGS in invalidNumbersResult.errors)
        assertTrue(DraftValidationError.NEGATIVE_TIME in invalidNumbersResult.errors)
    }

    @Test
    fun manageDraftUseCaseAutoSavesCommitsAndClearsDraft() = runTest {
        val draftRepo = InMemoryDraftRepository()
        val recipeRepo = InMemoryRecipeRepository()
        val useCase = ManageDraftUseCase(draftRepo, recipeRepo)

        val emptyDraft = RecipeDraft(id = DraftId("d-empty"))
        assertFalse(useCase.autoSaveIfMeaningful(emptyDraft))

        val validDraft = RecipeDraft(
            id = DraftId("d-valid"),
            title = "  Сирники  ",
            servings = 3,
            ingredientGroups = listOf(
                IngredientGroup(ingredients = listOf(Ingredient(name = "Сир кисломолочний"))),
            ),
            steps = listOf(Step(order = 1, instruction = "Змішати та обсмажити")),
        )
        assertTrue(useCase.autoSaveIfMeaningful(validDraft))
        assertNotNull(draftRepo.getDraft(validDraft.id))

        val result = useCase.commitDraft(validDraft, RecipeId("rec-1"), nowEpochMs = 1_700_000_000_000L)
        assertTrue(result is CommitDraftResult.Saved)
        val saved = (result as CommitDraftResult.Saved).recipe
        assertEquals("Сирники", saved.title)
        assertNotNull(recipeRepo.getRecipe(RecipeId("rec-1")))
        assertNull(draftRepo.getDraft(validDraft.id))
    }

    private class InMemoryRecipeRepository(initial: List<Recipe> = emptyList()) : RecipeRepository {
        private val items = MutableStateFlow(initial)
        override fun observeRecipes(): Flow<List<Recipe>> = items
        override fun observeRecipe(id: RecipeId): Flow<Recipe?> = items.map { list -> list.firstOrNull { it.id == id } }
        override suspend fun getRecipe(id: RecipeId): Recipe? = items.value.firstOrNull { it.id == id }
        override fun searchRecipes(ftsQuery: String): Flow<List<Recipe>> = items
        override suspend fun upsertRecipe(recipe: Recipe) {
            items.value = items.value.filterNot { it.id == recipe.id } + recipe
        }
        override suspend fun deleteRecipe(id: RecipeId) {
            items.value = items.value.filterNot { it.id == id }
        }
        override suspend fun toggleFavorite(id: RecipeId) {
            items.value = items.value.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
        }
        override fun observeAllTags(): Flow<List<Tag>> = items.map { list -> list.flatMap { it.tags }.distinctBy { it.id } }
    }

    private class InMemoryDraftRepository : DraftRepository {
        private val items = MutableStateFlow<List<RecipeDraft>>(emptyList())
        override fun observeLatestDraft(): Flow<RecipeDraft?> = items.map { it.maxByOrNull { d -> d.updatedAtEpochMs } }
        override fun observeDrafts(): Flow<List<RecipeDraft>> = items
        override suspend fun getDraft(id: DraftId): RecipeDraft? = items.value.firstOrNull { it.id == id }
        override suspend fun saveDraft(draft: RecipeDraft) {
            items.value = items.value.filterNot { it.id == draft.id } + draft
        }
        override suspend fun deleteDraft(id: DraftId) {
            items.value = items.value.filterNot { it.id == id }
        }
    }

    private class InMemorySettingsRepository(initial: AppSettings) : SettingsRepository {
        private val settings = MutableStateFlow(initial)
        val dailySelection = MutableStateFlow<DailyRecipeSelection?>(null)
        override fun observeSettings(): Flow<AppSettings> = settings
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
            settings.value = transform(settings.value)
        }
        override fun observeDailyRecipeSelection(): Flow<DailyRecipeSelection?> = dailySelection
        override suspend fun saveDailyRecipeSelection(selection: DailyRecipeSelection) {
            dailySelection.value = selection
        }
    }
}
