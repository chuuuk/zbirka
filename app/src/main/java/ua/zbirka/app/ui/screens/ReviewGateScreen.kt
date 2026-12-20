package ua.zbirka.app.ui.screens

import android.graphics.BitmapFactory
import kotlin.math.roundToInt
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
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import java.io.File
import java.util.UUID
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.ui.components.SparkleStrawberryIcon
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
@OptIn(ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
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
    onGenerateTags: (suspend (RecipeDraft) -> Result<List<String>>)? = null,
    onGroupSectionsWithAi: (suspend (RecipeDraft) -> Result<ua.zbirka.app.data.ai.GeminiRecipeSectionPlanDto>)? = null,
    onGenerateFromPlainText: (suspend (plainText: String) -> Result<RecipeDraft>)? = null,
    onCancel: () -> Unit,
    onConfirmSave: (RecipeDraft) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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
    var servingsNeedsCheck by remember(reviewDraft.draft.id) {
        mutableStateOf(reviewDraft.draft.servingsEstimated)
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
    var activeUnifiedIngIndex by remember(reviewDraft.draft.id) { mutableStateOf<Int?>(null) }
    var showNewIngredientSheet by remember { mutableStateOf(false) }
    val ingredientEditSnapshots = remember(reviewDraft.draft.id) { mutableStateMapOf<String, Pair<Ingredient, String>>() }
    var focusedNewIngredient by remember { mutableStateOf(false) }
    var focusedStepIdx by remember { mutableStateOf<Int?>(null) }
    var editingStepIdx by remember { mutableStateOf<Int?>(null) }
    var timerDialogStepIdx by remember { mutableStateOf<Int?>(null) }
    val ingredientQtyDrafts = remember(reviewDraft.draft.id) { mutableStateMapOf<String, String>() }
    var newIngredientName by remember { mutableStateOf("") }
    var newIngredientQty by remember { mutableStateOf("") }
    var newStepInstruction by remember { mutableStateOf("") }
    var showCaptionDialog by remember { mutableStateOf(false) }
    var videoCaptionDraft by remember(reviewDraft.draft.id) { mutableStateOf("") }
    var deletedIngredientUndo by remember { mutableStateOf<Pair<Int, Ingredient>?>(null) }
    var showReviewAiSheet by remember { mutableStateOf(false) }
    var isReviewAiBusy by remember { mutableStateOf(false) }
    var reviewAiToast by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reviewAiToast) {
        if (reviewAiToast != null) {
            kotlinx.coroutines.delay(3_200L)
            reviewAiToast = null
        }
    }

    var tagsText by remember(reviewDraft.draft.id) {
        mutableStateOf(reviewDraft.draft.tags.joinToString(", ") { it.name })
    }
    var isGeneratingTags by remember { mutableStateOf(false) }
    var tagError by remember { mutableStateOf<String?>(null) }

    androidx.compose.runtime.LaunchedEffect(deletedIngredientUndo) {
        if (deletedIngredientUndo != null) {
            kotlinx.coroutines.delay(4_000L)
            deletedIngredientUndo = null
        }
    }
    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val isUkLocale = remember(config) {
        config.locales[0]?.language?.startsWith("uk", ignoreCase = true) ?: true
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

    val parsedTags = remember(tagsText) {
        tagsText.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { name ->
                ua.zbirka.app.domain.model.Tag(
                    id = "tag_${ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(name)}",
                    name = name,
                    normalizedName = ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(name),
                )
            }
    }

    val editedDraft = remember(title, description, effectiveCoverPath, ingredients, steps, parsedTags, baseServings, reviewDraft.draft) {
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
            tags = parsedTags,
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

                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.mascotButtonBackground)
                            .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.iconControl)
                            .clickable { showReviewAiSheet = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        ua.zbirka.app.ui.components.SparkleStrawberryIcon(
                            tint = colors.accent,
                            size = sizes.iconLg,
                        )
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.recipe_base_servings_label),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            if (servingsNeedsCheck) {
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.warningContainer)
                                        .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = colors.onWarning,
                                        modifier = Modifier.size(sizes.iconXs),
                                    )
                                    Text(
                                        text = stringResource(R.string.review_gate_badge_check),
                                        style = typography.overline,
                                        color = colors.onWarning,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (servingsNeedsCheck) {
                                stringResource(R.string.review_servings_ai_estimated_hint)
                            } else {
                                stringResource(R.string.recipe_base_servings_hint)
                            },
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
                                .clickable(enabled = baseServings > 1) {
                                    baseServings = (baseServings - 1).coerceAtLeast(1)
                                    servingsNeedsCheck = false
                                },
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
                                .clickable(enabled = baseServings < 50) {
                                    baseServings = (baseServings + 1).coerceAtMost(50)
                                    servingsNeedsCheck = false
                                },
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
                val conflictsByIngId = remember(activeConflicts, ingredients) {
                    val result = linkedMapOf<String, MutableList<ImportConflict>>()
                    val ingConflictsAll = activeConflicts.filter { it.target == ImportConflictTarget.INGREDIENT }
                    for (conflict in ingConflictsAll) {
                        val normMsg = ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize("${conflict.message} ${conflict.suggestedValue.orEmpty()}")
                        // 1. Primary: match by ingredient name / root inside the conflict message (prevents shifted-index mismatch!)
                        val nameMatch = ingredients.firstOrNull { ing ->
                            val normIng = ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(ing.name)
                            if (normIng.length < 3) return@firstOrNull false
                            val root = if (normIng.length >= 5) normIng.dropLast(1) else normIng
                            normMsg.contains(normIng) || (root.length >= 3 && normMsg.contains(root))
                        }
                        // 2. Fallback: raw targetIndex ONLY if no ingredient name matched
                        val targetIng = nameMatch ?: conflict.targetIndex?.let { ingredients.getOrNull(it) }
                        if (targetIng != null) {
                            result.getOrPut(targetIng.id) { mutableListOf() }.add(conflict)
                        }
                    }
                    result
                }
                ua.zbirka.app.ui.components.UnifiedIngredientsCard(
                    ingredients = ingredients,
                    isUkrainian = isUkLocale,
                    activeEditIndex = activeUnifiedIngIndex,
                    onActiveEditIndexChange = { activeUnifiedIngIndex = it },
                    onUpdateIngredient = { idx, updated ->
                        ingredients = ingredients.mapIndexed { i, item -> if (i == idx) updated else item }
                    },
                    onDeleteIngredient = { idx, removed ->
                        deletedIngredientUndo = idx to removed
                        ingredients = ingredients.filterIndexed { i, _ -> i != idx }
                        if (activeUnifiedIngIndex == idx) activeUnifiedIngIndex = null
                    },
                    onOpenAddIngredientSheet = { showNewIngredientSheet = true },
                    onReorderIngredients = { fromIdx, toIdx ->
                        val mutable = ingredients.toMutableList()
                        if (fromIdx in mutable.indices && toIdx in mutable.indices) {
                            val moved = mutable.removeAt(fromIdx)
                            mutable.add(toIdx, moved)
                            ingredients = mutable
                        }
                    },
                    conflictsByIngredientId = conflictsByIngId,
                    onMarkConflictResolved = { cId -> gateState = gateState.markConflictResolved(cId) },
                )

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
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editingStepIdx = idx },
                            ) {
                                if (!step.title.isNullOrBlank()) {
                                    ua.zbirka.app.ui.components.DashedLabelDivider(
                                        label = step.title.orEmpty(),
                                    )
                                    Spacer(modifier = Modifier.height(spacing.xxs))
                                }
                                Text(
                                    text = step.instruction.ifBlank { stringResource(R.string.editor_add_step_hint) },
                                    style = typography.body,
                                    color = if (step.instruction.isNotBlank()) colors.ink else colors.inkMuted,
                                )

                                Spacer(modifier = Modifier.height(spacing.xs))
                                val timerSec = step.timerSeconds
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(if (timerSec != null && timerSec > 0) colors.accent.copy(alpha = 0.12f) else colors.surfaceMuted)
                                        .border(sizes.borderThin, if (timerSec != null && timerSec > 0) colors.accent.copy(alpha = 0.3f) else colors.cardBorder, shapes.chip)
                                        .clickable { timerDialogStepIdx = idx }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    if (timerSec != null && timerSec > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.Timer,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                    Text(
                                        text = if (timerSec != null && timerSec > 0) {
                                            formatStepTimer(
                                                seconds = timerSec,
                                                secUnit = stringResource(R.string.unit_sec_short),
                                                minUnit = stringResource(R.string.unit_min_short),
                                                hourUnit = stringResource(R.string.unit_hour_short),
                                            )
                                        } else {
                                            stringResource(R.string.cook_mode_add_timer_chip)
                                        },
                                        style = typography.caption,
                                        color = if (timerSec != null && timerSec > 0) colors.accent else colors.inkMuted,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .clickable {
                                        steps = steps.filterIndexed { i, _ -> i != idx }
                                            .mapIndexed { i, s -> s.copy(order = i + 1) }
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

                // Tags section right below Steps and above bottom pinned bar
                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.editor_field_tags),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.button)
                        .padding(start = spacing.md, end = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (tagsText.isEmpty()) {
                            Text(
                                text = "Супи, Українська",
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                        BasicTextField(
                            value = tagsText,
                            onValueChange = {
                                tagsText = it
                                if (tagError != null) tagError = null
                            },
                            singleLine = true,
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (onGenerateTags != null) {
                        val defaultTagError = stringResource(R.string.error_generating_tags)
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(shapes.iconControl)
                                .background(colors.accent.copy(alpha = 0.12f))
                                .clickable(enabled = !isGeneratingTags) {
                                    tagError = null
                                    scope.launch {
                                        isGeneratingTags = true
                                        val res = onGenerateTags(editedDraft)
                                        isGeneratingTags = false
                                        res.onSuccess { suggested ->
                                            val existing = tagsText.split(',')
                                                .map { it.trim() }
                                                .filter { it.isNotEmpty() }
                                            val seen = existing.map { ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(it) }.toMutableSet()
                                            val merged = existing + suggested.filter { seen.add(ua.zbirka.app.domain.policy.UkrainianSearchNormalizer.normalize(it)) }
                                            tagsText = merged.joinToString(", ")
                                        }.onFailure { err ->
                                            tagError = err.message ?: defaultTagError
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isGeneratingTags) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(sizes.iconSm),
                                    strokeWidth = sizes.borderAccent,
                                    color = colors.accent,
                                )
                            } else {
                                SparkleStrawberryIcon(
                                    tint = colors.accent,
                                    size = sizes.iconMd,
                                )
                            }
                        }
                    }
                }
                tagError?.let { errText ->
                    Spacer(modifier = Modifier.height(spacing.xxs))
                    Text(
                        text = errText,
                        style = typography.caption,
                        color = colors.onWarning,
                    )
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

            if (showNewIngredientSheet) {
                ua.zbirka.app.ui.components.NewIngredientSheet(
                    isUkrainian = isUkLocale,
                    onAddIngredient = { newIng ->
                        ingredients = ingredients + newIng
                    },
                    onDismiss = { showNewIngredientSheet = false },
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
            if (showReviewAiSheet) {
                val aiSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val flatToastMsg = stringResource(R.string.editor_ai_sections_flat_toast)
                val doneToastMsg = stringResource(R.string.editor_ai_done_toast)
                androidx.compose.material3.ModalBottomSheet(
                    onDismissRequest = { showReviewAiSheet = false },
                    sheetState = aiSheetState,
                    shape = shapes.sheetTop,
                    containerColor = colors.surface,
                    scrimColor = colors.scrim,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.editor_ai_menu_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                            modifier = Modifier.padding(bottom = spacing.xs),
                        )
                        if (onGroupSectionsWithAi != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                    .clickable(enabled = !isReviewAiBusy) {
                                        showReviewAiSheet = false
                                        scope.launch {
                                            isReviewAiBusy = true
                                            onGroupSectionsWithAi(editedDraft)
                                                .onSuccess { plan ->
                                                    if (plan.sections.isEmpty()) {
                                                        reviewAiToast = flatToastMsg
                                                    } else {
                                                        val ingMapping = plan.sections.map { it.title to it.ingredientIds }
                                                        ingredients = ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy.applyIdMappedSections(
                                                            flatIngredients = ingredients,
                                                            sectionToIngredientIds = ingMapping,
                                                        )
                                                        val stepOrderToSection = mutableMapOf<Int, String>()
                                                        for (sec in plan.sections) {
                                                            val firstOrder = sec.stepOrders.minOrNull()
                                                            if (firstOrder != null && sec.title.isNotBlank()) {
                                                                stepOrderToSection[firstOrder] = sec.title.trim()
                                                            }
                                                        }
                                                        steps = steps.map { st ->
                                                            st.copy(title = stepOrderToSection[st.order])
                                                        }
                                                        reviewAiToast = doneToastMsg
                                                    }
                                                }
                                                .onFailure { err ->
                                                    reviewAiToast = err.message
                                                }
                                            isReviewAiBusy = false
                                        }
                                    }
                                    .padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Text(stringResource(R.string.editor_ai_group_sections), style = typography.cardTitle, color = colors.ink)
                                Text(stringResource(R.string.editor_ai_group_sections_sub), style = typography.caption, color = colors.inkMuted)
                            }
                        }
                        if (onGenerateTags != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                    .clickable(enabled = !isReviewAiBusy) {
                                        showReviewAiSheet = false
                                        scope.launch {
                                            isReviewAiBusy = true
                                            onGenerateTags(editedDraft)
                                                .onSuccess { suggested ->
                                                    val merged = (tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() } + suggested)
                                                        .distinctBy { it.lowercase() }
                                                    tagsText = merged.joinToString(", ")
                                                    reviewAiToast = doneToastMsg
                                                }
                                                .onFailure { err ->
                                                    reviewAiToast = err.message
                                                }
                                            isReviewAiBusy = false
                                        }
                                    }
                                    .padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Text(stringResource(R.string.editor_ai_refine_meta), style = typography.cardTitle, color = colors.ink)
                                Text(stringResource(R.string.editor_ai_refine_meta_sub), style = typography.caption, color = colors.inkMuted)
                            }
                        }
                        if (onGenerateFromPlainText != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                    .clickable(enabled = !isReviewAiBusy) {
                                        showReviewAiSheet = false
                                        val raw = buildString {
                                            if (title.isNotBlank()) appendLine(title)
                                            if (description.isNotBlank()) appendLine(description)
                                            if (ingredients.isNotEmpty()) {
                                                appendLine(ingredients.joinToString("\n") { it.name })
                                            }
                                            if (steps.isNotEmpty()) {
                                                appendLine(steps.joinToString("\n") { "${it.order}. ${it.instruction}" })
                                            }
                                        }.trim()
                                        if (raw.isNotBlank()) {
                                            scope.launch {
                                                isReviewAiBusy = true
                                                onGenerateFromPlainText(raw)
                                                    .onSuccess { generated ->
                                                        if (generated.steps.isNotEmpty()) {
                                                            steps = generated.steps.mapIndexed { i, s -> s.copy(order = i + 1) }
                                                        }
                                                        reviewAiToast = doneToastMsg
                                                    }
                                                    .onFailure { err ->
                                                        reviewAiToast = err.message
                                                    }
                                                isReviewAiBusy = false
                                            }
                                        }
                                    }
                                    .padding(spacing.md),
                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Text(stringResource(R.string.editor_ai_polish_steps), style = typography.cardTitle, color = colors.ink)
                                Text(stringResource(R.string.editor_ai_polish_steps_sub), style = typography.caption, color = colors.inkMuted)
                            }
                        }
                    }
                }
            }

            val rToast = reviewAiToast
            androidx.compose.animation.AnimatedVisibility(
                visible = rToast != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = spacing.md, start = spacing.screenHorizontal, end = spacing.screenHorizontal),
            ) {
                ua.zbirka.app.ui.components.ZbirkaNotificationBanner(
                    message = rToast.orEmpty(),
                    mascotMood = ua.zbirka.app.ui.components.StrawberryMascotMood.CELEBRATE,
                    useThemeAccentMascot = true,
                )
            }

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
                        actionLabel = stringResource(R.string.ingredient_action_undo),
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

            editingStepIdx?.let { idx ->
                if (idx in steps.indices) {
                    StepEditModalDialog(
                        step = steps[idx],
                        onDismiss = { editingStepIdx = null },
                        onSave = { newTitle, newInstruction, newTimerSec ->
                            steps = steps.mapIndexed { i, s ->
                                if (i == idx) s.copy(title = newTitle, instruction = newInstruction, timerSeconds = newTimerSec) else s
                            }
                            editingStepIdx = null
                        },
                    )
                }
            }

            timerDialogStepIdx?.let { idx ->
                if (idx in steps.indices) {
                    StepTimerModalDialog(
                        currentTimerSeconds = steps[idx].timerSeconds,
                        onDismiss = { timerDialogStepIdx = null },
                        onSaveTimer = { newTimerSec ->
                            steps = steps.mapIndexed { i, s ->
                                if (i == idx) s.copy(timerSeconds = newTimerSec) else s
                            }
                            timerDialogStepIdx = null
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun StepEditModalDialog(
    step: Step,
    onDismiss: () -> Unit,
    onSave: (title: String?, instruction: String, timerSeconds: Int?) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var titleText by remember { mutableStateOf(step.title.orEmpty()) }
    var instructionText by remember { mutableStateOf(step.instruction) }
    var timerSec by remember { mutableStateOf(step.timerSeconds) }
    var showTimerSubDialog by remember { mutableStateOf(false) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.background)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.editor_edit_step_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )

                Text(
                    text = stringResource(R.string.editor_step_title_hint),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
                BasicTextField(
                    value = titleText,
                    onValueChange = { titleText = it },
                    singleLine = true,
                    textStyle = typography.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.button)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.button)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                )

                Text(
                    text = stringResource(R.string.editor_add_step_hint),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
                BasicTextField(
                    value = instructionText,
                    onValueChange = { instructionText = it },
                    textStyle = typography.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.newIngredientAmountWidth, max = sizes.dialogNotesMaxHeight)
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(spacing.md),
                )

                Row(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(if (timerSec != null && timerSec!! > 0) colors.accent.copy(alpha = 0.12f) else colors.surfaceMuted)
                        .border(sizes.borderThin, if (timerSec != null && timerSec!! > 0) colors.accent.copy(alpha = 0.3f) else colors.cardBorder, shapes.chip)
                        .clickable { showTimerSubDialog = true }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    if (timerSec != null && timerSec!! > 0) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                    }
                    Text(
                        text = if (timerSec != null && timerSec!! > 0) {
                            formatStepTimer(
                                seconds = timerSec!!,
                                secUnit = stringResource(R.string.unit_sec_short),
                                minUnit = stringResource(R.string.unit_min_short),
                                hourUnit = stringResource(R.string.unit_hour_short),
                            )
                        } else {
                            stringResource(R.string.cook_mode_add_timer_chip)
                        },
                        style = typography.caption,
                        color = if (timerSec != null && timerSec!! > 0) colors.accent else colors.inkMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(shapes.button)
                            .clickable { onDismiss() }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = typography.button,
                            color = colors.inkMuted,
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Box(
                        modifier = Modifier
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable {
                                onSave(
                                    titleText.trim().takeIf { it.isNotEmpty() },
                                    instructionText.trim(),
                                    timerSec,
                                )
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = typography.button,
                            color = colors.onAccent,
                        )
                    }
                }
            }
        }
    }

    if (showTimerSubDialog) {
        StepTimerModalDialog(
            currentTimerSeconds = timerSec,
            onDismiss = { showTimerSubDialog = false },
            onSaveTimer = { newSec ->
                timerSec = newSec
                showTimerSubDialog = false
            },
        )
    }
}

enum class TimerUnit { SEC, MIN, HOUR }

fun formatStepTimer(seconds: Int, secUnit: String, minUnit: String, hourUnit: String): String {
    return when {
        seconds < 60 -> "$seconds $secUnit"
        seconds >= 3600 && seconds % 3600 == 0 -> "${seconds / 3600} $hourUnit"
        seconds >= 3600 && seconds % 1800 == 0 -> "${seconds / 3600}.${(seconds % 3600) / 360} $hourUnit"
        else -> "${(seconds + 59) / 60} $minUnit"
    }
}

@Composable
fun StepTimerModalDialog(
    currentTimerSeconds: Int?,
    onDismiss: () -> Unit,
    onSaveTimer: (Int?) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val initialUnit = remember(currentTimerSeconds) {
        if (currentTimerSeconds != null && currentTimerSeconds > 0) {
            when {
                currentTimerSeconds < 60 -> TimerUnit.SEC
                currentTimerSeconds >= 3600 && currentTimerSeconds % 1800 == 0 -> TimerUnit.HOUR
                else -> TimerUnit.MIN
            }
        } else {
            TimerUnit.MIN
        }
    }
    var selectedUnit by remember { mutableStateOf(initialUnit) }

    fun parseToSeconds(text: String, unit: TimerUnit): Double? {
        val sanitized = text.replace(',', '.').trim()
        val num = sanitized.toDoubleOrNull() ?: return null
        if (num <= 0) return null
        return when (unit) {
            TimerUnit.SEC -> num
            TimerUnit.MIN -> num * 60.0
            TimerUnit.HOUR -> num * 3600.0
        }
    }

    fun formatUnitValue(seconds: Double, targetUnit: TimerUnit): String {
        val valInTarget = when (targetUnit) {
            TimerUnit.SEC -> seconds
            TimerUnit.MIN -> seconds / 60.0
            TimerUnit.HOUR -> seconds / 3600.0
        }
        val rounded = Math.round(valInTarget * 100.0) / 100.0
        return if (rounded % 1.0 == 0.0) {
            rounded.toLong().toString()
        } else {
            rounded.toString().removeSuffix(".0")
        }
    }

    val initialValStr = remember(currentTimerSeconds, initialUnit) {
        if (currentTimerSeconds == null || currentTimerSeconds <= 0) ""
        else formatUnitValue(currentTimerSeconds.toDouble(), initialUnit)
    }
    var valText by remember { mutableStateOf(initialValStr) }

    fun switchUnit(targetUnit: TimerUnit) {
        if (selectedUnit == targetUnit) return
        val sec = parseToSeconds(valText, selectedUnit)
        if (sec != null && sec > 0) {
            valText = formatUnitValue(sec, targetUnit)
        }
        selectedUnit = targetUnit
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.card)
                .background(colors.background)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                Text(
                    text = stringResource(R.string.editor_step_timer_prompt),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    BasicTextField(
                        value = valText,
                        onValueChange = { input ->
                            val filtered = if (selectedUnit == TimerUnit.HOUR) {
                                input.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            } else {
                                input.filter(Char::isDigit)
                            }
                            valText = filtered
                        },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier
                            .weight(1f)
                            .clip(shapes.button)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    )

                    Row(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.surfaceMuted)
                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                            .padding(spacing.xxs),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(if (selectedUnit == TimerUnit.SEC) colors.accent else colors.surfaceMuted)
                                .clickable { switchUnit(TimerUnit.SEC) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.unit_sec_short),
                                style = typography.caption,
                                color = if (selectedUnit == TimerUnit.SEC) colors.onAccent else colors.ink,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(if (selectedUnit == TimerUnit.MIN) colors.accent else colors.surfaceMuted)
                                .clickable { switchUnit(TimerUnit.MIN) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.unit_min_short),
                                style = typography.caption,
                                color = if (selectedUnit == TimerUnit.MIN) colors.onAccent else colors.ink,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(if (selectedUnit == TimerUnit.HOUR) colors.accent else colors.surfaceMuted)
                                .clickable { switchUnit(TimerUnit.HOUR) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.unit_hour_short),
                                style = typography.caption,
                                color = if (selectedUnit == TimerUnit.HOUR) colors.onAccent else colors.ink,
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted)
                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                        .clickable { onSaveTimer(null) }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.action_no_timer),
                        style = typography.caption,
                        color = colors.onWarning,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(shapes.button)
                            .clickable { onDismiss() }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.action_cancel),
                            style = typography.button,
                            color = colors.inkMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Box(
                        modifier = Modifier
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable {
                                val secDouble = parseToSeconds(valText, selectedUnit)
                                val newSec = secDouble?.roundToInt()?.takeIf { it > 0 }
                                onSaveTimer(newSec)
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                    ) {
                        Text(
                            text = stringResource(R.string.action_save),
                            style = typography.button,
                            color = colors.onAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}
