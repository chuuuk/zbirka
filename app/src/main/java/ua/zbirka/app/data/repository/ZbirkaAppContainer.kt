package ua.zbirka.app.data.repository

import android.content.Context
import ua.zbirka.app.data.ai.AiImportRepositoryImpl
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.IngredientTooltipCache
import ua.zbirka.app.data.ai.KeystoreSecretStore
import ua.zbirka.app.data.local.MenuDraftStore
import ua.zbirka.app.data.local.SettingsDataStore
import ua.zbirka.app.data.local.db.ZbirkaDatabase
import ua.zbirka.app.data.media.LocalMediaStorage
import ua.zbirka.app.data.remote.GitHubReleaseUpdateChecker
import ua.zbirka.app.data.remote.NetworkConnectivityChecker
import ua.zbirka.app.data.remote.WebImageSearchClient
import ua.zbirka.app.data.remote.WebRecipeExtractor
import ua.zbirka.app.domain.repository.AiImportRepository
import ua.zbirka.app.domain.repository.AppUpdateRepository
import ua.zbirka.app.domain.repository.BackupRepository
import ua.zbirka.app.domain.repository.CustomListRepository
import ua.zbirka.app.domain.repository.DraftRepository
import ua.zbirka.app.domain.repository.MenuRepository
import ua.zbirka.app.domain.repository.RecipeRepository
import ua.zbirka.app.domain.repository.SettingsRepository
import ua.zbirka.app.domain.repository.ShoppingRepository
import ua.zbirka.app.domain.usecase.BuildMergedMenuShoppingListUseCase
import ua.zbirka.app.domain.usecase.CheckForAppUpdateUseCase
import ua.zbirka.app.domain.usecase.FilterAndSortRecipesUseCase
import ua.zbirka.app.domain.usecase.ManageDraftUseCase
import ua.zbirka.app.domain.usecase.RescaleRecipeUseCase
import ua.zbirka.app.domain.usecase.ResolveDailyRecipeUseCase

/**
 * Lightweight dependency container wiring Room, DataStore, Keystore, local media,
 * concrete repositories, and pure domain use cases.
 */
class ZbirkaAppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: ZbirkaDatabase by lazy { ZbirkaDatabase.create(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore.create(appContext) }
    val menuDraftStore: MenuDraftStore by lazy { MenuDraftStore.create(appContext) }
    val mediaStorage: LocalMediaStorage by lazy { LocalMediaStorage(appContext) }
    val secretStore: KeystoreSecretStore by lazy { KeystoreSecretStore.create(appContext) }

    val recipeRepository: RecipeRepository by lazy { RecipeRepositoryImpl(database.recipeDao()) }
    val menuRepository: MenuRepository by lazy { MenuRepositoryImpl(database.menuDao()) }
    val shoppingRepository: ShoppingRepository by lazy { ShoppingRepositoryImpl(database.shoppingDao()) }
    val customListRepository: CustomListRepository by lazy { CustomListRepositoryImpl(database.customListDao()) }
    val draftRepository: DraftRepository by lazy { DraftRepositoryImpl(database.draftDao()) }
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(settingsDataStore, database.dailyRecipeDao())
    }
    val backupRepository: BackupRepository by lazy {
        BackupRepositoryImpl(
            recipeDao = database.recipeDao(),
            menuDao = database.menuDao(),
            settingsRepository = settingsRepository,
            mediaStorage = mediaStorage,
        )
    }
    val webRecipeExtractor: WebRecipeExtractor by lazy { WebRecipeExtractor() }
    val webImageSearchClient: WebImageSearchClient by lazy { WebImageSearchClient() }
    val networkChecker: NetworkConnectivityChecker by lazy { NetworkConnectivityChecker(appContext) }
    val appUpdateRepository: AppUpdateRepository by lazy { GitHubReleaseUpdateChecker(networkChecker) }
    val checkForAppUpdateUseCase: CheckForAppUpdateUseCase by lazy { CheckForAppUpdateUseCase(appUpdateRepository) }
    val geminiAiImportClient: GeminiAiImportClient by lazy { GeminiAiImportClient() }
    val ingredientTooltipCache: IngredientTooltipCache by lazy { IngredientTooltipCache(appContext) }
    val aiImportRepository: AiImportRepository by lazy {
        AiImportRepositoryImpl(
            secretStore = secretStore,
            settingsRepository = settingsRepository,
            webExtractor = webRecipeExtractor,
            geminiClient = geminiAiImportClient,
        )
    }

    val filterAndSortRecipesUseCase = FilterAndSortRecipesUseCase()
    val rescaleRecipeUseCase = RescaleRecipeUseCase()
    val buildMergedMenuShoppingListUseCase = BuildMergedMenuShoppingListUseCase()
    val manageDraftUseCase by lazy { ManageDraftUseCase(draftRepository, recipeRepository) }
    val resolveDailyRecipeUseCase by lazy { ResolveDailyRecipeUseCase(recipeRepository, settingsRepository) }
}
