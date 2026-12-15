package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Clean 3-action confirmation bottom sheet shown when exiting Recipe or Menu editors
 * with unsaved modifications: Save, Save draft, or Discard changes.
 * Tapping outside or pressing Back dismisses the sheet and keeps the user in the editor.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnsavedChangesSheet(
    bodyText: String,
    canSaveDirectly: Boolean = true,
    onSave: () -> Unit,
    onSaveDraft: () -> Unit,
    onDiscard: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetMediumTop,
        containerColor = colors.surface,
        contentColor = colors.ink,
        contentWindowInsets = { WindowInsets.ime },
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, bottom = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                        .clip(CircleShape)
                        .background(colors.outlineStrong.copy(alpha = 0.45f)),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal)
                .padding(bottom = spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(
                text = stringResource(R.string.unsaved_changes_title),
                style = typography.sectionHeading,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Text(
                text = bodyText,
                style = typography.body,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            // 1. Primary Cobalt-Blue Pill: Save directly
            if (canSaveDirectly) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable(onClick = onSave)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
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

            // 2. Secondary Pill: Save as deduplicated draft
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.buttonLarge)
                    .background(colors.surfaceMuted)
                    .border(sizes.borderThin, colors.blockBorder, shapes.buttonLarge)
                    .clickable(onClick = onSaveDraft)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.unsaved_changes_save_draft),
                    style = typography.button,
                    color = colors.ink,
                    maxLines = 1,
                )
            }

            // 3. Calm Ghost Action: Discard changes
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.buttonLarge)
                    .clickable(onClick = onDiscard)
                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.unsaved_changes_discard),
                    style = typography.button,
                    color = colors.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}
