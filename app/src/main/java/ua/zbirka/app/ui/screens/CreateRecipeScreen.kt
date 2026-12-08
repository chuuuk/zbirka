package ua.zbirka.app.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.ui.components.AiEdgeGlowOverlay
import ua.zbirka.app.ui.components.MissingApiKeyCard
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Create Recipe chooser screen matching design_refs/recipe-creation.png.
 * Supports Manual, From photo, From video, From link, quick paste / dictation,
 * AI disclosure, editable caption preview, error retry/manual fallback, and Resume draft.
 */
@Composable
fun CreateRecipeScreen(
    latestDraft: RecipeDraft?,
    isProcessingAi: Boolean,
    errorMessage: String?,
    captionPreviewText: String?,
    captionPreviewUrl: String?,
    hasApiKey: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onClose: () -> Unit,
    onManualClick: () -> Unit,
    onOpenManualWithText: (String) -> Unit,
    onPhotoImportClick: () -> Unit,
    onVideoImportClick: () -> Unit,
    onVoiceSpeechClick: () -> Unit,
    onSubmitLinkOrText: (String) -> Unit,
    onSubmitVoiceText: (String) -> Unit,
    onConfirmCaptionPreview: (editedText: String, sourceUrl: String?) -> Unit,
    onDismissCaptionPreview: () -> Unit,
    onRetryError: () -> Unit,
    onSaveOfflineDraft: (String) -> Unit,
    onResumeDraft: (RecipeDraft) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

    var pastedInput by remember { mutableStateOf("") }
    var showDictateDialog by remember { mutableStateOf(false) }
    var pendingDisclosureAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var hasAcceptedDisclosure by remember { mutableStateOf(false) }

    fun runWithDisclosure(action: () -> Unit) {
        if (hasAcceptedDisclosure) {
            action()
        } else {
            pendingDisclosureAction = action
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
                // Close button
                Box(
                    modifier = Modifier
                        .size(sizes.iconControl)
                        .clip(shapes.iconControl)
                        .background(colors.surface)
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_back),
                        tint = colors.ink,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.md))

                Text(
                    text = stringResource(R.string.create_recipe_title),
                    style = typography.screenTitle,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                Text(
                    text = stringResource(R.string.create_recipe_subtitle),
                    style = typography.body,
                    color = colors.inkMuted,
                )

                Spacer(modifier = Modifier.height(spacing.lg))

                // 2x2 Chooser Tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    CreateChooserTile(
                        title = stringResource(R.string.create_tile_manual),
                        subtitle = stringResource(R.string.create_tile_manual_sub),
                        icon = Icons.Rounded.Edit,
                        backgroundColor = colors.surface,
                        onClick = onManualClick,
                        modifier = Modifier.weight(1f),
                    )
                    CreateChooserTile(
                        title = stringResource(R.string.create_tile_photo),
                        subtitle = stringResource(R.string.create_tile_photo_sub),
                        icon = Icons.Rounded.CameraAlt,
                        backgroundColor = colors.cardTints.peachSoft,
                        onClick = { runWithDisclosure(onPhotoImportClick) },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    CreateChooserTile(
                        title = stringResource(R.string.create_tile_video),
                        subtitle = stringResource(R.string.create_tile_video_sub),
                        icon = Icons.Rounded.Videocam,
                        backgroundColor = colors.cardTints.lavenderSoft,
                        onClick = { runWithDisclosure(onVideoImportClick) },
                        modifier = Modifier.weight(1f),
                    )
                    CreateChooserTile(
                        title = stringResource(R.string.create_tile_voice),
                        subtitle = stringResource(R.string.create_tile_voice_sub),
                        icon = Icons.Rounded.Mic,
                        backgroundColor = colors.cardTints.mintSoft,
                        onClick = { runWithDisclosure { onVoiceSpeechClick() } },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // Quick paste link field ("Додати рецепт за посиланням" / "Add recipe by link") + Add action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.surface)
                        .padding(start = spacing.md, end = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (pastedInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.create_paste_placeholder),
                                style = typography.body,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = pastedInput,
                            onValueChange = { pastedInput = it },
                            singleLine = true,
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.width(spacing.xs))

                    Box(
                        modifier = Modifier
                            .height(sizes.minTouchTarget)
                            .clip(shapes.iconControl)
                            .background(colors.accent)
                            .clickable(enabled = pastedInput.isNotBlank() && !isProcessingAi) {
                                runWithDisclosure { onSubmitLinkOrText(pastedInput.trim()) }
                            }
                            .padding(horizontal = spacing.md),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.create_paste_action),
                            style = typography.chip,
                            color = colors.onAccent,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xs))

                // Optional fallback trigger to type/paste dictated recipe text manually
                Row(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .clickable { showDictateDialog = true }
                        .padding(horizontal = spacing.xs, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = colors.inkMuted,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.create_dictate_action),
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                }

                // Compact localized Missing API Key card or theme-styled error banner
                val isMissingKeyError = !hasApiKey ||
                    errorMessage?.contains("API key", ignoreCase = true) == true ||
                    errorMessage?.contains("ключ", ignoreCase = true) == true
                if (isMissingKeyError) {
                    Spacer(modifier = Modifier.height(spacing.sm))
                    MissingApiKeyCard(
                        onOpenSettings = onOpenSettings,
                        onRetry = if (!errorMessage.isNullOrBlank()) onRetryError else null,
                    )
                } else if (!errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.card)
                            .padding(spacing.md),
                    ) {
                        Text(
                            text = errorMessage,
                            style = typography.bodyMedium,
                            color = colors.ink,
                        )
                        Spacer(modifier = Modifier.height(spacing.sm))
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.accent)
                                    .clickable(onClick = onRetryError)
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.create_ai_error_retry),
                                    style = typography.chip,
                                    color = colors.onAccent,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .clickable(onClick = onManualClick)
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = stringResource(R.string.create_ai_error_manual),
                                    style = typography.chip,
                                    color = colors.ink,
                                )
                            }
                            if (pastedInput.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.surfaceMuted)
                                        .clickable { onSaveOfflineDraft(pastedInput.trim()) }
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.offline_save_as_draft),
                                        style = typography.chip,
                                        color = colors.ink,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // AI Disclosure Card (theme-harmonized banner surface)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.bannerBackground)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isProcessingAi) {
                                stringResource(R.string.create_ai_processing)
                            } else {
                                stringResource(R.string.create_ai_card_title)
                            },
                            style = typography.cardTitle,
                            color = colors.bannerText,
                        )
                        Spacer(modifier = Modifier.height(spacing.xxs))
                        Text(
                            text = stringResource(R.string.create_ai_card_body),
                            style = typography.caption,
                            color = colors.bannerSubtext,
                        )
                    }
                }

                // Resume local draft row (dashed border)
                if (latestDraft != null) {
                    Spacer(modifier = Modifier.height(spacing.md))
                    val strokeColor = colors.outlineStrong
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .drawBehind {
                                drawRoundRect(
                                    color = strokeColor,
                                    cornerRadius = CornerRadius(radii.card.toPx(), radii.card.toPx()),
                                    style = Stroke(
                                        width = sizes.borderThin.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                                    ),
                                )
                            }
                            .clickable { onResumeDraft(latestDraft) }
                            .padding(spacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.create_resume_draft,
                                    latestDraft.title.ifBlank { stringResource(R.string.create_recipe_title) },
                                ),
                                style = typography.cardTitle,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val stepsCount = latestDraft.steps.size
                            val itemsCount = latestDraft.ingredientGroups.sumOf { it.ingredients.size }
                            val stepsLabel = pluralStringResource(R.plurals.steps_count_plural, stepsCount, stepsCount)
                            val itemsLabel = pluralStringResource(R.plurals.items_count_plural, itemsCount, itemsCount)
                            Text(
                                text = "$stepsLabel · $itemsLabel",
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = stringResource(R.string.create_resume_action),
                            style = typography.button.copy(textDecoration = TextDecoration.Underline),
                            color = colors.accent,
                        )
                    }
                }
            }

            // Edge-only AI glow indicator while AI extraction is running
            AiEdgeGlowOverlay(active = isProcessingAi)

            // Editable caption preview modal before sending extracted web/social text to Gemini
            if (captionPreviewText != null) {
                var editedCaption by remember(captionPreviewText) { mutableStateOf(captionPreviewText) }
                AlertDialog(
                    onDismissRequest = onDismissCaptionPreview,
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.create_caption_preview_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.menuNotesMinHeight)
                                .clip(shapes.button)
                                .background(colors.background)
                                .padding(spacing.sm),
                        ) {
                            BasicTextField(
                                value = editedCaption,
                                onValueChange = { editedCaption = it },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { onConfirmCaptionPreview(editedCaption, captionPreviewUrl) },
                        ) {
                            Text(
                                text = stringResource(R.string.create_caption_preview_send),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = onDismissCaptionPreview) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            // Dedicated Dictate / Paste Recipe dialog
            if (showDictateDialog) {
                var dictatedText by remember { mutableStateOf(pastedInput) }
                AlertDialog(
                    onDismissRequest = { showDictateDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.dictate_dialog_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.menuNotesMinHeight)
                                .clip(shapes.button)
                                .background(colors.background)
                                .padding(spacing.sm),
                        ) {
                            if (dictatedText.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.dictate_dialog_hint),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                )
                            }
                            BasicTextField(
                                value = dictatedText,
                                onValueChange = { dictatedText = it },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            TextButton(
                                enabled = dictatedText.isNotBlank(),
                                onClick = {
                                    val clean = dictatedText.trim()
                                    showDictateDialog = false
                                    onOpenManualWithText(clean)
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.dictate_open_manual),
                                    style = typography.chip,
                                    color = colors.ink,
                                )
                            }
                            TextButton(
                                enabled = dictatedText.isNotBlank(),
                                onClick = {
                                    val clean = dictatedText.trim()
                                    showDictateDialog = false
                                    runWithDisclosure { onSubmitVoiceText(clean) }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.dictate_send_ai),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDictateDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        }
                    },
                )
            }

            // Explicit one-time disclosure before first network send to Gemini
            val pendingAction = pendingDisclosureAction
            if (pendingAction != null) {
                AlertDialog(
                    onDismissRequest = { pendingDisclosureAction = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.create_ai_disclosure_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.create_ai_disclosure_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                hasAcceptedDisclosure = true
                                pendingDisclosureAction = null
                                pendingAction()
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.create_ai_disclosure_confirm),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingDisclosureAction = null }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CreateChooserTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    backgroundColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = modifier
            .heightIn(min = sizes.chooserTileMinHeight)
            .clip(shapes.card)
            .background(backgroundColor)
            .clickable(onClick = onClick)
            .padding(spacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconControl)
                .clip(shapes.iconControl)
                .background(colors.accent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        Spacer(modifier = Modifier.height(spacing.md))

        Column {
            Text(
                text = title,
                style = typography.sectionHeading,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(spacing.xxs))
            Text(
                text = subtitle,
                style = typography.caption,
                color = colors.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
