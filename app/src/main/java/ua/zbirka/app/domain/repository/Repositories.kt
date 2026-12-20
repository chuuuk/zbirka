package ua.zbirka.app.domain.repository

import kotlinx.coroutines.flow.Flow
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.DailyRecipeSelection
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ReviewDraft
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.Tag

interface RecipeRepository : DomainRepository {
    fun observeRecipes(): Flow<List<Recipe>>
    fun observeRecipe(id: RecipeId): Flow<Recipe?>
    suspend fun getRecipe(id: RecipeId): Recipe?
    fun searchRecipes(ftsQuery: String): Flow<List<Recipe>>
    suspend fun upsertRecipe(recipe: Recipe)
    suspend fun deleteRecipe(id: RecipeId)
    suspend fun toggleFavorite(id: RecipeId)
    fun observeAllTags(): Flow<List<Tag>>
    suspend fun deleteTag(tagId: String) {}
}

interface MenuRepository : DomainRepository {
    fun observeMenus(): Flow<List<Menu>>
    fun observeMenu(id: MenuId): Flow<Menu?>
    suspend fun getMenu(id: MenuId): Menu?
    suspend fun upsertMenu(menu: Menu)
    suspend fun deleteMenu(id: MenuId)
    suspend fun duplicateMenu(
        sourceMenuId: MenuId,
        newMenuId: MenuId,
        newTitle: String,
        eventDateIso: String? = null,
    ): Menu?
}

interface ShoppingRepository : DomainRepository {
    fun observeShoppingItems(scope: ShoppingScope, scopeId: String): Flow<List<ShoppingItem>>
    suspend fun replaceShoppingItems(scope: ShoppingScope, scopeId: String, items: List<ShoppingItem>)
    suspend fun upsertShoppingItem(item: ShoppingItem)
    suspend fun deleteShoppingItem(itemId: String)
    suspend fun toggleItemChecked(itemId: String, isChecked: Boolean)
    suspend fun clearChecked(scope: ShoppingScope, scopeId: String)
    suspend fun clearScope(scope: ShoppingScope, scopeId: String)
}

interface CustomListRepository : DomainRepository {
    fun observeCustomLists(): Flow<List<CustomList>>
    suspend fun upsertCustomList(list: CustomList)
    suspend fun renameCustomList(id: CustomListId, newName: String) {}
    suspend fun deleteCustomList(id: CustomListId)
    suspend fun setRecipeMembership(listId: CustomListId, recipeId: RecipeId, isMember: Boolean)
}

interface DraftRepository : DomainRepository {
    fun observeLatestDraft(): Flow<RecipeDraft?>
    fun observeDrafts(): Flow<List<RecipeDraft>>
    suspend fun getDraft(id: DraftId): RecipeDraft?
    suspend fun saveDraft(draft: RecipeDraft)
    suspend fun deleteDraft(id: DraftId)
}

interface SettingsRepository : DomainRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    fun observeDailyRecipeSelection(): Flow<DailyRecipeSelection?>
    suspend fun saveDailyRecipeSelection(selection: DailyRecipeSelection)
}

data class BackupExportResult(
    val payloadJson: String,
    val recipeCount: Int,
    val menuCount: Int,
    val exportedAtEpochMs: Long,
)

data class BackupRestoreSummary(
    val recipesAdded: Int,
    val recipesUpdated: Int,
    val recipesSkippedNewer: Int,
    val menusAdded: Int,
    val menusUpdated: Int,
)

interface BackupRepository : DomainRepository {
    suspend fun exportBackupJson(): Result<BackupExportResult>
    suspend fun restoreBackupJson(rawJson: String): Result<BackupRestoreSummary>
    suspend fun exportBackupZip(outputStream: java.io.OutputStream): Result<BackupExportResult> =
        Result.failure(UnsupportedOperationException("ZIP backup not supported by this repository."))
    suspend fun restoreBackupZip(inputStream: java.io.InputStream): Result<BackupRestoreSummary> =
        Result.failure(UnsupportedOperationException("ZIP restore not supported by this repository."))
}

sealed interface AiImportInput {
    data class RawText(val text: String, val sourceUrl: String? = null) : AiImportInput
    data class Url(val url: String) : AiImportInput
    data class PhotoPaths(val imagePaths: List<String>, val captionHint: String? = null) : AiImportInput
    data class VideoPath(
        val videoPath: String,
        val captionHint: String? = null,
        val fallbackFramePaths: List<String> = emptyList(),
    ) : AiImportInput
}

interface AiImportRepository : DomainRepository {
    suspend fun hasConfiguredApiKey(): Boolean
    suspend fun importRecipe(input: AiImportInput): Result<ReviewDraft>
}
