package ua.zbirka.app.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ua.zbirka.app.data.local.SettingsDataStore
import ua.zbirka.app.data.local.backup.BackupCodec
import ua.zbirka.app.data.local.backup.BackupMergePlanner
import ua.zbirka.app.data.local.backup.ZipBackupArchiver
import ua.zbirka.app.data.local.db.CustomListDao
import ua.zbirka.app.data.local.db.CustomListEntity
import ua.zbirka.app.data.local.db.DailyRecipeDao
import ua.zbirka.app.data.local.db.DraftDao
import ua.zbirka.app.data.local.db.MenuDao
import ua.zbirka.app.data.local.db.RecipeDao
import ua.zbirka.app.data.local.db.RecipeDraftEntity
import ua.zbirka.app.data.local.db.RecipeListCrossRef
import ua.zbirka.app.data.local.db.ShoppingDao
import ua.zbirka.app.data.local.db.ZbirkaMappers
import ua.zbirka.app.data.media.LocalMediaStorage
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
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.repository.BackupExportResult
import ua.zbirka.app.domain.repository.BackupRepository
import ua.zbirka.app.domain.repository.BackupRestoreSummary
import ua.zbirka.app.domain.repository.CustomListRepository
import ua.zbirka.app.domain.repository.DraftRepository
import ua.zbirka.app.domain.repository.MenuRepository
import ua.zbirka.app.domain.repository.RecipeRepository
import ua.zbirka.app.domain.repository.SettingsRepository
import ua.zbirka.app.domain.repository.ShoppingRepository
import java.io.InputStream
import java.io.OutputStream

class RecipeRepositoryImpl(
    private val recipeDao: RecipeDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : RecipeRepository {

    override fun observeRecipes(): Flow<List<Recipe>> =
        recipeDao.observeAllRecipes().map { list -> list.map(ZbirkaMappers::toDomain) }

    override fun observeRecipe(id: RecipeId): Flow<Recipe?> =
        recipeDao.observeRecipe(id.value).map { it?.let(ZbirkaMappers::toDomain) }

    override suspend fun getRecipe(id: RecipeId): Recipe? =
        recipeDao.getRecipe(id.value)?.let(ZbirkaMappers::toDomain)

    override fun searchRecipes(ftsQuery: String): Flow<List<Recipe>> {
        val compiledQuery = UkrainianSearchNormalizer.buildFtsPrefixQuery(ftsQuery)
        if (compiledQuery.isBlank()) {
            return observeRecipes()
        }
        return recipeDao.searchRecipesByFts(compiledQuery).map { list ->
            list.map(ZbirkaMappers::toDomain)
        }
    }

    override suspend fun upsertRecipe(recipe: Recipe) {
        val safeRecipe = if (recipe.id.value.isBlank() || recipe.id.value == "0") {
            recipe.copy(id = RecipeId(java.util.UUID.randomUUID().toString()))
        } else {
            recipe
        }
        val bundle = ZbirkaMappers.toStorageBundle(safeRecipe)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            recipeDao.upsertFullRecipe(
                recipe = bundle.recipe,
                groups = bundle.groups,
                ingredients = bundle.ingredients,
                steps = bundle.steps,
                tags = bundle.tags,
                links = bundle.links,
                fts = bundle.fts,
            )
        }
        ua.zbirka.app.data.local.AppEventLogger.log(
            "RECIPE",
            "Saved '${safeRecipe.title}' (id=${safeRecipe.id.value}, ingredients=${safeRecipe.allIngredients.size}, steps=${safeRecipe.steps.size})",
        )
    }

    override suspend fun deleteRecipe(id: RecipeId) {
        recipeDao.deleteRecipeWithFts(id.value)
    }

    override suspend fun toggleFavorite(id: RecipeId) {
        recipeDao.toggleFavorite(id.value, updatedAtEpochMs = clock())
    }

    override fun observeAllTags(): Flow<List<Tag>> =
        recipeDao.observeAllTags().map { list -> list.map(ZbirkaMappers::toDomain) }

    override suspend fun deleteTag(tagId: String) {
        recipeDao.deleteTagCompletely(tagId)
    }
}

class MenuRepositoryImpl(
    private val menuDao: MenuDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : MenuRepository {

    override fun observeMenus(): Flow<List<Menu>> =
        menuDao.observeAllMenus().map { list -> list.map(ZbirkaMappers::toDomain) }

    override fun observeMenu(id: MenuId): Flow<Menu?> =
        menuDao.observeMenu(id.value).map { it?.let(ZbirkaMappers::toDomain) }

    override suspend fun getMenu(id: MenuId): Menu? =
        menuDao.getMenu(id.value)?.let(ZbirkaMappers::toDomain)

    override suspend fun upsertMenu(menu: Menu) {
        val bundle = ZbirkaMappers.toStorageBundle(menu)
        menuDao.upsertFullMenu(
            menu = bundle.menu,
            courses = bundle.courses,
            dishes = bundle.dishes,
        )
    }

    override suspend fun deleteMenu(id: MenuId) {
        menuDao.deleteMenu(id.value)
    }

    override suspend fun duplicateMenu(
        sourceMenuId: MenuId,
        newMenuId: MenuId,
        newTitle: String,
        eventDateIso: String?,
    ): Menu? {
        val source = getMenu(sourceMenuId) ?: return null
        val now = clock()
        val copy = source.copy(
            id = newMenuId,
            title = newTitle.trim().ifEmpty { source.title },
            eventDateIso = eventDateIso,
            courses = source.courses.mapIndexed { idx, course ->
                course.copy(id = "${newMenuId.value}_course_$idx")
            },
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        upsertMenu(copy)
        return copy
    }
}

class ShoppingRepositoryImpl(
    private val shoppingDao: ShoppingDao,
) : ShoppingRepository {

    override fun observeShoppingItems(scope: ShoppingScope, scopeId: String): Flow<List<ShoppingItem>> =
        shoppingDao.observeByScope(scope.name, scopeId).map { list ->
            list.map(ZbirkaMappers::toDomain)
        }

    override suspend fun replaceShoppingItems(
        scope: ShoppingScope,
        scopeId: String,
        items: List<ShoppingItem>,
    ) {
        val entities = items.mapIndexed { idx, item ->
            ZbirkaMappers.toEntity(item.copy(scope = scope, scopeId = scopeId), sortOrder = idx)
        }
        shoppingDao.replaceScopeItems(scope.name, scopeId, entities)
    }

    override suspend fun upsertShoppingItem(item: ShoppingItem) {
        shoppingDao.upsertItem(ZbirkaMappers.toEntity(item, sortOrder = Int.MAX_VALUE / 2))
    }

    override suspend fun deleteShoppingItem(itemId: String) {
        shoppingDao.deleteById(itemId)
    }

    override suspend fun toggleItemChecked(itemId: String, isChecked: Boolean) {
        shoppingDao.updateChecked(itemId, isChecked)
    }

    override suspend fun clearChecked(scope: ShoppingScope, scopeId: String) {
        shoppingDao.clearChecked(scope.name, scopeId)
    }

    override suspend fun clearScope(scope: ShoppingScope, scopeId: String) {
        shoppingDao.clearScope(scope.name, scopeId)
    }
}

class CustomListRepositoryImpl(
    private val customListDao: CustomListDao,
) : CustomListRepository {

    override fun observeCustomLists(): Flow<List<CustomList>> =
        customListDao.observeAllLists().map { list ->
            list.map { item ->
                CustomList(
                    id = CustomListId(item.list.id),
                    name = item.list.name,
                    normalizedName = item.list.normalizedName,
                    recipeIds = item.memberships.map { RecipeId(it.recipeId) }.toSet(),
                    createdAtEpochMs = item.list.createdAtEpochMs,
                    updatedAtEpochMs = item.list.updatedAtEpochMs,
                )
            }
        }

    override suspend fun upsertCustomList(list: CustomList) {
        val normalized = list.normalizedName.ifBlank { UkrainianSearchNormalizer.normalize(list.name) }
        customListDao.upsertList(
            CustomListEntity(
                id = list.id.value,
                name = list.name.trim(),
                normalizedName = normalized,
                createdAtEpochMs = list.createdAtEpochMs,
                updatedAtEpochMs = list.updatedAtEpochMs,
            ),
        )
    }

    override suspend fun renameCustomList(id: CustomListId, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        customListDao.renameList(
            listId = id.value,
            name = clean,
            normalizedName = UkrainianSearchNormalizer.normalize(clean),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    override suspend fun deleteCustomList(id: CustomListId) {
        customListDao.deleteList(id.value)
    }

    override suspend fun setRecipeMembership(listId: CustomListId, recipeId: RecipeId, isMember: Boolean) {
        if (isMember) {
            customListDao.addMembership(RecipeListCrossRef(listId = listId.value, recipeId = recipeId.value))
        } else {
            customListDao.removeMembership(listId = listId.value, recipeId = recipeId.value)
        }
    }
}

class DraftRepositoryImpl(
    private val draftDao: DraftDao,
) : DraftRepository {

    private fun draftSignature(draft: RecipeDraft): String {
        val normTitle = ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(draft.title)
        val normIngs = draft.ingredientGroups
            .flatMap { it.ingredients }
            .joinToString("|") { ing ->
                "${ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(ing.name)}:${ing.amount ?: ""}:${ing.unit?.name ?: ing.customUnit.orEmpty()}"
            }
        val normSteps = draft.steps.joinToString("|") {
            ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(it.instruction)
        }
        return "$normTitle##$normIngs##$normSteps##${draft.coverImagePath.orEmpty()}"
    }

    override fun observeLatestDraft(): Flow<RecipeDraft?> =
        draftDao.observeLatest().map { entity ->
            entity?.let { runCatching { BackupCodec.decodeDraft(it.payloadJson) }.getOrNull() }
        }

    override fun observeDrafts(): Flow<List<RecipeDraft>> =
        draftDao.observeAll().map { list ->
            val decoded = list.mapNotNull { runCatching { BackupCodec.decodeDraft(it.payloadJson) }.getOrNull() }
                .sortedByDescending { it.updatedAtEpochMs }
            val seenSignatures = mutableSetOf<String>()
            decoded.filter { draft -> seenSignatures.add(draftSignature(draft)) }
        }

    override suspend fun getDraft(id: DraftId): RecipeDraft? =
        draftDao.getById(id.value)?.let { runCatching { BackupCodec.decodeDraft(it.payloadJson) }.getOrNull() }

    override suspend fun saveDraft(draft: RecipeDraft) {
        val targetSig = draftSignature(draft)
        val existingEntities = draftDao.observeAll().first()
        existingEntities.forEach { existingEntity ->
            if (existingEntity.id != draft.id.value) {
                val decoded = runCatching { BackupCodec.decodeDraft(existingEntity.payloadJson) }.getOrNull()
                if (decoded != null && draftSignature(decoded) == targetSig) {
                    draftDao.deleteById(existingEntity.id)
                }
            }
        }
        val entity = RecipeDraftEntity(
            id = draft.id.value,
            payloadJson = BackupCodec.encodeDraft(draft),
            updatedAtEpochMs = draft.updatedAtEpochMs,
        )
        draftDao.upsert(entity)
    }

    override suspend fun deleteDraft(id: DraftId) {
        draftDao.deleteById(id.value)
    }
}

class SettingsRepositoryImpl(
    private val settingsDataStore: SettingsDataStore,
    private val dailyRecipeDao: DailyRecipeDao,
) : SettingsRepository {

    override fun observeSettings(): Flow<AppSettings> = settingsDataStore.observeSettings()

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        settingsDataStore.updateSettings(transform)
    }

    override fun observeDailyRecipeSelection(): Flow<DailyRecipeSelection?> =
        dailyRecipeDao.observeSelection().map { it?.let(ZbirkaMappers::toDomain) }

    override suspend fun saveDailyRecipeSelection(selection: DailyRecipeSelection) {
        dailyRecipeDao.upsertSelection(ZbirkaMappers.toEntity(selection))
    }
}

class BackupRepositoryImpl(
    private val recipeDao: RecipeDao,
    private val menuDao: MenuDao,
    private val settingsRepository: SettingsRepository,
    private val mediaStorage: LocalMediaStorage? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
) : BackupRepository {

    override suspend fun exportBackupJson(): Result<BackupExportResult> = runCatching {
        val recipes = recipeDao.getAllRecipesOnce().map(ZbirkaMappers::toDomain)
        val menus = menuDao.getAllMenusOnce().map(ZbirkaMappers::toDomain)
        val settings = settingsRepository.observeSettings().first()
        val now = clock()
        val json = BackupCodec.encodePackage(
            recipes = recipes,
            menus = menus,
            settings = settings,
            exportedAtEpochMs = now,
        )
        BackupExportResult(
            payloadJson = json,
            recipeCount = recipes.size,
            menuCount = menus.size,
            exportedAtEpochMs = now,
        )
    }

    override suspend fun restoreBackupJson(rawJson: String): Result<BackupRestoreSummary> = runCatching {
        val pkg = BackupCodec.decodePackage(rawJson).getOrThrow()
        val incomingRecipes = pkg.recipes.map(BackupCodec::toDomainRecipe)
        val incomingMenus = pkg.menus.map(BackupCodec::toDomainMenu)

        val existingRecipes = recipeDao.getAllRecipesOnce().map(ZbirkaMappers::toDomain)
        val existingMenus = menuDao.getAllMenusOnce().map(ZbirkaMappers::toDomain)

        val plan = BackupMergePlanner.planMerge(
            existingRecipes = existingRecipes,
            incomingRecipes = incomingRecipes,
            existingMenus = existingMenus,
            incomingMenus = incomingMenus,
        )

        // First pass: upsert recipes so foreign keys for linked recipes exist.
        for (recipe in plan.recipesToUpsert) {
            val bundle = ZbirkaMappers.toStorageBundle(recipe)
            recipeDao.upsertFullRecipe(
                recipe = bundle.recipe,
                groups = bundle.groups,
                ingredients = bundle.ingredients,
                steps = bundle.steps,
                tags = bundle.tags,
                links = emptyList(),
                fts = bundle.fts,
            )
        }
        // Second pass: restore many-to-many recipe links now that all targets are present.
        for (recipe in plan.recipesToUpsert.filter { it.linkedRecipes.isNotEmpty() }) {
            val bundle = ZbirkaMappers.toStorageBundle(recipe)
            recipeDao.upsertFullRecipe(
                recipe = bundle.recipe,
                groups = bundle.groups,
                ingredients = bundle.ingredients,
                steps = bundle.steps,
                tags = bundle.tags,
                links = bundle.links,
                fts = bundle.fts,
            )
        }

        for (menu in plan.menusToUpsert) {
            val bundle = ZbirkaMappers.toStorageBundle(menu)
            menuDao.upsertFullMenu(
                menu = bundle.menu,
                courses = bundle.courses,
                dishes = bundle.dishes,
            )
        }

        pkg.settings?.let { restoredSettings ->
            val domainSettings = BackupCodec.toDomainSettings(restoredSettings)
            settingsRepository.updateSettings { domainSettings }
        }

        plan.summary
    }

    override suspend fun exportBackupZip(outputStream: OutputStream): Result<BackupExportResult> = runCatching {
        val jsonResult = exportBackupJson().getOrThrow()
        val recipes = recipeDao.getAllRecipesOnce().map(ZbirkaMappers::toDomain)
        val images = buildMap {
            val storage = mediaStorage ?: return@buildMap
            recipes.mapNotNull { it.coverImagePath }.distinct().forEach { relPath ->
                val file = storage.resolveImageFile(relPath)
                if (file != null && file.exists()) {
                    put(relPath, file)
                }
            }
        }
        ZipBackupArchiver.writeZip(
            backupJson = jsonResult.payloadJson,
            imageFiles = images,
            outputStream = outputStream,
        )
        jsonResult
    }

    override suspend fun restoreBackupZip(inputStream: InputStream): Result<BackupRestoreSummary> = runCatching {
        val storage = requireNotNull(mediaStorage) { "LocalMediaStorage is required for ZIP restore." }
        val contents = ZipBackupArchiver.readZip(inputStream, storage.imagesDir).getOrThrow()
        restoreBackupJson(contents.backupJson).getOrThrow()
    }
}
