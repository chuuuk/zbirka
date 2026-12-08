package ua.zbirka.app.ui.components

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Localized update prompt dialog displayed when a newer GitHub release is available.
 * Zero hardcoded dimensions or raw hex colors — strictly uses ZbirkaTheme tokens.
 */
@Composable
fun AppUpdateDialog(
    release: AppReleaseInfo,
    onDismiss: () -> Unit,
    onUpdateClick: (String) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    AlertDialog(
        onDismissRequest = onDismiss,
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
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.update_dialog_subtitle, release.versionName),
                    style = typography.body,
                    color = colors.inkMuted,
                )
                if (release.releaseNotes.isNotBlank()) {
                    Spacer(modifier = Modifier.height(spacing.sm))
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
                            text = release.releaseNotes,
                            style = typography.caption,
                            color = colors.ink,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onUpdateClick(release.downloadUrl ?: release.htmlUrl) },
            ) {
                Text(
                    text = stringResource(R.string.update_action_update),
                    style = typography.button,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.update_action_later),
                    style = typography.button,
                    color = colors.ink,
                )
            }
        },
    )
}
