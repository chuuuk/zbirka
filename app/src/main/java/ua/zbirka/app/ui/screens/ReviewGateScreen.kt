package ua.zbirka.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.io.File
import java.util.UUID
import ua.zbirka.app.R
import ua.zbirka.app.data.remote.WebImageCandidate
import ua.zbirka.app.domain.model.ImportConflict
import ua.zbirka.app.domain.model.ImportConflictTarget
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.ReviewDraft
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.DraftValidationPolicy
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.components.CoverImageCropDialog
import ua.zbirka.app.ui.components.CoverPhotoSearchSheet
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.formatIngredientQuantity
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Pure helper for managing Review Gate conflict dismissal state (unit-testable on JVM).
 */
data class ReviewGateState(
    val reviewDraft: ReviewDraft,
    val resolvedConflictIds: Set<String> = emptySet(),
) {
    val activeConflicts: List<ImportConflict>
        get() = reviewDraft.conflicts.filterNot { it.id in resolvedConflictIds }

    fun markConflictResolved(conflictId: String): ReviewGateState =
        copy(resolvedConflictIds = resolvedConflictIds + conflictId)
}

/**
 * Mandatory human Review Gate screen matching design_refs/page-save.png.
 * Nothing is written to the library until the user explicitly taps "Save to Zbirka".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewGateScreen(
    reviewDraft: ReviewDraft,
    candidateCoverPaths: List<String> = emptyList(),
    galleryOverrideCoverPath: String? = null,
    onPickGalleryCover: (() -> Unit)? = null,
    onRemoveCover: (() -> Unit)? = null,
    onSearchWebPhotos: (suspend (query: String) -> Result<List<WebImageCandidate>>)? = null,
    onDownloadWebCover: (suspend (imageUrl: String) -> Result<String>)? = null,
    onRegenerateWithCaption: ((captionText: String) -> Unit)? = null,
    onSaveDraftOnBack: ((RecipeDraft) -> Unit)? = null,
    onCancel: () -> Unit,
    onConfirmSave: (RecipeDraft) -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var title by remember(reviewDraft.draft.id) { mutableStateOf(reviewDraft.draft.title) }
    var description by remember(reviewDraft.draft.id) { mutableStateOf(reviewDraft.draft.description) }
    var coverRemoved by remember(reviewDraft.draft.id) { mutableStateOf(false) }
    var selectedCoverPath by remember(reviewDraft.draft.id) {
        mutableStateOf(galleryOverrideCoverPath ?: reviewDraft.draft.coverImagePath)
    }
    var lastAppliedGalleryPath by remember(reviewDraft.draft.id) { mutableStateOf(galleryOverrideCoverPath) }
    LaunchedEffect(galleryOverrideCoverPath) {
        if (galleryOverrideCoverPath != null && galleryOverrideCoverPath != lastAppliedGalleryPath) {
            lastAppliedGalleryPath = galleryOverrideCoverPath
            coverRemoved = false
            selectedCoverPath = galleryOverrideCoverPath
        }
    }
    val effectiveCoverPath = if (coverRemoved) null else selectedCoverPath
    var ingredients by remember(reviewDraft.draft.id) {
        mutableStateOf(
            SmartUnitSuggestionPolicy.deduplicateIngredients(
                reviewDraft.draft.ingredientGroups
                    .flatMap { it.ingredients }
                    .map { UnitTokenNormalizer.sanitizeIngredient(it) },
            ),
        )
    }
    var steps by remember(reviewDraft.draft.id) { mutableStateOf(reviewDraft.draft.steps) }
    var baseServings by remember(reviewDraft.draft.id) {
        mutableStateOf((reviewDraft.draft.servings ?: 2).coerceIn(1, 50))
    }
    val initialAiIngredientCount = remember(reviewDraft.draft.id) {
        reviewDraft.draft.ingredientGroups.sumOf { it.ingredients.size }
    }
    var showEmptyIngredientsConfirm by remember { mutableStateOf(false) }
    var gateState by remember(reviewDraft.draft.id) { mutableStateOf(ReviewGateState(reviewDraft)) }
    var showCropDialog by remember { mutableStateOf(false) }
    var showDeleteCoverConfirm by remember { mutableStateOf(false) }
    var showPhotoSearchSheet by remember { mutableStateOf(false) }
    val uncroppedSourceByPath = remember(reviewDraft.draft.id) { mutableStateMapOf<String, String>() }
    var focusedIngredientId by remember { mutableStateOf<String?>(null) }
    val ingredientEditSnapshots = remember(reviewDraft.draft.id) { mutableStateMapOf<String, Pair<Ingredient, String>>() }
    var focusedNewIngredient by remember { mutableStateOf(false) }
    var focusedStepIdx by remember { mutableStateOf<Int?>(null) }
    val ingredientQtyDrafts = remember(reviewDraft.draft.id) { mutableStateMapOf<String, String>() }
    var newIngredientName by remember { mutableStateOf("") }
    var newIngredientQty by remember { mutableStateOf("") }
    var newStepInstruction by remember { mutableStateOf("") }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var videoCaptionDraft by remember(reviewDraft.draft.id) { mutableStateOf("") }
    var deletedIngredientUndo by remember { mutableStateOf<Pair<Int, Ingredient>?>(null) }

    androidx.compose.runtime.LaunchedEffect(deletedIngredientUndo) {
        if (deletedIngredientUndo != null) {
            kotlinx.coroutines.delay(4_000L)
            deletedIngredientUndo = null
        }
    }
    val isUkLocale = remember(context) {
        context.resources.configuration.locales[0]?.language?.startsWith("uk", ignoreCase = true) ?: true
    }
    val forbiddenQtyPlaceholders = remember {
        setOf("кількість", "amount", "напр. 200 г", "e.g. 200 g")
    }

    val ingredientBaseGrams = remember(reviewDraft.draft.id) { mutableStateMapOf<String, Double>() }

    fun applyUnitChip(currentQty: String, unitChip: String, ingredientId: String = "", ingredientName: String = ""): String {
        val converted = ua.zbirka.app.domain.policy.CulinaryUnitConverter.convertOnUnitChipTap(
            currentQtyText = currentQty,
            targetUnitChip = unitChip,
            ingredientName = ingredientName,
            existingBaseGrams = if (ingredientId.isNotEmpty()) ingredientBaseGrams[ingredientId] else null,
        )
        if (ingredientId.isNotEmpty()) {
            val base = converted.baseGramsOrMl
            if (base != null) ingredientBaseGrams[ingredientId] = base else ingredientBaseGrams.remove(ingredientId)
        }
        return converted.formattedText
    }

    val allFrameOptions = remember(candidateCoverPaths, reviewDraft.draft.coverImagePath, galleryOverrideCoverPath, coverRemoved) {
        buildList {
            galleryOverrideCoverPath?.let { add(it) }
            if (!coverRemoved) {
                reviewDraft.draft.coverImagePath?.let { add(it) }
            }
            addAll(candidateCoverPaths)
        }.distinct()
    }

    val editedDraft = remember(title, description, effectiveCoverPath, ingredients, steps, baseServings, reviewDraft.draft) {
        reviewDraft.draft.copy(
            title = title,
            description = description,
            servings = baseServings,
            coverImagePath = effectiveCoverPath,
            ingredientGroups = if (ingredients.isNotEmpty()) {
                listOf(IngredientGroup(title = null, ingredients = ingredients))
            } else {
                emptyList()
            },
            steps = steps.mapIndexed { idx, s -> s.copy(order = idx + 1) },
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }
    androidx.activity.compose.BackHandler(
        enabled = !showCropDialog && !showPhotoSearchSheet && !showDeleteCoverConfirm && !showCaptionDialog,
    ) {
        onSaveDraftOnBack?.invoke(editedDraft)
        onCancel()
    }
    val canSave = remember(editedDraft) { DraftValidationPolicy.validate(editedDraft).isValidToSave }
    val activeConflicts = gateState.activeConflicts

    ZbirkaScreenSurface {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (focusedIngredientId != null || focusedNewIngredient || focusedStepIdx != null) {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                focusedIngredientId = null
                                focusedNewIngredient = false
                                focusedStepIdx = null
                            }
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal)
                    .padding(top = spacing.xs, bottom = spacing.bottomBarClearance),
            ) {
                // Header: Back + source summary pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .clickable(onClick = onCancel),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    if (!reviewDraft.sourceSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .heightIn(min = sizes.iconControl)
                                .clip(shapes.iconControl)
                                .background(colors.cardTints.lavenderSoft)
                                .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = reviewDraft.sourceSummary,
                                style = typography.chip,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (onRegenerateWithCaption != null) {
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Box(
                            modifier = Modifier
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.chip)
                                .background(colors.mascotButtonBackground)
                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                .clickable { showCaptionDialog = true }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.review_add_video_caption),
                                style = typography.caption,
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.xs))

                Text(
                    text = stringResource(R.string.review_gate_title),
                    style = typography.screenTitle,
                    color = colors.ink,
                )

                // Dedicated full-width "Змінити обкладинку" header + action pills row below + live cover preview
                if (allFrameOptions.isNotEmpty() || onPickGalleryCover != null || onSearchWebPhotos != null) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.cover_section_change_title),
                            style = typography.overline,
                            color = colors.inkMuted,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (effectiveCoverPath != null) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = sizes.stepBadge)
                                        .clip(shapes.chip)
                                        .background(colors.surfaceMuted)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                        .clickable {
                                            showDeleteCoverConfirm = true
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.editor_cover_remove),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (onPickGalleryCover != null) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = sizes.stepBadge)
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                        .clickable(onClick = onPickGalleryCover)
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CameraAlt,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.review_cover_pick_gallery),
                                        style = typography.caption,
                                        color = colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                            if (onSearchWebPhotos != null && onDownloadWebCover != null) {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = sizes.stepBadge)
                                        .clip(shapes.chip)
                                        .background(colors.mascotButtonBackground)
                                        .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                        .clickable { showPhotoSearchSheet = true }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(R.string.cover_search_photo_action),
                                        style = typography.caption,
                                        color = colors.accent,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    val activeCoverBitmap = remember(effectiveCoverPath) {
                        val rel = effectiveCoverPath?.trim()?.removePrefix("/").orEmpty()
                        if (rel.isEmpty()) {
                            null
                        } else {
                            val file = File(context.filesDir, rel)
                            if (file.exists()) {
                                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                            } else {
                                null
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = activeCoverBitmap != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        activeCoverBitmap?.let { coverBitmap ->
                        Column {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.quickPreviewCoverHeight)
                                .clip(shapes.card)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card),
                        ) {
                            Image(
                                bitmap = coverBitmap,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(spacing.sm)
                                    .heightIn(min = sizes.stepBadge)
                                    .clip(shapes.chip)
                                    .background(colors.surface.copy(alpha = 0.92f))
                                    .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                    .clickable { showCropDialog = true }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Crop,
                                    contentDescription = stringResource(R.string.cover_crop_action),
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Text(
                                    text = stringResource(R.string.cover_crop_action),
                                    style = typography.caption,
                                    color = colors.ink,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                        }
                        }
                    }

                    if (allFrameOptions.size > 1 || (allFrameOptions.isNotEmpty() && activeCoverBitmap == null)) {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            allFrameOptions.forEach { relPath ->
                                val isSelected = effectiveCoverPath == relPath
                                val frameBitmap = remember(relPath) {
                                    val file = File(context.filesDir, relPath.trim().removePrefix("/"))
                                    if (file.exists()) {
                                        runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
                                    } else {
                                        null
                                    }
                                }
                                if (frameBitmap != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.framePickerThumbSize)
                                            .clip(shapes.iconControl)
                                            .border(
                                                width = if (isSelected) sizes.borderAccent else sizes.borderThin,
                                                color = if (isSelected) colors.accent else colors.cardBorder,
                                                shape = shapes.iconControl,
                                            )
                                            .clickable {
                                                coverRemoved = false
                                                selectedCoverPath = relPath
                                            },
                                    ) {
                                        Image(
                                            bitmap = frameBitmap,
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        if (isSelected) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(spacing.xxs)
                                                    .size(sizes.checkboxSize)
                                                    .clip(CircleShape)
                                                    .background(colors.accent),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = colors.onAccent,
                                                    modifier = Modifier.size(sizes.iconSm),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (ingredients.isEmpty() || steps.isEmpty()) {
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.card)
                            .padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.review_partial_notice_title),
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                        if (ingredients.isEmpty()) {
                            Text(
                                text = stringResource(R.string.review_partial_missing_ingredients),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                        if (steps.isEmpty()) {
                            Text(
                                text = stringResource(R.string.review_partial_missing_steps),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // Accent AI summary banner with guaranteed high contrast
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.accent)
                        .padding(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(
                        text = if (activeConflicts.isNotEmpty()) {
                            stringResource(
                                R.string.review_gate_summary,
                                ingredients.size,
                                steps.size,
                                activeConflicts.size,
                            )
                        } else {
                            stringResource(
                                R.string.review_gate_summary_clean,
                                ingredients.size,
                                steps.size,
                            )
                        },
                        style = typography.bodyMedium,
                        color = colors.onAccent,
                    )
                }

                // Title & Description cards
                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.review_gate_section_title),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.searchBarHeight)
                        .clip(shapes.card)
                        .background(colors.surface)
                        .padding(spacing.md),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = title,
                        onValueChange = { updated ->
                            title = updated.replace("\n", " ").replace("\r", "")
                        },
                        singleLine = false,
                        maxLines = 3,
                        textStyle = typography.cardTitle.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) },
                            onDone = { focusManager.clearFocus() },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.sm))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.menuNotesMinHeight)
                        .clip(shapes.card)
                        .background(colors.surface)
                        .padding(spacing.md),
                ) {
                    BasicTextField(
                        value = description,
                        onValueChange = { description = it },
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Base Recipe Yield stepper (sets baseServings WITHOUT scaling/altering ingredient amounts)
                Spacer(modifier = Modifier.height(spacing.md))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.recipe_base_servings_label),
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.recipe_base_servings_hint),
                            style = typography.caption,
                            color = colors.inkMuted,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .background(colors.surfaceMuted)
                                .clickable(enabled = baseServings > 1) { baseServings = (baseServings - 1).coerceAtLeast(1) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "−",
                                style = typography.cardTitle,
                                color = if (baseServings > 1) colors.ink else colors.inkMuted,
                            )
                        }
                        Text(
                            text = baseServings.toString(),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = baseServings < 50) { baseServings = (baseServings + 1).coerceAtMost(50) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+",
                                style = typography.cardTitle,
                                color = colors.onAccent,
                            )
                        }
                    }
                }

                // Ingredients card with yellow "Check" badges & conflict notes
                Spacer(modifier = Modifier.height(spacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.review_gate_section_ingredients),
                        style = typography.overline,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = ingredients.size.toString(),
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xs))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                ) {
                    ingredients.forEachIndexed { idx, ing ->
                        val ingConflicts = activeConflicts.filter {
                            it.target == ImportConflictTarget.INGREDIENT && it.targetIndex == idx
                        }
                        val formattedQty = formatIngredientQuantity(ing)
                        val qtyText = ingredientQtyDrafts[ing.id] ?: formattedQty
                        val isRowFocused = focusedIngredientId == ing.id

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.sm),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BasicTextField(
                                    value = ing.name,
                                    onValueChange = { updatedName ->
                                        ingredients = ingredients.mapIndexed { i, item ->
                                            if (i == idx) item.copy(name = updatedName) else item
                                        }
                                    },
                                    singleLine = false,
                                    maxLines = 2,
                                    textStyle = typography.body.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged { focusState ->
                                            if (focusState.isFocused) {
                                                if (!ingredientEditSnapshots.containsKey(ing.id)) {
                                                    ingredientEditSnapshots[ing.id] = ing to qtyText
                                                }
                                                focusedIngredientId = ing.id
                                            } else if (focusedIngredientId == ing.id) {
                                                focusedIngredientId = null
                                            }
                                        },
                                )

                                if (ingConflicts.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(spacing.xs))
                                    Box(
                                        modifier = Modifier
                                            .clip(shapes.chip)
                                            .background(colors.warning)
                                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.review_gate_badge_check),
                                            style = typography.chip,
                                            color = colors.onWarning,
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(spacing.sm))
                                Box(
                                    modifier = Modifier
                                        .widthIn(
                                            min = sizes.reviewQtyFieldWidth,
                                            max = sizes.reviewQtyFieldExpandedMax,
                                        )
                                        .clip(shapes.badge)
                                        .background(if (isRowFocused) colors.surfaceMuted else colors.surface)
                                        .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    if (qtyText.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.review_ingredient_qty_hint),
                                            style = typography.caption,
                                            color = colors.inkMuted,
                                            textAlign = TextAlign.End,
                                            maxLines = 1,
                                        )
                                    }
                                    BasicTextField(
                                        value = qtyText,
                                        onValueChange = { updatedQty ->
                                            ingredientQtyDrafts[ing.id] = updatedQty
                                            ingredientBaseGrams.remove(ing.id)
                                            val cleanQty = updatedQty.trim().takeUnless {
                                                it.lowercase() in forbiddenQtyPlaceholders
                                            }.orEmpty()
                                            val parsedQty = IngredientParser.parseQuantityOnly(cleanQty)
                                            ingredients = ingredients.mapIndexed { i, item ->
                                                if (i == idx) {
                                                    item.copy(
                                                        amount = parsedQty.amount,
                                                        amountMax = parsedQty.amountMax,
                                                        unit = parsedQty.unit,
                                                        customUnit = parsedQty.customUnit,
                                                    )
                                                } else {
                                                    item
                                                }
                                            }
                                        },
                                        singleLine = false,
                                        maxLines = 2,
                                        textStyle = typography.cardTitle.copy(
                                            color = colors.ink,
                                            textAlign = TextAlign.End,
                                        ),
                                        cursorBrush = SolidColor(colors.accent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                ingConflicts.forEach { c -> gateState = gateState.markConflictResolved(c.id) }
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                focusedIngredientId = null
                                            },
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { focusState ->
                                                if (focusState.isFocused) {
                                                    focusedIngredientId = ing.id
                                                } else if (focusedIngredientId == ing.id) {
                                                    focusedIngredientId = null
                                                }
                                            },
                                    )
                                }

                                if (isRowFocused) {
                                    Spacer(modifier = Modifier.width(spacing.xxs))
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .background(colors.surfaceMuted)
                                            .border(sizes.borderThin, colors.blockBorder, CircleShape)
                                            .clickable {
                                                val snap = ingredientEditSnapshots.remove(ing.id)
                                                if (snap != null) {
                                                    ingredients = ingredients.mapIndexed { i, item ->
                                                        if (i == idx) snap.first else item
                                                    }
                                                    ingredientQtyDrafts[ing.id] = snap.second
                                                    ingredientBaseGrams.remove(ing.id)
                                                }
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                focusedIngredientId = null
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Undo,
                                            contentDescription = stringResource(R.string.ingredient_revert_cd),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(spacing.xxs))
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .clickable {
                                                ingredientEditSnapshots.remove(ing.id)
                                                ingConflicts.forEach { c -> gateState = gateState.markConflictResolved(c.id) }
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                focusedIngredientId = null
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = stringResource(R.string.action_save),
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                            }

                            // Safe delete icon on opposite side + hybrid smart unit chips beneath the actively focused ingredient row
                            if (isRowFocused) {
                                val unitChips = remember(ing.name, ing.suggestedUnits, isUkLocale) {
                                    SmartUnitSuggestionPolicy.suggestUnitsForIngredient(
                                        ingredientName = ing.name,
                                        aiSuggestedUnits = ing.suggestedUnits,
                                        isUkrainian = isUkLocale,
                                    )
                                }
                                Spacer(modifier = Modifier.height(spacing.xs))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .background(colors.surfaceMuted)
                                            .border(sizes.borderThin, colors.blockBorder, CircleShape)
                                            .clickable {
                                                deletedIngredientUndo = idx to ing
                                                ingredientQtyDrafts.remove(ing.id)
                                                ingredients = ingredients.filterIndexed { i, _ -> i != idx }
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                                focusedIngredientId = null
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        unitChips.forEach { chipUnit ->
                                            Box(
                                                modifier = Modifier
                                                    .clip(shapes.chip)
                                                    .background(colors.mascotButtonBackground)
                                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                                    .clickable {
                                                        val nextQty = applyUnitChip(qtyText, chipUnit, ing.id, ing.name)
                                                        ingredientQtyDrafts[ing.id] = nextQty
                                                        val parsedQty = IngredientParser.parseQuantityOnly(nextQty)
                                                        ingredients = ingredients.mapIndexed { i, item ->
                                                            if (i == idx) {
                                                                item.copy(
                                                                    amount = parsedQty.amount,
                                                                    amountMax = parsedQty.amountMax,
                                                                    unit = parsedQty.unit,
                                                                    customUnit = parsedQty.customUnit,
                                                                )
                                                            } else {
                                                                item
                                                            }
                                                        }
                                                    }
                                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                            ) {
                                                Text(
                                                    text = chipUnit,
                                                    style = typography.caption,
                                                    color = colors.accent,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            ingConflicts.forEach { conflict ->
                                Spacer(modifier = Modifier.height(spacing.xs))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.iconControl)
                                        .background(colors.warningContainer)
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = conflict.message,
                                        style = typography.caption,
                                        color = colors.onWarning,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(spacing.xs))
                                    Text(
                                        text = stringResource(R.string.review_gate_accept_fix),
                                        style = typography.chip,
                                        color = colors.ink,
                                        modifier = Modifier
                                            .clip(shapes.chip)
                                            .background(colors.surface)
                                            .clickable { gateState = gateState.markConflictResolved(conflict.id) }
                                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    )
                                }
                            }
                        }

                        HorizontalDivider(thickness = sizes.borderThin, color = colors.outline)
                    }

                    // Subtle inline "+ Add ingredient" row at bottom of ingredients card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (newIngredientName.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.review_add_ingredient),
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                            BasicTextField(
                                value = newIngredientName,
                                onValueChange = { newIngredientName = it },
                                singleLine = true,
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(sizes.reviewQtyFieldWidth)
                                .clip(shapes.badge)
                                .background(colors.surfaceMuted)
                                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            if (newIngredientQty.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.review_ingredient_qty_hint),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                    textAlign = TextAlign.End,
                                    maxLines = 1,
                                )
                            }
                            BasicTextField(
                                value = newIngredientQty,
                                onValueChange = { newIngredientQty = it },
                                singleLine = true,
                                textStyle = typography.caption.copy(
                                    color = colors.ink,
                                    textAlign = TextAlign.End,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { focusedNewIngredient = it.isFocused },
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .background(if (newIngredientName.isNotBlank()) colors.accent else colors.surfaceMuted)
                                .clickable(enabled = newIngredientName.isNotBlank()) {
                                    val safeQty = newIngredientQty.trim().takeUnless {
                                        it.lowercase() in forbiddenQtyPlaceholders
                                    }.orEmpty()
                                    val combined = listOf(newIngredientName.trim(), safeQty)
                                        .filter { it.isNotEmpty() }
                                        .joinToString(" ")
                                    val newId = "rev_ing_${UUID.randomUUID().toString().take(8)}"
                                    val parsed = UnitTokenNormalizer.sanitizeIngredient(
                                        IngredientParser.parse(combined, id = newId),
                                    )
                                    val finalIng = if (parsed.name.isBlank()) {
                                        parsed.copy(name = newIngredientName.trim())
                                    } else {
                                        parsed
                                    }
                                    ingredients = SmartUnitSuggestionPolicy.deduplicateIngredients(ingredients + finalIng)
                                    newIngredientName = ""
                                    newIngredientQty = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.editor_add_ingredient),
                                tint = if (newIngredientName.isNotBlank()) colors.onAccent else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }

                    if (focusedNewIngredient || newIngredientName.isNotBlank()) {
                        val quickUnitChips = remember(newIngredientName, isUkLocale) {
                            SmartUnitSuggestionPolicy.suggestUnitsForIngredient(
                                ingredientName = newIngredientName,
                                isUkrainian = isUkLocale,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = spacing.sm)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            quickUnitChips.forEach { chipUnit ->
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.mascotButtonBackground)
                                        .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                        .clickable {
                                            newIngredientQty = applyUnitChip(newIngredientQty, chipUnit)
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                ) {
                                    Text(
                                        text = chipUnit,
                                        style = typography.caption,
                                        color = colors.accent,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Steps section
                Spacer(modifier = Modifier.height(spacing.lg))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.review_gate_section_steps),
                        style = typography.overline,
                        color = colors.inkMuted,
                    )
                    Text(
                        text = steps.size.toString(),
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                }
                Spacer(modifier = Modifier.height(spacing.xs))

                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    steps.forEachIndexed { idx, step ->
                        val isStepFocused = focusedStepIdx == idx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(spacing.md),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(shapes.badge)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = (idx + 1).toString(),
                                    style = typography.stepBadge,
                                    color = colors.onAccent,
                                )
                            }
                            Spacer(modifier = Modifier.width(spacing.sm))
                            BasicTextField(
                                value = step.instruction,
                                onValueChange = { updatedText ->
                                    steps = steps.mapIndexed { i, item ->
                                        if (i == idx) item.copy(instruction = updatedText) else item
                                    }
                                },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { focusState ->
                                        if (focusState.isFocused) {
                                            focusedStepIdx = idx
                                        } else if (focusedStepIdx == idx) {
                                            focusedStepIdx = null
                                        }
                                    },
                            )
                            if (isStepFocused) {
                                Spacer(modifier = Modifier.width(spacing.xs))
                                Box(
                                    modifier = Modifier
                                        .size(sizes.stepBadge)
                                        .clip(CircleShape)
                                        .clickable {
                                            steps = steps.filterIndexed { i, _ -> i != idx }
                                                .mapIndexed { i, s -> s.copy(order = i + 1) }
                                            focusedStepIdx = null
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_remove_item),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }
                        }
                    }

                    // Subtle "+ Add step" card at bottom of steps list
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (newStepInstruction.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.review_add_step),
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                            BasicTextField(
                                value = newStepInstruction,
                                onValueChange = { newStepInstruction = it },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(sizes.stepBadge)
                                .clip(CircleShape)
                                .background(if (newStepInstruction.isNotBlank()) colors.accent else colors.surfaceMuted)
                                .clickable(enabled = newStepInstruction.isNotBlank()) {
                                    steps = steps + Step(
                                        order = steps.size + 1,
                                        instruction = newStepInstruction.trim(),
                                    )
                                    newStepInstruction = ""
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.editor_add_step),
                                tint = if (newStepInstruction.isNotBlank()) colors.onAccent else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }
            }

            // Bottom sticky Cancel + Save to Zbirka bar with clear top border
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(colors.background),
            ) {
                HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                Box(
                    modifier = Modifier
                        .weight(0.4f)
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.outlineStrong, shapes.buttonLarge)
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_cancel),
                        style = typography.button,
                        color = colors.ink,
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(0.6f)
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(if (canSave) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = canSave) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            focusedIngredientId = null
                            if (initialAiIngredientCount > 0 && ingredients.isEmpty()) {
                                showEmptyIngredientsConfirm = true
                            } else {
                                onConfirmSave(editedDraft)
                            }
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (canSave) colors.onAccent else colors.inkMuted,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.editor_save_to_zbirka),
                        style = typography.button,
                        color = if (canSave) colors.onAccent else colors.inkMuted,
                    )
                }
                }
            }

            if (showCropDialog && effectiveCoverPath != null) {
                val fullUncroppedSource = uncroppedSourceByPath[effectiveCoverPath] ?: effectiveCoverPath
                CoverImageCropDialog(
                    sourceRelativePath = fullUncroppedSource,
                    onDismiss = { showCropDialog = false },
                    onCroppedPathSaved = { croppedPath ->
                        uncroppedSourceByPath[croppedPath] = fullUncroppedSource
                        coverRemoved = false
                        selectedCoverPath = croppedPath
                    },
                )
            }

            if (showPhotoSearchSheet && onSearchWebPhotos != null && onDownloadWebCover != null) {
                CoverPhotoSearchSheet(
                    initialQuery = title,
                    onSearchPhotos = onSearchWebPhotos,
                    onDownloadCover = onDownloadWebCover,
                    onCoverSelected = { localPath ->
                        coverRemoved = false
                        selectedCoverPath = localPath
                    },
                    onDismiss = { showPhotoSearchSheet = false },
                )
            }

            // 4-second Undo snackbar when an ingredient is removed
            val undoEntry = deletedIngredientUndo
            AnimatedVisibility(
                visible = undoEntry != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.bottomBarClearance),
            ) {
                if (undoEntry != null) {
                    ua.zbirka.app.ui.components.ZbirkaNotificationBanner(
                        message = stringResource(R.string.ingredient_deleted_snackbar, undoEntry.second.name),
                        actionLabel = stringResource(R.string.action_undo),
                        onActionClick = {
                            val (restoreIdx, restoredIng) = undoEntry
                            val mutable = ingredients.toMutableList()
                            mutable.add(restoreIdx.coerceIn(0, mutable.size), restoredIng)
                            ingredients = mutable
                            deletedIngredientUndo = null
                        },
                        fillWidth = true,
                    )
                }
            }

            if (showEmptyIngredientsConfirm) {
                AlertDialog(
                    onDismissRequest = { showEmptyIngredientsConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.review_empty_ingredients_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.review_empty_ingredients_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showEmptyIngredientsConfirm = false
                                onConfirmSave(editedDraft)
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
                        TextButton(onClick = { showEmptyIngredientsConfirm = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (showCaptionDialog && onRegenerateWithCaption != null) {
                AlertDialog(
                    onDismissRequest = { showCaptionDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.review_update_caption_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.freeTextIngredientsMinHeight)
                                .clip(shapes.button)
                                .background(colors.background)
                                .border(sizes.borderThin, colors.blockBorder, shapes.button)
                                .padding(spacing.sm),
                            contentAlignment = Alignment.TopStart,
                        ) {
                            if (videoCaptionDraft.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.media_import_caption_hint),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                )
                            }
                            BasicTextField(
                                value = videoCaptionDraft,
                                onValueChange = { videoCaptionDraft = it },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            enabled = videoCaptionDraft.isNotBlank(),
                            onClick = {
                                val caption = videoCaptionDraft.trim()
                                showCaptionDialog = false
                                onRegenerateWithCaption(caption)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.review_regenerate_with_caption),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCaptionDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        }
                    },
                )
            }

            if (showDeleteCoverConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteCoverConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.cover_delete_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.cover_delete_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteCoverConfirm = false
                                coverRemoved = true
                                selectedCoverPath = null
                                onRemoveCover?.invoke()
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = typography.button,
                                color = colors.favorite,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteCoverConfirm = false }) {
                            Text(
                                text = stringResource(R.string.cover_delete_keep),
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
