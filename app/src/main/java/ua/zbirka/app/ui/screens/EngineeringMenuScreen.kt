package ua.zbirka.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ua.zbirka.app.BuildConfig
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.AiConfigBundle
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Dedicated full-screen Engineering Menu with three collapsible accordion sections:
 * 1) Version & changelog
 * 2) Testing & diagnostics
 * 3) Logs (N) with category filter, copy, and clear actions
 */
@Composable
fun EngineeringMenuScreen(
    settings: AppSettings,
    recipeCount: Int,
    menuCount: Int,
    draftCount: Int,
    customListCount: Int,
    hasApiKey: Boolean,
    isOnline: Boolean,
    onSaveAiConfig: (primaryModel: String, fallbacks: List<String>, apiKeyOverride: String?) -> Unit = { _, _, _ -> },
    onExportAiConfigJson: () -> String = { AiModelConfig.exportConfigJson(AiConfigBundle(primaryModel = settings.aiModelName)) },
    onRunUrlDiagnostic: (suspend () -> String)? = null,
    onRunApiPingDiagnostic: (suspend () -> String)? = null,
    onRunIntegrityDiagnostic: (() -> String)? = null,
    onRunDbPersistenceTest: (suspend () -> String)? = null,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()

    val logEntries by AppEventLogger.entries.collectAsStateWithLifecycle()

    // All spoiler sections start collapsed by default
    var versionExpanded by remember { mutableStateOf(false) }
    var diagnosticsExpanded by remember { mutableStateOf(false) }
    var logsExpanded by remember { mutableStateOf(false) }
    var copiedLogs by remember { mutableStateOf(false) }
    var diagFeedback by remember { mutableStateOf<String?>(null) }
    var isRunningDiag by remember { mutableStateOf(false) }
    val diagDoneLabel = stringResource(R.string.engineering_diag_done)

    ZbirkaScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            // Header: Standardized compact single-line ZbirkaTopBar
            ua.zbirka.app.ui.components.ZbirkaTopBar(
                title = stringResource(R.string.engineering_menu_title),
                onBack = onBack,
                applyHorizontalPadding = false,
            )

            // Accordion 1: Version & changelog
            EngineeringAccordionCard(
                title = stringResource(R.string.engineering_section_version),
                expanded = versionExpanded,
                onToggle = { versionExpanded = !versionExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.bannerBackground)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.engineering_current_version,
                                BuildConfig.VERSION_NAME,
                                BuildConfig.VERSION_CODE,
                            ),
                            style = typography.cardTitle,
                            color = colors.bannerText,
                        )
                    }

                    Text(
                        text = stringResource(R.string.changelog_1_4_1_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_4_1_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_4_0_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_4_0_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_8_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_8_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_7_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_7_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_6_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_6_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_5_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_5_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_4_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_4_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_3_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_3_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_2_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_2_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_1_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_1_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_3_0_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_3_0_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_9_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_9_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_8_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_8_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_7_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_7_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_6_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_6_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_5_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_5_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_4_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_4_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_3_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_3_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_2_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_2_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_1_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_1_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_2_0_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_2_0_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = stringResource(R.string.changelog_1_1_9_title),
                        style = typography.cardTitle,
                        color = colors.accent,
                    )
                    Text(
                        text = stringResource(R.string.changelog_1_1_9_body),
                        style = typography.caption,
                        color = colors.ink,
                    )
                    Spacer(modifier = Modifier.height(spacing.xs))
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
                }
            }

            // Accordion 2: Testing & diagnostics (built-in tests 1, 2, 3)
            EngineeringAccordionCard(
                title = stringResource(R.string.engineering_section_diagnostics),
                expanded = diagnosticsExpanded,
                onToggle = { diagnosticsExpanded = !diagnosticsExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.background)
                            .padding(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        DiagnosticRow("Theme", settings.themeMode.name)
                        DiagnosticRow("Language", settings.language.name)
                        DiagnosticRow("AI Provider", settings.aiProvider.displayName)
                        DiagnosticRow("AI Model", settings.aiModelName)
                        DiagnosticRow("Session Model", AiModelConfig.getSessionWorkingModel(settings.aiProvider) ?: "auto")
                        DiagnosticRow(
                            "API Key",
                            stringResource(
                                if (hasApiKey) R.string.engineering_diag_api_set else R.string.engineering_diag_api_missing,
                            ),
                        )
                        DiagnosticRow(
                            "Network",
                            stringResource(
                                if (isOnline) R.string.engineering_diag_status_online else R.string.engineering_diag_status_offline,
                            ),
                        )
                        DiagnosticRow(
                            "Library",
                            stringResource(
                                R.string.engineering_diag_library_summary,
                                recipeCount,
                                menuCount,
                                customListCount,
                                draftCount,
                            ),
                        )
                    }

                    // Built-in Diagnostic Tests 1, 2, 3
                    DiagnosticActionButton(
                        label = stringResource(R.string.engineering_diag_test_url),
                        onClick = {
                            if (!isRunningDiag) {
                                isRunningDiag = true
                                diagFeedback = "Running URL fetch & parse..."
                                scope.launch {
                                    diagFeedback = onRunUrlDiagnostic?.invoke() ?: diagDoneLabel
                                    isRunningDiag = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DiagnosticActionButton(
                        label = stringResource(R.string.engineering_diag_test_ping),
                        onClick = {
                            if (!isRunningDiag) {
                                isRunningDiag = true
                                diagFeedback = "Pinging active AI providers..."
                                scope.launch {
                                    diagFeedback = onRunApiPingDiagnostic?.invoke() ?: diagDoneLabel
                                    isRunningDiag = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DiagnosticActionButton(
                        label = stringResource(R.string.engineering_diag_test_integrity),
                        onClick = {
                            diagFeedback = onRunIntegrityDiagnostic?.invoke() ?: diagDoneLabel
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DiagnosticActionButton(
                        label = stringResource(R.string.engineering_diag_db_test),
                        onClick = {
                            if (!isRunningDiag) {
                                isRunningDiag = true
                                diagFeedback = "Running DB persistence self-test..."
                                scope.launch {
                                    diagFeedback = onRunDbPersistenceTest?.invoke() ?: diagDoneLabel
                                    isRunningDiag = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        DiagnosticActionButton(
                            label = stringResource(R.string.engineering_diag_log_test),
                            onClick = {
                                AppEventLogger.log(
                                    "DIAG",
                                    "Diagnostics check OK (theme=${settings.themeMode.name}, recipes=$recipeCount, online=$isOnline)",
                                )
                                diagFeedback = diagDoneLabel
                            },
                            modifier = Modifier.weight(1f),
                        )
                        DiagnosticActionButton(
                            label = stringResource(R.string.engineering_diag_check_network),
                            onClick = {
                                AppEventLogger.log(
                                    "DIAG",
                                    "Connectivity check: online=$isOnline, apiKeyConfigured=$hasApiKey, model=${settings.aiModelName}",
                                )
                                diagFeedback = diagDoneLabel
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    DiagnosticActionButton(
                        label = stringResource(R.string.engineering_diag_log_library),
                        onClick = {
                            AppEventLogger.log(
                                "DIAG",
                                "Library snapshot: recipes=$recipeCount, menus=$menuCount, lists=$customListCount, drafts=$draftCount",
                            )
                            diagFeedback = diagDoneLabel
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    diagFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = typography.caption,
                            color = colors.accent,
                        )
                    }
                }
            }

            // Accordion 3: Logs (N) — clean outlined Copy Logs + Clear row above monospace viewer
            EngineeringAccordionCard(
                title = stringResource(R.string.engineering_section_logs_count, logEntries.size),
                expanded = logsExpanded,
                onToggle = { logsExpanded = !logsExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.minTouchTarget)
                                .clip(shapes.button)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.outline, shapes.button)
                                .clickable(enabled = logEntries.isNotEmpty()) {
                                    val formatted = AppEventLogger.formatAll()
                                    runCatching {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Zbirka Logs", formatted))
                                    }
                                    copiedLogs = true
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (logEntries.isNotEmpty()) colors.ink else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(
                                    if (copiedLogs) R.string.engineering_logs_copied else R.string.engineering_copy_logs,
                                ),
                                style = typography.chip,
                                color = if (logEntries.isNotEmpty()) colors.ink else colors.inkMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .heightIn(min = sizes.minTouchTarget)
                                .clip(shapes.button)
                                .clickable(enabled = logEntries.isNotEmpty()) {
                                    AppEventLogger.clear()
                                    copiedLogs = false
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.action_clear),
                                style = typography.chip,
                                color = if (logEntries.isNotEmpty()) colors.accent else colors.inkMuted,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    // Clean monospace log container
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.background)
                            .border(sizes.borderThin, colors.outline, shapes.button)
                            .padding(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        if (logEntries.isEmpty()) {
                            Text(
                                text = stringResource(R.string.engineering_logs_empty),
                                style = typography.caption.copy(fontFamily = FontFamily.Monospace),
                                color = colors.inkMuted,
                            )
                        } else {
                            logEntries.asReversed().forEach { entry ->
                                Text(
                                    text = "[${entry.timestamp}] [${entry.category}] ${entry.message}",
                                    style = typography.caption.copy(fontFamily = FontFamily.Monospace),
                                    color = colors.ink,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineeringAccordionCard(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.primaryActionHeight)
                .clickable(onClick = onToggle)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = typography.cardTitle,
                color = colors.ink,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
            ) + fadeIn(
                tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
            ),
            exit = shrinkVertically(
                tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
            ) + fadeOut(
                tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = spacing.md, end = spacing.md, bottom = spacing.md),
            ) {
                content()
            }
        }
    }
}

@Composable
private fun DiagnosticActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = modifier
            .heightIn(min = sizes.minTouchTarget)
            .clip(shapes.button)
            .background(colors.surfaceMuted)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = typography.chip,
            color = colors.ink,
            maxLines = 2,
            softWrap = true,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
private fun DiagnosticRow(
    label: String,
    value: String,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = typography.caption,
            color = colors.inkMuted,
        )
        Text(
            text = value,
            style = typography.bodyMedium,
            color = colors.ink,
        )
    }
}
