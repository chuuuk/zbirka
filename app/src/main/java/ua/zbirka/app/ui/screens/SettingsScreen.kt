package ua.zbirka.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.zbirka.app.BuildConfig
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.AiConfigBundle
import ua.zbirka.app.data.ai.AiKeyValidator
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.FullAiConfigBundle
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.data.ai.KeyFormatValidation
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AiProvider
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.domain.model.UpdateCheckResult
import ua.zbirka.app.domain.repository.BackupExportResult
import ua.zbirka.app.domain.repository.BackupRestoreSummary
import ua.zbirka.app.ui.components.CustomAccentPickerSheet
import ua.zbirka.app.ui.components.LibraryBulkDeleteSheet
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaAccent
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaPalette
import ua.zbirka.app.ui.theme.ZbirkaTheme
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.time.LocalDate

/**
 * Pure rapid-tap detector for the 3-tap hidden Engineering Menu on the Settings version footer.
 */
class EngineeringTapDetector(
    private val requiredTaps: Int = 3,
    private val windowMs: Long = 1_500L,
) {
    private val timestamps = ArrayDeque<Long>()

    fun registerTap(nowMs: Long): Boolean {
        while (timestamps.isNotEmpty() && nowMs - timestamps.first() > windowMs) {
            timestamps.removeFirst()
        }
        timestamps.addLast(nowMs)
        return if (timestamps.size >= requiredTaps) {
            timestamps.clear()
            true
        } else {
            false
        }
    }
}

private const val ABOUT_LINKEDIN_URL = "https://www.linkedin.com/in/overchuk/"
private const val ABOUT_GITHUB_URL = "https://github.com/chuuuk/"

private enum class EngineeringTab {
    CHANGELOG,
    LOGS,
}

/**
 * Settings screen matching refs/setting.png with uniform circular accent swatches,
 * compact "Zbirka • Version <versionName>" footer, info dialog on "Zbirka" tap,
 * and hidden 3-tap Engineering Menu (Changelog & App Logs) on "Version" tap.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    recipeCount: Int,
    allRecipes: List<Recipe> = emptyList(),
    allMenus: List<Menu> = emptyList(),
    hasApiKey: Boolean,
    maskedApiKeyHint: String? = null,
    configuredProviders: Set<AiProvider> = if (hasApiKey) setOf(settings.aiProvider) else emptySet(),
    maskedKeysByProvider: Map<AiProvider, String> = maskedApiKeyHint?.let { mapOf(settings.aiProvider to it) }.orEmpty(),
    onBack: () -> Unit,
    onUpdateThemeMode: (ThemeModePreference) -> Unit,
    onUpdateCustomTheme: (accentArgb: Long, base: ua.zbirka.app.domain.model.CustomThemeBase) -> Unit = { _, _ -> },
    onUpdateAccent: (AccentPreference) -> Unit,
    onUpdateLanguage: (AppLocale) -> Unit,
    onUpdateAlwaysShowReview: (Boolean) -> Unit,
    onDeleteSelectedItems: (recipeIds: Set<RecipeId>, menuIds: Set<MenuId>) -> Unit = { _, _ -> },
    onClearEntireLibrary: () -> Unit = {},
    onSaveApiKey: (String) -> Unit = {},
    onSaveAiConfig: (
        provider: AiProvider,
        primaryModel: String,
        fallbacks: List<String>,
        customBaseUrl: String,
        newApiKey: String?,
    ) -> Unit = { _, _, _, _, newKey ->
        if (!newKey.isNullOrBlank()) onSaveApiKey(newKey)
    },
    onMarkProviderVerified: (AiProvider, Boolean) -> Unit = { _, _ -> },
    onClearApiKey: (AiProvider) -> Unit = {},
    onTestAiConnection: (suspend (
        provider: AiProvider,
        primaryModel: String,
        fallbacks: List<String>,
        customBaseUrl: String,
        overrideKey: String?,
    ) -> Result<Pair<String, Long>>)? = null,
    onExportAiConfigJson: () -> Pair<String, Int> = {
        AiModelConfig.exportConfigJson(
            AiConfigBundle(
                provider = settings.aiProvider.id,
                baseUrl = settings.aiCustomBaseUrl.ifBlank { null },
                primaryModel = settings.aiModelName,
                fallbackModels = settings.aiFallbackModels.ifEmpty { AiModelConfig.getFallbackModels() },
            ),
        ) to 1
    },
    onImportFullAiConfig: (FullAiConfigBundle) -> Int = { bundle ->
        var count = 0
        bundle.providers.forEach { entry ->
            val prov = entry.resolvedProvider() ?: return@forEach
            onSaveAiConfig(
                prov,
                entry.primaryModel,
                entry.fallbackModels,
                entry.customBaseUrl.orEmpty(),
                entry.resolvedValidApiKey(),
            )
            count++
        }
        count
    },
    onExportBackup: suspend () -> Result<BackupExportResult> = { Result.failure(IllegalStateException("Unavailable")) },
    onRestoreBackup: suspend (String) -> Result<BackupRestoreSummary> = { Result.failure(IllegalStateException("Unavailable")) },
    onExportBackupZip: (suspend (java.io.OutputStream) -> Result<BackupExportResult>)? = null,
    onRestoreBackupZip: (suspend (java.io.InputStream) -> Result<BackupRestoreSummary>)? = null,
    onOpenEngineeringMenu: () -> Unit = {},
    onCheckForUpdates: suspend () -> UpdateCheckResult = { UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME) },
    onUpdateAvailable: (AppReleaseInfo) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var aiSpoilerExpanded by remember { mutableStateOf(false) }
    var libraryHubExpanded by remember { mutableStateOf(false) }
    var showBulkDeleteSheet by remember { mutableStateOf(false) }
    var showCleanEmptyConfirm by remember { mutableStateOf(false) }
    var resetLibraryStep by remember { mutableStateOf(0) }
    var showCustomAccentSheet by remember { mutableStateOf(false) }
    val activeMenusCount = remember(allMenus) { allMenus.count { !it.isDraft } }
    val emptyRecipeIds = remember(allRecipes) {
        allRecipes
            .filter { r -> r.allIngredients.isEmpty() && r.steps.isEmpty() }
            .map { it.id }
            .toSet()
    }
    val emptyMenuIds = remember(allMenus) {
        allMenus
            .filter { m -> !m.isDraft && m.allDishes.isEmpty() }
            .map { it.id }
            .toSet()
    }
    val totalEmptyCount = emptyRecipeIds.size + emptyMenuIds.size
    var selectedProvider by remember { mutableStateOf(settings.aiProvider) }
    val selectedSavedProfile = settings.profileFor(selectedProvider)
    var primaryModelInput by remember(selectedProvider, selectedSavedProfile.primaryModel) {
        mutableStateOf(selectedSavedProfile.primaryModel)
    }
    var fallbacksInput by remember(selectedProvider, selectedSavedProfile.fallbackModels) {
        mutableStateOf(selectedSavedProfile.fallbackModels.joinToString(", "))
    }
    var customBaseUrlInput by remember(selectedProvider, selectedSavedProfile.customBaseUrl) {
        mutableStateOf(selectedSavedProfile.customBaseUrl)
    }
    var apiKeyInput by remember(selectedProvider) { mutableStateOf("") }
    var keyValidationError by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var baseUrlValidationError by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var isTestingConnection by remember { mutableStateOf(false) }
    var connectionVerifiedText by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var connectionErrorText by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var aiConfigStatusMessage by remember { mutableStateOf<String?>(null) }
    val selectedHasSavedKey = selectedProvider in configuredProviders
    val selectedMaskedHint = maskedKeysByProvider[selectedProvider]
        ?: if (selectedProvider == settings.aiProvider) maskedApiKeyHint else null

    var showAboutInfoDialog by remember { mutableStateOf(false) }
    var showEngineeringMenu by remember { mutableStateOf(false) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    val tapDetector = remember { EngineeringTapDetector() }
    val logEntries by AppEventLogger.entries.collectAsStateWithLifecycle()

    fun runLiveConnectionTest(
        provider: AiProvider,
        model: String,
        fallbacks: List<String>,
        baseUrl: String,
        overrideKey: String?,
    ) {
        val tester = onTestAiConnection ?: return
        isTestingConnection = true
        connectionVerifiedText = null
        connectionErrorText = null
        scope.launch {
            tester(provider, model, fallbacks, baseUrl, overrideKey).onSuccess { (workingModel, latencyMs) ->
                isTestingConnection = false
                onMarkProviderVerified(provider, true)
                connectionVerifiedText = context.getString(
                    R.string.settings_ai_key_verified,
                    workingModel,
                    latencyMs,
                )
                connectionErrorText = null
                keyValidationError = null
                AppEventLogger.log("AI_CONFIG", "Live connection verified: ${provider.id}/$workingModel (${latencyMs}ms)")
            }.onFailure { err ->
                isTestingConnection = false
                onMarkProviderVerified(provider, false)
                connectionVerifiedText = null
                connectionErrorText = ImportErrorMapper.toUserMessage(context, err)
                AppEventLogger.log("AI_CONFIG", "Live connection test failed (${provider.id}): ${err.message}")
            }
        }
    }

    val importAiConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull().orEmpty()
            AiModelConfig.parseFullOrLegacyConfigJson(raw).onSuccess { fullBundle ->
                val importedCount = onImportFullAiConfig(fullBundle)
                val activeProv = fullBundle.resolvedActiveProvider()
                val activeEntry = fullBundle.providers.firstOrNull { it.resolvedProvider() == activeProv }
                    ?: fullBundle.providers.first()
                selectedProvider = activeProv
                primaryModelInput = activeEntry.primaryModel
                fallbacksInput = activeEntry.fallbackModels.joinToString(", ")
                customBaseUrlInput = activeEntry.customBaseUrl.orEmpty()
                apiKeyInput = ""
                keyValidationError = null
                baseUrlValidationError = null
                aiConfigStatusMessage = if (importedCount > 1) {
                    context.getString(R.string.settings_ai_config_imported_count, importedCount)
                } else {
                    context.getString(R.string.settings_ai_config_imported, activeProv.displayName)
                }
                val providerIds = fullBundle.providers.joinToString(", ") { it.provider }
                AppEventLogger.log("AI_CONFIG", "Imported full AI config: active=${activeProv.id}, providers=[$providerIds]")
                val activeKey = activeEntry.resolvedValidApiKey()
                if (activeKey != null || activeProv in configuredProviders) {
                    runLiveConnectionTest(
                        provider = activeProv,
                        model = activeEntry.primaryModel,
                        fallbacks = activeEntry.fallbackModels,
                        baseUrl = activeEntry.customBaseUrl.orEmpty(),
                        overrideKey = activeKey,
                    )
                }
            }.onFailure { err ->
                aiConfigStatusMessage = context.getString(R.string.settings_ai_config_import_failed)
                AppEventLogger.log("AI_CONFIG", "JSON config import failed: ${err.message}")
            }
        }
    }

    val exportAiConfigLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val (payload, exportedCount) = onExportAiConfigJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open destination")
                exportedCount
            }.onSuccess { exportedCount ->
                aiConfigStatusMessage = if (exportedCount > 1) {
                    context.getString(R.string.settings_ai_config_exported_count, exportedCount)
                } else {
                    context.getString(R.string.settings_ai_config_exported)
                }
                AppEventLogger.log("AI_CONFIG", "Exported full AI config JSON ($exportedCount providers).")
            }.onFailure { err ->
                aiConfigStatusMessage = context.getString(R.string.settings_ai_config_export_failed)
                AppEventLogger.log("AI_CONFIG", "Exported AI config JSON failed: ${err.message}")
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val zipExporter = onExportBackupZip
                if (zipExporter != null) {
                    val outStream = runCatching { context.contentResolver.openOutputStream(uri) }.getOrNull()
                    if (outStream == null) {
                        backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                    } else {
                        val res = runCatching { outStream.use { zipExporter(it).getOrThrow() } }
                        res.onSuccess { exported ->
                            backupStatusMessage = context.getString(
                                R.string.settings_backup_exported_msg,
                                exported.recipeCount,
                                exported.menuCount,
                            )
                        }.onFailure {
                            backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                        }
                    }
                } else {
                    val res = onExportBackup()
                    res.onSuccess { exported ->
                        runCatching {
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                out.write(exported.payloadJson.toByteArray(Charsets.UTF_8))
                            } ?: error("Cannot open destination")
                        }.onSuccess {
                            backupStatusMessage = context.getString(
                                R.string.settings_backup_exported_msg,
                                exported.recipeCount,
                                exported.menuCount,
                            )
                        }.onFailure {
                            backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                        }
                    }.onFailure {
                        backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                    }
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes == null || bytes.isEmpty()) {
                backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
            } else {
                pendingRestoreBytes = bytes
            }
        }
    }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                ua.zbirka.app.ui.components.ZbirkaTopBar(
                    title = stringResource(R.string.settings_title),
                    onBack = onBack,
                    applyHorizontalPadding = false,
                )

                Spacer(modifier = Modifier.height(spacing.md))
                Text(
                    text = stringResource(R.string.settings_section_appearance),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(spacing.xs))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .padding(spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = typography.cardTitle,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    // Six-theme palette selector in consistent order (2 columns x 3 rows so labels never clip):
                    // Light · Lavender · Mint · Burgundy · Dark · OLED (plus System auto-follow)
                    val themeRows = listOf(
                        listOf(
                            Triple(ThemeModePreference.LIGHT, stringResource(R.string.settings_theme_light), ZbirkaPalette.LightAccent),
                            Triple(ThemeModePreference.LAVENDER, stringResource(R.string.settings_theme_lavender), ZbirkaPalette.LavenderAccent),
                        ),
                        listOf(
                            Triple(ThemeModePreference.MINT, stringResource(R.string.settings_theme_mint), ZbirkaPalette.MintAccent),
                            Triple(ThemeModePreference.BURGUNDY, stringResource(R.string.settings_theme_burgundy), ZbirkaPalette.BurgundyAccent),
                        ),
                        listOf(
                            Triple(ThemeModePreference.DARK, stringResource(R.string.settings_theme_dark), ZbirkaPalette.DarkAccent),
                            Triple(ThemeModePreference.OLED, stringResource(R.string.settings_theme_oled), ZbirkaPalette.OledAccent),
                        ),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        themeRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                rowItems.forEach { (mode, label, swatchColor) ->
                                    val selected = settings.themeMode == mode
                                    val tileBg by animateColorAsState(
                                        targetValue = if (selected) colors.accent else colors.inactiveSelectorSurface,
                                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        label = "theme_tile_bg",
                                    )
                                    val tileBorder by animateColorAsState(
                                        targetValue = if (selected) colors.accent else colors.blockBorder,
                                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        label = "theme_tile_border",
                                    )
                                    val tileDot by animateColorAsState(
                                        targetValue = if (selected) colors.onAccent else swatchColor,
                                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        label = "theme_tile_dot",
                                    )
                                    val tileInk by animateColorAsState(
                                        targetValue = if (selected) colors.onAccent else colors.ink,
                                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        label = "theme_tile_ink",
                                    )
                                    val pressSource = remember { MutableInteractionSource() }
                                    val isPressed by pressSource.collectIsPressedAsState()
                                    val pressScale by animateFloatAsState(
                                        targetValue = if (isPressed) 0.97f else 1f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                        label = "theme_tile_scale",
                                    )
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .graphicsLayer {
                                                scaleX = pressScale
                                                scaleY = pressScale
                                            }
                                            .heightIn(min = sizes.minTouchTarget)
                                            .clip(shapes.iconControl)
                                            .background(tileBg)
                                            .border(sizes.borderThin, tileBorder, shapes.iconControl)
                                            .clickable(
                                                interactionSource = pressSource,
                                                indication = null,
                                            ) { onUpdateThemeMode(mode) }
                                            .padding(horizontal = spacing.sm),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(spacing.sm)
                                                .clip(CircleShape)
                                                .background(tileDot),
                                        )
                                        Spacer(modifier = Modifier.width(spacing.xs))
                                        Text(
                                            text = label,
                                            style = typography.chip,
                                            color = tileInk,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }

                        val systemSelected = settings.themeMode == ThemeModePreference.SYSTEM
                        val customSelected = settings.themeMode == ThemeModePreference.CUSTOM
                        val systemBg by animateColorAsState(
                            targetValue = if (systemSelected) colors.accent else colors.inactiveSelectorSurface,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "system_theme_bg",
                        )
                        val systemBorder by animateColorAsState(
                            targetValue = if (systemSelected) colors.accent else colors.blockBorder,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "system_theme_border",
                        )
                        val systemInk by animateColorAsState(
                            targetValue = if (systemSelected) colors.onAccent else colors.ink,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "system_theme_ink",
                        )
                        val customBg by animateColorAsState(
                            targetValue = if (customSelected) colors.accent else colors.inactiveSelectorSurface,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "custom_theme_bg",
                        )
                        val customBorder by animateColorAsState(
                            targetValue = if (customSelected) colors.accent else colors.blockBorder,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "custom_theme_border",
                        )
                        val customInk by animateColorAsState(
                            targetValue = if (customSelected) colors.onAccent else colors.ink,
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            label = "custom_theme_ink",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.iconControl)
                                    .background(systemBg)
                                    .border(sizes.borderThin, systemBorder, shapes.iconControl)
                                    .clickable { onUpdateThemeMode(ThemeModePreference.SYSTEM) }
                                    .padding(horizontal = spacing.sm),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_theme_system),
                                    style = typography.chip,
                                    color = systemInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.iconControl)
                                    .background(customBg)
                                    .border(sizes.borderThin, customBorder, shapes.iconControl)
                                    .clickable { showCustomAccentSheet = true }
                                    .padding(horizontal = spacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconSm)
                                        .clip(CircleShape)
                                        .background(androidx.compose.ui.graphics.Color(settings.customAccentArgb))
                                        .border(sizes.borderThin, customInk.copy(alpha = 0.4f), CircleShape),
                                )
                                Text(
                                    text = stringResource(R.string.theme_custom),
                                    style = typography.chip,
                                    color = customInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.md))
                    Text(
                        text = stringResource(R.string.settings_language_label),
                        style = typography.cardTitle,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    val isLargeFontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                    val languageOptions = listOf(
                        Triple(AppLocale.System, stringResource(R.string.language_system), 1.28f),
                        Triple(AppLocale.Ukrainian, stringResource(R.string.language_ukrainian), 1.16f),
                        Triple(AppLocale.English, stringResource(R.string.language_english), 0.86f),
                    )
                    if (isLargeFontScale) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.button)
                                .background(colors.surfaceMuted)
                                .padding(spacing.xxs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            languageOptions.forEach { (locale, label, _) ->
                                val selected = settings.language == locale
                                val langBg by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.surfaceMuted,
                                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                    label = "lang_pill_bg",
                                )
                                val langInk by animateColorAsState(
                                    targetValue = if (selected) colors.onAccent else colors.ink,
                                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                    label = "lang_pill_ink",
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(langBg)
                                        .clickable { onUpdateLanguage(locale) }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = typography.chip,
                                        color = langInk,
                                        maxLines = 2,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                        }
                    } else {
                        val selectedIdx = languageOptions.indexOfFirst { it.first == settings.language }.coerceAtLeast(0)
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.segmentedHeight)
                                .clip(shapes.button)
                                .background(colors.surfaceMuted)
                                .padding(spacing.xxs),
                        ) {
                            val slotWidth = maxWidth / languageOptions.size
                            val indicatorOffset by animateDpAsState(
                                targetValue = slotWidth * selectedIdx,
                                animationSpec = spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                                label = "lang_slider_offset",
                            )
                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .width(slotWidth)
                                    .fillMaxHeight()
                                    .clip(shapes.iconControl)
                                    .background(colors.accent),
                            )
                            Row(modifier = Modifier.fillMaxSize()) {
                                languageOptions.forEach { (locale, label, _) ->
                                    val selected = settings.language == locale
                                    val langInk by animateColorAsState(
                                        targetValue = if (selected) colors.onAccent else colors.ink,
                                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        label = "lang_pill_ink",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .clip(shapes.iconControl)
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                            ) { onUpdateLanguage(locale) }
                                            .padding(horizontal = spacing.xxs),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = typography.chip,
                                            color = langInk,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Unified collapsible AI Assistant & Models spoiler (replaces narrow "ІМПОРТ" header & split Engineering AI controls)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing))
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                            ) { aiSpoilerExpanded = !aiSpoilerExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(shapes.iconControl)
                                .background(colors.cardTints.lavenderSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_ai_spoiler_title),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                val rawKeyStatus = stringResource(
                                    if (hasApiKey) R.string.settings_ai_key_added_short else R.string.settings_ai_key_missing,
                                ).trim()
                                Text(
                                    text = "${settings.aiProvider.displayName} · $rawKeyStatus",
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (hasApiKey) {
                                    Icon(
                                        imageVector = androidx.compose.material.icons.Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }
                        }
                        Icon(
                            imageVector = if (aiSpoilerExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    AnimatedVisibility(
                        visible = aiSpoilerExpanded,
                        enter = expandVertically(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                        exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)

                            // 1. Provider selector
                            Text(
                                text = stringResource(R.string.settings_ai_provider_label),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                AiProvider.entries.forEach { provider ->
                                    val isSelected = selectedProvider == provider
                                    val providerProfile = settings.profileFor(provider)
                                    val isProviderConfigured = provider in configuredProviders
                                    val isProviderVerified = isProviderConfigured && providerProfile.isVerified
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = sizes.stepBadge)
                                            .clip(shapes.chip)
                                            .background(if (isSelected) colors.accent else colors.inactiveSelectorSurface)
                                            .border(
                                                sizes.borderThin,
                                                if (isSelected) colors.accent else colors.blockBorder,
                                                shapes.chip,
                                            )
                                            .clickable {
                                                if (selectedProvider != provider) {
                                                    selectedProvider = provider
                                                    val nextProfile = settings.profileFor(provider)
                                                    primaryModelInput = nextProfile.primaryModel
                                                    fallbacksInput = nextProfile.fallbackModels.joinToString(", ")
                                                    customBaseUrlInput = nextProfile.customBaseUrl
                                                    apiKeyInput = ""
                                                    keyValidationError = null
                                                    baseUrlValidationError = null
                                                    connectionVerifiedText = null
                                                    connectionErrorText = null
                                                    aiConfigStatusMessage = null
                                                }
                                            }
                                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                    ) {
                                        if (isProviderVerified) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = if (isSelected) colors.onAccent else ZbirkaPalette.SoftSuccess,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )
                                        } else if (isProviderConfigured) {
                                            Box(
                                                modifier = Modifier
                                                    .size(spacing.xs)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) colors.onAccent else colors.accent),
                                            )
                                        }
                                        Text(
                                            text = provider.displayName,
                                            style = typography.chip,
                                            color = if (isSelected) colors.onAccent else colors.ink,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }

                            // 2. Custom Base URL (when Custom OpenAI-compatible provider is selected)
                            if (selectedProvider == AiProvider.CUSTOM) {
                                Text(
                                    text = stringResource(R.string.settings_ai_base_url_label),
                                    style = typography.overline,
                                    color = colors.inkMuted,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .border(
                                            sizes.borderThin,
                                            if (baseUrlValidationError != null) ZbirkaPalette.SoftError else colors.blockBorder,
                                            shapes.button,
                                        )
                                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                                ) {
                                    if (customBaseUrlInput.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.settings_ai_base_url_hint),
                                            style = typography.caption,
                                            color = colors.inkMuted,
                                        )
                                    }
                                    BasicTextField(
                                        value = customBaseUrlInput,
                                        onValueChange = { updated ->
                                            customBaseUrlInput = updated
                                            baseUrlValidationError = if (updated.isNotBlank() && !AiKeyValidator.isValidBaseUrl(updated)) {
                                                context.getString(R.string.settings_ai_base_url_invalid)
                                            } else {
                                                null
                                            }
                                        },
                                        singleLine = true,
                                        textStyle = typography.bodyMedium.copy(color = colors.ink),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                baseUrlValidationError?.let { errMsg ->
                                    Text(
                                        text = errMsg,
                                        style = typography.caption,
                                        color = ZbirkaPalette.SoftError,
                                    )
                                }
                            }

                            // 3. API Key input, active status, format validation & live test feedback
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_ai_key_label),
                                    style = typography.overline,
                                    color = colors.inkMuted,
                                )
                                if (selectedHasSavedKey) {
                                    Text(
                                        text = stringResource(R.string.settings_ai_clear_key),
                                        style = typography.caption,
                                        color = ZbirkaPalette.SoftError,
                                        modifier = Modifier
                                            .clip(shapes.chip)
                                            .clickable {
                                                onClearApiKey(selectedProvider)
                                                onMarkProviderVerified(selectedProvider, false)
                                                apiKeyInput = ""
                                                connectionVerifiedText = null
                                                connectionErrorText = null
                                            }
                                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                    )
                                }
                            }

                            if (selectedHasSavedKey && !selectedMaskedHint.isNullOrBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_ai_key_active_status, selectedMaskedHint),
                                        style = typography.caption,
                                        color = colors.ink,
                                    )
                                }
                            }

                            val hasKeyError = keyValidationError != null || connectionErrorText != null
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(
                                        sizes.borderThin,
                                        if (hasKeyError) ZbirkaPalette.SoftError else colors.blockBorder,
                                        shapes.button,
                                    )
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                            ) {
                                if (apiKeyInput.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.settings_ai_key_input_hint),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                    )
                                }
                                BasicTextField(
                                    value = apiKeyInput,
                                    onValueChange = { updated ->
                                        apiKeyInput = updated
                                        connectionErrorText = null
                                        connectionVerifiedText = null
                                        val check = AiKeyValidator.validateKeyFormat(selectedProvider, updated)
                                        keyValidationError = if (check == KeyFormatValidation.INVALID_FORMAT) {
                                            context.getString(R.string.settings_ai_key_invalid_format)
                                        } else {
                                            null
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = typography.bodyMedium.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            if (isTestingConnection) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(sizes.updateSpinnerSize),
                                        strokeWidth = sizes.borderAccent,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_ai_key_testing),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                            } else if (connectionVerifiedText != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ZbirkaPalette.SoftSuccess,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = connectionVerifiedText.orEmpty(),
                                        style = typography.caption,
                                        color = ZbirkaPalette.SoftSuccess,
                                    )
                                }
                            } else if (keyValidationError != null || connectionErrorText != null) {
                                Text(
                                    text = keyValidationError ?: connectionErrorText.orEmpty(),
                                    style = typography.caption,
                                    color = ZbirkaPalette.SoftError,
                                )
                            }

                            // 4. Primary model ID
                            Text(
                                text = stringResource(R.string.engineering_ai_primary_label),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                            ) {
                                BasicTextField(
                                    value = primaryModelInput,
                                    onValueChange = { primaryModelInput = it },
                                    singleLine = true,
                                    textStyle = typography.bodyMedium.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            // 5. Fallback model chain
                            Text(
                                text = stringResource(R.string.engineering_ai_fallbacks_label),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                            ) {
                                BasicTextField(
                                    value = fallbacksInput,
                                    onValueChange = { fallbacksInput = it },
                                    singleLine = true,
                                    textStyle = typography.bodyMedium.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            // 6. Explicit Cancel / Save actions for the selected provider + instant live verification
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(0.42f)
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                        .clickable(enabled = !isTestingConnection) {
                                            val saved = settings.profileFor(selectedProvider)
                                            primaryModelInput = saved.primaryModel
                                            fallbacksInput = saved.fallbackModels.joinToString(", ")
                                            customBaseUrlInput = saved.customBaseUrl
                                            apiKeyInput = ""
                                            keyValidationError = null
                                            baseUrlValidationError = null
                                            connectionErrorText = null
                                            aiConfigStatusMessage = null
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_cancel),
                                        style = typography.button,
                                        color = colors.ink,
                                        maxLines = 1,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .weight(0.58f)
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.button)
                                        .background(colors.accent)
                                        .clickable(enabled = !isTestingConnection) {
                                            val trimmedKey = apiKeyInput.trim()
                                            if (trimmedKey.isNotEmpty() &&
                                                AiKeyValidator.validateKeyFormat(selectedProvider, trimmedKey) == KeyFormatValidation.INVALID_FORMAT
                                            ) {
                                                keyValidationError = context.getString(R.string.settings_ai_key_invalid_format)
                                                return@clickable
                                            }
                                            val trimmedBaseUrl = customBaseUrlInput.trim()
                                            if (selectedProvider == AiProvider.CUSTOM && !AiKeyValidator.isValidBaseUrl(trimmedBaseUrl)) {
                                                baseUrlValidationError = context.getString(R.string.settings_ai_base_url_invalid)
                                                return@clickable
                                            }
                                            val parsedFallbacks = fallbacksInput
                                                .split(',')
                                                .map { it.trim() }
                                                .filter { it.isNotEmpty() }
                                            val cleanPrimary = AiModelConfig.sanitizeModelName(primaryModelInput, selectedProvider)
                                            primaryModelInput = cleanPrimary
                                            keyValidationError = null
                                            baseUrlValidationError = null
                                            connectionErrorText = null
                                            // Save ONLY this provider's profile; never wipe stored key when trimmedKey is empty
                                            onSaveAiConfig(
                                                selectedProvider,
                                                cleanPrimary,
                                                parsedFallbacks,
                                                trimmedBaseUrl,
                                                trimmedKey.ifEmpty { null },
                                            )
                                            apiKeyInput = ""
                                            aiConfigStatusMessage = context.getString(R.string.settings_ai_config_saved)
                                            if (trimmedKey.isNotEmpty() || selectedHasSavedKey) {
                                                runLiveConnectionTest(
                                                    provider = selectedProvider,
                                                    model = cleanPrimary,
                                                    fallbacks = parsedFallbacks,
                                                    baseUrl = trimmedBaseUrl,
                                                    overrideKey = trimmedKey.ifEmpty { null },
                                                )
                                            }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_save),
                                        style = typography.button,
                                        color = colors.onAccent,
                                        maxLines = 1,
                                    )
                                }
                            }

                            // Dashed divider separating per-provider config from global JSON config & review toggle
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = spacing.xs)
                                    .height(sizes.borderThin),
                            ) {
                                drawLine(
                                    color = colors.outlineStrong.copy(alpha = 0.45f),
                                    start = Offset(0f, size.height / 2f),
                                    end = Offset(size.width, size.height / 2f),
                                    strokeWidth = size.height,
                                    pathEffect = PathEffect.dashPathEffect(
                                        floatArrayOf(
                                            sizes.dashedBorderDashLength.toPx(),
                                            sizes.dashedBorderGapLength.toPx(),
                                        ),
                                        0f,
                                    ),
                                )
                            }

                            // 7. JSON Config Import / Export
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                        .clickable {
                                            runCatching { importAiConfigLauncher.launch(arrayOf("application/json", "*/*")) }
                                                .onFailure {
                                                    aiConfigStatusMessage = context.getString(R.string.settings_ai_config_import_failed)
                                                }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.engineering_ai_import_json),
                                        style = typography.chip,
                                        color = colors.ink,
                                        maxLines = 1,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = sizes.minTouchTarget)
                                        .clip(shapes.button)
                                        .background(colors.background)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                        .clickable {
                                            runCatching { exportAiConfigLauncher.launch("zbirka-ai-config.json") }
                                                .onFailure {
                                                    aiConfigStatusMessage = context.getString(R.string.settings_ai_config_export_failed)
                                                }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.engineering_ai_export_json),
                                        style = typography.chip,
                                        color = colors.ink,
                                        maxLines = 1,
                                    )
                                }
                            }

                            aiConfigStatusMessage?.let { status ->
                                Text(
                                    text = status,
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }

                            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_always_review_title),
                                        style = typography.cardTitle,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_always_review_body),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                                Switch(
                                    checked = settings.alwaysShowReview,
                                    onCheckedChange = onUpdateAlwaysShowReview,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.onAccent,
                                        checkedTrackColor = colors.accent,
                                    ),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Unified expandable "Бібліотека та копії" Hub (Backup/Restore + Multi-Select Delete + Clean Empty + Reset)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing))
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { libraryHubExpanded = !libraryHubExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(shapes.iconControl)
                                .background(colors.cardTints.lavenderSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderCopy,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_library_hub_title),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            val recipesPluralText = pluralStringResource(
                                R.plurals.library_recipes_count_plural,
                                recipeCount,
                                recipeCount,
                            )
                            val menusWord = stringResource(R.string.tab_menus).lowercase()
                            Text(
                                text = "$recipesPluralText · $activeMenusCount $menusWord",
                                style = typography.caption,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = if (libraryHubExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    AnimatedVisibility(
                        visible = libraryHubExpanded,
                        enter = expandVertically(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                        exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                            androidx.compose.foundation.Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizes.borderThin),
                            ) {
                                drawLine(
                                    color = colors.outlineStrong.copy(alpha = 0.45f),
                                    start = androidx.compose.ui.geometry.Offset(0f, size.height / 2f),
                                    end = androidx.compose.ui.geometry.Offset(size.width, size.height / 2f),
                                    strokeWidth = sizes.borderThin.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(
                                            sizes.dashedBorderDashLength.toPx(),
                                            sizes.dashedBorderGapLength.toPx(),
                                        ),
                                        0f,
                                    ),
                                )
                            }

                            // 1. Export backup
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val fileName = "zbirka-backup-${LocalDate.now()}.zip"
                                        runCatching { exportBackupLauncher.launch(fileName) }
                                            .onFailure { err ->
                                                AppEventLogger.logException("BACKUP", "CreateDocument launcher failed", err)
                                                backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                                            }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Backup,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_export),
                                        style = typography.cardTitle,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_export_sub),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                            }

                            // 2. Restore from backup
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        runCatching { importBackupLauncher.launch(arrayOf("application/zip", "application/json", "application/octet-stream", "*/*")) }
                                            .onFailure { err ->
                                                AppEventLogger.logException("BACKUP", "OpenDocument launcher failed", err)
                                                backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                                            }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Restore,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_backup_restore),
                                        style = typography.cardTitle,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_backup_restore_sub),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                            }

                            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)

                            // 3. Selective Multi-Select Deletion
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showBulkDeleteSheet = true },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Checklist,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Text(
                                    text = stringResource(R.string.settings_library_select_delete),
                                    style = typography.cardTitle,
                                    color = colors.ink,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            // 4. One-Tap Empty Items Cleanup
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (totalEmptyCount > 0) {
                                            showCleanEmptyConfirm = true
                                        } else {
                                            backupStatusMessage = context.getString(R.string.settings_library_clean_empty_none)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CleaningServices,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_library_clean_empty),
                                        style = typography.cardTitle,
                                        color = colors.ink,
                                    )
                                    if (totalEmptyCount > 0) {
                                        Text(
                                            text = stringResource(R.string.settings_library_clean_empty_found, totalEmptyCount),
                                            style = typography.caption,
                                            color = colors.accent,
                                        )
                                    }
                                }
                            }

                            // 5. Full Library Reset (2-step confirmation)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = recipeCount > 0 || activeMenusCount > 0) {
                                        resetLibraryStep = 1
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteForever,
                                        contentDescription = null,
                                        tint = colors.favorite,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Text(
                                    text = stringResource(R.string.settings_library_reset_all),
                                    style = typography.cardTitle,
                                    color = if (recipeCount > 0 || activeMenusCount > 0) colors.favorite else colors.inkMuted,
                                    modifier = Modifier.weight(1f),
                                )
                            }

                            backupStatusMessage?.let { status ->
                                Text(
                                    text = status,
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // Compact centered footer: "Zbirka • Version <versionName>" (auto-update runs silently on startup)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = spacing.md),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = typography.caption,
                        color = colors.inkMuted,
                        modifier = Modifier
                            .clip(shapes.chip)
                            .clickable { showAboutInfoDialog = true }
                            .padding(horizontal = spacing.xs, vertical = spacing.xs),
                    )
                    Text(
                        text = "•",
                        style = typography.caption,
                        color = colors.inkMuted,
                        modifier = Modifier.padding(horizontal = spacing.xxs),
                    )
                    Text(
                        text = stringResource(R.string.settings_footer_version, BuildConfig.VERSION_NAME),
                        style = typography.caption,
                        color = colors.inkMuted,
                        modifier = Modifier
                            .clip(shapes.chip)
                            .clickable {
                                if (tapDetector.registerTap(System.currentTimeMillis())) {
                                    onOpenEngineeringMenu()
                                }
                            }
                            .padding(horizontal = spacing.xs, vertical = spacing.xs),
                    )
                }
            }

            if (showCustomAccentSheet) {
                CustomAccentPickerSheet(
                    initialArgb = settings.customAccentArgb,
                    initialBase = settings.customThemeBase,
                    onSave = { argb, base ->
                        onUpdateCustomTheme(argb, base)
                        showCustomAccentSheet = false
                    },
                    onDismiss = { showCustomAccentSheet = false },
                )
            }

            if (showAboutInfoDialog) {
                AlertDialog(
                    onDismissRequest = { showAboutInfoDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_launcher_foreground),
                                    contentDescription = stringResource(R.string.app_name),
                                    modifier = Modifier
                                        .size(sizes.aboutMascotSize)
                                        .clip(shapes.iconControl),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = typography.statValue,
                                        color = colors.accent,
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_footer_version, BuildConfig.VERSION_NAME),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = colors.cardBorder,
                                thickness = sizes.borderThin,
                            )
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_about_dialog_body),
                                style = typography.body,
                                color = colors.ink,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(ABOUT_LINKEDIN_URL)),
                                                )
                                            }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_brand_linkedin),
                                        contentDescription = stringResource(R.string.about_link_linkedin),
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.about_link_linkedin),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                                Text(
                                    text = "•",
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                    modifier = Modifier.padding(horizontal = spacing.xxs),
                                )
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(ABOUT_GITHUB_URL)),
                                                )
                                            }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_brand_github),
                                        contentDescription = stringResource(R.string.about_link_github),
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.about_link_github),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showAboutInfoDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_close),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                )
            }

            val restoreBytes = pendingRestoreBytes
            if (restoreBytes != null) {
                AlertDialog(
                    onDismissRequest = { pendingRestoreBytes = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_backup_restore_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.settings_backup_restore_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingRestoreBytes = null
                                scope.launch {
                                    val isZip = ua.zbirka.app.data.local.backup.ZipBackupArchiver.isZipArchive(restoreBytes)
                                    val result = if (isZip && onRestoreBackupZip != null) {
                                        onRestoreBackupZip(java.io.ByteArrayInputStream(restoreBytes))
                                    } else {
                                        onRestoreBackup(restoreBytes.toString(Charsets.UTF_8))
                                    }
                                    result
                                        .onSuccess { summary ->
                                            backupStatusMessage = context.getString(
                                                R.string.settings_backup_restored_msg,
                                                summary.recipesAdded,
                                                summary.recipesUpdated,
                                                summary.menusAdded,
                                            )
                                        }
                                        .onFailure {
                                            backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
                                        }
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.settings_backup_restore),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingRestoreBytes = null }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (showBulkDeleteSheet) {
                LibraryBulkDeleteSheet(
                    recipes = allRecipes,
                    menus = allMenus,
                    onConfirmDelete = { rIds, mIds ->
                        val deletedTotal = rIds.size + mIds.size
                        onDeleteSelectedItems(rIds, mIds)
                        backupStatusMessage = context.getString(R.string.settings_library_deleted_count, deletedTotal)
                    },
                    onDismiss = { showBulkDeleteSheet = false },
                )
            }

            if (showCleanEmptyConfirm) {
                AlertDialog(
                    onDismissRequest = { showCleanEmptyConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_library_clean_empty),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.settings_library_clean_empty_found, totalEmptyCount),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showCleanEmptyConfirm = false
                                val removed = totalEmptyCount
                                onDeleteSelectedItems(emptyRecipeIds, emptyMenuIds)
                                backupStatusMessage = context.getString(R.string.settings_library_clean_empty_done, removed)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCleanEmptyConfirm = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (resetLibraryStep == 1) {
                AlertDialog(
                    onDismissRequest = { resetLibraryStep = 0 },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_library_reset_step1_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.settings_library_reset_step1_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = { resetLibraryStep = 2 }) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = typography.button,
                                color = colors.favorite,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { resetLibraryStep = 0 }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            } else if (resetLibraryStep == 2) {
                AlertDialog(
                    onDismissRequest = { resetLibraryStep = 0 },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_library_reset_step2_title),
                            style = typography.sectionHeading,
                            color = colors.favorite,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(
                                R.string.settings_library_reset_step2_body,
                                recipeCount,
                                activeMenusCount,
                            ),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                resetLibraryStep = 0
                                onClearEntireLibrary()
                                backupStatusMessage = context.getString(R.string.settings_library_reset_done)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.settings_library_reset_all),
                                style = typography.button,
                                color = colors.favorite,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { resetLibraryStep = 0 }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (showEngineeringMenu) {
                var copiedLogs by remember { mutableStateOf(false) }

                AlertDialog(
                    onDismissRequest = { showEngineeringMenu = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.engineering_menu_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        // Single continuous stream: Changes first, followed directly by Logs (no tab switcher)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.menuNotesMinHeight, max = sizes.detailHeroHeight)
                                .clip(shapes.button)
                                .background(colors.background)
                                .verticalScroll(rememberScrollState())
                                .padding(spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = stringResource(R.string.engineering_tab_changelog),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                            Text(
                                text = stringResource(
                                    R.string.engineering_current_version,
                                    BuildConfig.VERSION_NAME,
                                    BuildConfig.VERSION_CODE,
                                ),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_8_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_8_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_7_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_7_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_6_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_6_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_5_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_5_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_4_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_4_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_3_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_3_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_2_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_2_body),
                                style = typography.caption,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.changelog_1_1_0_title),
                                style = typography.cardTitle,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.changelog_1_1_0_body),
                                style = typography.caption,
                                color = colors.ink,
                            )

                            Spacer(modifier = Modifier.height(spacing.xs))

                            Text(
                                text = stringResource(R.string.engineering_tab_logs),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                            if (logEntries.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.engineering_logs_empty),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            } else {
                                Text(
                                    text = AppEventLogger.formatAll(),
                                    style = typography.caption,
                                    color = colors.ink,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        // Two clean stacked blocks: upper row for Copy & Clear, lower full-width Close button
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (logEntries.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = sizes.minTouchTarget)
                                            .clip(shapes.button)
                                            .background(colors.accent)
                                            .clickable {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(ClipData.newPlainText("Zbirka Logs", AppEventLogger.formatAll()))
                                                copiedLogs = true
                                            }
                                            .padding(horizontal = spacing.sm),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (copiedLogs) R.string.engineering_logs_copied else R.string.action_copy,
                                            ),
                                            style = typography.chip,
                                            color = colors.onAccent,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = sizes.minTouchTarget)
                                            .clip(shapes.button)
                                            .background(colors.surfaceMuted)
                                            .clickable {
                                                AppEventLogger.clear()
                                                copiedLogs = false
                                            }
                                            .padding(horizontal = spacing.sm),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_clear),
                                            style = typography.chip,
                                            color = colors.ink,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.accent)
                                    .clickable { showEngineeringMenu = false }
                                    .padding(horizontal = spacing.md),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_close),
                                    style = typography.button,
                                    color = colors.onAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}
