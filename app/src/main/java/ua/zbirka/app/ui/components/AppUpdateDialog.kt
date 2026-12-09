package ua.zbirka.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.data.remote.ApkDownloadState
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.domain.policy.ReleaseNotesFormatter
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Localized in-app OTA update dialog with clean language-filtered release notes,
 * unknown-sources permission guidance, live APK download progress, and cancel/retry actions.
 * Zero hardcoded dimensions or raw hex colors — strictly uses ZbirkaTheme tokens.
 */
@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    languageTag: String,
    downloadState: ApkDownloadState,
    onDismiss: () -> Unit,
    onStartUpdate: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val formattedNotes = remember(release.releaseNotes, languageTag) {
        ReleaseNotesFormatter.formatForLanguage(release.releaseNotes, languageTag)
    }
    val isDownloading = downloadState is ApkDownloadState.Downloading

    AlertDialog(
        onDismissRequest = {
            if (!isDownloading) onDismiss()
        },
        containerColor = colors.surface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(R.string.update_dialog_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.settings_footer_version, release.versionName),
                    style = typography.caption,
                    color = colors.accent,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                when (downloadState) {
                    ApkDownloadState.Idle -> {
                        Text(
                            text = stringResource(R.string.update_dialog_subtitle, release.versionName),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                        if (formattedNotes.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = sizes.dialogNotesMaxHeight)
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                    .verticalScroll(rememberScrollState())
                                    .padding(spacing.sm),
                            ) {
                                Text(
                                    text = formattedNotes,
                                    style = typography.caption,
                                    color = colors.ink,
                                )
                            }
                        }
                    }

                    ApkDownloadState.NeedsInstallPermission -> {
                        Text(
                            text = stringResource(R.string.update_permission_needed),
                            style = typography.body,
                            color = colors.ink,
                        )
                    }

                    is ApkDownloadState.Downloading -> {
                        val progressLabel = if (downloadState.progressPercent != null) {
                            stringResource(R.string.update_downloading_percent, downloadState.progressPercent)
                        } else {
                            stringResource(R.string.update_downloading)
                        }
                        Text(
                            text = progressLabel,
                            style = typography.bodyMedium,
                            color = colors.ink,
                        )
                        if (downloadState.progressPercent != null) {
                            val animatedProgress by animateFloatAsState(
                                targetValue = (downloadState.progressPercent / 100f).coerceIn(0f, 1f),
                                animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                label = "apk_download_progress",
                            )
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizes.progressBarHeight)
                                    .clip(shapes.chip),
                                color = colors.accent,
                                trackColor = colors.surfaceMuted,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(sizes.progressBarHeight)
                                    .clip(shapes.chip),
                                color = colors.accent,
                                trackColor = colors.surfaceMuted,
                            )
                        }
                    }

                    is ApkDownloadState.Error -> {
                        Text(
                            text = stringResource(R.string.update_download_failed),
                            style = typography.body,
                            color = colors.ink,
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                ApkDownloadState.Idle -> {
                    TextButton(onClick = onStartUpdate) {
                        Text(
                            text = stringResource(R.string.update_action_update),
                            style = typography.button,
                            color = colors.accent,
                        )
                    }
                }
                ApkDownloadState.NeedsInstallPermission -> {
                    TextButton(onClick = onOpenInstallSettings) {
                        Text(
                            text = stringResource(R.string.update_open_settings),
                            style = typography.button,
                            color = colors.accent,
                        )
                    }
                }
                is ApkDownloadState.Downloading -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = typography.button,
                            color = colors.ink,
                        )
                    }
                }
                is ApkDownloadState.Error -> {
                    TextButton(onClick = onStartUpdate) {
                        Text(
                            text = stringResource(R.string.update_action_retry),
                            style = typography.button,
                            color = colors.accent,
                        )
                    }
                }
            }
        },
        dismissButton = {
            if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(
                            if (downloadState is ApkDownloadState.Error) R.string.action_close else R.string.update_action_later,
                        ),
                        style = typography.button,
                        color = colors.ink,
                    )
                }
            }
        },
    )
}
