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
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ua.zbirka.app.BuildConfig
import ua.zbirka.app.R
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.domain.model.UpdateCheckResult
import ua.zbirka.app.domain.repository.BackupExportResult
import ua.zbirka.app.domain.repository.BackupRestoreSummary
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
@Composable
fun SettingsScreen(
    settings: AppSettings,
    recipeCount: Int,
    hasApiKey: Boolean,
    onBack: () -> Unit,
    onUpdateThemeMode: (ThemeModePreference) -> Unit,
    onUpdateAccent: (AccentPreference) -> Unit,
    onUpdateLanguage: (AppLocale) -> Unit,
    onUpdateAlwaysShowReview: (Boolean) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onExportBackup: suspend () -> Result<BackupExportResult> = { Result.failure(IllegalStateException("Unavailable")) },
    onRestoreBackup: suspend (String) -> Result<BackupRestoreSummary> = { Result.failure(IllegalStateException("Unavailable")) },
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

    var showApiKeyDialog by remember { mutableStateOf(false) }
    var showAboutInfoDialog by remember { mutableStateOf(false) }
    var showEngineeringMenu by remember { mutableStateOf(false) }
    var backupStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var isCheckingUpdates by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    val tapDetector = remember { EngineeringTapDetector() }
    val logEntries by AppEventLogger.entries.collectAsStateWithLifecycle()

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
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

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                backupStatusMessage = context.getString(R.string.settings_backup_error_msg)
            } else {
                pendingRestoreJson = raw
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
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.iconControl)
                        .clip(shapes.iconControl)
                        .background(colors.surface)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.ink,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.md))

                Text(
                    text = stringResource(R.string.settings_title),
                    style = typography.screenTitle,
                    color = colors.ink,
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
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = sizes.minTouchTarget)
                                            .clip(shapes.iconControl)
                                            .background(tileBg)
                                            .border(sizes.borderThin, tileBorder, shapes.iconControl)
                                            .clickable { onUpdateThemeMode(mode) }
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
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
                    }

                    Spacer(modifier = Modifier.height(spacing.md))
                    Text(
                        text = stringResource(R.string.settings_language_label),
                        style = typography.cardTitle,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.surfaceMuted)
                            .padding(spacing.xxs),
                    ) {
                        listOf(
                            AppLocale.System to stringResource(R.string.language_system),
                            AppLocale.Ukrainian to stringResource(R.string.language_ukrainian),
                            AppLocale.English to stringResource(R.string.language_english),
                        ).forEach { (locale, label) ->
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
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.iconControl)
                                    .background(langBg)
                                    .clickable { onUpdateLanguage(locale) }
                                    .padding(horizontal = spacing.xs),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = typography.chip,
                                    color = langInk,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.settings_section_ai),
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
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showApiKeyDialog = true },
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
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_ai_key_label),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(
                                    if (hasApiKey) R.string.settings_ai_key_saved else R.string.settings_ai_key_missing,
                                ),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                    }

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

                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.settings_section_backup),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(spacing.xs))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val fileName = "zbirka-backup-${LocalDate.now()}.json"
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching { importBackupLauncher.launch(arrayOf("application/json", "text/*", "*/*")) }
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

                    backupStatusMessage?.let { status ->
                        Text(
                            text = status,
                            style = typography.caption,
                            color = colors.accent,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Manual GitHub Releases update check button directly above footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.primaryActionHeight)
                            .clip(shapes.button)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.button)
                            .clickable(enabled = !isCheckingUpdates) {
                                isCheckingUpdates = true
                                updateStatusMessage = null
                                scope.launch {
                                    when (val result = onCheckForUpdates()) {
                                        is UpdateCheckResult.UpdateAvailable -> {
                                            updateStatusMessage = null
                                            onUpdateAvailable(result.release)
                                        }
                                        is UpdateCheckResult.UpToDate -> {
                                            updateStatusMessage = context.getString(
                                                R.string.settings_updates_up_to_date,
                                                result.currentVersion,
                                            )
                                        }
                                        UpdateCheckResult.Offline -> {
                                            updateStatusMessage = context.getString(R.string.settings_updates_offline)
                                        }
                                        is UpdateCheckResult.Error -> {
                                            updateStatusMessage = context.getString(R.string.settings_updates_error)
                                        }
                                    }
                                    isCheckingUpdates = false
                                }
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCheckingUpdates) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(sizes.updateSpinnerSize),
                                strokeWidth = sizes.borderAccent,
                                color = colors.accent,
                            )
                            Spacer(modifier = Modifier.width(spacing.sm))
                            Text(
                                text = stringResource(R.string.settings_updates_checking),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.settings_check_updates),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = updateStatusMessage != null,
                        enter = expandVertically(
                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ) + fadeIn(
                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ),
                        exit = shrinkVertically(
                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ) + fadeOut(
                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        updateStatusMessage?.let { status ->
                            Text(
                                text = status,
                                style = typography.caption,
                                color = colors.accent,
                                modifier = Modifier.padding(top = spacing.xs),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // Compact centered footer: "Zbirka • Version <versionName>"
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

            if (showApiKeyDialog) {
                var keyInput by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showApiKeyDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.settings_ai_key_label),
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
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                onSaveApiKey(keyInput)
                                showApiKeyDialog = false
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
                        TextButton(onClick = { showApiKeyDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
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

            val restorePayload = pendingRestoreJson
            if (restorePayload != null) {
                AlertDialog(
                    onDismissRequest = { pendingRestoreJson = null },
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
                                pendingRestoreJson = null
                                scope.launch {
                                    onRestoreBackup(restorePayload)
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
                        TextButton(onClick = { pendingRestoreJson = null }) {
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
