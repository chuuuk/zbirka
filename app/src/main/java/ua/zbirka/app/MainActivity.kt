package ua.zbirka.app

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.CoroutineExceptionHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.pluralStringResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import ua.zbirka.app.data.remote.ApkDownloadState
import ua.zbirka.app.data.remote.AppUpdateInstaller
import ua.zbirka.app.data.remote.LinkImportDiagnostics
import ua.zbirka.app.ui.components.MissingApiKeyCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.data.media.CookTimerStore
import ua.zbirka.app.data.remote.OfflineImportDecision
import ua.zbirka.app.data.remote.OfflineImportFallbackPolicy
import ua.zbirka.app.data.remote.WebExtractionResult
import ua.zbirka.app.data.repository.ZbirkaAppContainer
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientExplanation
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.NotARecipeException
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeFilter
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.ReviewDraft
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.domain.model.UpdateCheckResult
import ua.zbirka.app.domain.policy.DuplicateDetectionPolicy
import ua.zbirka.app.domain.policy.DuplicateRecipeMatch
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.ShoppingListMerger
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.repository.AiImportInput
import ua.zbirka.app.domain.usecase.CommitDraftResult
import ua.zbirka.app.ui.components.AddRecipeActionSheet
import ua.zbirka.app.ui.components.AiActionSheet
import ua.zbirka.app.ui.components.AiAssistantProcessingOverlay
import ua.zbirka.app.ui.components.AiEdgeGlowOverlay
import ua.zbirka.app.ui.components.AiMenuAnchor
import ua.zbirka.app.ui.components.AppUpdateDialog
import ua.zbirka.app.ui.components.CustomListsSheet
import ua.zbirka.app.ui.components.HomeSegmentSwitcher
import ua.zbirka.app.ui.components.QuickPreviewSheet
import ua.zbirka.app.ui.components.SplashLaunchState
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.ZbirkaSplashOverlay
import ua.zbirka.app.ui.navigation.ShareIntakeParser
import ua.zbirka.app.ui.navigation.SharedIntakePayload
import ua.zbirka.app.ui.navigation.ZbirkaBackStack
import ua.zbirka.app.ui.navigation.ZbirkaRoute
import ua.zbirka.app.ui.components.NonRecipeErrorOverlay
import ua.zbirka.app.ui.screens.AiCookingChatScreen
import ua.zbirka.app.ui.screens.ThinkingWordPicker
import ua.zbirka.app.ui.screens.CookModeScreen
import ua.zbirka.app.ui.screens.EngineeringMenuScreen
import ua.zbirka.app.ui.screens.HomeSegment
import ua.zbirka.app.ui.screens.ManualRecipeEditorScreen
import ua.zbirka.app.ui.screens.MenuDetailScreen
import ua.zbirka.app.ui.screens.MenuEditorScreen
import ua.zbirka.app.ui.screens.MenusListScreen
import ua.zbirka.app.ui.screens.RecipeDetailScreen
import ua.zbirka.app.ui.screens.RecipesHomeScreen
import ua.zbirka.app.ui.screens.RecipesHomeUiState
import ua.zbirka.app.ui.screens.ReviewGateScreen
import ua.zbirka.app.ui.screens.SettingsScreen
import ua.zbirka.app.ui.screens.ShoppingListScreen
import ua.zbirka.app.ui.theme.ZbirkaAccent
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import java.io.File
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private val appContainer by lazy { ZbirkaAppContainer(applicationContext) }
    private val pendingSharePayload = MutableStateFlow<SharedIntakePayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppEventLogger.installCrashHandler(applicationContext)
        AppUpdateInstaller.cleanupCachedApks(applicationContext)
        AppEventLogger.log("APP", "Zbirka launched (v${BuildConfig.VERSION_NAME})")
        runCatching { handleIncomingShareIntent(intent) }
            .onFailure { AppEventLogger.logException("SHARE", "Failed to parse launch intent", it) }

        setContent {
            ZbirkaAppRoot(
                container = appContainer,
                pendingShareFlow = pendingSharePayload,
                onConsumeShare = { pendingSharePayload.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingShareIntent(intent, isNewIntent = true)
    }

    private fun handleIncomingShareIntent(intent: Intent?, isNewIntent: Boolean = false) {
        if (intent == null) return
        // Never re-trigger share imports when relaunched from Android Recents history
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) {
            return
        }
        val action = intent.action
        val type = intent.type.orEmpty()
        var parsedPayload: SharedIntakePayload? = null
        var fingerprint: String? = null
        if (action == Intent.ACTION_SEND) {
            when {
                type.startsWith("text/") -> {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                    parsedPayload = ShareIntakeParser.parseTextOrUrl(sharedText)
                    fingerprint = "SEND|text|${sharedText?.trim().orEmpty()}"
                }
                type.startsWith("image/") -> {
                    val uri = intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM)
                    if (uri != null) {
                        parsedPayload = SharedIntakePayload.Images(listOf(uri.toString()))
                        fingerprint = "SEND|image|$uri"
                    }
                }
                type.startsWith("video/") -> {
                    val uri = intent.getParcelableExtraCompat<Uri>(Intent.EXTRA_STREAM)
                    if (uri != null) {
                        parsedPayload = SharedIntakePayload.Video(uri.toString())
                        fingerprint = "SEND|video|$uri"
                    }
                }
            }
        } else if (action == Intent.ACTION_SEND_MULTIPLE && type.startsWith("image/")) {
            val uris = intent.getParcelableArrayListExtraCompat<Uri>(Intent.EXTRA_STREAM).orEmpty()
            if (uris.isNotEmpty()) {
                val limited = uris.take(GeminiAiImportClient.MAX_PHOTOS).map { it.toString() }
                parsedPayload = SharedIntakePayload.Images(limited)
                fingerprint = "SEND_MULTI|image|${limited.joinToString(",")}"
            }
        }
        if (parsedPayload != null && fingerprint != null) {
            val prefs = getSharedPreferences("zbirka_share_dedup", Context.MODE_PRIVATE)
            val lastFingerprint = prefs.getString("last_share_fingerprint", null)
            // Always clear consumed intent extras immediately
            intent.action = Intent.ACTION_MAIN
            intent.removeExtra(Intent.EXTRA_TEXT)
            intent.removeExtra(Intent.EXTRA_STREAM)
            setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN))

            if (!isNewIntent && fingerprint == lastFingerprint) {
                AppEventLogger.log("SHARE", "Ignored already-processed share intent on relaunch")
                return
            }
            prefs.edit().putString("last_share_fingerprint", fingerprint).apply()
            pendingSharePayload.value = parsedPayload
        }
    }

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> Intent.getParcelableExtraCompat(name: String): T? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(name, T::class.java)
        } else {
            getParcelableExtra(name) as? T
        }

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> Intent.getParcelableArrayListExtraCompat(name: String): ArrayList<T>? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableArrayListExtra(name, T::class.java)
        } else {
            getParcelableArrayListExtra(name)
        }
}

private enum class AiImportKind {
    LINK,
    VIDEO,
    PHOTO,
    TEXT,
}

@Composable
private fun ZbirkaAppRoot(
    container: ZbirkaAppContainer,
    pendingShareFlow: MutableStateFlow<SharedIntakePayload?>,
    onConsumeShare: () -> Unit,
) {
    val baseContext = LocalContext.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
        ?: (baseContext as? ActivityResultRegistryOwner)
    val onBackPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current
        ?: (baseContext as? OnBackPressedDispatcherOwner)
    val safeExceptionHandler = remember {
        CoroutineExceptionHandler { _, throwable ->
            AppEventLogger.logException("COROUTINE", "Unhandled UI coroutine error", throwable)
        }
    }
    val scope = rememberCoroutineScope { safeExceptionHandler }

    val persistedSettings by container.settingsRepository
        .observeSettings()
        .collectAsStateWithLifecycle(initialValue = null)
    val settings = persistedSettings ?: AppSettings()

    // In-place localized context prevents Activity recreation, black flashes, and theme resets.
    val localizedContext = remember(baseContext, settings.language) {
        buildLocalizedContext(baseContext, settings.language)
    }
    val activeLanguageTag = remember(settings.language) {
        ua.zbirka.app.domain.policy.LocaleFallbackPolicy.resolveEffectiveLanguageTag(
            appLocale = settings.language,
            systemLanguageTag = Locale.getDefault().toLanguageTag(),
        )
    }

    val allRecipes by container.recipeRepository
        .observeRecipes()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var loggedInitialLibrary by remember { mutableStateOf(false) }
    LaunchedEffect(allRecipes) {
        if (allRecipes.isNotEmpty() && !loggedInitialLibrary) {
            loggedInitialLibrary = true
            val counts = allRecipes.take(12).joinToString(",") { "${it.allIngredients.size}" }
            AppEventLogger.log(
                "RECIPE",
                "Loaded library: count=${allRecipes.size}, ingredients=[$counts]",
            )
        }
    }
    val allTags by container.recipeRepository
        .observeAllTags()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val allMenus by container.menuRepository
        .observeMenus()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeMenuDraft by container.menuDraftStore
        .observeMenuDraft()
        .collectAsStateWithLifecycle(initialValue = null)
    val customLists by container.customListRepository
        .observeCustomLists()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val globalShoppingItems by container.shoppingRepository
        .observeShoppingItems(ShoppingScope.RECIPE, "global")
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val latestDraft by container.draftRepository
        .observeLatestDraft()
        .collectAsStateWithLifecycle(initialValue = null)
    val allDrafts by container.draftRepository
        .observeDrafts()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val activeTimers by CookTimerStore.timers.collectAsStateWithLifecycle()
    val incomingShare by pendingShareFlow.collectAsStateWithLifecycle()

    var backStack by remember { mutableStateOf(ZbirkaBackStack()) }
    var activeSegment by remember { mutableStateOf(HomeSegment.RECIPES) }
    var filter by remember { mutableStateOf(RecipeFilter()) }
    var selectedCustomListId by remember { mutableStateOf<CustomListId?>(null) }
    var quickPreviewRecipe by remember { mutableStateOf<Recipe?>(null) }
    var lastQuickPreviewRecipe by remember { mutableStateOf<Recipe?>(null) }
    if (quickPreviewRecipe != null) {
        lastQuickPreviewRecipe = quickPreviewRecipe
    }
    val recipesGridState = rememberLazyGridState()
    val recipesListState = rememberLazyListState()
    var dailyRecipe by remember { mutableStateOf<Recipe?>(null) }
    var deletedRecipeForUndo by remember { mutableStateOf<Recipe?>(null) }
    var deletedDraftForUndo by remember { mutableStateOf<RecipeDraft?>(null) }
    var deletedMenuForUndo by remember { mutableStateOf<Menu?>(null) }
    var showAddRecipeSheet by remember { mutableStateOf(false) }
    var showPasteTextAiDialog by remember { mutableStateOf(false) }
    var showAiActionSheet by remember { mutableStateOf(false) }
    var showLinkImportDialog by remember { mutableStateOf(false) }
    var aiMenuAnchor by remember { mutableStateOf(AiMenuAnchor.BOTTOM_END) }
    var showCustomListsSheet by remember { mutableStateOf(false) }
    var editingCustomListId by remember { mutableStateOf<CustomListId?>(null) }

    // Auto-dismiss "Recipe deleted / Undo" banner after 4.5 seconds
    LaunchedEffect(deletedRecipeForUndo) {
        if (deletedRecipeForUndo != null) {
            delay(4_500L)
            deletedRecipeForUndo = null
        }
    }
    LaunchedEffect(deletedDraftForUndo) {
        if (deletedDraftForUndo != null) {
            delay(4_500L)
            deletedDraftForUndo = null
        }
    }
    LaunchedEffect(deletedMenuForUndo) {
        if (deletedMenuForUndo != null) {
            delay(4_500L)
            deletedMenuForUndo = null
        }
    }
    var assignListsRecipeId by remember { mutableStateOf<RecipeId?>(null) }

    // Create / AI import transient state
    var isProcessingAi by remember { mutableStateOf(false) }
    var activeAiImportKind by remember { mutableStateOf(AiImportKind.LINK) }
    var savedConfirmationTitle by remember { mutableStateOf<String?>(null) }
    var pendingDuplicateDraft by remember { mutableStateOf<Pair<RecipeDraft, DuplicateRecipeMatch>?>(null) }
    var pendingMediaCaptionImport by remember { mutableStateOf<Pair<Boolean, List<Uri>>?>(null) }
    var activeMediaImportKey by remember { mutableStateOf<String?>(null) }
    var aiErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(savedConfirmationTitle) {
        if (savedConfirmationTitle != null) {
            delay(2_600L)
            savedConfirmationTitle = null
        }
    }

    var failedImportExtractedText by remember { mutableStateOf<String?>(null) }
    var failedImportSourceUrl by remember { mutableStateOf<String?>(null) }
    var captionPreviewText by remember { mutableStateOf<String?>(null) }
    var captionPreviewUrl by remember { mutableStateOf<String?>(null) }
    var captionPreviewImageUrl by remember { mutableStateOf<String?>(null) }
    var linkRestrictedFallbackUrl by remember { mutableStateOf<String?>(null) }
    var lastFailedInput by remember { mutableStateOf<(() -> Unit)?>(null) }
    var editorCoverImagePath by remember { mutableStateOf<String?>(null) }
    var coverExplicitlyRemoved by remember { mutableStateOf(false) }

    fun clearPendingImportState() {
        isProcessingAi = false
        aiErrorMessage = null
        failedImportExtractedText = null
        failedImportSourceUrl = null
        captionPreviewText = null
        captionPreviewUrl = null
        captionPreviewImageUrl = null
        linkRestrictedFallbackUrl = null
        showLinkImportDialog = false
    }
    var apiKeyRevision by remember { mutableStateOf(0) }
    val configuredProviders = remember(apiKeyRevision) {
        ua.zbirka.app.domain.model.AiProvider.entries.filter { p ->
            runCatching { container.secretStore.hasApiKey(p) }.getOrDefault(false)
        }.toSet()
    }
    val maskedKeysByProvider = remember(apiKeyRevision) {
        buildMap {
            ua.zbirka.app.domain.model.AiProvider.entries.forEach { p ->
                runCatching { container.secretStore.readMaskedApiKeyHint(p) }.getOrNull()?.let { hint ->
                    put(p, hint)
                }
            }
        }
    }
    val hasApiKey = settings.aiProvider in configuredProviders
    val maskedApiKeyHint = maskedKeysByProvider[settings.aiProvider]
    val activeFallbacks = remember(settings.aiFallbackModels, settings.aiProvider) {
        settings.aiFallbackModels.ifEmpty {
            if (settings.aiProvider == ua.zbirka.app.domain.model.AiProvider.GEMINI) {
                AiModelConfig.getFallbackModels()
            } else {
                settings.aiProvider.defaultFallbackModels
            }
        }
    }
    var splashState by remember { mutableStateOf(SplashLaunchState()) }
    var availableUpdateRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var apkDownloadState by remember { mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle) }
    var activeDownloadJob by remember { mutableStateOf<Job?>(null) }
    var showHomeApiKeyDialog by remember { mutableStateOf(false) }
    var homeAiImportedToast by remember { mutableStateOf<String?>(null) }
    val homeImportAiConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                baseContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull().orEmpty()
            AiModelConfig.parseFullOrLegacyConfigJson(raw).onSuccess { fullBundle ->
                val activeProv = fullBundle.resolvedActiveProvider()
                val restoredProfiles = settings.aiProviderProfiles.toMutableMap()
                fullBundle.providers.forEach { entry ->
                    val prov = entry.resolvedProvider() ?: return@forEach
                    val validKey = entry.resolvedValidApiKey()
                    if (!validKey.isNullOrBlank()) {
                        container.secretStore.saveApiKey(prov, validKey)
                    }
                    val safePrimary = AiModelConfig.sanitizeModelName(entry.primaryModel, prov)
                    val safeFallbacks = entry.fallbackModels
                        .map { AiModelConfig.sanitizeModelName(it, prov) }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .ifEmpty { prov.defaultFallbackModels }
                    restoredProfiles[prov] = ua.zbirka.app.domain.model.AiProviderProfile(
                        primaryModel = safePrimary,
                        fallbackModels = safeFallbacks,
                        customBaseUrl = entry.customBaseUrl.orEmpty().trim(),
                        isVerified = restoredProfiles[prov]?.isVerified ?: false,
                    )
                }
                val activeProfile = restoredProfiles[activeProv] ?: settings.profileFor(activeProv)
                AiModelConfig.setFallbackModels(activeProfile.fallbackModels, activeProv)
                AiModelConfig.clearSessionWorkingModel()
                scope.launch {
                    container.settingsRepository.updateSettings { current ->
                        current.copy(
                            aiProvider = activeProv,
                            aiModelName = activeProfile.primaryModel,
                            aiFallbackModels = activeProfile.fallbackModels,
                            aiCustomBaseUrl = activeProfile.customBaseUrl,
                            aiProviderProfiles = restoredProfiles,
                            alwaysShowReview = fullBundle.alwaysShowReview ?: current.alwaysShowReview,
                        )
                    }
                }
                apiKeyRevision += 1
                homeAiImportedToast = localizedContext.getString(R.string.home_gemini_onboarding_imported_toast)
                AppEventLogger.log("AI_CONFIG", "Imported AI keys from Home onboarding card (active=${activeProv.id})")
            }.onFailure { err ->
                homeAiImportedToast = localizedContext.getString(R.string.settings_ai_config_import_failed)
                AppEventLogger.log("AI_CONFIG", "Home AI config import failed: ${err.message}")
            }
        }
    }
    LaunchedEffect(homeAiImportedToast) {
        if (homeAiImportedToast != null) {
            delay(3_200L)
            homeAiImportedToast = null
        }
    }

    fun startInAppUpdate(release: AppReleaseInfo) {
        val apkUrl = release.downloadUrl
        if (apkUrl.isNullOrBlank()) {
            availableUpdateRelease = null
            apkDownloadState = ApkDownloadState.Idle
            runCatching {
                baseContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl)))
            }
            return
        }
        if (!AppUpdateInstaller.canInstallPackages(baseContext)) {
            apkDownloadState = ApkDownloadState.NeedsInstallPermission
            return
        }
        activeDownloadJob?.cancel()
        apkDownloadState = ApkDownloadState.Downloading(progressPercent = 0, downloadedBytes = 0L, totalBytes = -1L)
        activeDownloadJob = scope.launch {
            val result = AppUpdateInstaller.downloadApk(
                context = baseContext,
                downloadUrl = apkUrl,
                versionName = release.versionName,
                onProgress = { percent, downloaded, total ->
                    apkDownloadState = ApkDownloadState.Downloading(percent, downloaded, total)
                },
            )
            result.onSuccess { apkFile ->
                AppUpdateInstaller.launchSystemInstaller(baseContext, apkFile)
                    .onSuccess {
                        availableUpdateRelease = null
                        apkDownloadState = ApkDownloadState.Idle
                    }
                    .onFailure { err ->
                        apkDownloadState = ApkDownloadState.Error(err.message ?: "Install failed")
                    }
            }.onFailure { err ->
                if (err is CancellationException) {
                    apkDownloadState = ApkDownloadState.Idle
                } else {
                    apkDownloadState = ApkDownloadState.Error(err.message ?: "Download failed")
                }
            }
        }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val pending = availableUpdateRelease
        if (pending != null && AppUpdateInstaller.canInstallPackages(baseContext)) {
            startInAppUpdate(pending)
        }
    }

    LaunchedEffect(persistedSettings) {
        if (persistedSettings != null) {
            splashState = splashState.markDataReady()
        }
    }
    LaunchedEffect(Unit) {
        delay(ZbirkaMotion.SPLASH_MIN_HOLD_MS)
        splashState = splashState.markMinHoldComplete()
    }
    // Silent background GitHub Releases update check on app launch
    LaunchedEffect(Unit) {
        runCatching {
            when (val result = container.checkForAppUpdateUseCase(BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    AppEventLogger.log("UPDATE", "New release available: ${result.release.tagName}")
                    availableUpdateRelease = result.release
                }
                else -> Unit
            }
        }
    }

    var showNonRecipeError by remember { mutableStateOf(false) }
    var nonRecipePhraseIndex by remember { mutableStateOf(-1) }

    fun handleImportFailure(err: Throwable) {
        val isNotRecipe = err is NotARecipeException || err.cause is NotARecipeException
        if (isNotRecipe) {
            nonRecipePhraseIndex = ThinkingWordPicker.pickNextIndex(
                poolSize = 12,
                previousIndex = nonRecipePhraseIndex,
            )
            showNonRecipeError = true
        } else {
            aiErrorMessage = ImportErrorMapper.toUserMessage(localizedContext, err)
        }
    }

    fun copyUriToTempFile(uri: Uri, prefix: String, extension: String): File? = runCatching {
        val outFile = File(baseContext.cacheDir, "${prefix}_${UUID.randomUUID()}.$extension")
        baseContext.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        outFile
    }.getOrNull()

    fun runAiImport(
        input: AiImportInput,
        retryAction: () -> Unit,
        imageUrl: String? = null,
        existingRecipeId: RecipeId? = null,
    ) {
        lastFailedInput = retryAction
        val extractedTextForFallback = (input as? AiImportInput.RawText)?.text
        val sourceUrlForFallback = when (input) {
            is AiImportInput.RawText -> input.sourceUrl
            is AiImportInput.Url -> input.url
            else -> null
        }
        if (!container.networkChecker.isOnline()) {
            AppEventLogger.log("AI", "Aborted ${input::class.simpleName} import: device is offline")
            failedImportExtractedText = extractedTextForFallback
            failedImportSourceUrl = sourceUrlForFallback
            aiErrorMessage = localizedContext.getString(R.string.import_error_offline)
            return
        }
        scope.launch {
            activeAiImportKind = when (input) {
                is AiImportInput.VideoPath -> AiImportKind.VIDEO
                is AiImportInput.PhotoPaths -> AiImportKind.PHOTO
                is AiImportInput.Url -> AiImportKind.LINK
                is AiImportInput.RawText -> if (input.sourceUrl != null) AiImportKind.LINK else AiImportKind.TEXT
            }
            isProcessingAi = true
            aiErrorMessage = null
            failedImportExtractedText = null
            failedImportSourceUrl = null
            val textLen = extractedTextForFallback?.length ?: 0
            AppEventLogger.log(
                "AI",
                "Starting AI import (${input::class.simpleName}, model=${settings.aiModelName}, chars=$textLen)",
            )
            try {
                val result = container.aiImportRepository.importRecipe(input)
                val downloadedCover = if (result.isSuccess) {
                    val direct = if (!imageUrl.isNullOrBlank()) {
                        container.webRecipeExtractor.downloadCoverImage(imageUrl, container.mediaStorage)
                    } else {
                        null
                    }
                    direct ?: result.getOrNull()?.draft?.let { draft ->
                        if (draft.coverImagePath == null && draft.title.isNotBlank()) {
                            container.webRecipeExtractor.fetchFallbackCoverImage(
                                recipeTitle = draft.title,
                                languageTag = activeLanguageTag,
                                mediaStorage = container.mediaStorage,
                            )
                        } else {
                            null
                        }
                    }
                } else {
                    null
                }
                isProcessingAi = false
                result.onSuccess { reviewDraft ->
                    val finalReview = if (downloadedCover != null && reviewDraft.draft.coverImagePath == null) {
                        reviewDraft.copy(draft = reviewDraft.draft.copy(coverImagePath = downloadedCover))
                    } else {
                        reviewDraft
                    }
                    AppEventLogger.log(
                        "AI",
                        "AI import ready: '${finalReview.draft.title}' (${finalReview.extractedIngredientCount} ingredients, ${finalReview.extractedStepCount} steps)",
                    )
                    backStack = backStack.push(
                        ZbirkaRoute.ReviewGate(
                            reviewDraft = finalReview,
                            existingRecipeId = existingRecipeId,
                        ),
                    )
                }.onFailure { err ->
                    AppEventLogger.logException(
                        "AI",
                        "AI import failed (${input::class.simpleName}, model=${settings.aiModelName}, chars=$textLen)",
                        err,
                    )
                    failedImportExtractedText = extractedTextForFallback
                    failedImportSourceUrl = sourceUrlForFallback
                    handleImportFailure(err)
                }
            } catch (ce: CancellationException) {
                isProcessingAi = false
                AppEventLogger.log("AI", "AI import cancelled (${input::class.simpleName})")
                throw ce
            } catch (t: Throwable) {
                isProcessingAi = false
                AppEventLogger.logException(
                    "AI",
                    "Unexpected AI import error (model=${settings.aiModelName}, chars=$textLen)",
                    t,
                )
                failedImportExtractedText = extractedTextForFallback
                failedImportSourceUrl = sourceUrlForFallback
                handleImportFailure(t)
            }
        }
    }

    fun processLinkOrTextInput(rawInput: String) {
        val parsed = ShareIntakeParser.parseTextOrUrl(rawInput)
        if (parsed == null) {
            AppEventLogger.log("LINK", "Ignored empty link/text input")
            return
        }
        if (!container.networkChecker.isOnline()) {
            AppEventLogger.log("LINK", "Aborted import: device is offline")
            lastFailedInput = { processLinkOrTextInput(rawInput) }
            aiErrorMessage = localizedContext.getString(R.string.offline_ai_unavailable)
            return
        }
        when (parsed) {
            is SharedIntakePayload.Url -> {
                val safeUrl = LinkImportDiagnostics.sanitizeUrlForLog(parsed.url)
                val sourceKind = LinkImportDiagnostics.detectSourceKind(parsed.url)
                lastFailedInput = { processLinkOrTextInput(rawInput) }
                scope.launch {
                    isProcessingAi = true
                    aiErrorMessage = null
                    linkRestrictedFallbackUrl = null
                    try {
                        val extracted = container.webRecipeExtractor.fetchAndExtract(parsed.url)
                        extracted.onSuccess { res ->
                            when (res) {
                                is WebExtractionResult.StructuredDraft -> {
                                    val coverPath = res.imageUrl?.let {
                                        container.webRecipeExtractor.downloadCoverImage(it, container.mediaStorage)
                                    }
                                    isProcessingAi = false
                                    val draftWithCover = if (coverPath != null) {
                                        res.draft.copy(coverImagePath = coverPath)
                                    } else {
                                        res.draft
                                    }
                                    backStack = backStack.push(
                                        ZbirkaRoute.ReviewGate(
                                            ReviewDraft(
                                                draft = draftWithCover,
                                                conflicts = emptyList(),
                                                sourceSummary = res.sourceTitle ?: parsed.url,
                                            ),
                                        ),
                                    )
                                }
                                is WebExtractionResult.CaptionPreview -> {
                                    isProcessingAi = false
                                    val isRestricted = LinkImportDiagnostics.isRestrictedOrEmptyExtraction(
                                        res.extractedText,
                                        parsed.url,
                                    )
                                    val isTooSparseForBlog = res.extractedText.trim().length < 120
                                    if (isRestricted || isTooSparseForBlog) {
                                        AppEventLogger.log(
                                            "LINK",
                                            "$sourceKind blocked/restricted or insufficient page text (${res.extractedText.length} chars, $safeUrl) — showing manual paste fallback",
                                        )
                                        linkRestrictedFallbackUrl = parsed.url
                                    } else {
                                        AppEventLogger.log(
                                            "LINK",
                                            "$sourceKind extracted ${res.extractedText.length} chars — sending directly to AI parser",
                                        )
                                        runAiImport(
                                            input = AiImportInput.RawText(res.extractedText, sourceUrl = parsed.url),
                                            retryAction = { processLinkOrTextInput(rawInput) },
                                            imageUrl = res.imageUrl,
                                        )
                                    }
                                }
                            }
                        }.onFailure { err ->
                            isProcessingAi = false
                            AppEventLogger.logException("LINK", "$sourceKind import failed ($safeUrl)", err)
                            linkRestrictedFallbackUrl = parsed.url
                        }
                    } catch (ce: CancellationException) {
                        isProcessingAi = false
                        AppEventLogger.log("LINK", "$sourceKind import cancelled ($safeUrl)")
                        throw ce
                    } catch (t: Throwable) {
                        isProcessingAi = false
                        AppEventLogger.logException("LINK", "Unexpected error importing $safeUrl", t)
                        linkRestrictedFallbackUrl = parsed.url
                    }
                }
            }
            is SharedIntakePayload.Text -> {
                AppEventLogger.log("LINK", "Starting raw text recipe import (${parsed.text.length} chars)")
                runAiImport(
                    input = AiImportInput.RawText(parsed.text),
                    retryAction = { processLinkOrTextInput(rawInput) },
                )
            }
            else -> Unit
        }
    }

    suspend fun <T> runAcrossConfiguredProviders(
        preferFastText: Boolean = false,
        block: suspend (
            provider: ua.zbirka.app.domain.model.AiProvider,
            apiKey: String,
            primaryModel: String,
            fallbackModels: List<String>,
            customBaseUrl: String,
        ) -> Result<T>,
    ): Result<T> {
        val providerChain = AiModelConfig.buildProviderFallbackChain(
            activeProvider = settings.aiProvider,
            configuredProviders = configuredProviders,
            preferFastText = preferFastText,
        )
        if (providerChain.isEmpty()) {
            return Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
        }
        var lastErr: Throwable = IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing))
        for ((idx, prov) in providerChain.withIndex()) {
            val key = container.secretStore.readApiKey(prov) ?: continue
            val isPrimary = prov == settings.aiProvider
            val profile = settings.profileFor(prov)
            val model = AiModelConfig.sanitizeModelName(
                if (isPrimary) settings.aiModelName else profile.primaryModel,
                prov,
            )
            val fallbacks = (if (isPrimary) activeFallbacks else profile.fallbackModels)
                .ifEmpty { prov.defaultFallbackModels }
            val baseUrl = if (isPrimary) settings.aiCustomBaseUrl else profile.customBaseUrl
            if (idx > 0) {
                AppEventLogger.log("AI", "Cross-provider fallback -> switching to ${prov.id}/$model")
            }
            val res = block(prov, key, model, fallbacks, baseUrl)
            if (res.isSuccess) return res
            val err = res.exceptionOrNull()!!
            lastErr = err
            if (err is ua.zbirka.app.domain.model.NotARecipeException) return Result.failure(err)
            if (idx < providerChain.lastIndex) {
                AppEventLogger.log("AI", "Provider ${prov.id}/$model failed (${err.message}); falling back to ${providerChain[idx + 1].id}")
            }
        }
        return Result.failure(lastErr)
    }

    fun processPhotoUris(
        uris: List<Uri>,
        captionHint: String? = null,
        pinnedCoverIndex: Int? = null,
    ) {
        if (uris.isEmpty()) return
        val limitedUris = uris.take(GeminiAiImportClient.MAX_PHOTOS)
        lastFailedInput = { processPhotoUris(limitedUris, captionHint, pinnedCoverIndex) }
        if (!container.networkChecker.isOnline()) {
            aiErrorMessage = localizedContext.getString(R.string.offline_ai_unavailable)
            return
        }
        scope.launch {
            activeAiImportKind = AiImportKind.PHOTO
            isProcessingAi = true
            aiErrorMessage = null
            if (configuredProviders.isEmpty()) {
                isProcessingAi = false
                aiErrorMessage = localizedContext.getString(R.string.settings_ai_key_missing)
                return@launch
            }
            val tempFiles = limitedUris
                .mapNotNull { copyUriToTempFile(it, "ai_photo", "jpg") }
            val photoSummary = localizedContext.getString(R.string.import_photos_summary, tempFiles.size)
            val effectivePrompt = captionHint?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { "USER CAPTION (TOP PRIORITY):\n$it\n\nExtract ONE unified recipe combining this caption with all attached photos/screenshots." }
                ?: "Extract ONE unified recipe from all attached photos/screenshots, stitching ingredients and steps cleanly."
            val result = runAcrossConfiguredProviders(preferFastText = false) { prov, key, model, fallbacks, baseUrl ->
                container.geminiAiImportClient.generateStructuredRecipe(
                    apiKey = key,
                    modelName = model,
                    sourceType = SourceType.PHOTO,
                    promptText = effectivePrompt,
                    targetLanguageTag = activeLanguageTag,
                    imageFiles = tempFiles,
                    sourceSummary = photoSummary,
                    provider = prov,
                    customBaseUrl = baseUrl,
                    fallbackModels = fallbacks,
                )
            }
            isProcessingAi = false
            result.onSuccess { parsed ->
                if (parsed.isDetectedMenu && parsed.detectedMenuPlan != null) {
                    backStack = backStack.push(
                        ZbirkaRoute.MenuEditor(menuId = null, initialAiPlan = parsed.detectedMenuPlan),
                    )
                } else {
                    val primaryUriIdx = pinnedCoverIndex?.takeIf { it in limitedUris.indices } ?: 0
                    val primaryUri = limitedUris[primaryUriIdx]
                    val uncroppedPrimary = container.mediaStorage.importAndProcessImage(
                        sourceUri = primaryUri,
                        cropBox = null,
                    ).getOrNull()
                    val aiCroppedPrimary = if (pinnedCoverIndex == null && parsed.cropBox != null) {
                        container.mediaStorage.importAndProcessImage(
                            sourceUri = primaryUri,
                            cropBox = parsed.cropBox,
                        ).getOrNull()
                    } else {
                        null
                    }
                    val coverPath = uncroppedPrimary ?: aiCroppedPrimary
                    val candidateCovers = buildList {
                        uncroppedPrimary?.let { add(it) }
                        aiCroppedPrimary?.let { add(it) }
                        limitedUris.forEachIndexed { idx, extraUri ->
                            if (idx != primaryUriIdx) {
                                container.mediaStorage.importAndProcessImage(
                                    sourceUri = extraUri,
                                    cropBox = null,
                                ).getOrNull()?.let { add(it) }
                            }
                        }
                    }.distinct()
                    val updatedReview = parsed.reviewDraft.copy(
                        draft = parsed.reviewDraft.draft.copy(coverImagePath = coverPath),
                    )
                    container.draftRepository.saveDraft(updatedReview.draft)
                    backStack = backStack.push(
                        ZbirkaRoute.ReviewGate(
                            reviewDraft = updatedReview,
                            candidateCoverPaths = candidateCovers,
                        ),
                    )
                }
            }.onFailure { err ->
                AppEventLogger.logException("AI", "Photo import failed (model=${settings.aiModelName})", err)
                handleImportFailure(err)
            }
            tempFiles.forEach { it.delete() }
        }
    }

    fun processVideoUri(uri: Uri, captionHint: String? = null) {
        val importKey = "video:${uri}|${captionHint.orEmpty().trim()}"
        if (isProcessingAi && activeMediaImportKey == importKey) {
            AppEventLogger.log("LINK", "Ignored duplicate video import trigger for same URI")
            return
        }
        lastFailedInput = { processVideoUri(uri, captionHint) }
        AppEventLogger.log("LINK", "Start Video import from local URI (hasCaption=${!captionHint.isNullOrBlank()})")
        if (!container.networkChecker.isOnline()) {
            AppEventLogger.log("LINK", "Aborted Video import: device is offline")
            aiErrorMessage = localizedContext.getString(R.string.offline_ai_unavailable)
            return
        }
        scope.launch {
            activeMediaImportKey = importKey
            activeAiImportKind = AiImportKind.VIDEO
            isProcessingAi = true
            aiErrorMessage = null
            var tempFile: File? = null
            try {
                tempFile = copyUriToTempFile(uri, "ai_video", "mp4")
                if (tempFile == null) {
                    isProcessingAi = false
                    AppEventLogger.log("LINK", "Video import failed: unable to read selected video stream")
                    aiErrorMessage = localizedContext.getString(R.string.import_error_dialog_title)
                    return@launch
                }
                val sizeKb = (tempFile.length() / 1024L).coerceAtLeast(1L)
                AppEventLogger.log("LINK", "Video copied for AI analysis (${sizeKb} KB)")
                val candidateFrames = container.mediaStorage.extractVideoCandidateFrames(tempFile, maxFrames = 7)
                val extractedCoverPath = candidateFrames.lastOrNull()
                    ?: container.mediaStorage.extractVideoCoverFrame(tempFile).getOrNull()
                if (candidateFrames.isNotEmpty()) {
                    AppEventLogger.log("MEDIA", "Extracted ${candidateFrames.size} candidate cover frames from video")
                }
                val absoluteFallbackFrames = candidateFrames.mapNotNull { relPath ->
                    File(baseContext.filesDir, relPath.trim().removePrefix("/"))
                        .takeIf { it.exists() }
                        ?.absolutePath
                }
                val result = container.aiImportRepository.importRecipe(
                    AiImportInput.VideoPath(
                        videoPath = tempFile.absolutePath,
                        captionHint = captionHint?.trim()?.takeIf { it.isNotEmpty() },
                        fallbackFramePaths = absoluteFallbackFrames,
                    ),
                )
                isProcessingAi = false
                result.onSuccess { reviewDraft ->
                    val enrichedReview = if (reviewDraft.draft.coverImagePath == null && extractedCoverPath != null) {
                        reviewDraft.copy(draft = reviewDraft.draft.copy(coverImagePath = extractedCoverPath))
                    } else {
                        reviewDraft
                    }
                    // Auto-save imported recipe draft immediately so Back navigation never loses it
                    container.draftRepository.saveDraft(enrichedReview.draft)
                    AppEventLogger.log(
                        "LINK",
                        "Video import parsed '${enrichedReview.draft.title}' (${enrichedReview.extractedIngredientCount} ingredients, ${enrichedReview.extractedStepCount} steps)",
                    )
                    backStack = backStack.push(
                        ZbirkaRoute.ReviewGate(
                            reviewDraft = enrichedReview,
                            candidateCoverPaths = candidateFrames,
                        ),
                    )
                }.onFailure { err ->
                    AppEventLogger.logException("LINK", "Video import failed (model=${settings.aiModelName})", err)
                    handleImportFailure(err)
                }
            } catch (ce: CancellationException) {
                isProcessingAi = false
                AppEventLogger.log("LINK", "Video import cancelled")
                throw ce
            } catch (t: Throwable) {
                isProcessingAi = false
                AppEventLogger.logException("LINK", "Unexpected error during video import", t)
                handleImportFailure(t)
            } finally {
                activeMediaImportKey = null
                tempFile?.delete()
            }
        }
    }

    fun processVoiceTranscript(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return
        lastFailedInput = { processVoiceTranscript(clean) }
        if (!container.networkChecker.isOnline()) {
            aiErrorMessage = localizedContext.getString(R.string.offline_ai_unavailable)
            return
        }
        scope.launch {
            activeAiImportKind = AiImportKind.TEXT
            isProcessingAi = true
            aiErrorMessage = null
            val apiKey = container.secretStore.readApiKey(settings.aiProvider)
            if (apiKey == null) {
                isProcessingAi = false
                aiErrorMessage = localizedContext.getString(R.string.settings_ai_key_missing)
                return@launch
            }
            val result = container.geminiAiImportClient.generateStructuredRecipe(
                apiKey = apiKey,
                modelName = settings.aiModelName,
                sourceType = SourceType.VOICE,
                promptText = clean,
                targetLanguageTag = activeLanguageTag,
                sourceSummary = localizedContext.getString(R.string.create_tile_voice),
                provider = settings.aiProvider,
                customBaseUrl = settings.aiCustomBaseUrl,
                fallbackModels = activeFallbacks,
            )
            isProcessingAi = false
            result.onSuccess { parsed ->
                if (parsed.isDetectedMenu && parsed.detectedMenuPlan != null) {
                    backStack = backStack.push(
                        ZbirkaRoute.MenuEditor(menuId = null, initialAiPlan = parsed.detectedMenuPlan),
                    )
                } else {
                    backStack = backStack.push(ZbirkaRoute.ReviewGate(parsed.reviewDraft))
                }
            }.onFailure { err ->
                AppEventLogger.logException("AI", "Voice import failed (model=${settings.aiModelName})", err)
                failedImportExtractedText = clean
                failedImportSourceUrl = null
                handleImportFailure(err)
            }
        }
    }

    val voiceSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val spoken = activityResult.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrEmpty()) {
                processVoiceTranscript(spoken)
            }
        }
    }

    val photoImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val current = pendingMediaCaptionImport
            if (current != null && !current.first) {
                val merged = (current.second + uris).distinct().take(GeminiAiImportClient.MAX_PHOTOS)
                pendingMediaCaptionImport = false to merged
            } else {
                pendingMediaCaptionImport = false to uris.take(GeminiAiImportClient.MAX_PHOTOS)
            }
        }
    }

    val videoImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) pendingMediaCaptionImport = true to listOf(uri)
    }

    var pendingCameraPhotoUri by remember { mutableStateOf<Uri?>(null) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val capturedUri = pendingCameraPhotoUri
        pendingCameraPhotoUri = null
        if (success && capturedUri != null) {
            pendingMediaCaptionImport = false to listOf(capturedUri)
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val cameraDir = File(baseContext.cacheDir, "camera").apply { mkdirs() }
            val photoFile = File(cameraDir, "recipe_capture_${System.currentTimeMillis()}.jpg")
            val contentUri = FileProvider.getUriForFile(
                baseContext,
                "${baseContext.packageName}.fileprovider",
                photoFile,
            )
            pendingCameraPhotoUri = contentUri
            takePictureLauncher.launch(contentUri)
        }.onFailure { err ->
            pendingCameraPhotoUri = null
            AppEventLogger.logException("MEDIA", "Camera capture failed to launch", err)
            aiErrorMessage = localizedContext.getString(R.string.camera_permission_denied)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            aiErrorMessage = localizedContext.getString(R.string.camera_permission_denied)
        }
    }

    val visualMediaImportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = GeminiAiImportClient.MAX_PHOTOS),
    ) { uris ->
        if (uris.isNotEmpty()) {
            val firstMime = baseContext.contentResolver.getType(uris.first()).orEmpty()
            if (uris.size == 1 && firstMime.startsWith("video/", ignoreCase = true)) {
                pendingMediaCaptionImport = true to listOf(uris.first())
            } else {
                val imageUris = uris.filterNot { u ->
                    baseContext.contentResolver.getType(u).orEmpty().startsWith("video/", ignoreCase = true)
                }.ifEmpty { uris }
                pendingMediaCaptionImport = false to imageUris.take(GeminiAiImportClient.MAX_PHOTOS)
            }
        }
    }

    val coverPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            container.mediaStorage.importAndProcessImage(sourceUri = uri, cropBox = null)
                .onSuccess { path ->
                    editorCoverImagePath = path
                    coverExplicitlyRemoved = false
                }
        }
    }

    LaunchedEffect(incomingShare) {
        val payload = incomingShare ?: return@LaunchedEffect
        onConsumeShare()
        AppEventLogger.log("SHARE", "Received shared payload: ${payload::class.simpleName}")
        backStack = backStack.popToHome()
        when (payload) {
            is SharedIntakePayload.Url -> processLinkOrTextInput(payload.url)
            is SharedIntakePayload.Text -> processLinkOrTextInput(payload.text)
            is SharedIntakePayload.Images -> pendingMediaCaptionImport = false to payload.uriStrings.map(Uri::parse)
            is SharedIntakePayload.Video -> pendingMediaCaptionImport = true to listOf(Uri.parse(payload.uriString))
        }
    }

    var currentDateIso by remember { mutableStateOf(LocalDate.now().toString()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            val nowIso = LocalDate.now().toString()
            if (nowIso != currentDateIso) {
                currentDateIso = nowIso
            }
        }
    }
    LaunchedEffect(allRecipes, settings.dailyRecipeEnabled, currentDateIso) {
        val todayIso = LocalDate.now().toString()
        if (todayIso != currentDateIso) {
            currentDateIso = todayIso
        }
        dailyRecipe = container.resolveDailyRecipeUseCase(todayIso)?.recipe
    }

    // Hydrate persisted sort order and active filter state whenever DataStore settings emit
    LaunchedEffect(
        settings.sortOption,
        settings.favoritesOnlyFilter,
        settings.selectedTagFilter,
        settings.selectedCustomListId,
    ) {
        filter = filter.copy(
            sortOption = settings.sortOption,
            favoritesOnly = settings.favoritesOnlyFilter,
            selectedTag = settings.selectedTagFilter,
        )
        selectedCustomListId = settings.selectedCustomListId?.let { CustomListId(it) }
    }

    fun persistFilterState(nextFilter: RecipeFilter, nextCustomListId: CustomListId?) {
        scope.launch {
            container.settingsRepository.updateSettings { current ->
                current.copy(
                    sortOption = nextFilter.sortOption,
                    favoritesOnlyFilter = nextFilter.favoritesOnly,
                    selectedTagFilter = nextFilter.selectedTag,
                    selectedCustomListId = nextCustomListId?.value,
                )
            }
        }
    }

    val visibleLibraryRecipes = remember(allRecipes) {
        allRecipes.filterNot { it.isEmptyStub }
    }
    val activeTagKeys = remember(visibleLibraryRecipes) {
        visibleLibraryRecipes
            .flatMap { recipe -> recipe.tags }
            .map { tag -> tag.normalizedName.ifBlank { UkrainianSearchNormalizer.normalize(tag.name) } }
            .filter { it.isNotBlank() }
            .toSet()
    }
    val visibleTags = remember(allTags, activeTagKeys) {
        allTags.filter { tag ->
            val key = tag.normalizedName.ifBlank { UkrainianSearchNormalizer.normalize(tag.name) }
            key in activeTagKeys
        }
    }
    LaunchedEffect(visibleTags, filter.selectedTag) {
        val selected = filter.selectedTag
        if (selected != null) {
            val selectedKey = UkrainianSearchNormalizer.normalize(selected)
            val stillExists = visibleTags.any { tag ->
                val key = tag.normalizedName.ifBlank { UkrainianSearchNormalizer.normalize(tag.name) }
                key == selectedKey || tag.name.equals(selected, ignoreCase = true)
            }
            if (!stillExists) {
                filter = filter.copy(selectedTag = null)
            }
        }
    }
    val filteredRecipes = remember(visibleLibraryRecipes, filter, customLists, selectedCustomListId) {
        val base = container.filterAndSortRecipesUseCase(visibleLibraryRecipes, filter)
        val listId = selectedCustomListId
        if (listId == null) {
            base
        } else {
            val memberIds = customLists.firstOrNull { it.id == listId }?.recipeIds.orEmpty()
            base.filter { it.id in memberIds }
        }
    }
    val recipesById = remember(allRecipes) { allRecipes.associateBy { it.id } }
    val menusById = remember(allMenus) { allMenus.associateBy { it.id } }

    fun syncMenuShoppingList(menu: Menu) {
        scope.launch {
            val existingItems = container.shoppingRepository
                .observeShoppingItems(ShoppingScope.MENU, menu.id.value)
                .first()
            val checkedKeys = existingItems
                .filter { it.isChecked }
                .map { "${it.normalizedName}|${it.unit?.name.orEmpty()}|${it.customUnit.orEmpty()}" }
                .toSet()

            val rebuilt = container.buildMergedMenuShoppingListUseCase(menu, recipesById)
                .map { item ->
                    val key = "${item.normalizedName}|${item.unit?.name.orEmpty()}|${item.customUnit.orEmpty()}"
                    if (key in checkedKeys) item.copy(isChecked = true) else item
                }

            container.shoppingRepository.replaceShoppingItems(
                scope = ShoppingScope.MENU,
                scopeId = menu.id.value,
                items = rebuilt,
            )
        }
    }

    fun duplicateMenu(source: Menu) {
        scope.launch {
            val copySuffix = localizedContext.getString(R.string.menu_copy_suffix)
            val newId = MenuId(UUID.randomUUID().toString())
            val duplicated = container.menuRepository.duplicateMenu(
                sourceMenuId = source.id,
                newMenuId = newId,
                newTitle = "${source.title} ($copySuffix)",
                eventDateIso = null,
            )
            if (duplicated != null) {
                syncMenuShoppingList(duplicated)
                AppEventLogger.log("MENU", "Duplicated menu '${source.title}'")
            }
        }
    }

    fun commitDraftAndOpenRecipe(
        draft: RecipeDraft,
        existingRecipeId: RecipeId? = null,
        bypassDuplicateCheck: Boolean = false,
    ) {
        if (existingRecipeId == null && !bypassDuplicateCheck) {
            val duplicate = DuplicateDetectionPolicy.findDuplicateRecipe(
                draft = draft,
                existingRecipes = visibleLibraryRecipes,
            )
            if (duplicate != null) {
                AppEventLogger.log(
                    "RECIPE",
                    "Detected duplicate recipe '${duplicate.existingRecipe.title}' (reason=${duplicate.reason})",
                )
                pendingDuplicateDraft = draft to duplicate
                return
            }
        }
        scope.launch {
            val targetRecipeId = existingRecipeId ?: RecipeId(UUID.randomUUID().toString())
            val result = container.manageDraftUseCase.commitDraft(
                draft = draft,
                recipeId = targetRecipeId,
                nowEpochMs = System.currentTimeMillis(),
            )
            if (result is CommitDraftResult.Saved) {
                val savedRecipe = result.recipe
                val suppressFallbackCover = coverExplicitlyRemoved
                editorCoverImagePath = null
                coverExplicitlyRemoved = false
                clearPendingImportState()
                savedConfirmationTitle = savedRecipe.title
                AppEventLogger.log("RECIPE", "Saved '${savedRecipe.title}' to Zbirka")
                if (existingRecipeId != null) {
                    val updatedMap = recipesById + (savedRecipe.id to savedRecipe)
                    allMenus.filter { menu -> menu.allDishes.any { it.recipeId == savedRecipe.id } }
                        .forEach { linkedMenu ->
                            val existingItems = container.shoppingRepository
                                .observeShoppingItems(ShoppingScope.MENU, linkedMenu.id.value)
                                .first()
                            val checkedKeys = existingItems
                                .filter { it.isChecked }
                                .map { "${it.normalizedName}|${it.unit?.name.orEmpty()}|${it.customUnit.orEmpty()}" }
                                .toSet()
                            val rebuilt = container.buildMergedMenuShoppingListUseCase(linkedMenu, updatedMap)
                                .map { item ->
                                    val key = "${item.normalizedName}|${item.unit?.name.orEmpty()}|${item.customUnit.orEmpty()}"
                                    if (key in checkedKeys) item.copy(isChecked = true) else item
                                }
                            container.shoppingRepository.replaceShoppingItems(
                                scope = ShoppingScope.MENU,
                                scopeId = linkedMenu.id.value,
                                items = rebuilt,
                            )
                        }
                }
                backStack = backStack.popToHome().push(ZbirkaRoute.RecipeDetail(savedRecipe.id))

                // If created without a cover photo and online (and user did not explicitly remove cover), fetch & cache a dish photo by title
                if (!suppressFallbackCover &&
                    savedRecipe.coverImagePath == null &&
                    savedRecipe.title.isNotBlank() &&
                    container.networkChecker.isOnline()
                ) {
                    scope.launch {
                        val fallbackPath = container.webRecipeExtractor.fetchFallbackCoverImage(
                            recipeTitle = savedRecipe.title,
                            languageTag = activeLanguageTag,
                            mediaStorage = container.mediaStorage,
                        )
                        if (fallbackPath != null) {
                            val latest = container.recipeRepository.getRecipe(savedRecipe.id) ?: savedRecipe
                            if (latest.coverImagePath == null) {
                                container.recipeRepository.upsertRecipe(
                                    latest.copy(
                                        coverImagePath = fallbackPath,
                                        updatedAtEpochMs = System.currentTimeMillis(),
                                    ),
                                )
                                AppEventLogger.log("MEDIA", "Cached web fallback cover for '${savedRecipe.title}'")
                            }
                        }
                    }
                }
            }
        }
    }

    BackHandler(
        enabled = showNonRecipeError ||
            showAiActionSheet ||
            showCustomListsSheet ||
            quickPreviewRecipe != null ||
            backStack.canNavigateBack,
    ) {
        when {
            showNonRecipeError -> showNonRecipeError = false
            showAiActionSheet -> showAiActionSheet = false
            showCustomListsSheet -> {
                showCustomListsSheet = false
                assignListsRecipeId = null
            }
            quickPreviewRecipe != null -> quickPreviewRecipe = null
            else -> backStack = backStack.pop()
        }
    }

    val providedLocals = buildList {
        add(LocalContext provides localizedContext)
        add(LocalConfiguration provides localizedContext.resources.configuration)
        add(LocalResources provides localizedContext.resources)
        if (activityResultRegistryOwner != null) {
            add(LocalActivityResultRegistryOwner provides activityResultRegistryOwner)
        }
        if (onBackPressedDispatcherOwner != null) {
            add(LocalOnBackPressedDispatcherOwner provides onBackPressedDispatcherOwner)
        }
    }

    CompositionLocalProvider(*providedLocals.toTypedArray()) {
        ZbirkaTheme(
            themeMode = settings.themeMode.toUiThemeMode(),
            accent = null,
            customAccentArgb = settings.customAccentArgb,
            customThemeBase = settings.customThemeBase,
        ) {
            val isLightTheme = !ZbirkaTheme.colors.isDark
            val hostView = LocalView.current
            LaunchedEffect(isLightTheme) {
                val activity = baseContext as? ComponentActivity
                if (activity != null) {
                    val barStyle = if (isLightTheme) {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                        )
                    } else {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    }
                    activity.enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle,
                    )
                    val controller = WindowInsetsControllerCompat(activity.window, hostView)
                    controller.isAppearanceLightStatusBars = isLightTheme
                    controller.isAppearanceLightNavigationBars = isLightTheme
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ZbirkaTheme.colors.background),
            ) {
                AnimatedContent(
                    targetState = backStack.current,
                    transitionSpec = {
                        val goingHome = targetState == ZbirkaRoute.Home && initialState != ZbirkaRoute.Home
                        val enterAnim = fadeIn(
                            tween(ZbirkaMotion.ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ) + slideInHorizontally(
                            animationSpec = tween(ZbirkaMotion.ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
                            initialOffsetX = { fullWidth -> if (goingHome) -(fullWidth / 14) else fullWidth / 14 },
                        )
                        val exitAnim = fadeOut(
                            tween(ZbirkaMotion.ROUTE_EXIT_MS, easing = FastOutSlowInEasing),
                        ) + slideOutHorizontally(
                            animationSpec = tween(ZbirkaMotion.ROUTE_EXIT_MS, easing = FastOutSlowInEasing),
                            targetOffsetX = { fullWidth -> if (goingHome) fullWidth / 14 else -(fullWidth / 14) },
                        )
                        enterAnim togetherWith exitAnim using SizeTransform(clip = false)
                    },
                    label = "zbirka_route_transition",
                ) { route ->
                    when (route) {
                        ZbirkaRoute.Home -> {
                            val homePagerState = rememberPagerState(
                                initialPage = if (activeSegment == HomeSegment.MENUS) 1 else 0,
                                pageCount = { 2 },
                            )
                            LaunchedEffect(homePagerState.settledPage) {
                                activeSegment = if (homePagerState.settledPage == 1) {
                                    HomeSegment.MENUS
                                } else {
                                    HomeSegment.RECIPES
                                }
                            }
                            BackHandler(
                                enabled = activeSegment == HomeSegment.MENUS &&
                                    !showNonRecipeError &&
                                    !showAiActionSheet &&
                                    !showCustomListsSheet &&
                                    quickPreviewRecipe == null &&
                                    backStack.entries.size == 1,
                            ) {
                                activeSegment = HomeSegment.RECIPES
                                scope.launch {
                                    homePagerState.animateScrollToPage(page = 0)
                                }
                            }
                            val pagerOffsetFraction = (
                                homePagerState.currentPage + homePagerState.currentPageOffsetFraction
                                ).coerceIn(0f, 1f)
                            val homeColors = ZbirkaTheme.colors
                            val homeTypography = ZbirkaTheme.typography
                            val homeSpacing = ZbirkaTheme.spacing
                            val homeSizes = ZbirkaTheme.sizes
                            val homeShapes = ZbirkaTheme.shapes

                            ZbirkaScreenSurface {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding(),
                                ) {
                                    // Persistent top header + sliding Recipes/Menus tab switcher
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = homeSpacing.screenHorizontal)
                                            .padding(top = homeSpacing.xs),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = stringResource(R.string.app_name),
                                                    style = homeTypography.wordmark,
                                                    color = homeColors.ink,
                                                )
                                                Text(
                                                    text = pluralStringResource(
                                                        R.plurals.recipes_count_plural,
                                                        visibleLibraryRecipes.size,
                                                        visibleLibraryRecipes.size,
                                                    ),
                                                    style = homeTypography.caption,
                                                    color = homeColors.inkMuted,
                                                )
                                            }

                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(homeSpacing.xs),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(homeSizes.iconControl)
                                                        .clip(homeShapes.iconControl)
                                                        .background(homeColors.surface)
                                                        .border(homeSizes.borderThin, homeColors.blockBorder, homeShapes.iconControl)
                                                        .clickable {
                                                            backStack = backStack.push(ZbirkaRoute.ShoppingList())
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ShoppingCart,
                                                        contentDescription = stringResource(R.string.shopping_title),
                                                        tint = homeColors.ink,
                                                        modifier = Modifier.size(homeSizes.iconMd),
                                                    )
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .size(homeSizes.iconControl)
                                                        .clip(homeShapes.iconControl)
                                                        .background(homeColors.surface)
                                                        .border(homeSizes.borderThin, homeColors.blockBorder, homeShapes.iconControl)
                                                        .clickable {
                                                            backStack = backStack.push(ZbirkaRoute.Settings)
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Settings,
                                                        contentDescription = stringResource(R.string.settings_title),
                                                        tint = homeColors.ink,
                                                        modifier = Modifier.size(homeSizes.iconMd),
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(homeSpacing.md))

                                        HomeSegmentSwitcher(
                                            activeSegment = if (pagerOffsetFraction >= 0.5f) HomeSegment.MENUS else HomeSegment.RECIPES,
                                            pageOffsetFraction = pagerOffsetFraction,
                                            onSelectSegment = { segment ->
                                                val targetPage = if (segment == HomeSegment.MENUS) 1 else 0
                                                scope.launch {
                                                    homePagerState.animateScrollToPage(
                                                        page = targetPage,
                                                        animationSpec = tween(
                                                            durationMillis = ZbirkaMotion.TAB_TRANSITION_MS,
                                                            easing = FastOutSlowInEasing,
                                                        ),
                                                    )
                                                }
                                            },
                                        )
                                    }

                                    HorizontalPager(
                                        state = homePagerState,
                                        beyondViewportPageCount = 1,
                                        pageSpacing = homeSpacing.md,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clipToBounds(),
                                        userScrollEnabled = quickPreviewRecipe == null,
                                    ) { page ->
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clipToBounds(),
                                        ) {
                                        if (page == 1) {
                                            MenusListScreen(
                                                menus = allMenus,
                                                recipesById = recipesById,
                                                totalRecipeCount = visibleLibraryRecipes.size,
                                                menuDraft = activeMenuDraft,
                                                onResumeMenuDraft = { draft ->
                                                    backStack = backStack.push(ZbirkaRoute.MenuEditor(initialDraft = draft))
                                                },
                                                onDiscardMenuDraft = {
                                                    scope.launch {
                                                        container.menuDraftStore.clearMenuDraft()
                                                        AppEventLogger.log("MENU", "Discarded menu draft")
                                                    }
                                                },
                                                deletedMenuForUndo = deletedMenuForUndo,
                                                onSelectRecipesSegment = {
                                                    activeSegment = HomeSegment.RECIPES
                                                    scope.launch {
                                                        homePagerState.animateScrollToPage(
                                                            page = 0,
                                                            animationSpec = tween(
                                                                durationMillis = ZbirkaMotion.TAB_TRANSITION_MS,
                                                                easing = FastOutSlowInEasing,
                                                            ),
                                                        )
                                                    }
                                                },
                                                onOpenMenu = { menu ->
                                                    if (menu.isDraft) {
                                                        backStack = backStack.push(ZbirkaRoute.MenuEditor(menuId = menu.id))
                                                    } else {
                                                        syncMenuShoppingList(menu)
                                                        backStack = backStack.push(ZbirkaRoute.MenuDetail(menu.id))
                                                    }
                                                },
                                                onCreateMenu = {
                                                    backStack = backStack.push(ZbirkaRoute.MenuEditor(menuId = null))
                                                },
                                                onDuplicateMenu = { menu -> duplicateMenu(menu) },
                                                onDeleteMenu = { menu ->
                                                    deletedMenuForUndo = menu
                                                    scope.launch {
                                                        container.shoppingRepository.clearScope(ShoppingScope.MENU, menu.id.value)
                                                        container.menuRepository.deleteMenu(menu.id)
                                                        ua.zbirka.app.data.media.MenuReminderScheduler.clearAndCancelForMenu(localizedContext, menu.id)
                                                        AppEventLogger.log("MENU", "Deleted menu '${menu.title}'")
                                                    }
                                                },
                                                onUndoDeleteMenu = {
                                                    val toRestore = deletedMenuForUndo
                                                    deletedMenuForUndo = null
                                                    if (toRestore != null) {
                                                        scope.launch {
                                                            container.menuRepository.upsertMenu(toRestore)
                                                            syncMenuShoppingList(toRestore)
                                                            AppEventLogger.log("MENU", "Restored menu '${toRestore.title}'")
                                                        }
                                                    }
                                                },
                                                onSettingsClick = { backStack = backStack.push(ZbirkaRoute.Settings) },
                                                showHeader = false,
                                            )
                                        } else {
                                            RecipesHomeScreen(
                                                state = RecipesHomeUiState(
                                                    activeSegment = activeSegment,
                                                    totalRecipeCount = visibleLibraryRecipes.size,
                                                    recipes = filteredRecipes,
                                                    recipeDrafts = allDrafts,
                                                    availableTags = visibleTags,
                                                    customLists = remember(customLists, allRecipes) {
                                                        val liveIds = allRecipes.map { it.id }.toSet()
                                                        customLists.map { cl -> cl.copy(recipeIds = cl.recipeIds.filter { it in liveIds }.toSet()) }
                                                    },
                                                    selectedCustomListId = selectedCustomListId,
                                                    filter = filter,
                                                    settings = settings,
                                                    dailyRecipe = dailyRecipe,
                                                    quickPreviewRecipe = quickPreviewRecipe,
                                                    deletedRecipeForUndo = deletedRecipeForUndo,
                                                    deletedDraftForUndo = deletedDraftForUndo,
                                                    showGeminiOnboarding = !hasApiKey && !settings.aiOnboardingDismissed,
                                                ),
                                                onSelectSegment = { segment ->
                                                    activeSegment = segment
                                                    val targetPage = if (segment == HomeSegment.MENUS) 1 else 0
                                                    scope.launch {
                                                        homePagerState.animateScrollToPage(
                                                            page = targetPage,
                                                            animationSpec = tween(
                                                                durationMillis = ZbirkaMotion.TAB_TRANSITION_MS,
                                                                easing = FastOutSlowInEasing,
                                                            ),
                                                        )
                                                    }
                                                },
                                                onQueryChange = { filter = filter.copy(query = it) },
                                                onSelectAllFilter = {
                                                    val nextFilter = filter.copy(favoritesOnly = false, selectedTag = null)
                                                    selectedCustomListId = null
                                                    filter = nextFilter
                                                    persistFilterState(nextFilter, null)
                                                },
                                                onSelectFavoritesFilter = {
                                                    val nextFilter = filter.copy(favoritesOnly = !filter.favoritesOnly, selectedTag = null)
                                                    selectedCustomListId = null
                                                    filter = nextFilter
                                                    persistFilterState(nextFilter, null)
                                                },
                                                onSelectTagFilter = { tagName ->
                                                    val nextFilter = filter.copy(
                                                        favoritesOnly = false,
                                                        selectedTag = if (filter.selectedTag == tagName) null else tagName,
                                                    )
                                                    selectedCustomListId = null
                                                    filter = nextFilter
                                                    persistFilterState(nextFilter, null)
                                                },
                                                onSelectCustomList = { listId ->
                                                    val nextFilter = filter.copy(favoritesOnly = false, selectedTag = null)
                                                    val nextListId = if (selectedCustomListId == listId) null else listId
                                                    filter = nextFilter
                                                    selectedCustomListId = nextListId
                                                    persistFilterState(nextFilter, nextListId)
                                                },
                                                onManageCustomListsClick = {
                                                    assignListsRecipeId = null
                                                    editingCustomListId = null
                                                    showCustomListsSheet = true
                                                },
                                                onEditCustomList = { listId ->
                                                    assignListsRecipeId = null
                                                    editingCustomListId = listId
                                                    showCustomListsSheet = true
                                                },
                                                onAddRecipeToCollection = { recipe ->
                                                    editingCustomListId = null
                                                    assignListsRecipeId = recipe.id
                                                    showCustomListsSheet = true
                                                },
                                                onToggleFavoriteRecipe = { recipe ->
                                                    scope.launch {
                                                        container.recipeRepository.toggleFavorite(recipe.id)
                                                        quickPreviewRecipe = quickPreviewRecipe?.let { current ->
                                                            if (current.id == recipe.id) current.copy(isFavorite = !current.isFavorite) else current
                                                        }
                                                    }
                                                },
                                                onOpenShoppingList = {
                                                    backStack = backStack.push(ZbirkaRoute.ShoppingList())
                                                },
                                                onSelectSort = { sort ->
                                                    val nextFilter = filter.copy(sortOption = sort)
                                                    filter = nextFilter
                                                    persistFilterState(nextFilter, selectedCustomListId)
                                                },
                                                onSelectViewMode = { mode ->
                                                    scope.launch {
                                                        container.settingsRepository.updateSettings { it.copy(viewMode = mode) }
                                                    }
                                                },
                                                onOpenRecipe = { recipe ->
                                                    backStack = backStack.push(
                                                        ZbirkaRoute.RecipeDetail(
                                                            recipeId = recipe.id,
                                                            orderedRecipeIds = filteredRecipes.map { it.id },
                                                        ),
                                                    )
                                                },
                                                onResumeRecipeDraft = { draft ->
                                                    editorCoverImagePath = draft.coverImagePath
                                                    backStack = backStack.push(ZbirkaRoute.ManualEditor(draft = draft))
                                                },
                                                onDeleteRecipeDraft = { draft ->
                                                    deletedDraftForUndo = draft
                                                    scope.launch {
                                                        container.draftRepository.deleteDraft(draft.id)
                                                        AppEventLogger.log("DRAFT", "Deleted recipe draft '${draft.title.ifBlank { "Untitled" }}'")
                                                    }
                                                },
                                                onUndoDeleteRecipeDraft = {
                                                    val toRestore = deletedDraftForUndo
                                                    deletedDraftForUndo = null
                                                    if (toRestore != null) {
                                                        scope.launch {
                                                            container.draftRepository.saveDraft(toRestore)
                                                            AppEventLogger.log("DRAFT", "Restored recipe draft '${toRestore.title.ifBlank { "Untitled" }}'")
                                                        }
                                                    }
                                                },
                                                onDeleteTag = { tag ->
                                                    if (filter.selectedTag == tag.name) {
                                                        filter = filter.copy(selectedTag = null)
                                                    }
                                                    scope.launch {
                                                        container.recipeRepository.deleteTag(tag.id)
                                                        AppEventLogger.log("TAG", "Deleted tag '${tag.name}'")
                                                    }
                                                },
                                                onDeleteCustomList = { customList ->
                                                    if (selectedCustomListId == customList.id) {
                                                        selectedCustomListId = null
                                                    }
                                                    scope.launch {
                                                        container.customListRepository.deleteCustomList(customList.id)
                                                        AppEventLogger.log("LIST", "Deleted custom list '${customList.name}'")
                                                    }
                                                },
                                                onOpenQuickPreview = { recipe -> quickPreviewRecipe = recipe },
                                                onDismissQuickPreview = { quickPreviewRecipe = null },
                                                onStartCookMode = { recipe ->
                                                    backStack = backStack.push(ZbirkaRoute.CookMode(recipe))
                                                },
                                                onToggleFavorite = { recipe ->
                                                    scope.launch { container.recipeRepository.toggleFavorite(recipe.id) }
                                                },
                                                onDeleteRecipe = { recipe ->
                                                    deletedRecipeForUndo = recipe
                                                    scope.launch {
                                                        container.recipeRepository.deleteRecipe(recipe.id)
                                                        AppEventLogger.log("RECIPE", "Deleted '${recipe.title}'")
                                                    }
                                                },
                                                onUndoDeleteRecipe = {
                                                    val toRestore = deletedRecipeForUndo
                                                    deletedRecipeForUndo = null
                                                    if (toRestore != null) {
                                                        scope.launch {
                                                            container.recipeRepository.upsertRecipe(toRestore)
                                                            AppEventLogger.log("RECIPE", "Restored '${toRestore.title}'")
                                                        }
                                                    }
                                                },
                                                onNewRecipeClick = {
                                                    editorCoverImagePath = null
                                                    backStack = backStack.push(ZbirkaRoute.ManualEditor(draft = null))
                                                },
                                                onAiImportClick = {
                                                    aiErrorMessage = null
                                                    showAddRecipeSheet = true
                                                },
                                                onOpenAiMenu = {
                                                    aiMenuAnchor = AiMenuAnchor.BOTTOM_END
                                                    showAiActionSheet = true
                                                },
                                                hasApiKey = hasApiKey,
                                                onQuickManualClick = {
                                                    editorCoverImagePath = null
                                                    backStack = backStack.push(ZbirkaRoute.ManualEditor(draft = null))
                                                },
                                                onQuickVoiceClick = {
                                                    aiErrorMessage = null
                                                    val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (activeLanguageTag.startsWith("uk")) "uk-UA" else "en-US")
                                                        putExtra(RecognizerIntent.EXTRA_PROMPT, localizedContext.getString(R.string.voice_prompt_hint))
                                                    }
                                                    runCatching { voiceSpeechLauncher.launch(speechIntent) }
                                                },
                                                onQuickPhotoClick = {
                                                    aiErrorMessage = null
                                                    photoImportPicker.launch("image/*")
                                                },
                                                onQuickVideoClick = {
                                                    aiErrorMessage = null
                                                    videoImportPicker.launch("video/*")
                                                },
                                                onQuickLinkClick = {
                                                    aiErrorMessage = null
                                                    showLinkImportDialog = true
                                                },
                                                onQuickAiMenuClick = {
                                                    backStack = backStack.push(ZbirkaRoute.MenuEditor(menuId = null))
                                                },
                                                onSettingsClick = { backStack = backStack.push(ZbirkaRoute.Settings) },
                                                onConnectGeminiClick = { showHomeApiKeyDialog = true },
                                                onImportGeminiClick = {
                                                    runCatching { homeImportAiConfigLauncher.launch(arrayOf("application/json", "*/*")) }
                                                },
                                                onDismissGeminiOnboarding = {
                                                    scope.launch {
                                                        container.settingsRepository.updateSettings {
                                                            it.copy(aiOnboardingDismissed = true)
                                                        }
                                                    }
                                                },
                                                showHeader = false,
                                                renderQuickPreviewOverlay = false,
                                                gridState = recipesGridState,
                                                listState = recipesListState,
                                            )
                                        }
                                        }
                                    }
                                }
                            }
                        }

                        is ZbirkaRoute.ManualEditor -> {
                            ManualRecipeEditorScreen(
                                initialDraft = route.draft,
                                isEditingExistingRecipe = route.existingRecipeId != null,
                                existingRecipes = visibleLibraryRecipes,
                                coverImagePath = editorCoverImagePath,
                                onPickCoverPhoto = { coverPhotoPicker.launch("image/*") },
                                onRemoveCoverPhoto = {
                                    editorCoverImagePath = null
                                    coverExplicitlyRemoved = true
                                },
                                onAutoSaveDraft = { draft ->
                                    scope.launch { container.manageDraftUseCase.autoSaveIfMeaningful(draft) }
                                },
                                onSaveDraftToLibrary = { draft ->
                                    commitDraftAndOpenRecipe(draft, existingRecipeId = route.existingRecipeId)
                                },
                                hasApiKey = hasApiKey,
                                onOpenSettings = { backStack = backStack.push(ZbirkaRoute.Settings) },
                                onGenerateFromPlainText = { plainText ->
                                    AppEventLogger.log(
                                        "AI",
                                        "Editor plain-text recipe generation started (${plainText.length} chars, model=${settings.aiModelName})",
                                    )
                                    if (!container.networkChecker.isOnline()) {
                                        AppEventLogger.log("AI", "Editor generation blocked: device offline")
                                        Result.failure(
                                            IllegalStateException(localizedContext.getString(R.string.offline_ai_unavailable)),
                                        )
                                    } else if (!container.secretStore.hasApiKey(settings.aiProvider)) {
                                        apiKeyRevision += 1
                                        AppEventLogger.log("AI", "Editor generation blocked: missing API key for ${settings.aiProvider.id}")
                                        Result.failure(
                                            IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)),
                                        )
                                    } else {
                                        try {
                                            val aiResult = container.aiImportRepository.importRecipe(
                                                AiImportInput.RawText(
                                                    text = plainText,
                                                    sourceUrl = route.draft?.sourceUrl,
                                                ),
                                            )
                                            aiResult.onSuccess { reviewDraft ->
                                                val ingCount = reviewDraft.draft.ingredientGroups.sumOf { it.ingredients.size }
                                                val stepCount = reviewDraft.draft.steps.size
                                                AppEventLogger.log(
                                                    "AI",
                                                    "Editor generation succeeded: title='${reviewDraft.draft.title.take(60)}', ingredients=$ingCount, steps=$stepCount",
                                                )
                                            }.onFailure { err ->
                                                AppEventLogger.logException(
                                                    "AI",
                                                    "Editor generation failed (model=${settings.aiModelName}, chars=${plainText.length})",
                                                    err,
                                                )
                                            }
                                            aiResult.fold(
                                                onSuccess = { Result.success(it.draft) },
                                                onFailure = { err ->
                                                    Result.failure(
                                                        IllegalStateException(
                                                            ImportErrorMapper.toUserMessage(localizedContext, err),
                                                        ),
                                                    )
                                                },
                                            )
                                        } catch (ce: CancellationException) {
                                            AppEventLogger.log("AI", "Editor generation cancelled")
                                            throw ce
                                        } catch (t: Throwable) {
                                            AppEventLogger.logException("AI", "Unexpected error in editor generation", t)
                                            Result.failure(
                                                IllegalStateException(
                                                    ImportErrorMapper.toUserMessage(localizedContext, t),
                                                ),
                                            )
                                        }
                                    }
                                },
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                onGenerateTags = { draft ->
                                    val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                    if (apiKey == null) {
                                        Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
                                    } else {
                                        container.geminiAiImportClient.suggestRecipeTags(
                                            apiKey = apiKey,
                                            modelName = settings.aiModelName,
                                            draft = draft,
                                            targetLanguageTag = activeLanguageTag,
                                            provider = settings.aiProvider,
                                            customBaseUrl = settings.aiCustomBaseUrl,
                                            fallbackModels = activeFallbacks,
                                        )
                                    }
                                },
                                onGroupSectionsWithAi = { draft ->
                                    runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                        container.geminiAiImportClient.groupRecipeIntoSections(
                                            apiKey = key,
                                            modelName = model,
                                            draft = draft,
                                            targetLanguageTag = activeLanguageTag,
                                            provider = prov,
                                            customBaseUrl = baseUrl,
                                            fallbackModels = fallbacks,
                                        )
                                    }
                                },
                                onAskInChat = { _ ->
                                    backStack = backStack.push(ZbirkaRoute.AiCookingChat)
                                },
                                onOpenAiMenu = {
                                    aiMenuAnchor = AiMenuAnchor.TOP_END
                                    showAiActionSheet = true
                                },
                                onDiscardDraft = { dId ->
                                    scope.launch { container.draftRepository.deleteDraft(dId) }
                                },
                                onSearchWebPhotos = { query ->
                                    container.webImageSearchClient.searchDishPhotos(query)
                                },
                                onDownloadWebCover = { imageUrl ->
                                    container.webImageSearchClient.downloadAndCacheCover(
                                        context = baseContext,
                                        imageUrl = imageUrl,
                                        mediaStorage = container.mediaStorage,
                                    )
                                },
                            )
                        }

                        is ZbirkaRoute.ReviewGate -> {
                            ReviewGateScreen(
                                reviewDraft = route.reviewDraft,
                                candidateCoverPaths = route.candidateCoverPaths,
                                galleryOverrideCoverPath = editorCoverImagePath,
                                onPickGalleryCover = {
                                    runCatching { coverPhotoPicker.launch("image/*") }
                                },
                                onRemoveCover = {
                                    editorCoverImagePath = null
                                    coverExplicitlyRemoved = true
                                },
                                onSearchWebPhotos = { query ->
                                    container.webImageSearchClient.searchDishPhotos(query)
                                },
                                onDownloadWebCover = { imageUrl ->
                                    container.webImageSearchClient.downloadAndCacheCover(
                                        context = baseContext,
                                        imageUrl = imageUrl,
                                        mediaStorage = container.mediaStorage,
                                    )
                                },
                                onGroupSectionsWithAi = { draft ->
                                    runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                        container.geminiAiImportClient.groupRecipeIntoSections(
                                            apiKey = key,
                                            modelName = model,
                                            draft = draft,
                                            targetLanguageTag = activeLanguageTag,
                                            provider = prov,
                                            customBaseUrl = baseUrl,
                                            fallbackModels = fallbacks,
                                        )
                                    }
                                },
                                onGenerateFromPlainText = { plainText ->
                                    container.aiImportRepository.importRecipe(
                                        AiImportInput.RawText(
                                            text = plainText,
                                            sourceUrl = route.reviewDraft.draft.sourceUrl,
                                        ),
                                    ).map { it.draft }
                                },
                                onRegenerateWithCaption = if (
                                    route.reviewDraft.draft.sourceType == SourceType.VIDEO ||
                                    route.reviewDraft.draft.sourceType == SourceType.PHOTO ||
                                    route.candidateCoverPaths.isNotEmpty()
                                ) {
                                    { newCaption ->
                                        scope.launch {
                                            activeAiImportKind = if (route.reviewDraft.draft.sourceType == SourceType.VIDEO) {
                                                AiImportKind.VIDEO
                                            } else {
                                                AiImportKind.PHOTO
                                            }
                                            isProcessingAi = true
                                            val frameFiles = buildList {
                                                route.candidateCoverPaths.forEach { rel ->
                                                    File(baseContext.filesDir, rel.trim().removePrefix("/"))
                                                        .takeIf { it.exists() }
                                                        ?.let { add(it) }
                                                }
                                                route.reviewDraft.draft.coverImagePath?.let { rel ->
                                                    File(baseContext.filesDir, rel.trim().removePrefix("/"))
                                                        .takeIf { it.exists() }
                                                        ?.let { add(it) }
                                                }
                                            }.distinctBy { it.absolutePath }.take(GeminiAiImportClient.MAX_PHOTOS)
                                            val regenPrompt = "USER CAPTION (TOP PRIORITY):\n$newCaption\n\n" +
                                                "Regenerate the complete recipe giving top priority to exact weights, ingredients, and steps from this caption while using the attached frames for cooking techniques and cover selection."
                                            val regenRes = runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                                container.geminiAiImportClient.generateStructuredRecipe(
                                                    apiKey = key,
                                                    modelName = model,
                                                    sourceType = route.reviewDraft.draft.sourceType,
                                                    promptText = regenPrompt,
                                                    targetLanguageTag = activeLanguageTag,
                                                    imageFiles = frameFiles,
                                                    sourceSummary = route.reviewDraft.sourceSummary,
                                                    provider = prov,
                                                    customBaseUrl = baseUrl,
                                                    fallbackModels = fallbacks,
                                                )
                                            }
                                            isProcessingAi = false
                                            regenRes.onSuccess { parsed ->
                                                val preservedCover = editorCoverImagePath
                                                    ?: route.reviewDraft.draft.coverImagePath
                                                    ?: route.candidateCoverPaths.lastOrNull()
                                                val updatedReview = parsed.reviewDraft.copy(
                                                    draft = parsed.reviewDraft.draft.copy(coverImagePath = preservedCover),
                                                )
                                                backStack = backStack.pop().push(
                                                    ZbirkaRoute.ReviewGate(
                                                        reviewDraft = updatedReview,
                                                        candidateCoverPaths = route.candidateCoverPaths,
                                                        existingRecipeId = route.existingRecipeId,
                                                    ),
                                                )
                                            }.onFailure { err ->
                                                AppEventLogger.logException("AI", "Caption regeneration failed", err)
                                                handleImportFailure(err)
                                            }
                                        }
                                    }
                                } else {
                                    null
                                },
                                onSaveDraftOnBack = { editedDraft ->
                                    if (route.existingRecipeId == null && editedDraft.title.isNotBlank()) {
                                        scope.launch { container.draftRepository.saveDraft(editedDraft) }
                                    }
                                },
                                onGenerateTags = { draft ->
                                    val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                    if (apiKey == null) {
                                        Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
                                    } else {
                                        container.geminiAiImportClient.suggestRecipeTags(
                                            apiKey = apiKey,
                                            modelName = settings.aiModelName,
                                            draft = draft,
                                            targetLanguageTag = activeLanguageTag,
                                            provider = settings.aiProvider,
                                            customBaseUrl = settings.aiCustomBaseUrl,
                                            fallbackModels = activeFallbacks,
                                        )
                                    }
                                },
                                onCancel = {
                                    editorCoverImagePath = null
                                    coverExplicitlyRemoved = false
                                    clearPendingImportState()
                                    backStack = backStack.popToHome()
                                },
                                onConfirmSave = { editedDraft ->
                                    commitDraftAndOpenRecipe(editedDraft, existingRecipeId = route.existingRecipeId)
                                },
                            )
                        }

                        ZbirkaRoute.Settings -> {
                            SettingsScreen(
                                settings = settings,
                                recipeCount = visibleLibraryRecipes.size,
                                allRecipes = visibleLibraryRecipes,
                                allMenus = allMenus.filterNot { it.isDraft },
                                hasApiKey = hasApiKey,
                                maskedApiKeyHint = maskedApiKeyHint,
                                configuredProviders = configuredProviders,
                                maskedKeysByProvider = maskedKeysByProvider,
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                onUpdateThemeMode = { mode ->
                                    AppEventLogger.log("SETTINGS", "Theme mode -> $mode")
                                    scope.launch { container.settingsRepository.updateSettings { it.copy(themeMode = mode) } }
                                },
                                onUpdateCustomTheme = { argb, base ->
                                    AppEventLogger.log("SETTINGS", "Custom theme -> argb=#${argb.toString(16)} base=$base")
                                    scope.launch {
                                        container.settingsRepository.updateSettings {
                                            it.copy(
                                                themeMode = ThemeModePreference.CUSTOM,
                                                customAccentArgb = argb,
                                                customThemeBase = base,
                                            )
                                        }
                                    }
                                },
                                onUpdateAccent = { accent ->
                                    AppEventLogger.log("SETTINGS", "Accent -> $accent")
                                    scope.launch { container.settingsRepository.updateSettings { it.copy(accent = accent) } }
                                },
                                onUpdateLanguage = { locale ->
                                    AppEventLogger.log("SETTINGS", "Language -> $locale")
                                    scope.launch { container.settingsRepository.updateSettings { it.copy(language = locale) } }
                                },
                                onUpdateAlwaysShowReview = { enabled ->
                                    scope.launch {
                                        container.settingsRepository.updateSettings { it.copy(alwaysShowReview = enabled) }
                                    }
                                },
                                onSaveApiKey = { rawKey ->
                                    if (rawKey.trim().isNotEmpty()) {
                                        container.secretStore.saveApiKey(settings.aiProvider, rawKey)
                                        apiKeyRevision += 1
                                        AppEventLogger.log("SETTINGS", "Updated encrypted API key for ${settings.aiProvider.id}")
                                    }
                                },
                                onSaveAiConfig = { provider, primaryModel, fallbacks, customBaseUrl, newApiKey ->
                                    val safePrimary = AiModelConfig.sanitizeModelName(primaryModel, provider)
                                    AiModelConfig.setFallbackModels(fallbacks, provider)
                                    if (!newApiKey.isNullOrBlank()) {
                                        container.secretStore.saveApiKey(provider, newApiKey)
                                        apiKeyRevision += 1
                                    }
                                    scope.launch {
                                        container.settingsRepository.updateSettings { current ->
                                            val existingProfile = current.profileFor(provider)
                                            val updatedProfile = existingProfile.copy(
                                                primaryModel = safePrimary,
                                                fallbackModels = fallbacks,
                                                customBaseUrl = customBaseUrl.trim(),
                                            )
                                            current.copy(
                                                aiProvider = provider,
                                                aiModelName = safePrimary,
                                                aiFallbackModels = fallbacks,
                                                aiCustomBaseUrl = customBaseUrl.trim(),
                                                aiProviderProfiles = current.aiProviderProfiles + (provider to updatedProfile),
                                            )
                                        }
                                    }
                                    AppEventLogger.log(
                                        "SETTINGS",
                                        "Saved AI profile: provider=${provider.id}, model=$safePrimary, fallbacks=${fallbacks.size}, keyUpdated=${!newApiKey.isNullOrBlank()}",
                                    )
                                },
                                onMarkProviderVerified = { provider, verified ->
                                    scope.launch {
                                        container.settingsRepository.updateSettings { current ->
                                            val updatedProfile = current.profileFor(provider).copy(isVerified = verified)
                                            current.copy(
                                                aiProviderProfiles = current.aiProviderProfiles + (provider to updatedProfile),
                                            )
                                        }
                                    }
                                },
                                onClearApiKey = { provider ->
                                    container.secretStore.clearApiKey(provider)
                                    apiKeyRevision += 1
                                    AppEventLogger.log("SETTINGS", "Cleared stored API key for ${provider.id}")
                                },
                                onTestAiConnection = { provider, primaryModel, fallbacks, customBaseUrl, overrideKey ->
                                    if (!container.networkChecker.isOnline()) {
                                        Result.failure(IllegalStateException(localizedContext.getString(R.string.import_error_offline)))
                                    } else {
                                        val effectiveKey = overrideKey?.trim()?.takeIf { it.isNotEmpty() }
                                            ?: container.secretStore.readApiKey(provider)
                                        if (effectiveKey == null) {
                                            Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
                                        } else {
                                            container.geminiAiImportClient.pingActiveModel(
                                                apiKey = effectiveKey,
                                                modelName = primaryModel,
                                                provider = provider,
                                                customBaseUrl = customBaseUrl,
                                                fallbackModels = fallbacks,
                                            )
                                        }
                                    }
                                },
                                onExportAiConfigJson = {
                                    val entries = ua.zbirka.app.domain.model.AiProvider.entries.mapNotNull { prov ->
                                        val savedKey = container.secretStore.readApiKey(prov)
                                        val savedProfile = settings.aiProviderProfiles[prov]
                                        val isCurrent = prov == settings.aiProvider
                                        if (savedKey.isNullOrBlank() && savedProfile == null && !isCurrent) {
                                            return@mapNotNull null
                                        }
                                        val resolvedProfile = settings.profileFor(prov)
                                        ua.zbirka.app.data.ai.AiProviderConfigEntry(
                                            provider = prov.id,
                                            apiKey = savedKey,
                                            primaryModel = if (isCurrent) settings.aiModelName else resolvedProfile.primaryModel,
                                            fallbackModels = if (isCurrent) activeFallbacks else resolvedProfile.fallbackModels,
                                            customBaseUrl = (if (isCurrent) settings.aiCustomBaseUrl else resolvedProfile.customBaseUrl).ifBlank { null },
                                            enabled = !savedKey.isNullOrBlank() || isCurrent,
                                        )
                                    }
                                    val fallbackOrder = buildList {
                                        add(settings.aiProvider.id)
                                        entries.filter { it.enabled && it.provider != settings.aiProvider.id }.forEach { add(it.provider) }
                                    }.distinct()
                                    val bundle = ua.zbirka.app.data.ai.FullAiConfigBundle(
                                        schemaVersion = ua.zbirka.app.data.ai.FullAiConfigBundle.CURRENT_SCHEMA_VERSION,
                                        activeProvider = settings.aiProvider.id,
                                        providerFallbackOrder = fallbackOrder,
                                        providers = entries,
                                        alwaysShowReview = settings.alwaysShowReview,
                                    )
                                    val providerIds = entries.joinToString(", ") { it.provider }
                                    AppEventLogger.log("AI_CONFIG", "Exported full AI config: active=${settings.aiProvider.id}, providers=[$providerIds]")
                                    AiModelConfig.exportFullConfigJson(bundle) to entries.size
                                },
                                onImportFullAiConfig = { fullBundle ->
                                    var importedCount = 0
                                    val activeProv = fullBundle.resolvedActiveProvider()
                                    val restoredProfiles = settings.aiProviderProfiles.toMutableMap()
                                    fullBundle.providers.forEach { entry ->
                                        val prov = entry.resolvedProvider() ?: return@forEach
                                        val validKey = entry.resolvedValidApiKey()
                                        if (!validKey.isNullOrBlank()) {
                                            container.secretStore.saveApiKey(prov, validKey)
                                        }
                                        val safePrimary = AiModelConfig.sanitizeModelName(entry.primaryModel, prov)
                                        val safeFallbacks = entry.fallbackModels
                                            .map { AiModelConfig.sanitizeModelName(it, prov) }
                                            .filter { it.isNotBlank() }
                                            .distinct()
                                            .ifEmpty { prov.defaultFallbackModels }
                                        restoredProfiles[prov] = ua.zbirka.app.domain.model.AiProviderProfile(
                                            primaryModel = safePrimary,
                                            fallbackModels = safeFallbacks,
                                            customBaseUrl = entry.customBaseUrl.orEmpty().trim(),
                                            isVerified = restoredProfiles[prov]?.isVerified ?: false,
                                        )
                                        importedCount++
                                    }
                                    val activeProfile = restoredProfiles[activeProv] ?: settings.profileFor(activeProv)
                                    AiModelConfig.setFallbackModels(activeProfile.fallbackModels, activeProv)
                                    AiModelConfig.clearSessionWorkingModel()
                                    apiKeyRevision += 1
                                    scope.launch {
                                        container.settingsRepository.updateSettings { current ->
                                            current.copy(
                                                aiProvider = activeProv,
                                                aiModelName = activeProfile.primaryModel,
                                                aiFallbackModels = activeProfile.fallbackModels,
                                                aiCustomBaseUrl = activeProfile.customBaseUrl,
                                                aiProviderProfiles = restoredProfiles,
                                                alwaysShowReview = fullBundle.alwaysShowReview ?: current.alwaysShowReview,
                                            )
                                        }
                                    }
                                    importedCount
                                },
                                onExportBackup = {
                                    container.backupRepository.exportBackupJson().also { res ->
                                        res.onSuccess {
                                            AppEventLogger.log("BACKUP", "Exported backup (${it.recipeCount} recipes, ${it.menuCount} menus)")
                                        }
                                    }
                                },
                                onRestoreBackup = { rawJson ->
                                    container.backupRepository.restoreBackupJson(rawJson).also { res ->
                                        res.onSuccess {
                                            AppEventLogger.log("BACKUP", "Restored backup (+${it.recipesAdded} recipes, +${it.menusAdded} menus)")
                                        }
                                    }
                                },
                                onExportBackupZip = { outputStream ->
                                    container.backupRepository.exportBackupZip(outputStream).also { res ->
                                        res.onSuccess {
                                            AppEventLogger.log("BACKUP", "Exported ZIP backup (${it.recipeCount} recipes, ${it.menuCount} menus)")
                                        }
                                    }
                                },
                                onRestoreBackupZip = { inputStream ->
                                    container.backupRepository.restoreBackupZip(inputStream).also { res ->
                                        res.onSuccess {
                                            AppEventLogger.log("BACKUP", "Restored ZIP backup (+${it.recipesAdded} recipes, +${it.menusAdded} menus)")
                                        }
                                    }
                                },
                                onDeleteSelectedItems = { recipeIds, menuIds ->
                                    scope.launch {
                                        recipeIds.forEach { rid ->
                                            container.recipeRepository.deleteRecipe(rid)
                                        }
                                        menuIds.forEach { mid ->
                                            container.menuRepository.deleteMenu(mid)
                                            container.shoppingRepository.replaceShoppingItems(
                                                scope = ShoppingScope.MENU,
                                                scopeId = mid.value,
                                                items = emptyList(),
                                            )
                                        }
                                        AppEventLogger.log("LIBRARY", "Bulk deleted ${recipeIds.size} recipes and ${menuIds.size} menus")
                                    }
                                },
                                onClearEntireLibrary = {
                                    scope.launch {
                                        allRecipes.forEach { r ->
                                            container.recipeRepository.deleteRecipe(r.id)
                                        }
                                        allMenus.forEach { m ->
                                            container.menuRepository.deleteMenu(m.id)
                                            container.shoppingRepository.replaceShoppingItems(
                                                scope = ShoppingScope.MENU,
                                                scopeId = m.id.value,
                                                items = emptyList(),
                                            )
                                        }
                                        AppEventLogger.log("LIBRARY", "Cleared entire library")
                                    }
                                },
                                onOpenEngineeringMenu = {
                                    backStack = backStack.push(ZbirkaRoute.EngineeringMenu)
                                },
                                onCheckForUpdates = {
                                    container.checkForAppUpdateUseCase(BuildConfig.VERSION_NAME)
                                },
                                onUpdateAvailable = { release ->
                                    availableUpdateRelease = release
                                },
                            )
                        }

                        ZbirkaRoute.EngineeringMenu -> {
                            EngineeringMenuScreen(
                                settings = settings,
                                recipeCount = visibleLibraryRecipes.size,
                                menuCount = allMenus.size,
                                draftCount = allDrafts.size,
                                customListCount = customLists.size,
                                hasApiKey = hasApiKey,
                                isOnline = container.networkChecker.isOnline(),
                                onRunUrlDiagnostic = {
                                    val sampleUrl = "https://www.allrecipes.com/recipe/21014/good-old-fashioned-pancakes/"
                                    val startMs = System.currentTimeMillis()
                                    val result = container.webRecipeExtractor.fetchAndExtract(sampleUrl)
                                    val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
                                    val summary = result.fold(
                                        onSuccess = { extracted ->
                                            val title = when (extracted) {
                                                is WebExtractionResult.StructuredDraft -> extracted.draft.title
                                                is WebExtractionResult.CaptionPreview -> extracted.pageTitle.orEmpty()
                                            }
                                            val core = ua.zbirka.app.domain.policy.DishMetadataPolicy.resolveDishCore(title)
                                            val type = ua.zbirka.app.domain.policy.DishMetadataPolicy.resolveDishType(title)
                                            "URL OK (${elapsedMs}ms): title='$title', dishCore='$core', dishType='${type ?: "-"}'"
                                        },
                                        onFailure = { err ->
                                            "URL FAIL (${elapsedMs}ms): ${err.message}"
                                        },
                                    )
                                    AppEventLogger.log("DIAG_URL", summary)
                                    summary
                                },
                                onRunApiPingDiagnostic = {
                                    val configuredProviders = ua.zbirka.app.domain.model.AiProvider.entries.mapNotNull { provider ->
                                        val savedKey = container.secretStore.readApiKey(provider)
                                        if (savedKey.isNullOrBlank()) null else provider to savedKey
                                    }
                                    if (configuredProviders.isEmpty()) {
                                        localizedContext.getString(R.string.settings_ai_key_missing)
                                    } else {
                                        val lines = mutableListOf<String>()
                                        for ((provider, key) in configuredProviders) {
                                            val profile = settings.profileFor(provider)
                                            val activeMarker = if (provider == settings.aiProvider) "*" else ""
                                            val line = container.geminiAiImportClient.pingActiveModel(
                                                apiKey = key,
                                                modelName = profile.primaryModel,
                                                provider = provider,
                                                customBaseUrl = profile.customBaseUrl,
                                                fallbackModels = profile.fallbackModels,
                                            ).fold(
                                                onSuccess = { (model, ms) ->
                                                    val msg = "OK$activeMarker ${provider.displayName}: $model (${ms}ms)"
                                                    AppEventLogger.log("DIAG_PING", msg)
                                                    msg
                                                },
                                                onFailure = { err ->
                                                    val msg = "FAIL$activeMarker ${provider.displayName}: ${ImportErrorMapper.toUserMessage(localizedContext, err)}"
                                                    AppEventLogger.log("DIAG_PING", "$msg [${err.message}]")
                                                    msg
                                                },
                                            )
                                            lines += line
                                        }
                                        lines.joinToString("\n")
                                    }
                                },
                                onRunIntegrityDiagnostic = {
                                    val report = ua.zbirka.app.domain.policy.LibraryIntegrityPolicy.inspect(
                                        recipes = allRecipes,
                                        menus = allMenus,
                                    )
                                    val summary = report.toConciseSummary()
                                    AppEventLogger.log("DIAG_INTEGRITY", summary)
                                    summary
                                },
                                onRunDbPersistenceTest = {
                                    val testRecipeId = RecipeId("db_self_test_${UUID.randomUUID()}")
                                    val testListId = CustomListId("db_self_test_list_${UUID.randomUUID()}")
                                    val now = System.currentTimeMillis()
                                    try {
                                        val testIngredients = (1..5).map { idx ->
                                            Ingredient(
                                                id = "ing_$idx",
                                                name = "Test Ingredient $idx",
                                                amount = (idx * 50).toDouble(),
                                                unit = MeasurementUnit.G,
                                            )
                                        }
                                        val testSteps = (1..3).map { idx ->
                                            Step(order = idx, instruction = "Test step $idx")
                                        }
                                        val testRecipe = Recipe(
                                            id = testRecipeId,
                                            title = "DB Self-Test Recipe",
                                            servings = 4,
                                            ingredientGroups = listOf(IngredientGroup(title = null, ingredients = testIngredients)),
                                            steps = testSteps,
                                            createdAtEpochMs = now,
                                            updatedAtEpochMs = now,
                                        )
                                        container.recipeRepository.upsertRecipe(testRecipe)
                                        container.customListRepository.upsertCustomList(
                                            CustomList(
                                                id = testListId,
                                                name = "DB Test Collection",
                                                recipeIds = setOf(testRecipeId),
                                                createdAtEpochMs = now,
                                                updatedAtEpochMs = now,
                                            ),
                                        )
                                        container.customListRepository.setRecipeMembership(testListId, testRecipeId, true)
                                        container.recipeRepository.toggleFavorite(testRecipeId)
                                        val reloaded = container.recipeRepository.getRecipe(testRecipeId)
                                        val ingCount = reloaded?.allIngredients?.size ?: -1
                                        val stepCount = reloaded?.steps?.size ?: -1
                                        val favOk = reloaded?.isFavorite == true
                                        AppEventLogger.log(
                                            "DB_TEST",
                                            "Reloaded from Room: ingredients=$ingCount, steps=$stepCount, favorite=$favOk",
                                        )
                                        val passed = ingCount == 5 && stepCount == 3 && favOk
                                        val verdict = if (passed) {
                                            "[DB_TEST] PASS (ingredients=5, steps=3, favorite=true)"
                                        } else {
                                            "[DB_TEST] FAIL (expected 5/3/true, got $ingCount/$stepCount/$favOk)"
                                        }
                                        AppEventLogger.log("DB_TEST", verdict)
                                        verdict
                                    } catch (err: Exception) {
                                        val failMsg = "[DB_TEST] FAIL: ${err.message ?: err::class.java.simpleName}"
                                        AppEventLogger.log("DB_TEST", failMsg)
                                        failMsg
                                    } finally {
                                        runCatching { container.recipeRepository.deleteRecipe(testRecipeId) }
                                        runCatching { container.customListRepository.deleteCustomList(testListId) }
                                    }
                                },
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                            )
                        }

                        is ZbirkaRoute.RecipeDetail -> {
                            val resolveIngredientTooltip: suspend (String, String) -> Result<IngredientExplanation> = { ingredientName, recipeTitle ->
                                val cached = container.ingredientTooltipCache.get(ingredientName, activeLanguageTag)
                                if (cached != null) {
                                    Result.success(cached)
                                } else if (!container.networkChecker.isOnline()) {
                                    Result.failure(
                                        IllegalStateException(
                                            localizedContext.getString(R.string.ingredient_tooltip_offline_fallback),
                                        ),
                                    )
                                } else {
                                    val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                    if (apiKey == null) {
                                        Result.failure(
                                            IllegalStateException(
                                                localizedContext.getString(R.string.ingredient_tooltip_offline_fallback),
                                            ),
                                        )
                                    } else {
                                        container.geminiAiImportClient.explainIngredient(
                                            apiKey = apiKey,
                                            modelName = settings.aiModelName,
                                            ingredientName = ingredientName,
                                            recipeTitle = recipeTitle,
                                            targetLanguageTag = activeLanguageTag,
                                            provider = settings.aiProvider,
                                            customBaseUrl = settings.aiCustomBaseUrl,
                                            fallbackModels = activeFallbacks,
                                        ).onSuccess { explanation ->
                                            container.ingredientTooltipCache.put(activeLanguageTag, explanation)
                                        }
                                    }
                                }
                            }

                            val pagerRecipeIds = remember(route.recipeId, route.orderedRecipeIds, recipesById) {
                                val validOrdered = route.orderedRecipeIds.filter { it in recipesById }
                                if (validOrdered.isNotEmpty() && route.recipeId in validOrdered) {
                                    validOrdered
                                } else if (route.recipeId in recipesById) {
                                    listOf(route.recipeId)
                                } else {
                                    emptyList()
                                }
                            }

                            if (pagerRecipeIds.isEmpty()) {
                                LaunchedEffect(route.recipeId) { backStack = backStack.pop() }
                            } else {
                                val initialPage = remember(route.recipeId, pagerRecipeIds) {
                                    pagerRecipeIds.indexOf(route.recipeId).coerceAtLeast(0)
                                }
                                val detailPagerState = rememberPagerState(
                                    initialPage = initialPage,
                                    pageCount = { pagerRecipeIds.size },
                                )
                                HorizontalPager(
                                    state = detailPagerState,
                                    key = { idx -> pagerRecipeIds[idx].value },
                                    beyondViewportPageCount = 1,
                                    userScrollEnabled = pagerRecipeIds.size > 1,
                                    modifier = Modifier.fillMaxSize(),
                                ) { pageIndex ->
                                    val pageRecipeId = pagerRecipeIds[pageIndex]
                                    val pageRecipe = recipesById[pageRecipeId]
                                    if (pageRecipe != null) {
                                        RecipeDetailScreen(
                                            recipe = pageRecipe,
                                            linkedRecipesResolved = recipesById,
                                            onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                            onToggleFavorite = {
                                                scope.launch { container.recipeRepository.toggleFavorite(pageRecipe.id) }
                                            },
                                            onStartCookMode = { scaledRecipe ->
                                                backStack = backStack.push(
                                                    ZbirkaRoute.CookMode(
                                                        recipe = scaledRecipe,
                                                        selectedServings = scaledRecipe.servings.coerceAtLeast(1),
                                                    ),
                                                )
                                            },
                                            onAddToShoppingList = { scaledRecipe ->
                                                scope.launch {
                                                    val existing = container.shoppingRepository
                                                        .observeShoppingItems(ShoppingScope.RECIPE, "global")
                                                        .first()
                                                    val incoming = ShoppingListMerger.merge(
                                                        contributions = listOf(
                                                            ShoppingListMerger.RecipeContribution(
                                                                recipe = scaledRecipe,
                                                                targetServings = scaledRecipe.servings,
                                                            ),
                                                        ),
                                                        scope = ShoppingScope.RECIPE,
                                                        scopeId = "global",
                                                    )
                                                    val merged = ShoppingListMerger.mergeIntoExisting(
                                                        existing = existing,
                                                        incoming = incoming,
                                                        scope = ShoppingScope.RECIPE,
                                                        scopeId = "global",
                                                    )
                                                    container.shoppingRepository.replaceShoppingItems(
                                                        scope = ShoppingScope.RECIPE,
                                                        scopeId = "global",
                                                        items = merged,
                                                    )
                                                    AppEventLogger.log(
                                                        "SHOPPING",
                                                        "Added ${incoming.size} ingredients from '${scaledRecipe.title}' (${scaledRecipe.servings} servings)",
                                                    )
                                                }
                                            },
                                            onOpenShoppingList = {
                                                backStack = backStack.push(ZbirkaRoute.ShoppingList())
                                            },
                                            onManageListsForRecipe = {
                                                assignListsRecipeId = pageRecipe.id
                                                showCustomListsSheet = true
                                            },
                                            onDeleteRecipe = { toDelete ->
                                                scope.launch {
                                                    container.recipeRepository.deleteRecipe(toDelete.id)
                                                    AppEventLogger.log("RECIPE", "Deleted '${toDelete.title}'")
                                                    backStack = backStack.pop()
                                                }
                                            },
                                            onGenerateRecipeWithAi = { targetRecipe ->
                                                val prompt = "Create a complete, authentic recipe for \"${targetRecipe.title}\" for ${targetRecipe.servings.coerceAtLeast(1)} servings with exact metric ingredients, short description, and step-by-step instructions."
                                                runAiImport(
                                                    input = AiImportInput.RawText(prompt),
                                                    retryAction = {
                                                        runAiImport(
                                                            input = AiImportInput.RawText(prompt),
                                                            retryAction = {},
                                                            existingRecipeId = targetRecipe.id,
                                                        )
                                                    },
                                                    existingRecipeId = targetRecipe.id,
                                                )
                                            },
                                            onFillRecipeManually = { targetRecipe ->
                                                editorCoverImagePath = targetRecipe.coverImagePath
                                                val prefilledDraft = RecipeDraft(
                                                    id = DraftId(UUID.randomUUID().toString()),
                                                    title = targetRecipe.title,
                                                    description = targetRecipe.description,
                                                    type = targetRecipe.type,
                                                    difficulty = targetRecipe.difficulty,
                                                    prepTimeMinutes = targetRecipe.prepTimeMinutes,
                                                    cookTimeMinutes = targetRecipe.cookTimeMinutes,
                                                    servings = targetRecipe.servings.coerceAtLeast(1),
                                                    coverImagePath = targetRecipe.coverImagePath,
                                                    sourceType = targetRecipe.sourceType,
                                                    sourceUrl = targetRecipe.sourceUrl,
                                                    ingredientGroups = targetRecipe.ingredientGroups,
                                                    steps = targetRecipe.steps,
                                                    tags = targetRecipe.tags,
                                                    linkedRecipeIds = targetRecipe.linkedRecipes.map { it.linkedRecipeId },
                                                    updatedAtEpochMs = System.currentTimeMillis(),
                                                )
                                                backStack = backStack.push(
                                                    ZbirkaRoute.ManualEditor(
                                                        draft = prefilledDraft,
                                                        existingRecipeId = targetRecipe.id,
                                                    ),
                                                )
                                            },
                                            onStartStepTimer = { label, seconds ->
                                                AppEventLogger.log("TIMER", "Started '$label' (${seconds}s)")
                                                CookTimerStore.startTimer(baseContext, label, seconds)
                                            },
                                            onOpenLinkedRecipe = { linkedId ->
                                                if (linkedId in recipesById) {
                                                    backStack = backStack.push(ZbirkaRoute.RecipeDetail(linkedId))
                                                }
                                            },
                                            onSelectTag = { tagName ->
                                                val nextFilter = filter.copy(
                                                    favoritesOnly = false,
                                                    selectedTag = tagName,
                                                )
                                                activeSegment = HomeSegment.RECIPES
                                                selectedCustomListId = null
                                                filter = nextFilter
                                                persistFilterState(nextFilter, null)
                                                backStack = backStack.popToHome()
                                            },
                                            onResolveIngredientTooltip = resolveIngredientTooltip,
                                        )
                                    }
                                }
                            }
                        }

                        is ZbirkaRoute.CookMode -> {
                            CookModeScreen(
                                recipe = route.recipe,
                                selectedServings = route.selectedServings,
                                activeTimers = activeTimers,
                                isUkrainian = activeLanguageTag.startsWith("uk"),
                                hasApiKey = hasApiKey,
                                onExit = { backStack = backStack.pop() },
                                onStartTimer = { label, seconds ->
                                    AppEventLogger.log("TIMER", "Started '$label' (${seconds}s)")
                                    CookTimerStore.startTimer(baseContext, label, seconds)
                                },
                                onPauseTimer = { timerId -> CookTimerStore.pauseTimer(baseContext, timerId) },
                                onResumeTimer = { timerId -> CookTimerStore.resumeTimer(baseContext, timerId) },
                                onDismissTimer = { timerId -> CookTimerStore.dismissTimer(baseContext, timerId) },
                                onAskCookingAi = { question, recipeContext, history ->
                                    if (!container.networkChecker.isOnline()) {
                                        Result.failure(IllegalStateException(localizedContext.getString(R.string.import_error_offline)))
                                    } else {
                                        val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                        if (apiKey == null) {
                                            Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
                                        } else {
                                            container.geminiAiImportClient.answerCookingQuestion(
                                                apiKey = apiKey,
                                                modelName = settings.aiModelName,
                                                question = question,
                                                targetLanguageTag = activeLanguageTag,
                                                history = history,
                                                recipeContext = recipeContext,
                                                provider = settings.aiProvider,
                                                customBaseUrl = settings.aiCustomBaseUrl,
                                                fallbackModels = activeFallbacks,
                                            ).map { it.text }
                                        }
                                    }
                                },
                                onResolveIngredientTooltip = { ingredientName, recipeTitle ->
                                    val cached = container.ingredientTooltipCache.get(ingredientName, activeLanguageTag)
                                    if (cached != null) {
                                        Result.success(cached)
                                    } else if (!container.networkChecker.isOnline()) {
                                        Result.failure(
                                            IllegalStateException(
                                                localizedContext.getString(R.string.ingredient_tooltip_offline_fallback),
                                            ),
                                        )
                                    } else {
                                        val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                        if (apiKey == null) {
                                            Result.failure(
                                                IllegalStateException(
                                                    localizedContext.getString(R.string.ingredient_tooltip_offline_fallback),
                                                ),
                                            )
                                        } else {
                                            container.geminiAiImportClient.explainIngredient(
                                                apiKey = apiKey,
                                                modelName = settings.aiModelName,
                                                ingredientName = ingredientName,
                                                recipeTitle = recipeTitle,
                                                targetLanguageTag = activeLanguageTag,
                                                provider = settings.aiProvider,
                                                customBaseUrl = settings.aiCustomBaseUrl,
                                                fallbackModels = activeFallbacks,
                                            ).onSuccess { explanation ->
                                                container.ingredientTooltipCache.put(activeLanguageTag, explanation)
                                            }
                                        }
                                    }
                                },
                            )
                        }

                        is ZbirkaRoute.MenuEditor -> {
                            val existingMenu = route.initialDraft ?: route.menuId?.let { menusById[it] }
                            MenuEditorScreen(
                                existingMenu = existingMenu,
                                initialAiPlan = route.initialAiPlan,
                                autoOpenAiFill = route.autoOpenAiFill,
                                availableRecipes = allRecipes,
                                isUkrainian = activeLanguageTag.startsWith("uk"),
                                hasApiKey = hasApiKey,
                                onGenerateDishIngredients = { dishName, guests ->
                                    if (configuredProviders.isEmpty()) {
                                        Result.failure(
                                            IllegalStateException(
                                                localizedContext.getString(R.string.menu_dish_ai_no_key),
                                            ),
                                        )
                                    } else {
                                        runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                            container.geminiAiImportClient.generateDishIngredients(
                                                apiKey = key,
                                                modelName = model,
                                                dishName = dishName,
                                                guestCount = guests,
                                                targetLanguageTag = activeLanguageTag,
                                                provider = prov,
                                                customBaseUrl = baseUrl,
                                                fallbackModels = fallbacks,
                                            )
                                        }.fold(
                                            onSuccess = { Result.success(it) },
                                            onFailure = { err ->
                                                Result.failure(
                                                    IllegalStateException(
                                                        ImportErrorMapper.toUserMessage(localizedContext, err),
                                                    ),
                                                )
                                            },
                                        )
                                    }
                                },
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                onRequestDatePicker = { currentIso, onPicked ->
                                    runCatching {
                                        val initial = runCatching { LocalDate.parse(currentIso) }.getOrElse { LocalDate.now() }
                                        DatePickerDialog(
                                            baseContext,
                                            { _, year, monthZeroBased, dayOfMonth ->
                                                val picked = LocalDate.of(year, monthZeroBased + 1, dayOfMonth)
                                                onPicked(picked.toString())
                                            },
                                            initial.year,
                                            initial.monthValue - 1,
                                            initial.dayOfMonth,
                                        ).show()
                                    }.onFailure { err ->
                                        AppEventLogger.logException("MENU", "DatePickerDialog failed", err)
                                    }
                                },
                                onAutoSaveDraft = { draftMenu ->
                                    scope.launch {
                                        container.menuDraftStore.saveMenuDraft(draftMenu)
                                        AppEventLogger.log("MENU", "Saved isolated menu draft '${draftMenu.title}'")
                                    }
                                },
                                onDiscardDraft = {
                                    scope.launch {
                                        container.menuDraftStore.clearMenuDraft()
                                    }
                                },
                                onAiFillMenu = { rawListText, photoUri ->
                                    if (!container.networkChecker.isOnline()) {
                                        Result.failure(IllegalStateException(localizedContext.getString(R.string.offline_ai_unavailable)))
                                    } else {
                                        val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                        if (apiKey == null) {
                                            Result.failure(IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)))
                                        } else {
                                            val photoFile = photoUri?.let { copyUriToTempFile(it, "ai_menu_photo", "jpg") }
                                            try {
                                                container.geminiAiImportClient.generateMenuPlan(
                                                    apiKey = apiKey,
                                                    modelName = settings.aiModelName,
                                                    rawListText = rawListText.ifBlank { "Create a structured menu from this photo." },
                                                    libraryRecipeTitles = allRecipes.map { it.title },
                                                    targetLanguageTag = activeLanguageTag,
                                                    imageFiles = listOfNotNull(photoFile),
                                                    provider = settings.aiProvider,
                                                    customBaseUrl = settings.aiCustomBaseUrl,
                                                    fallbackModels = activeFallbacks,
                                                    libraryRecipes = allRecipes.filterNot { it.isEmptyStub }.map { it.id.value to it.title },
                                                )
                                            } finally {
                                                photoFile?.delete()
                                            }
                                        }
                                    }
                                },
                                onSave = { savedMenu ->
                                    scope.launch {
                                        container.menuRepository.upsertMenu(savedMenu.copy(isDraft = false))
                                        container.menuDraftStore.clearMenuDraft()
                                        syncMenuShoppingList(savedMenu)
                                        ua.zbirka.app.data.media.MenuReminderScheduler.rescheduleIfEnabled(
                                            localizedContext,
                                            savedMenu,
                                            allRecipes.associateBy { it.id },
                                        )
                                        AppEventLogger.log("MENU", "Saved menu '${savedMenu.title}'")
                                        backStack = backStack.pop()
                                        if (existingMenu == null || existingMenu.isDraft) {
                                            backStack = backStack.push(ZbirkaRoute.MenuDetail(savedMenu.id))
                                        }
                                    }
                                },
                            )
                        }

                        is ZbirkaRoute.MenuDetail -> {
                            val menu = menusById[route.menuId]
                            if (menu == null) {
                                LaunchedEffect(route.menuId) { backStack = backStack.pop() }
                            } else {
                                val menuShoppingFlow = remember(menu.id) {
                                    container.shoppingRepository.observeShoppingItems(ShoppingScope.MENU, menu.id.value)
                                }
                                val shoppingItems by menuShoppingFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                                MenuDetailScreen(
                                    menu = menu,
                                    availableRecipes = visibleLibraryRecipes,
                                    recipesById = recipesById,
                                    shoppingItems = shoppingItems,
                                    isUkrainian = activeLanguageTag.startsWith("uk"),
                                    hasApiKey = hasApiKey,
                                    onGenerateMenuTips = { menuTitle, guests, dishTitles ->
                                        if (configuredProviders.isEmpty()) {
                                            Result.failure(IllegalStateException("No API key"))
                                        } else {
                                            runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                                container.geminiAiImportClient.generateMenuTips(
                                                    apiKey = key,
                                                    modelName = model,
                                                    menuTitle = menuTitle,
                                                    guestCount = guests,
                                                    dishTitles = dishTitles,
                                                    targetLanguageTag = activeLanguageTag,
                                                    provider = prov,
                                                    customBaseUrl = baseUrl,
                                                    fallbackModels = fallbacks,
                                                )
                                            }
                                        }
                                    },
                                    onGenerateDishIngredients = { dishName, guests ->
                                        if (configuredProviders.isEmpty()) {
                                            Result.failure(
                                                IllegalStateException(
                                                    localizedContext.getString(R.string.menu_dish_ai_no_key),
                                                ),
                                            )
                                        } else {
                                            runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                                container.geminiAiImportClient.generateDishIngredients(
                                                    apiKey = key,
                                                    modelName = model,
                                                    dishName = dishName,
                                                    guestCount = guests,
                                                    targetLanguageTag = activeLanguageTag,
                                                    provider = prov,
                                                    customBaseUrl = baseUrl,
                                                    fallbackModels = fallbacks,
                                                )
                                            }.fold(
                                                onSuccess = { Result.success(it) },
                                                onFailure = { err ->
                                                    Result.failure(
                                                        IllegalStateException(
                                                            ImportErrorMapper.toUserMessage(localizedContext, err),
                                                        ),
                                                    )
                                                },
                                            )
                                        }
                                    },
                                    onBack = {
                                        coverExplicitlyRemoved = false
                                        backStack = backStack.pop()
                                    },
                                    onUpdateMenu = { updated ->
                                        scope.launch {
                                            container.menuRepository.upsertMenu(updated)
                                            syncMenuShoppingList(updated)
                                            ua.zbirka.app.data.media.MenuReminderScheduler.rescheduleIfEnabled(
                                                localizedContext,
                                                updated,
                                                allRecipes.associateBy { it.id },
                                            )
                                        }
                                    },
                                    onOpenShoppingList = {
                                        backStack = backStack.push(ZbirkaRoute.ShoppingList())
                                    },
                                    onAddMenuToGlobalShoppingList = { currentMenu ->
                                        val incoming = container.buildMergedMenuShoppingListUseCase(currentMenu, recipesById)
                                        if (incoming.isNotEmpty()) {
                                            scope.launch {
                                                val existing = container.shoppingRepository
                                                    .observeShoppingItems(ShoppingScope.RECIPE, "global")
                                                    .first()
                                                val merged = ShoppingListMerger.mergeIntoExisting(
                                                    existing = existing,
                                                    incoming = incoming,
                                                    scope = ShoppingScope.RECIPE,
                                                    scopeId = "global",
                                                )
                                                container.shoppingRepository.replaceShoppingItems(
                                                    scope = ShoppingScope.RECIPE,
                                                    scopeId = "global",
                                                    items = merged,
                                                )
                                                AppEventLogger.log(
                                                    "SHOPPING",
                                                    "Added ${incoming.size} items from menu '${currentMenu.title}' to global shopping list",
                                                )
                                            }
                                        }
                                        incoming.size
                                    },
                                    onAddDishIngredientsToGlobalShoppingList = { dishTitle, dishIngredients ->
                                        if (dishIngredients.isNotEmpty()) {
                                            val syntheticRecipe = Recipe(
                                                id = RecipeId("dish_${UUID.randomUUID().toString().take(8)}"),
                                                title = dishTitle,
                                                servings = 1,
                                                ingredientGroups = listOf(
                                                    ua.zbirka.app.domain.model.IngredientGroup(
                                                        title = null,
                                                        ingredients = dishIngredients,
                                                    ),
                                                ),
                                            )
                                            val incoming = ShoppingListMerger.merge(
                                                contributions = listOf(
                                                    ShoppingListMerger.RecipeContribution(
                                                        recipe = syntheticRecipe,
                                                        targetServings = 1,
                                                    ),
                                                ),
                                                scope = ShoppingScope.RECIPE,
                                                scopeId = "global",
                                            )
                                            if (incoming.isNotEmpty()) {
                                                scope.launch {
                                                    val existing = container.shoppingRepository
                                                        .observeShoppingItems(ShoppingScope.RECIPE, "global")
                                                        .first()
                                                    val merged = ShoppingListMerger.mergeIntoExisting(
                                                        existing = existing,
                                                        incoming = incoming,
                                                        scope = ShoppingScope.RECIPE,
                                                        scopeId = "global",
                                                    )
                                                    container.shoppingRepository.replaceShoppingItems(
                                                        scope = ShoppingScope.RECIPE,
                                                        scopeId = "global",
                                                        items = merged,
                                                    )
                                        AppEventLogger.log(
                                            "SHOPPING",
                                            "Added ${incoming.size} items from dish '$dishTitle' to global shopping list",
                                        )
                                                }
                                            }
                                        }
                                    },
                                    onSaveDishToRecipes = { dishTitle, dishIngredients, dishServings ->
                                        val newDraft = RecipeDraft(
                                            id = DraftId(UUID.randomUUID().toString()),
                                            title = dishTitle,
                                            servings = dishServings.coerceAtLeast(1),
                                            ingredientGroups = listOf(
                                                ua.zbirka.app.domain.model.IngredientGroup(
                                                    title = null,
                                                    ingredients = dishIngredients,
                                                ),
                                            ),
                                            steps = listOf(
                                                ua.zbirka.app.domain.model.Step(
                                                    order = 1,
                                                    instruction = if (activeLanguageTag.startsWith("uk")) {
                                                        "Підготуйте всі інгредієнти та приготуйте «$dishTitle» за класичною технологією."
                                                    } else {
                                                        "Prepare all ingredients and cook “$dishTitle” following classic technique."
                                                    },
                                                ),
                                            ),
                                            sourceType = SourceType.MANUAL,
                                            updatedAtEpochMs = System.currentTimeMillis(),
                                        )
                                        commitDraftAndOpenRecipe(newDraft, existingRecipeId = null)
                                    },
                                    onAiParseDishesForSection = { rawText, guests ->
                                        runAcrossConfiguredProviders { prov, key, model, fallbacks, baseUrl ->
                                            container.geminiAiImportClient.generateMenuPlan(
                                                apiKey = key,
                                                modelName = model,
                                                rawListText = "$rawText ($guests guests)",
                                                libraryRecipeTitles = visibleLibraryRecipes.map { it.title },
                                                targetLanguageTag = activeLanguageTag,
                                                provider = prov,
                                                customBaseUrl = baseUrl,
                                                fallbackModels = fallbacks,
                                                libraryRecipes = visibleLibraryRecipes.filterNot { it.isEmptyStub }.map { it.id.value to it.title },
                                            )
                                        }.map { plan ->
                                            val isUk = activeLanguageTag.startsWith("uk")
                                            plan.courses.flatMap { c -> c.resolvedDishes() }.mapIndexedNotNull { idx, dishDto ->
                                                val cleanTitle = dishDto.title.trim()
                                                if (cleanTitle.isEmpty()) return@mapIndexedNotNull null
                                                val parsedIngs = dishDto.ingredients.mapIndexedNotNull { iIdx, ingDto ->
                                                    val cName = ingDto.name.trim()
                                                    if (cName.isEmpty()) return@mapIndexedNotNull null
                                                    val unitStr = ingDto.unit?.trim()?.let { rawU ->
                                                        if (isUk) ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.normalizeUnitToUkrainian(rawU) else rawU
                                                    }
                                                    val (nAmt, mUnit, cUnit) = ua.zbirka.app.data.ai.MetricUnitNormalizer.normalizeMeasurement(
                                                        amount = ingDto.amount,
                                                        rawUnit = unitStr,
                                                    )
                                                    ua.zbirka.app.domain.model.Ingredient(
                                                        id = "sec_ai_${UUID.randomUUID().toString().take(8)}_$iIdx",
                                                        name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(cName),
                                                        amount = nAmt,
                                                        unit = mUnit,
                                                        customUnit = cUnit,
                                                        note = ingDto.note?.trim()?.takeIf { it.isNotEmpty() },
                                                    )
                                                }
                                                val matchedById = dishDto.matchedRecipeId
                                                    ?.trim()
                                                    ?.takeIf { it.isNotEmpty() }
                                                    ?.let { id -> visibleLibraryRecipes.firstOrNull { !it.isEmptyStub && it.id.value == id } }
                                                val matched = matchedById
                                                    ?: ua.zbirka.app.domain.policy.MenuDishLinkPolicy.findBestMatchingRecipe(cleanTitle, visibleLibraryRecipes)
                                                if (matched != null) {
                                                    ua.zbirka.app.domain.model.MenuDish(
                                                        recipeId = matched.id,
                                                        order = idx + 1,
                                                        servingsOverride = if (dishDto.isPortioned == true) guests else null,
                                                        ingredients = parsedIngs.ifEmpty { matched.allIngredients },
                                                        isPortionedOverride = dishDto.isPortioned,
                                                    )
                                                } else {
                                                    ua.zbirka.app.domain.policy.MenuDishLinkPolicy.createUnlinkedDish(
                                                        title = cleanTitle,
                                                        order = idx + 1,
                                                        servingsOverride = if (dishDto.isPortioned == true) guests else null,
                                                        quantityLabel = dishDto.portionHint,
                                                    ).copy(
                                                        ingredients = parsedIngs,
                                                        isPortionedOverride = dishDto.isPortioned,
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onOpenRecipe = { recipeId ->
                                        val target = recipesById[recipeId]
                                        if (target != null && !target.isEmptyStub) {
                                            backStack = backStack.push(ZbirkaRoute.RecipeDetail(recipeId))
                                        }
                                    },
                                    onStartCookingMenu = { currentMenu ->
                                        val combined = MenuSchedulePolicy.buildCombinedMenuCookRecipe(
                                            menu = currentMenu,
                                            recipesById = recipesById,
                                        )
                                        backStack = backStack.push(ZbirkaRoute.CookMode(combined))
                                    },
                                    onEditMenu = { currentMenu ->
                                        backStack = backStack.push(ZbirkaRoute.MenuEditor(currentMenu.id))
                                    },
                                    onDuplicateMenu = { currentMenu -> duplicateMenu(currentMenu) },
                                    onDeleteMenu = { currentMenu ->
                                        scope.launch {
                                            container.shoppingRepository.clearScope(ShoppingScope.MENU, currentMenu.id.value)
                                            container.menuRepository.deleteMenu(currentMenu.id)
                                            ua.zbirka.app.data.media.MenuReminderScheduler.clearAndCancelForMenu(localizedContext, currentMenu.id)
                                            AppEventLogger.log("MENU", "Deleted menu '${currentMenu.title}'")
                                            backStack = backStack.pop()
                                        }
                                    },
                                )
                            }
                        }

                        is ZbirkaRoute.ShoppingList -> {
                            val menu = route.menuId?.let { menusById[it] }
                            val isGlobal = route.scope == ShoppingScope.RECIPE && route.scopeId == "global"
                            val scopedFlow = remember(route.scope, route.scopeId) {
                                container.shoppingRepository.observeShoppingItems(route.scope, route.scopeId)
                            }
                            val scopedItems by scopedFlow.collectAsStateWithLifecycle(
                                initialValue = if (isGlobal) globalShoppingItems else emptyList(),
                            )
                            val shoppingItems = if (isGlobal) globalShoppingItems else scopedItems

                            ShoppingListScreen(
                                title = menu?.title.orEmpty(),
                                items = shoppingItems,
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                onToggleItemChecked = { itemId, isChecked ->
                                    scope.launch {
                                        container.shoppingRepository.toggleItemChecked(itemId, isChecked)
                                    }
                                },
                                onAddItem = { rawText ->
                                    scope.launch {
                                        val parsed = IngredientParser.parse(rawText)
                                        val cleanName = parsed.name.ifBlank { rawText.trim() }
                                        if (parsed.amount == null &&
                                            DuplicateDetectionPolicy.isDuplicateShoppingItem(cleanName, shoppingItems)
                                        ) {
                                            return@launch
                                        }
                                        val item = ShoppingItem(
                                            id = UUID.randomUUID().toString(),
                                            scope = route.scope,
                                            scopeId = route.scopeId,
                                            name = cleanName,
                                            normalizedName = parsed.normalizedName,
                                            amount = parsed.amount,
                                            amountMax = parsed.amountMax,
                                            unit = parsed.unit,
                                            customUnit = parsed.customUnit,
                                            formattedAmount = PortionScaler.formatAmount(parsed.amount, parsed.amountMax, parsed.unit),
                                            note = parsed.note,
                                            isChecked = false,
                                        )
                                        val merged = ShoppingListMerger.mergeIntoExisting(
                                            existing = shoppingItems,
                                            incoming = listOf(item),
                                            scope = route.scope,
                                            scopeId = route.scopeId,
                                        )
                                        container.shoppingRepository.replaceShoppingItems(
                                            scope = route.scope,
                                            scopeId = route.scopeId,
                                            items = merged,
                                        )
                                    }
                                },
                                onDeleteItem = { itemId ->
                                    scope.launch {
                                        container.shoppingRepository.deleteShoppingItem(itemId)
                                    }
                                },
                                onClearChecked = {
                                    scope.launch {
                                        container.shoppingRepository.clearChecked(route.scope, route.scopeId)
                                    }
                                },
                                onClearAll = {
                                    scope.launch {
                                        container.shoppingRepository.clearScope(route.scope, route.scopeId)
                                    }
                                },
                            )
                        }

                        ZbirkaRoute.AiCookingChat -> {
                            val recentTitles = remember(allRecipes) {
                                allRecipes
                                    .sortedByDescending { it.updatedAtEpochMs }
                                    .map { it.title }
                                    .filter { it.isNotBlank() }
                                    .take(4)
                            }
                            AiCookingChatScreen(
                                hasApiKey = hasApiKey,
                                isOnline = container.networkChecker.isOnline(),
                                recentRecipeTitles = recentTitles,
                                isUkrainian = activeLanguageTag.startsWith("uk"),
                                onOpenSettings = { backStack = backStack.push(ZbirkaRoute.Settings) },
                                onBack = {
                                    coverExplicitlyRemoved = false
                                    backStack = backStack.pop()
                                },
                                onSaveStructuredRecipe = { draft ->
                                    editorCoverImagePath = draft.coverImagePath
                                    backStack = backStack.push(ZbirkaRoute.ManualEditor(draft = draft))
                                },
                                onSaveMessageAsRecipe = { messageText ->
                                    runAiImport(
                                        input = AiImportInput.RawText(text = messageText),
                                        retryAction = {
                                            runAiImport(
                                                input = AiImportInput.RawText(text = messageText),
                                                retryAction = {},
                                            )
                                        },
                                    )
                                },
                                onAskQuestion = { question, history ->
                                    if (!container.networkChecker.isOnline()) {
                                        Result.failure(
                                            IllegalStateException(localizedContext.getString(R.string.offline_ai_unavailable)),
                                        )
                                    } else {
                                        val apiKey = container.secretStore.readApiKey(settings.aiProvider)
                                        if (apiKey == null) {
                                            Result.failure(
                                                IllegalStateException(localizedContext.getString(R.string.settings_ai_key_missing)),
                                            )
                                        } else {
                                            container.geminiAiImportClient.answerCookingQuestion(
                                                apiKey = apiKey,
                                                modelName = settings.aiModelName,
                                                question = question,
                                                targetLanguageTag = activeLanguageTag,
                                                history = history,
                                                provider = settings.aiProvider,
                                                customBaseUrl = settings.aiCustomBaseUrl,
                                                fallbackModels = activeFallbacks,
                                            ).fold(
                                                onSuccess = { Result.success(it) },
                                                onFailure = { err ->
                                                    AppEventLogger.logException("CHAT", "Cooking chat failed (model=${settings.aiModelName})", err)
                                                    Result.failure(
                                                        IllegalStateException(
                                                            ImportErrorMapper.toUserMessage(localizedContext, err),
                                                        ),
                                                    )
                                                },
                                            )
                                        }
                                    }
                                },
                            )
                        }
                    }
                }

                // Root-level Quick Preview overlay so the dimming scrim covers the entire screen including top header
                AnimatedVisibility(
                    visible = quickPreviewRecipe != null,
                    enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    lastQuickPreviewRecipe?.let { previewRecipe ->
                        QuickPreviewSheet(
                            recipe = previewRecipe,
                            onDismiss = { quickPreviewRecipe = null },
                            onOpenRecipe = { recipe ->
                                quickPreviewRecipe = null
                                backStack = backStack.push(
                                    ZbirkaRoute.RecipeDetail(
                                        recipeId = recipe.id,
                                        orderedRecipeIds = filteredRecipes.map { it.id },
                                    ),
                                )
                            },
                            onStartCookMode = { recipe ->
                                quickPreviewRecipe = null
                                backStack = backStack.push(ZbirkaRoute.CookMode(recipe))
                            },
                            sheetModifier = Modifier.animateEnterExit(
                                enter = slideInVertically(
                                    animationSpec = tween(ZbirkaMotion.ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it },
                                ),
                                exit = slideOutVertically(
                                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                    targetOffsetY = { it },
                                ),
                            ),
                        )
                    }
                }

                // Left "+ Add recipe" popover menu (Create manually / Paste text AI)
                AnimatedVisibility(
                    visible = showAddRecipeSheet,
                    enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    AddRecipeActionSheet(
                        onDismiss = { showAddRecipeSheet = false },
                        hasApiKey = hasApiKey,
                        onOpenSettings = {
                            showAddRecipeSheet = false
                            backStack = backStack.push(ZbirkaRoute.Settings)
                        },
                        onCreateManually = {
                            showAddRecipeSheet = false
                            editorCoverImagePath = null
                            backStack = backStack.push(ZbirkaRoute.ManualEditor(draft = null))
                        },
                        onPasteTextAi = {
                            showAddRecipeSheet = false
                            aiErrorMessage = null
                            showPasteTextAiDialog = true
                        },
                    )
                }

                // Pure full-screen fade on the scrim so dimming covers 100% of screen edges with zero gap
                AnimatedVisibility(
                    visible = showAiActionSheet,
                    enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    AiActionSheet(
                        anchor = aiMenuAnchor,
                        onDismiss = { showAiActionSheet = false },
                        onOpenCookingChat = {
                            showAiActionSheet = false
                            backStack = backStack.push(ZbirkaRoute.AiCookingChat)
                        },
                        onVoiceImport = {
                            showAiActionSheet = false
                            aiErrorMessage = null
                            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE,
                                    if (activeLanguageTag.startsWith("uk")) "uk-UA" else "en-US",
                                )
                                putExtra(RecognizerIntent.EXTRA_PROMPT, localizedContext.getString(R.string.voice_prompt_hint))
                            }
                            runCatching { voiceSpeechLauncher.launch(speechIntent) }
                                .onFailure {
                                    showPasteTextAiDialog = true
                                }
                        },
                        onTakePhotoImport = {
                            showAiActionSheet = false
                            aiErrorMessage = null
                            val hasCameraPerm = ContextCompat.checkSelfPermission(
                                baseContext,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasCameraPerm) {
                                launchCameraCapture()
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        onPhotoOrVideoImport = {
                            showAiActionSheet = false
                            aiErrorMessage = null
                            runCatching {
                                visualMediaImportPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
                                )
                            }.onFailure { err ->
                                AppEventLogger.logException("MEDIA", "PickVisualMedia unavailable, falling back to photo picker", err)
                                runCatching { photoImportPicker.launch("image/*") }
                            }
                        },
                        onLinkImport = {
                            showAiActionSheet = false
                            aiErrorMessage = null
                            showLinkImportDialog = true
                        },
                    )
                }

                AnimatedVisibility(
                    visible = showNonRecipeError,
                    enter = fadeIn(tween(ZbirkaMotion.DIALOG_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                ) {
                    NonRecipeErrorOverlay(
                        phraseIndex = nonRecipePhraseIndex,
                        canRetry = lastFailedInput != null,
                        onBack = { showNonRecipeError = false },
                        onRetry = {
                            showNonRecipeError = false
                            lastFailedInput?.invoke()
                        },
                    )
                }

                if (showCustomListsSheet) {
                    CustomListsSheet(
                        lists = remember(customLists, allRecipes) {
                            val liveIds = allRecipes.map { it.id }.toSet()
                            customLists.map { cl -> cl.copy(recipeIds = cl.recipeIds.filter { it in liveIds }.toSet()) }
                        },
                        assignRecipeId = assignListsRecipeId,
                        allRecipes = allRecipes,
                        initialEditingListId = editingCustomListId,
                        onDismiss = {
                            showCustomListsSheet = false
                            assignListsRecipeId = null
                            editingCustomListId = null
                        },
                        onRenameList = { listId, newName ->
                            scope.launch {
                                container.customListRepository.renameCustomList(listId, newName)
                            }
                        },
                        onCreateList = { rawName ->
                            scope.launch {
                                val name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(rawName)
                                if (name.isEmpty()) return@launch
                                val listId = CustomListId(UUID.randomUUID().toString())
                                val now = System.currentTimeMillis()
                                val recipeId = assignListsRecipeId
                                val newList = CustomList(
                                    id = listId,
                                    name = name,
                                    recipeIds = if (recipeId != null) setOf(recipeId) else emptySet(),
                                    createdAtEpochMs = now,
                                    updatedAtEpochMs = now,
                                )
                                container.customListRepository.upsertCustomList(newList)
                                if (recipeId != null) {
                                    container.customListRepository.setRecipeMembership(
                                        listId = listId,
                                        recipeId = recipeId,
                                        isMember = true,
                                    )
                                }
                            }
                        },
                        onDeleteList = { listId ->
                            scope.launch {
                                if (selectedCustomListId == listId) {
                                    selectedCustomListId = null
                                }
                                container.customListRepository.deleteCustomList(listId)
                            }
                        },
                        onToggleMembership = { listId, recipeId, isMember ->
                            scope.launch {
                                container.customListRepository.setRecipeMembership(listId, recipeId, isMember)
                            }
                        },
                    )
                }

                if (showPasteTextAiDialog) {
                    var rawRecipeInput by remember { mutableStateOf("") }
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val spacing = ZbirkaTheme.spacing
                    val sizes = ZbirkaTheme.sizes
                    val shapes = ZbirkaTheme.shapes
                    AlertDialog(
                        onDismissRequest = { showPasteTextAiDialog = false },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(R.string.paste_text_ai_modal_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            val pasteFocusRequester = remember { FocusRequester() }
                            val pasteInteractionSource = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.chooserTileMinHeight)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.outline, shapes.button)
                                    .clickable(
                                        interactionSource = pasteInteractionSource,
                                        indication = null,
                                    ) {
                                        pasteFocusRequester.requestFocus()
                                    }
                                    .padding(spacing.sm),
                            ) {
                                if (rawRecipeInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.paste_text_ai_modal_hint),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                    )
                                }
                                BasicTextField(
                                    value = rawRecipeInput,
                                    onValueChange = { rawRecipeInput = it },
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = sizes.chooserTileMinHeight)
                                        .focusRequester(pasteFocusRequester),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = rawRecipeInput.isNotBlank(),
                                onClick = {
                                    val submitted = rawRecipeInput.trim()
                                    showPasteTextAiDialog = false
                                    if (submitted.isNotEmpty()) {
                                        val isBareUrl = Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(submitted) &&
                                            android.webkit.URLUtil.isValidUrl(submitted)
                                        if (isBareUrl) {
                                            processLinkOrTextInput(submitted)
                                        } else {
                                            runAiImport(
                                                input = AiImportInput.RawText(submitted),
                                                retryAction = {
                                                    runAiImport(
                                                        input = AiImportInput.RawText(submitted),
                                                        retryAction = {},
                                                    )
                                                },
                                            )
                                        }
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.paste_text_ai_modal_action),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showPasteTextAiDialog = false }) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = typography.button,
                                    color = colors.ink,
                                )
                            }
                        },
                    )
                }

                if (showLinkImportDialog) {
                    var linkInput by remember { mutableStateOf("") }
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val spacing = ZbirkaTheme.spacing
                    val sizes = ZbirkaTheme.sizes
                    val shapes = ZbirkaTheme.shapes
                    AlertDialog(
                        onDismissRequest = { showLinkImportDialog = false },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(R.string.link_modal_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizes.searchBarHeight)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.outline, shapes.button)
                                    .padding(horizontal = spacing.md),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (linkInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.link_modal_hint),
                                        style = typography.body,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                BasicTextField(
                                    value = linkInput,
                                    onValueChange = { linkInput = it },
                                    singleLine = true,
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = linkInput.isNotBlank(),
                                onClick = {
                                    val submitted = linkInput.trim()
                                    showLinkImportDialog = false
                                    if (submitted.isNotEmpty()) {
                                        processLinkOrTextInput(submitted)
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.link_modal_import),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showLinkImportDialog = false }) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = typography.button,
                                    color = colors.ink,
                                )
                            }
                        },
                    )
                }

                // Explicit feedback modal for restricted/auth-walled/failed links (e.g. Instagram Reels login wall)
                val restrictedUrl = linkRestrictedFallbackUrl
                if (restrictedUrl != null) {
                    var manualCaptionInput by remember(restrictedUrl) { mutableStateOf("") }
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val spacing = ZbirkaTheme.spacing
                    val sizes = ZbirkaTheme.sizes
                    val shapes = ZbirkaTheme.shapes
                    AlertDialog(
                        onDismissRequest = { linkRestrictedFallbackUrl = null },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(R.string.link_restricted_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Text(
                                    text = stringResource(R.string.link_restricted_body),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = sizes.menuNotesMinHeight)
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.outline, shapes.button)
                                        .padding(spacing.sm),
                                ) {
                                    if (manualCaptionInput.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.link_paste_caption_hint),
                                            style = typography.body,
                                            color = colors.inkMuted,
                                        )
                                    }
                                    BasicTextField(
                                        value = manualCaptionInput,
                                        onValueChange = { manualCaptionInput = it },
                                        textStyle = typography.body.copy(color = colors.ink),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = manualCaptionInput.isNotBlank(),
                                onClick = {
                                    val pastedText = manualCaptionInput.trim()
                                    linkRestrictedFallbackUrl = null
                                    if (pastedText.isNotEmpty()) {
                                        AppEventLogger.log("LINK", "User pasted manual caption (${pastedText.length} chars) for restricted link")
                                        runAiImport(
                                            input = AiImportInput.RawText(pastedText, sourceUrl = restrictedUrl),
                                            retryAction = {
                                                runAiImport(
                                                    input = AiImportInput.RawText(pastedText, sourceUrl = restrictedUrl),
                                                    retryAction = {},
                                                )
                                            },
                                        )
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.link_paste_text_action),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        },
                        dismissButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                TextButton(
                                    onClick = {
                                        val pastedText = manualCaptionInput.trim()
                                        linkRestrictedFallbackUrl = null
                                        AppEventLogger.log(
                                            "LINK",
                                            "Opening manual editor from restricted link fallback (captionChars=${pastedText.length})",
                                        )
                                        editorCoverImagePath = null
                                        backStack = backStack.push(
                                            ZbirkaRoute.ManualEditor(
                                                draft = RecipeDraft(
                                                    id = DraftId(UUID.randomUUID().toString()),
                                                    sourceType = SourceType.LINK,
                                                    sourceUrl = restrictedUrl,
                                                    rawInputText = pastedText.ifEmpty { null },
                                                    updatedAtEpochMs = System.currentTimeMillis(),
                                                ),
                                            ),
                                        )
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.link_open_editor_action),
                                        style = typography.button,
                                        color = colors.accent,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        linkRestrictedFallbackUrl = null
                                        processLinkOrTextInput(restrictedUrl)
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.create_ai_error_retry),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                                TextButton(onClick = { linkRestrictedFallbackUrl = null }) {
                                    Text(
                                        text = stringResource(R.string.action_cancel),
                                        style = typography.button,
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                        },
                    )
                }

                if (showHomeApiKeyDialog) {
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val spacing = ZbirkaTheme.spacing
                    val sizes = ZbirkaTheme.sizes
                    val shapes = ZbirkaTheme.shapes
                    var keyInput by remember { mutableStateOf("") }
                    AlertDialog(
                        onDismissRequest = { showHomeApiKeyDialog = false },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(R.string.settings_ai_key_label),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
                            val step1Prefix = stringResource(R.string.home_api_key_step_1_prefix)
                            val step1Link = stringResource(R.string.home_api_key_step_1_link)
                            val step1Suffix = stringResource(R.string.home_api_key_step_1_suffix)
                            val step1Text = androidx.compose.ui.text.buildAnnotatedString {
                                append(step1Prefix)
                                pushStyle(
                                    androidx.compose.ui.text.SpanStyle(
                                        color = colors.accent,
                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                    ),
                                )
                                append(step1Link)
                                pop()
                                append(step1Suffix)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    Text(
                                        text = step1Text,
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                        modifier = Modifier.clickable {
                                            runCatching { uriHandler.openUri("https://aistudio.google.com/apikey") }
                                        },
                                    )
                                    Text(
                                        text = stringResource(R.string.home_api_key_step_2),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                    Text(
                                        text = stringResource(R.string.home_api_key_step_3),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(sizes.searchBarHeight)
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .padding(horizontal = spacing.md),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (keyInput.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.settings_ai_key_hint),
                                            style = typography.body,
                                            color = colors.inkMuted,
                                        )
                                    }
                                    BasicTextField(
                                        value = keyInput,
                                        onValueChange = { keyInput = it },
                                        singleLine = true,
                                        textStyle = typography.body.copy(color = colors.ink),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(
                                enabled = keyInput.isNotBlank(),
                                onClick = {
                                    container.secretStore.saveApiKey(settings.aiProvider, keyInput.trim())
                                    apiKeyRevision += 1
                                    AppEventLogger.log("SETTINGS", "Saved API key from Home onboarding (${settings.aiProvider.id})")
                                    showHomeApiKeyDialog = false
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.action_save),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showHomeApiKeyDialog = false }) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = typography.button,
                                    color = colors.ink,
                                )
                            }
                        },
                    )
                }

                val pendingUpdate = availableUpdateRelease
                if (pendingUpdate != null) {
                    AppUpdateDialog(
                        release = pendingUpdate,
                        languageTag = activeLanguageTag,
                        downloadState = apkDownloadState,
                        onDismiss = {
                            activeDownloadJob?.cancel()
                            activeDownloadJob = null
                            apkDownloadState = ApkDownloadState.Idle
                            availableUpdateRelease = null
                        },
                        onStartUpdate = {
                            startInAppUpdate(pendingUpdate)
                        },
                        onOpenInstallSettings = {
                            runCatching {
                                unknownSourcesLauncher.launch(
                                    AppUpdateInstaller.createUnknownSourcesSettingsIntent(baseContext),
                                )
                            }.onFailure { err ->
                                AppEventLogger.logException("UPDATE", "Failed to open unknown sources settings", err)
                            }
                        },
                        onCancelDownload = {
                            activeDownloadJob?.cancel()
                            activeDownloadJob = null
                            apkDownloadState = ApkDownloadState.Idle
                        },
                    )
                }

                // Surface AI/import errors cleanly when triggered from Home or Manual Editor
                val visibleGlobalError = aiErrorMessage
                if (visibleGlobalError != null) {
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val isKeyError = !hasApiKey ||
                        visibleGlobalError.contains("API key", ignoreCase = true) ||
                        visibleGlobalError.contains("ключ", ignoreCase = true)
                    AlertDialog(
                        onDismissRequest = { aiErrorMessage = null },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(
                                    if (isKeyError) R.string.ai_missing_key_title else R.string.import_error_dialog_title,
                                ),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            if (isKeyError) {
                                MissingApiKeyCard(
                                    onOpenSettings = {
                                        aiErrorMessage = null
                                        backStack = backStack.push(ZbirkaRoute.Settings)
                                    },
                                    onRetry = {
                                        aiErrorMessage = null
                                        lastFailedInput?.invoke()
                                    },
                                )
                            } else {
                                Text(
                                    text = visibleGlobalError,
                                    style = typography.body,
                                    color = colors.inkMuted,
                                )
                            }
                        },
                        confirmButton = {
                            if (!isKeyError) {
                                TextButton(
                                    onClick = {
                                        aiErrorMessage = null
                                        lastFailedInput?.invoke()
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.create_ai_error_retry),
                                        style = typography.button,
                                        color = colors.accent,
                                    )
                                }
                            }
                        },
                        dismissButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(ZbirkaTheme.spacing.xs)) {
                                if (!isKeyError && !failedImportExtractedText.isNullOrBlank()) {
                                    TextButton(
                                        onClick = {
                                            val fallbackText = failedImportExtractedText
                                            val fallbackUrl = failedImportSourceUrl
                                            aiErrorMessage = null
                                            failedImportExtractedText = null
                                            failedImportSourceUrl = null
                                            editorCoverImagePath = null
                                            backStack = backStack.push(
                                                ZbirkaRoute.ManualEditor(
                                                    draft = RecipeDraft(
                                                        id = DraftId(UUID.randomUUID().toString()),
                                                        sourceType = if (fallbackUrl != null) SourceType.LINK else SourceType.TEXT,
                                                        sourceUrl = fallbackUrl,
                                                        rawInputText = fallbackText,
                                                        updatedAtEpochMs = System.currentTimeMillis(),
                                                    ),
                                                ),
                                            )
                                        },
                                    ) {
                                        Text(
                                            text = stringResource(R.string.link_open_editor_action),
                                            style = typography.button,
                                            color = colors.accent,
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        aiErrorMessage = null
                                        failedImportExtractedText = null
                                        failedImportSourceUrl = null
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_close),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                            }
                        },
                    )
                }

                // Intermediate staging sheet for Multi-Photo & Video imports
                val pendingMedia = pendingMediaCaptionImport
                if (pendingMedia != null) {
                    val (isVideoImport, mediaUris) = pendingMedia
                    ua.zbirka.app.ui.components.MediaImportCaptionSheet(
                        isVideo = isVideoImport,
                        mediaUris = mediaUris,
                        onAddMorePhotos = if (!isVideoImport) {
                            { runCatching { photoImportPicker.launch("image/*") } }
                        } else {
                            null
                        },
                        onRemovePhotoAt = if (!isVideoImport) {
                            { removeIdx ->
                                val nextList = mediaUris.filterIndexed { i, _ -> i != removeIdx }
                                pendingMediaCaptionImport = if (nextList.isEmpty()) null else (false to nextList)
                            }
                        } else {
                            null
                        },
                        onRecognize = { caption, pinnedCoverIdx ->
                            pendingMediaCaptionImport = null
                            if (isVideoImport) {
                                mediaUris.firstOrNull()?.let { processVideoUri(it, caption) }
                            } else {
                                processPhotoUris(mediaUris, caption, pinnedCoverIdx)
                            }
                        },
                        onDismiss = { pendingMediaCaptionImport = null },
                    )
                }

                // Duplicate recipe confirmation dialog (Open existing / Update existing / Save as copy)
                val duplicatePrompt = pendingDuplicateDraft
                if (duplicatePrompt != null) {
                    val (draftToSave, match) = duplicatePrompt
                    val colors = ZbirkaTheme.colors
                    val typography = ZbirkaTheme.typography
                    val spacing = ZbirkaTheme.spacing
                    AlertDialog(
                        onDismissRequest = { pendingDuplicateDraft = null },
                        containerColor = colors.surface,
                        title = {
                            Text(
                                text = stringResource(R.string.duplicate_recipe_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                Text(
                                    text = stringResource(R.string.duplicate_recipe_body, match.existingRecipe.title),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    pendingDuplicateDraft = null
                                    commitDraftAndOpenRecipe(
                                        draft = draftToSave,
                                        existingRecipeId = match.existingRecipe.id,
                                        bypassDuplicateCheck = true,
                                    )
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.duplicate_action_update_existing),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        },
                        dismissButton = {
                            Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                TextButton(
                                    onClick = {
                                        pendingDuplicateDraft = null
                                        clearPendingImportState()
                                        backStack = backStack.popToHome().push(
                                            ZbirkaRoute.RecipeDetail(match.existingRecipe.id),
                                        )
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.duplicate_action_open_existing),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        pendingDuplicateDraft = null
                                        commitDraftAndOpenRecipe(
                                            draft = draftToSave,
                                            existingRecipeId = null,
                                            bypassDuplicateCheck = true,
                                        )
                                    },
                                ) {
                                    Text(
                                        text = stringResource(R.string.duplicate_action_save_copy),
                                        style = typography.button,
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                        },
                    )
                }

                // Pick randomized warm assistant status phrase per AI processing request
                var attachmentStatusIndex by remember { mutableStateOf(-1) }
                LaunchedEffect(isProcessingAi) {
                    if (isProcessingAi) {
                        attachmentStatusIndex = ThinkingWordPicker.pickNextIndex(
                            poolSize = 6,
                            previousIndex = attachmentStatusIndex,
                        )
                    }
                }
                val variedAttachmentStatuses = listOf(
                    R.string.ai_import_status_1,
                    R.string.ai_import_status_2,
                    R.string.ai_import_status_3,
                    R.string.ai_import_status_4,
                    R.string.ai_import_status_5,
                    R.string.ai_import_status_6,
                )
                val activeStatusLabelRes = when (activeAiImportKind) {
                    AiImportKind.VIDEO,
                    AiImportKind.PHOTO,
                    -> variedAttachmentStatuses[attachmentStatusIndex.coerceIn(0, variedAttachmentStatuses.lastIndex)]
                    AiImportKind.TEXT -> R.string.ai_import_loading_text
                    AiImportKind.LINK -> R.string.link_import_loading
                }
                val activeStatusMessage = stringResource(activeStatusLabelRes)

                // Dedicated assistant processing state + edge gradient render BELOW banners so banners stay crisp
                AiAssistantProcessingOverlay(
                    visible = isProcessingAi,
                    statusMessage = activeStatusMessage,
                )

                AiEdgeGlowOverlay(active = isProcessingAi)

                // Brief warm mascot confirmation banner rendered cleanly ON TOP of any gradient
                AnimatedVisibility(
                    visible = savedConfirmationTitle != null,
                    enter = fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            animationSpec = tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                            initialOffsetY = { -it },
                        ),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        slideOutVertically(
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            targetOffsetY = { -it },
                        ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = ZbirkaTheme.spacing.md, start = ZbirkaTheme.spacing.screenHorizontal, end = ZbirkaTheme.spacing.screenHorizontal),
                ) {
                    ZbirkaNotificationBanner(
                        message = stringResource(R.string.recipe_saved_toast),
                        mascotMood = StrawberryMascotMood.CELEBRATE,
                        useThemeAccentMascot = false,
                    )
                }

                ZbirkaSplashOverlay(visible = splashState.shouldShowSplash)

                val homeToast = homeAiImportedToast
                AnimatedVisibility(
                    visible = homeToast != null,
                    enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) +
                        slideInVertically(
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            initialOffsetY = { -it },
                        ),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) +
                        slideOutVertically(
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            targetOffsetY = { -it },
                        ),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(
                            top = ZbirkaTheme.spacing.md,
                            start = ZbirkaTheme.spacing.screenHorizontal,
                            end = ZbirkaTheme.spacing.screenHorizontal,
                        ),
                ) {
                    ZbirkaNotificationBanner(
                        message = homeToast.orEmpty(),
                        mascotMood = StrawberryMascotMood.CELEBRATE,
                        useThemeAccentMascot = true,
                    )
                }
            }
        }
    }
}

private fun buildLocalizedContext(base: Context, locale: AppLocale): Context {
    val effectiveTag = ua.zbirka.app.domain.policy.LocaleFallbackPolicy.resolveEffectiveLanguageTag(
        appLocale = locale,
        systemLanguageTag = Locale.getDefault().toLanguageTag(),
    )
    val targetLocale = Locale.forLanguageTag(effectiveTag)
    val config = Configuration(base.resources.configuration).apply {
        setLocale(targetLocale)
    }
    return base.createConfigurationContext(config)
}

private fun ThemeModePreference.toUiThemeMode(): ZbirkaThemeMode = when (this) {
    ThemeModePreference.LIGHT -> ZbirkaThemeMode.Light
    ThemeModePreference.LAVENDER -> ZbirkaThemeMode.Lavender
    ThemeModePreference.MINT -> ZbirkaThemeMode.Mint
    ThemeModePreference.BURGUNDY -> ZbirkaThemeMode.Burgundy
    ThemeModePreference.DARK -> ZbirkaThemeMode.Dark
    ThemeModePreference.OLED -> ZbirkaThemeMode.Oled
    ThemeModePreference.SYSTEM -> ZbirkaThemeMode.System
    ThemeModePreference.CUSTOM -> ZbirkaThemeMode.Custom
}

private fun AccentPreference.toUiAccent(): ZbirkaAccent = when (this) {
    AccentPreference.PERSIMMON -> ZbirkaAccent.Persimmon
    AccentPreference.BLUE -> ZbirkaAccent.Blue
    AccentPreference.LIME -> ZbirkaAccent.Lime
    AccentPreference.LAVENDER -> ZbirkaAccent.Lavender
    AccentPreference.MINT -> ZbirkaAccent.Mint
    AccentPreference.LEMON -> ZbirkaAccent.Lemon
}
