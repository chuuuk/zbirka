package ua.zbirka.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.remote.WebImageCandidate
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.DraftValidationPolicy
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import androidx.activity.compose.BackHandler
import ua.zbirka.app.ui.components.AiEdgeGlowOverlay
import ua.zbirka.app.ui.components.CoverImageCropDialog
import ua.zbirka.app.ui.components.CoverPhotoSearchSheet
import ua.zbirka.app.ui.components.MissingApiKeyCard
import ua.zbirka.app.ui.components.SparkleStrawberryIcon
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.TitleOnlyAiHelperSheet
import ua.zbirka.app.ui.components.UnsavedChangesSheet
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.difficultyLabel
import ua.zbirka.app.ui.components.formatIngredientQuantity
import ua.zbirka.app.ui.components.zbirkaMarquee
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.util.UUID

/**
 * Pure non-destructive merger that populates structured fields from a Gemini-parsed [RecipeDraft]
 * into an active manual editor draft without overwriting fields the user already typed.
 */
object ManualRecipeAiMerger {

    fun merge(current: RecipeDraft, generated: RecipeDraft): RecipeDraft {
        val mergedTitle = current.title.trim().ifEmpty { generated.title.trim() }
        val mergedDescription = current.description.trim().ifEmpty { generated.description.trim() }
        val mergedPrep = current.prepTimeMinutes ?: generated.prepTimeMinutes
        val mergedCook = current.cookTimeMinutes ?: generated.cookTimeMinutes
        val mergedServings = current.servings ?: generated.servings
        val isMostlyEmpty = current.title.isBlank() &&
            current.ingredientGroups.all { it.ingredients.isEmpty() } &&
            current.steps.isEmpty()
        val mergedDifficulty = if (isMostlyEmpty) generated.difficulty else current.difficulty

        val existingIngredients = current.ingredientGroups.flatMap { it.ingredients }
        val existingIngredientKeys = existingIngredients
            .map { UkrainianSearchNormalizer.normalize(it.name) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val appendedIngredients = generated.ingredientGroups
            .flatMap { it.ingredients }
            .filter { candidate ->
                val key = UkrainianSearchNormalizer.normalize(candidate.name)
                key.isEmpty() || existingIngredientKeys.add(key)
            }
        val mergedIngredients = existingIngredients + appendedIngredients

        val existingStepKeys = current.steps
            .map { UkrainianSearchNormalizer.normalize(it.instruction) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val appendedSteps = generated.steps.filter { candidate ->
            val key = UkrainianSearchNormalizer.normalize(candidate.instruction)
            key.isEmpty() || existingStepKeys.add(key)
        }
        val mergedSteps = (current.steps + appendedSteps).mapIndexed { index, step ->
            step.copy(order = index + 1)
        }

        val existingTagKeys = current.tags
            .map { UkrainianSearchNormalizer.normalize(it.name) }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        val appendedTags = generated.tags.filter { candidate ->
            val key = UkrainianSearchNormalizer.normalize(candidate.name)
            key.isEmpty() || existingTagKeys.add(key)
        }
        val mergedTags = current.tags + appendedTags

        return current.copy(
            title = mergedTitle,
            description = mergedDescription,
            difficulty = mergedDifficulty,
            prepTimeMinutes = mergedPrep,
            cookTimeMinutes = mergedCook,
            servings = mergedServings,
            coverImagePath = current.coverImagePath ?: generated.coverImagePath,
            sourceUrl = current.sourceUrl ?: generated.sourceUrl,
            rawInputText = current.rawInputText ?: generated.rawInputText,
            ingredientGroups = if (mergedIngredients.isNotEmpty()) {
                listOf(IngredientGroup(title = null, ingredients = mergedIngredients))
            } else {
                emptyList()
            },
            steps = mergedSteps,
            tags = mergedTags,
        )
    }
}

/**
 * Full manual recipe creator/editor with live local draft autosave,
 * cover photo picker hook, parsed ingredients, plain-text Gemini recipe builder,
 * reorderable steps with timers, tags, and linked prep-recipes.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ManualRecipeEditorScreen(
    initialDraft: RecipeDraft?,
    isEditingExistingRecipe: Boolean = false,
    existingRecipes: List<Recipe>,
    coverImagePath: String?,
    onPickCoverPhoto: () -> Unit,
    onRemoveCoverPhoto: () -> Unit = {},
    onSearchWebPhotos: (suspend (query: String) -> Result<List<WebImageCandidate>>)? = null,
    onDownloadWebCover: (suspend (imageUrl: String) -> Result<String>)? = null,
    onAutoSaveDraft: (RecipeDraft) -> Unit,
    onDiscardDraft: (DraftId) -> Unit = {},
    onSaveDraftToLibrary: (RecipeDraft) -> Unit,
    hasApiKey: Boolean = true,
    onOpenSettings: () -> Unit = {},
    onGenerateFromPlainText: (suspend (plainText: String) -> Result<RecipeDraft>)? = null,
    onGenerateTags: (suspend (RecipeDraft) -> Result<List<String>>)? = null,
    onGroupSectionsWithAi: (suspend (RecipeDraft) -> Result<ua.zbirka.app.data.ai.GeminiRecipeSectionPlanDto>)? = null,
    onAskInChat: ((RecipeDraft) -> Unit)? = null,
    onOpenAiMenu: () -> Unit = {},
    onBack: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val draftId = remember(initialDraft?.id) { initialDraft?.id ?: DraftId(UUID.randomUUID().toString()) }
    var title by remember(draftId) { mutableStateOf(initialDraft?.title.orEmpty()) }
    var description by remember(draftId) { mutableStateOf(initialDraft?.description.orEmpty()) }
    var prepMinutesText by remember(draftId) { mutableStateOf(initialDraft?.prepTimeMinutes?.toString().orEmpty()) }
    var cookMinutesText by remember(draftId) { mutableStateOf(initialDraft?.cookTimeMinutes?.toString().orEmpty()) }
    var servingsText by remember(draftId) { mutableStateOf((initialDraft?.servings ?: 2).toString()) }
    var servings by remember(draftId) { mutableIntStateOf(initialDraft?.servings ?: 2) }
    var servingsEdited by remember(draftId) { mutableStateOf(initialDraft?.servings != null) }
    var difficulty by remember(draftId) { mutableStateOf(initialDraft?.difficulty ?: Difficulty.MEDIUM) }
    var tagsText by remember(draftId) { mutableStateOf(initialDraft?.tags?.joinToString(", ") { it.name }.orEmpty()) }
    var ingredients by remember(draftId) {
        mutableStateOf(initialDraft?.ingredientGroups?.flatMap { it.ingredients }.orEmpty())
    }
    var steps by remember(draftId) { mutableStateOf(initialDraft?.steps.orEmpty()) }
    var linkedRecipeIds by remember(draftId) { mutableStateOf(initialDraft?.linkedRecipeIds.orEmpty()) }
    var plainRecipeText by remember(draftId) { mutableStateOf(initialDraft?.rawInputText.orEmpty()) }
    var activeCoverImagePath by remember(draftId) {
        mutableStateOf(coverImagePath ?: initialDraft?.coverImagePath)
    }
    var uncroppedCoverSourcePath by remember(draftId) {
        mutableStateOf(coverImagePath ?: initialDraft?.coverImagePath)
    }
    var showCoverCropDialog by remember { mutableStateOf(false) }
    var showDeleteCoverConfirm by remember { mutableStateOf(false) }
    var showPhotoSearchSheet by remember { mutableStateOf(false) }
    var showTitleOnlyAiSheet by remember { mutableStateOf(false) }
    var showUnsavedChangesSheet by remember { mutableStateOf(false) }
    var editingIngredientIdx by remember(draftId) { mutableStateOf<Int?>(null) }
    var showNewIngredientSheet by remember { mutableStateOf(false) }
    var deletedIngredientUndo by remember { mutableStateOf<Pair<Int, Ingredient>?>(null) }
    LaunchedEffect(deletedIngredientUndo) {
        if (deletedIngredientUndo != null) {
            kotlinx.coroutines.delay(4_000L)
            deletedIngredientUndo = null
        }
    }
    var editIngredientName by remember { mutableStateOf("") }
    var editIngredientQty by remember { mutableStateOf("") }
    LaunchedEffect(coverImagePath) {
        if (coverImagePath != null) {
            activeCoverImagePath = coverImagePath
            uncroppedCoverSourcePath = coverImagePath
        }
    }

    var newIngredientRaw by remember { mutableStateOf("") }
    var newStepText by remember { mutableStateOf("") }
    var newStepTimerMin by remember { mutableStateOf("") }
    var showManualStepEntry by remember { mutableStateOf(false) }
    var linkedRecipesExpanded by remember(draftId) { mutableStateOf(false) }
    var linkedRecipeSearchQuery by remember(draftId) { mutableStateOf("") }
    var editingStepIdx by remember(draftId) { mutableStateOf<Int?>(null) }
    var timerDialogStepIdx by remember(draftId) { mutableStateOf<Int?>(null) }
    var showEditorAiSheet by remember { mutableStateOf(false) }
    var isEditorAiBusy by remember { mutableStateOf(false) }
    var editorAiToast by remember { mutableStateOf<String?>(null) }
    var showAddIngredientSectionDialog by remember { mutableStateOf(false) }
    var newIngredientSectionName by remember { mutableStateOf("") }
    var editingStepSectionIdx by remember { mutableStateOf<Int?>(null) }
    var stepSectionInput by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()
    val showTopDivider by remember { androidx.compose.runtime.derivedStateOf { scrollState.value > 0 } }
    LaunchedEffect(editorAiToast) {
        if (editorAiToast != null) {
            kotlinx.coroutines.delay(3_200L)
            editorAiToast = null
        }
    }

    var isGenerating by remember { mutableStateOf(false) }
    var isGeneratingTags by remember { mutableStateOf(false) }
    var generateError by remember { mutableStateOf<String?>(null) }
    var tagError by remember { mutableStateOf<String?>(null) }
    var showMissingKeyPrompt by remember { mutableStateOf(false) }

    val emptyPlainTextError = stringResource(R.string.editor_plain_text_empty_error)
    val genericAiError = stringResource(R.string.ai_sparse_extraction_error)

    fun buildCurrentDraft(includeDefaultServings: Boolean = true): RecipeDraft {
        val parsedTags = tagsText.split(',')
            .map { ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(it) }
            .filter { it.isNotEmpty() }
            .distinctBy { UkrainianSearchNormalizer.normalize(it) }
            .map { name ->
                Tag(
                    id = "tag_${UkrainianSearchNormalizer.normalize(name)}",
                    name = name,
                    normalizedName = UkrainianSearchNormalizer.normalize(name),
                )
            }
        return RecipeDraft(
            id = draftId,
            title = title,
            description = description,
            difficulty = difficulty,
            prepTimeMinutes = prepMinutesText.toIntOrNull(),
            cookTimeMinutes = cookMinutesText.toIntOrNull(),
            servings = if (includeDefaultServings || servingsEdited) {
                servingsText.toIntOrNull()?.takeIf { it > 0 } ?: servings
            } else {
                null
            },
            coverImagePath = activeCoverImagePath,
            sourceType = initialDraft?.sourceType ?: SourceType.MANUAL,
            sourceUrl = initialDraft?.sourceUrl,
            rawInputText = plainRecipeText.trim().ifEmpty { null },
            ingredientGroups = if (ingredients.isNotEmpty()) {
                listOf(IngredientGroup(title = null, ingredients = ingredients))
            } else {
                emptyList()
            },
            steps = steps.mapIndexed { idx, s -> s.copy(order = idx + 1) },
            tags = parsedTags,
            linkedRecipeIds = linkedRecipeIds,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
    }

    fun triggerPlainTextGeneration() {
        val raw = plainRecipeText.trim()
        if (raw.isEmpty()) {
            generateError = emptyPlainTextError
            return
        }
        if (!hasApiKey) {
            showMissingKeyPrompt = true
            generateError = null
            return
        }
        val generator = onGenerateFromPlainText ?: return
        if (isGenerating) return

        showMissingKeyPrompt = false
        generateError = null
        isGenerating = true
        scope.launch {
            try {
                val result = generator(raw)
                result.onSuccess { generated ->
                    val merged = ManualRecipeAiMerger.merge(
                        current = buildCurrentDraft(includeDefaultServings = false),
                        generated = generated,
                    )
                    title = merged.title
                    description = merged.description
                    prepMinutesText = merged.prepTimeMinutes?.toString().orEmpty()
                    cookMinutesText = merged.cookTimeMinutes?.toString().orEmpty()
                    merged.servings?.let {
                        servings = it.coerceAtLeast(1)
                        servingsEdited = true
                        servingsText = servings.toString()
                    }
                    difficulty = merged.difficulty
                    tagsText = merged.tags.joinToString(", ") { it.name }
                    ingredients = merged.ingredientGroups.flatMap { it.ingredients }
                    steps = merged.steps
                    generateError = null
                }.onFailure { err ->
                    generateError = err.message?.takeIf { it.isNotBlank() } ?: genericAiError
                }
            } finally {
                isGenerating = false
            }
        }
    }

    val currentDraft = buildCurrentDraft()
    val validation = remember(currentDraft) { DraftValidationPolicy.validate(currentDraft) }

    // Capture initial snapshot so opening an existing recipe and exiting without edits never creates a duplicate draft
    val initialSnapshot = remember(draftId) {
        listOf(
            initialDraft?.title.orEmpty().trim(),
            initialDraft?.description.orEmpty().trim(),
            initialDraft?.prepTimeMinutes?.toString().orEmpty(),
            initialDraft?.cookTimeMinutes?.toString().orEmpty(),
            (initialDraft?.servings ?: 2).toString(),
            (initialDraft?.difficulty ?: Difficulty.MEDIUM).name,
            initialDraft?.tags?.joinToString(", ") { it.name }.orEmpty().trim(),
            initialDraft?.ingredientGroups?.flatMap { it.ingredients }.orEmpty().toString(),
            initialDraft?.steps.orEmpty().toString(),
            initialDraft?.linkedRecipeIds.orEmpty().toString(),
            (coverImagePath ?: initialDraft?.coverImagePath).orEmpty(),
            initialDraft?.rawInputText.orEmpty().trim(),
        )
    }
    val currentSnapshot = listOf(
        title.trim(),
        description.trim(),
        prepMinutesText,
        cookMinutesText,
        servingsText,
        difficulty.name,
        tagsText.trim(),
        ingredients.toString(),
        steps.toString(),
        linkedRecipeIds.toString(),
        activeCoverImagePath.orEmpty(),
        plainRecipeText.trim(),
    )
    val hasActualChanges = currentSnapshot != initialSnapshot
    val isTitleOnlyEntry = !isEditingExistingRecipe &&
        title.isNotBlank() &&
        ingredients.isEmpty() &&
        steps.isEmpty() &&
        description.isBlank() &&
        activeCoverImagePath == null &&
        plainRecipeText.isBlank()
    val shouldPersistDraft = !isEditingExistingRecipe && hasActualChanges && validation.shouldAutoSave && !isTitleOnlyEntry

    // Never silently spawn a draft when editing an existing recipe; auto-save only new non-title-only drafts
    LaunchedEffect(currentSnapshot, shouldPersistDraft) {
        if (shouldPersistDraft) {
            onAutoSaveDraft(currentDraft)
        }
    }

    fun handleEditorBack() {
        if (isTitleOnlyEntry) {
            showTitleOnlyAiSheet = true
            return
        }
        if (hasActualChanges) {
            showUnsavedChangesSheet = true
            return
        }
        onBack()
    }

    BackHandler(enabled = !showTitleOnlyAiSheet && !showPhotoSearchSheet && !showUnsavedChangesSheet) {
        handleEditorBack()
    }

    val editorConfigForOil = androidx.compose.ui.platform.LocalConfiguration.current
    val isUkForOil = remember(editorConfigForOil) {
        val lang = editorConfigForOil.locales[0]?.language.orEmpty()
        lang.isBlank() || lang.equals("uk", ignoreCase = true)
    }

    fun commitInlineIngredientEdit(index: Int) {
        val existing = ingredients.getOrNull(index) ?: return
        val cleanName = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(editIngredientName)
        if (cleanName.isNotEmpty()) {
            val cleanQty = editIngredientQty.trim()
            val updated = if (cleanQty.isBlank()) {
                val isOil = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.isFryingOilOrFat(cleanName)
                existing.copy(
                    name = cleanName,
                    normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                    amount = null,
                    amountMax = null,
                    unit = if (isOil) ua.zbirka.app.domain.model.MeasurementUnit.CUSTOM else ua.zbirka.app.domain.model.MeasurementUnit.TO_TASTE,
                    customUnit = if (isOil) (if (isUkForOil) "для смаження" else "for frying") else null,
                )
            } else {
                val parsedQty = IngredientParser.parseQuantityOnly(cleanQty)
                existing.copy(
                    name = cleanName,
                    normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                    amount = parsedQty.amount,
                    amountMax = parsedQty.amountMax,
                    unit = parsedQty.unit,
                    customUnit = parsedQty.customUnit,
                    suggestedUnits = existing.suggestedUnits,
                )
            }
            ingredients = ingredients.toMutableList().apply { this[index] = updated }
        }
        editingIngredientIdx = null
        focusManager.clearFocus()
        keyboardController?.hide()
    }

    ZbirkaScreenSurface {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            val activeIdx = editingIngredientIdx
                            if (activeIdx != null) {
                                commitInlineIngredientEdit(activeIdx)
                            } else {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                            }
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // Pinned, cleanly aligned top header so title never clips or shifts during scrolling
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                            .clickable { handleEditorBack() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    Text(
                        text = stringResource(
                            if (isEditingExistingRecipe) R.string.edit_recipe_title else R.string.create_recipe_title,
                        ),
                        style = typography.sectionHeading,
                        color = colors.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.mascotButtonBackground)
                            .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.iconControl)
                            .clickable { showEditorAiSheet = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        SparkleStrawberryIcon(
                            tint = colors.accent,
                            size = sizes.iconLg,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showTopDivider,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200)),
                ) {
                    HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(top = spacing.md, bottom = spacing.xl),
                ) {

                // Cover photo preview, picker & optional removal action
                val editorContext = LocalContext.current
                val coverPreviewBitmap = remember(activeCoverImagePath) {
                    activeCoverImagePath?.let { relPath ->
                        runCatching {
                            val file = File(editorContext.filesDir, relPath)
                            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                        }.getOrNull()
                    }
                }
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeCoverImagePath != null) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.quickPreviewActionSize)
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                    .clickable { showDeleteCoverConfirm = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cover_action_delete_cd),
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.quickPreviewActionSize)
                                .clip(shapes.chip)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                .clickable(onClick = onPickCoverPhoto)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs, Alignment.CenterHorizontally),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Text(
                                text = stringResource(R.string.cover_action_gallery_short),
                                style = typography.caption,
                                color = colors.ink,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        if (onSearchWebPhotos != null && onDownloadWebCover != null) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.quickPreviewActionSize)
                                    .clip(shapes.chip)
                                    .background(colors.mascotButtonBackground)
                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                    .clickable { showPhotoSearchSheet = true }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs, Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Text(
                                    text = stringResource(R.string.cover_action_search_short),
                                    style = typography.caption,
                                    color = colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = coverPreviewBitmap != null,
                        enter = fadeIn() + expandVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                        exit = fadeOut() + shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)),
                    ) {
                        val bmp = coverPreviewBitmap
                        if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(sizes.quickPreviewCoverHeight)
                                .clip(shapes.card)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .clickable { showCoverCropDialog = true },
                        ) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.editor_cover_change),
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
                                    .clickable { showCoverCropDialog = true }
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

                    if (showCoverCropDialog && activeCoverImagePath != null) {
                        val fullSource = uncroppedCoverSourcePath ?: activeCoverImagePath!!
                        CoverImageCropDialog(
                            sourceRelativePath = fullSource,
                            onDismiss = { showCoverCropDialog = false },
                            onCroppedPathSaved = { croppedPath ->
                                activeCoverImagePath = croppedPath
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                Text(
                    text = stringResource(R.string.editor_field_title_heading),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                SimpleInputBox(
                    value = title,
                    onValueChange = { updated ->
                        title = updated.replace("\n", " ").replace("\r", "")
                    },
                    placeholder = stringResource(R.string.editor_field_title_placeholder),
                    singleLine = false,
                    minHeight = sizes.searchBarHeight,
                )

                // Preparation (Steps + natural-text Gemini builder) section — directly below Recipe title
                // Ingredients section — placed below Preparation
                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.section_ingredients),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.xs))

                val isUkEditorLocale = remember(editorContext) {
                    val lang = editorContext.resources.configuration.locales.get(0)?.language.orEmpty()
                    lang.isBlank() || lang.equals("uk", ignoreCase = true)
                }

                ua.zbirka.app.ui.components.UnifiedIngredientsCard(
                    ingredients = ingredients,
                    isUkrainian = isUkEditorLocale,
                    activeEditIndex = editingIngredientIdx,
                    onActiveEditIndexChange = { editingIngredientIdx = it },
                    onUpdateIngredient = { idx, updated ->
                        ingredients = ingredients.mapIndexed { i, item -> if (i == idx) updated else item }
                    },
                    onDeleteIngredient = { idx, removed ->
                        deletedIngredientUndo = idx to removed
                        ingredients = ingredients.filterIndexed { i, _ -> i != idx }
                        if (editingIngredientIdx == idx) editingIngredientIdx = null
                    },
                    onOpenAddIngredientSheet = { showNewIngredientSheet = true },
                    onAddSection = {
                        newIngredientSectionName = ""
                        showAddIngredientSectionDialog = true
                    },
                    onReorderIngredients = { fromIdx, toIdx ->
                        val mutable = ingredients.toMutableList()
                        if (fromIdx in mutable.indices && toIdx in mutable.indices) {
                            val moved = mutable.removeAt(fromIdx)
                            mutable.add(toIdx, moved)
                            ingredients = mutable
                        }
                    },
                )

                Spacer(modifier = Modifier.height(spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.section_steps),
                        style = typography.sectionHeading,
                        color = colors.ink,
                    )
                    if (steps.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.surfaceMuted)
                                .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                .clickable {
                                    stepSectionInput = ""
                                    editingStepSectionIdx = 0
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Text(
                                text = stringResource(R.string.step_add_section),
                                style = typography.caption,
                                color = colors.inkMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(spacing.xs))

                Column(
                    modifier = Modifier.animateContentSize(
                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    val stepHaptics = LocalHapticFeedback.current
                    var draggedStepIdx by remember { mutableStateOf<Int?>(null) }
                    var stepDragOffsetY by remember { mutableFloatStateOf(0f) }
                    val stepRowHeights = remember { mutableStateMapOf<Int, Float>() }
                    steps.forEachIndexed { idx, step ->
                        val isDraggingStep = draggedStepIdx == idx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDraggingStep) 10f else 0f)
                                .onSizeChanged { stepRowHeights[idx] = it.height.toFloat() }
                                .graphicsLayer {
                                    translationY = if (isDraggingStep) stepDragOffsetY else 0f
                                }
                                .pointerInput(steps.size, idx) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggedStepIdx = idx
                                            stepDragOffsetY = 0f
                                            stepHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val currentIdx = draggedStepIdx ?: return@detectDragGesturesAfterLongPress
                                            stepDragOffsetY += dragAmount.y
                                            val h = stepRowHeights[currentIdx]?.coerceAtLeast(48f) ?: 80f
                                            val threshold = h * 0.55f
                                            if (stepDragOffsetY > threshold && currentIdx < steps.lastIndex) {
                                                val list = steps.toMutableList()
                                                val moved = list.removeAt(currentIdx)
                                                list.add(currentIdx + 1, moved)
                                                steps = list.mapIndexed { i, s -> s.copy(order = i + 1) }
                                                draggedStepIdx = currentIdx + 1
                                                stepDragOffsetY -= h
                                                stepHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else if (stepDragOffsetY < -threshold && currentIdx > 0) {
                                                val list = steps.toMutableList()
                                                val moved = list.removeAt(currentIdx)
                                                list.add(currentIdx - 1, moved)
                                                steps = list.mapIndexed { i, s -> s.copy(order = i + 1) }
                                                draggedStepIdx = currentIdx - 1
                                                stepDragOffsetY += h
                                                stepHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                        },
                                        onDragEnd = {
                                            draggedStepIdx = null
                                            stepDragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedStepIdx = null
                                            stepDragOffsetY = 0f
                                        },
                                    )
                                },
                        ) {
                            if (!step.title.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    ua.zbirka.app.ui.components.DashedLabelDivider(
                                        label = step.title.orEmpty(),
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable {
                                                stepSectionInput = step.title.orEmpty()
                                                editingStepSectionIdx = idx
                                            },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .clickable {
                                                steps = steps.mapIndexed { i, s ->
                                                    if (i == idx) s.copy(title = null) else s
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.section_remove_cd),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .background(colors.surface)
                                    .border(
                                        width = if (isDraggingStep) sizes.borderAccent else sizes.borderThin,
                                        color = if (isDraggingStep) colors.accent else colors.cardBorder,
                                        shape = shapes.button,
                                    )
                                    .padding(spacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.stepBadge)
                                        .clip(shapes.badge)
                                        .background(colors.accent),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = (idx + 1).toString(), style = typography.stepBadge, color = colors.onAccent)
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { editingStepIdx = idx },
                                ) {
                                    Text(
                                        text = step.instruction,
                                        style = typography.body,
                                        color = colors.ink,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(spacing.xxs))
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
                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable { steps = steps.filterIndexed { i, _ -> i != idx }.mapIndexed { i, s -> s.copy(order = i + 1) } },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Close, null, tint = colors.inkMuted, modifier = Modifier.size(sizes.iconSm))
                                }
                            }
                        }
                    }

                    // Optional expandable manual step & timer entry for fine-tuning
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .clickable { showManualStepEntry = !showManualStepEntry }
                            .padding(horizontal = spacing.xs, vertical = spacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.editor_add_manual_step_toggle),
                            style = typography.caption,
                            color = colors.inkMuted,
                        )
                        Icon(
                            imageVector = if (showManualStepEntry) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                    }

                    AnimatedVisibility(
                        visible = showManualStepEntry,
                        enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                        exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                            fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            SimpleInputBox(
                                value = newStepText,
                                onValueChange = { newStepText = it },
                                placeholder = stringResource(R.string.editor_add_step_hint),
                                singleLine = false,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SimpleInputBox(
                                        value = newStepTimerMin,
                                        onValueChange = { newStepTimerMin = it.filter(Char::isDigit) },
                                        placeholder = stringResource(R.string.editor_step_timer_min),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .height(sizes.searchBarHeight)
                                        .clip(shapes.button)
                                        .background(colors.accent)
                                        .clickable {
                                            if (newStepText.isNotBlank()) {
                                                val sec = newStepTimerMin.toIntOrNull()?.takeIf { it > 0 }?.times(60)
                                                steps = steps + Step(
                                                    order = steps.size + 1,
                                                    instruction = newStepText.trim(),
                                                    timerSeconds = sec,
                                                )
                                                newStepText = ""
                                                newStepTimerMin = ""
                                            }
                                        }
                                        .padding(horizontal = spacing.md),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(R.string.editor_add_step),
                                        style = typography.chip,
                                        color = colors.onAccent,
                                    )
                                }
                            }
                        }
                    }

                    // Spacious plain-text natural recipe builder input
                    SimpleInputBox(
                        value = plainRecipeText,
                        onValueChange = {
                            plainRecipeText = it
                            if (generateError != null) generateError = null
                        },
                        placeholder = stringResource(R.string.editor_plain_text_hint),
                        singleLine = false,
                        minHeight = sizes.chooserTileMinHeight,
                        enabled = !isGenerating,
                    )

                    // Prominent Gemini action: Generate structured recipe from plain text
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(if (isGenerating) colors.surfaceMuted else colors.accent)
                            .clickable(enabled = !isGenerating) { triggerPlainTextGeneration() }
                            .padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(sizes.iconSm),
                                strokeWidth = sizes.borderAccent,
                                color = colors.accent,
                            )
                        } else {
                            SparkleStrawberryIcon(
                                tint = colors.onAccent,
                                size = sizes.iconMd,
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(
                                if (isGenerating) R.string.editor_generating_recipe
                                else R.string.editor_generate_recipe_button,
                            ),
                            style = typography.button,
                            color = if (isGenerating) colors.ink else colors.onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!hasApiKey && showMissingKeyPrompt) {
                        MissingApiKeyCard(
                            onOpenSettings = onOpenSettings,
                            onRetry = { triggerPlainTextGeneration() },
                        )
                    }

                    val currentError = generateError
                    if (currentError != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.button)
                                .background(colors.warningContainer)
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                        ) {
                            Text(
                                text = currentError,
                                style = typography.caption,
                                color = colors.onWarning,
                            )
                        }
                    }
                }

                // Dashed horizontal divider with centered "Enter manually" label
                Spacer(modifier = Modifier.height(spacing.md))
                DashedLabelDivider(label = stringResource(R.string.editor_enter_manually_divider))
                Spacer(modifier = Modifier.height(spacing.md))

                FieldHeading(stringResource(R.string.editor_field_description))
                Spacer(modifier = Modifier.height(spacing.xs))
                SimpleInputBox(
                    value = description,
                    onValueChange = { description = it },
                    placeholder = stringResource(R.string.editor_field_description),
                    singleLine = false,
                )

                Spacer(modifier = Modifier.height(spacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        FieldHeading(stringResource(R.string.editor_field_prep_min))
                        Spacer(modifier = Modifier.height(spacing.xxs))
                        SimpleInputBox(
                            value = prepMinutesText,
                            onValueChange = { prepMinutesText = it.filter(Char::isDigit) },
                            placeholder = "15",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FieldHeading(stringResource(R.string.editor_field_cook_min))
                        Spacer(modifier = Modifier.height(spacing.xxs))
                        SimpleInputBox(
                            value = cookMinutesText,
                            onValueChange = { cookMinutesText = it.filter(Char::isDigit) },
                            placeholder = "30",
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        FieldHeading(stringResource(R.string.stat_servings))
                        Spacer(modifier = Modifier.height(spacing.xxs))
                        SimpleInputBox(
                            value = servingsText,
                            onValueChange = { updated ->
                                val filtered = updated.filter(Char::isDigit)
                                servingsText = filtered
                                val parsed = filtered.toIntOrNull()
                                if (parsed != null && parsed > 0) {
                                    servings = parsed
                                    servingsEdited = true
                                }
                            },
                            placeholder = "2",
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.sm))
                // Difficulty selector pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Difficulty.entries.forEach { level ->
                        val selected = difficulty == level
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(sizes.minTouchTarget)
                                .clip(shapes.chip)
                                .background(if (selected) colors.accent else colors.surface)
                                .then(
                                    if (selected) Modifier
                                    else Modifier.border(sizes.borderThin, colors.cardBorder, shapes.chip),
                                )
                                .clickable { difficulty = level },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = difficultyLabel(level),
                                style = typography.chip,
                                color = if (selected) colors.onAccent else colors.ink,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(spacing.sm))
                FieldHeading(stringResource(R.string.editor_field_tags))
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(colors.surface)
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
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(shapes.iconControl)
                                .background(colors.accent.copy(alpha = 0.12f))
                                .clickable(enabled = !isGeneratingTags) {
                                    if (!hasApiKey) {
                                        showMissingKeyPrompt = true
                                        return@clickable
                                    }
                                    tagError = null
                                    scope.launch {
                                        isGeneratingTags = true
                                        val res = onGenerateTags(buildCurrentDraft())
                                        isGeneratingTags = false
                                        res.onSuccess { suggested ->
                                            val existing = tagsText.split(',')
                                                .map { it.trim() }
                                                .filter { it.isNotEmpty() }
                                            val seen = existing.map { UkrainianSearchNormalizer.normalize(it) }.toMutableSet()
                                            val merged = existing + suggested.filter { seen.add(UkrainianSearchNormalizer.normalize(it)) }
                                            tagsText = merged.joinToString(", ")
                                        }.onFailure { err ->
                                            tagError = err.message ?: genericAiError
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

                // Linked prep-recipes collapsible accordion (collapsed by default)
                if (existingRecipes.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(spacing.lg))
                    val accordionStateLabel = stringResource(
                        if (linkedRecipesExpanded) R.string.accordion_state_expanded
                        else R.string.accordion_state_collapsed,
                    )
                    val toggleContentDescription = stringResource(
                        if (linkedRecipesExpanded) R.string.editor_linked_recipes_collapse
                        else R.string.editor_linked_recipes_expand,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.minTouchTarget)
                                .semantics { stateDescription = accordionStateLabel }
                                .clickable { linkedRecipesExpanded = !linkedRecipesExpanded }
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.editor_linked_recipes),
                                style = typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (linkedRecipeIds.isNotEmpty()) {
                                    Text(
                                        text = "(${linkedRecipeIds.size})",
                                        style = typography.caption,
                                        color = colors.accent,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                                Icon(
                                    imageVector = if (linkedRecipesExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = toggleContentDescription,
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = linkedRecipesExpanded,
                            enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                            exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                                fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                        ) {
                            Column(
                                modifier = Modifier.padding(bottom = spacing.xs),
                            ) {
                                HorizontalDivider(thickness = sizes.borderThin, color = colors.cardBorder)
                                Box(modifier = Modifier.padding(spacing.sm)) {
                                    SimpleInputBox(
                                        value = linkedRecipeSearchQuery,
                                        onValueChange = { linkedRecipeSearchQuery = it },
                                        placeholder = stringResource(R.string.search_placeholder),
                                        singleLine = true,
                                    )
                                }

                                val normalizedQuery = remember(linkedRecipeSearchQuery) {
                                    UkrainianSearchNormalizer.normalize(linkedRecipeSearchQuery)
                                }
                                val filteredCandidates = remember(existingRecipes, normalizedQuery) {
                                    if (normalizedQuery.isBlank()) existingRecipes
                                    else existingRecipes.filter { recipe ->
                                        UkrainianSearchNormalizer.normalize(recipe.title).contains(normalizedQuery) ||
                                            recipe.tags.any { UkrainianSearchNormalizer.normalize(it.name).contains(normalizedQuery) }
                                    }
                                }

                                filteredCandidates.forEachIndexed { idx, candidate ->
                                    if (idx > 0) {
                                        HorizontalDivider(thickness = sizes.borderThin, color = colors.cardBorder)
                                    }
                                    val isLinked = candidate.id in linkedRecipeIds
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                linkedRecipeIds = if (isLinked) {
                                                    linkedRecipeIds - candidate.id
                                                } else {
                                                    linkedRecipeIds + candidate.id
                                                }
                                            }
                                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = candidate.title,
                                            style = typography.bodyMedium,
                                            color = if (isLinked) colors.accent else colors.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isLinked) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                null,
                                                tint = colors.accent,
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

                // Pinned bottom Save to Zbirka bar separated cleanly from scrollable form & IME-safe
                HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background)
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(if (validation.isValidToSave) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = validation.isValidToSave) {
                                val openIdx = editingIngredientIdx
                                if (openIdx != null) {
                                    commitInlineIngredientEdit(openIdx)
                                }
                                onSaveDraftToLibrary(buildCurrentDraft(includeDefaultServings = true))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.editor_save_to_zbirka),
                            style = typography.button,
                            color = if (validation.isValidToSave) colors.onAccent else colors.inkMuted,
                        )
                    }
                }
            }

            // Edge glow renders BELOW the top notification banner so gradient never bleeds into the banner
            AiEdgeGlowOverlay(active = isGenerating || isGeneratingTags)

            // Top status banner with animated strawberry mascot while AI formats pasted text
            AnimatedVisibility(
                visible = isGenerating,
                enter = fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                    slideInVertically(
                        animationSpec = tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        initialOffsetY = { -it / 2 },
                    ),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                    slideOutVertically(
                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                        targetOffsetY = { -it / 2 },
                    ),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = spacing.md, start = spacing.screenHorizontal, end = spacing.screenHorizontal),
            ) {
                ZbirkaNotificationBanner(
                    message = stringResource(R.string.editor_formatting_status_banner),
                    mascotMood = StrawberryMascotMood.THINKING,
                    useThemeAccentMascot = true,
                )
            }

            if (showPhotoSearchSheet && onSearchWebPhotos != null && onDownloadWebCover != null) {
                CoverPhotoSearchSheet(
                    initialQuery = title,
                    onSearchPhotos = onSearchWebPhotos,
                    onDownloadCover = onDownloadWebCover,
                    onCoverSelected = { localPath ->
                        activeCoverImagePath = localPath
                        uncroppedCoverSourcePath = localPath
                    },
                    onDismiss = { showPhotoSearchSheet = false },
                )
            }

            if (showTitleOnlyAiSheet) {
                TitleOnlyAiHelperSheet(
                    enteredTitle = title,
                    hasApiKey = hasApiKey && onGenerateFromPlainText != null,
                    onGenerateFromTitle = { optionalNote ->
                        showTitleOnlyAiSheet = false
                        val prompt = buildString {
                            append(title.trim())
                            if (optionalNote.isNotBlank()) {
                                append(". ")
                                append(optionalNote)
                            }
                        }
                        plainRecipeText = prompt
                        triggerPlainTextGeneration()
                    },
                    onExitWithoutSaving = {
                        showTitleOnlyAiSheet = false
                        onDiscardDraft(draftId)
                        onBack()
                    },
                    onDismiss = { showTitleOnlyAiSheet = false },
                )
            }

            if (showUnsavedChangesSheet) {
                UnsavedChangesSheet(
                    bodyText = stringResource(R.string.unsaved_changes_recipe_body),
                    canSaveDirectly = validation.isValidToSave,
                    onSave = {
                        showUnsavedChangesSheet = false
                        val openIdx = editingIngredientIdx
                        if (openIdx != null) {
                            commitInlineIngredientEdit(openIdx)
                        }
                        onSaveDraftToLibrary(buildCurrentDraft(includeDefaultServings = true))
                    },
                    onSaveDraft = {
                        showUnsavedChangesSheet = false
                        onAutoSaveDraft(buildCurrentDraft())
                        onBack()
                    },
                    onDiscard = {
                        showUnsavedChangesSheet = false
                        if (!isEditingExistingRecipe && initialDraft == null) {
                            onDiscardDraft(draftId)
                        }
                        onBack()
                    },
                    onDismiss = { showUnsavedChangesSheet = false },
                )
            }

            if (showNewIngredientSheet) {
                val libraryNames = remember(existingRecipes) {
                    existingRecipes.flatMap { r -> r.allIngredients.map { it.name } }.distinct()
                }
                val sheetContext = androidx.compose.ui.platform.LocalContext.current
                val isUkLoc = remember(sheetContext) {
                    val lang = sheetContext.resources.configuration.locales[0]?.language.orEmpty()
                    lang.isBlank() || lang.equals("uk", ignoreCase = true)
                }
                ua.zbirka.app.ui.components.NewIngredientSheet(
                    isUkrainian = isUkLoc,
                    suggestedLibraryNames = libraryNames,
                    availableRecipes = existingRecipes,
                    onAddIngredient = { newIng ->
                        ingredients = ingredients + newIng
                    },
                    onDismiss = { showNewIngredientSheet = false },
                )
            }

            if (showAddIngredientSectionDialog) {
                AlertDialog(
                    onDismissRequest = { showAddIngredientSectionDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.section_rename_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        SimpleInputBox(
                            value = newIngredientSectionName,
                            onValueChange = { newIngredientSectionName = it },
                            placeholder = stringResource(R.string.ingredient_section_placeholder),
                            singleLine = true,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = newIngredientSectionName.isNotBlank(),
                            onClick = {
                                val divider = ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy.createSectionDivider(newIngredientSectionName)
                                ingredients = listOf(divider) + ingredients
                                showAddIngredientSectionDialog = false
                            },
                        ) {
                            Text(stringResource(R.string.action_save), style = typography.button, color = colors.accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddIngredientSectionDialog = false }) {
                            Text(stringResource(R.string.action_cancel), style = typography.button, color = colors.ink)
                        }
                    },
                )
            }

            val targetStepSecIdx = editingStepSectionIdx
            if (targetStepSecIdx != null && targetStepSecIdx in steps.indices) {
                AlertDialog(
                    onDismissRequest = { editingStepSectionIdx = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.section_rename_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        SimpleInputBox(
                            value = stepSectionInput,
                            onValueChange = { stepSectionInput = it },
                            placeholder = stringResource(R.string.ingredient_section_placeholder),
                            singleLine = true,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val clean = stepSectionInput.trim().takeIf { it.isNotEmpty() }
                                steps = steps.mapIndexed { i, s ->
                                    if (i == targetStepSecIdx) s.copy(title = clean) else s
                                }
                                editingStepSectionIdx = null
                            },
                        ) {
                            Text(stringResource(R.string.action_save), style = typography.button, color = colors.accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { editingStepSectionIdx = null }) {
                            Text(stringResource(R.string.action_cancel), style = typography.button, color = colors.ink)
                        }
                    },
                )
            }

            if (showEditorAiSheet) {
                val aiSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                val flatToastMsg = stringResource(R.string.editor_ai_sections_flat_toast)
                val doneToastMsg = stringResource(R.string.editor_ai_done_toast)
                androidx.compose.material3.ModalBottomSheet(
                    onDismissRequest = { showEditorAiSheet = false },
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
                                    .clickable(enabled = !isEditorAiBusy) {
                                        showEditorAiSheet = false
                                        scope.launch {
                                            isEditorAiBusy = true
                                            val draftSnapshot = buildCurrentDraft()
                                            onGroupSectionsWithAi(draftSnapshot)
                                                .onSuccess { plan ->
                                                    if (plan.sections.isEmpty()) {
                                                        editorAiToast = flatToastMsg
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
                                                        editorAiToast = doneToastMsg
                                                    }
                                                }
                                                .onFailure { err ->
                                                    editorAiToast = err.message
                                                }
                                            isEditorAiBusy = false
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
                                    .clickable(enabled = !isEditorAiBusy) {
                                        showEditorAiSheet = false
                                        scope.launch {
                                            isEditorAiBusy = true
                                            onGenerateTags(buildCurrentDraft())
                                                .onSuccess { suggested ->
                                                    val merged = (tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() } + suggested)
                                                        .distinctBy { it.lowercase() }
                                                    tagsText = merged.joinToString(", ")
                                                    editorAiToast = doneToastMsg
                                                }
                                                .onFailure { err ->
                                                    editorAiToast = err.message
                                                }
                                            isEditorAiBusy = false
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
                                    .clickable(enabled = !isEditorAiBusy) {
                                        showEditorAiSheet = false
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
                                                isEditorAiBusy = true
                                                onGenerateFromPlainText(raw)
                                                    .onSuccess { generated ->
                                                        if (generated.steps.isNotEmpty()) {
                                                            steps = generated.steps.mapIndexed { i, s -> s.copy(order = i + 1) }
                                                        }
                                                        editorAiToast = doneToastMsg
                                                    }
                                                    .onFailure { err ->
                                                        editorAiToast = err.message
                                                    }
                                                isEditorAiBusy = false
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
                        if (onAskInChat != null) {
                            Spacer(modifier = Modifier.height(spacing.xs))
                            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.button)
                                    .clickable {
                                        showEditorAiSheet = false
                                        onAskInChat(buildCurrentDraft())
                                    }
                                    .padding(vertical = spacing.sm, horizontal = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                SparkleStrawberryIcon(tint = colors.accent, size = sizes.iconMd)
                                Text(
                                    text = stringResource(R.string.editor_ai_ask_chat),
                                    style = typography.button,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }

            val toastText = editorAiToast
            AnimatedVisibility(
                visible = toastText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = spacing.md, start = spacing.screenHorizontal, end = spacing.screenHorizontal),
            ) {
                ZbirkaNotificationBanner(
                    message = toastText.orEmpty(),
                    mascotMood = StrawberryMascotMood.CELEBRATE,
                    useThemeAccentMascot = true,
                )
            }

            val editorUndoEntry = deletedIngredientUndo
            AnimatedVisibility(
                visible = editorUndoEntry != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.bottomBarClearance),
            ) {
                if (editorUndoEntry != null) {
                    ua.zbirka.app.ui.components.ZbirkaNotificationBanner(
                        message = stringResource(R.string.ingredient_deleted_snackbar, editorUndoEntry.second.name),
                        actionLabel = stringResource(R.string.ingredient_action_undo),
                        onActionClick = {
                            val (restoreIdx, restoredIng) = editorUndoEntry
                            val mutable = ingredients.toMutableList()
                            mutable.add(restoreIdx.coerceIn(0, mutable.size), restoredIng)
                            ingredients = mutable
                            deletedIngredientUndo = null
                        },
                        fillWidth = true,
                    )
                }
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
                                activeCoverImagePath = null
                                onRemoveCoverPhoto()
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
private fun DashedLabelDivider(label: String) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        DashedHorizontalLine(
            color = colors.outlineStrong,
            strokeWidth = sizes.borderThin,
            dashLength = sizes.dashedBorderDashLength,
            gapLength = sizes.dashedBorderGapLength,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = label,
            style = typography.caption,
            color = colors.inkMuted,
            maxLines = 1,
            softWrap = false,
        )
        DashedHorizontalLine(
            color = colors.outlineStrong,
            strokeWidth = sizes.borderThin,
            dashLength = sizes.dashedBorderDashLength,
            gapLength = sizes.dashedBorderGapLength,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DashedHorizontalLine(
    color: androidx.compose.ui.graphics.Color,
    strokeWidth: Dp,
    dashLength: Dp,
    gapLength: Dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.height(strokeWidth)) {
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = strokeWidth.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx()), 0f),
        )
    }
}

@Composable
private fun FieldHeading(text: String) {
    Text(
        text = text,
        style = ZbirkaTheme.typography.overline,
        color = ZbirkaTheme.colors.inkMuted,
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SimpleInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    minHeight: Dp? = null,
    enabled: Boolean = true,
    onDone: (() -> Unit)? = null,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .bringIntoViewRequester(bringIntoViewRequester)
            .then(
                if (singleLine) Modifier.height(sizes.searchBarHeight)
                else Modifier.heightIn(min = minHeight ?: sizes.menuNotesMinHeight),
            )
            .clip(shapes.button)
            .background(colors.surface)
            .border(sizes.borderThin, colors.blockBorder, shapes.button)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = typography.body, color = colors.inkMuted)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            textStyle = typography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.accent),
            keyboardOptions = if (onDone != null) KeyboardOptions(imeAction = ImeAction.Done) else KeyboardOptions.Default,
            keyboardActions = if (onDone != null) KeyboardActions(onDone = { onDone() }) else KeyboardActions.Default,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focusState ->
                    if (focusState.isFocused) {
                        coroutineScope.launch {
                            kotlinx.coroutines.delay(160L)
                            bringIntoViewRequester.bringIntoView()
                        }
                    }
                },
        )
    }
}
