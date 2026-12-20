package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.ImportConflict
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.CulinaryUnitConverter
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Shared, native gesture-driven ingredients editor card used identically across:
 * 1) RecipeReviewScreen (ReviewGateScreen)
 * 2) EditRecipeScreen / ManualRecipeEditorScreen
 * 3) MenuDishDetailSheet
 *
 * v1.4.1 upgrades:
 * - Zero `⋮` overflow icons: tap name -> full-width inline rename + circular blue `✓`
 * - Tap quantity pill -> numeric BasicTextField + 4dp gap + unit label + single horizontal row of unit chips
 * - BringIntoViewRequester with bottom clearance so unit chips stay visible above keyboard & Save bar
 * - Jitter-free long-press drag-and-drop reorder (`detectDragGesturesAfterLongPress` + `key(ing.id)`)
 * - Smooth horizontal swipe-left revealing a rounded right-side delete slot with trash icon
 * - Unified `WarningAmber` icon inside yellow `Перевір` badges
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnifiedIngredientsCard(
    ingredients: List<Ingredient>,
    isUkrainian: Boolean,
    activeEditIndex: Int?,
    onActiveEditIndexChange: (Int?) -> Unit,
    onUpdateIngredient: (index: Int, updated: Ingredient) -> Unit,
    onDeleteIngredient: (index: Int, removed: Ingredient) -> Unit,
    onOpenAddIngredientSheet: () -> Unit,
    onAddSection: (() -> Unit)? = null,
    onReorderIngredients: ((fromIndex: Int, toIndex: Int) -> Unit)? = null,
    conflictsByIngredientId: Map<String, List<ImportConflict>> = emptyMap(),
    onMarkConflictResolved: (conflictId: String) -> Unit = {},
    onOpenLinkedRecipe: ((RecipeId) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    val baseGramsCache = remember { mutableStateMapOf<String, Double>() }
    var renamingIndex by remember { mutableStateOf<Int?>(null) }

    // Long-press drag reorder state
    var draggedId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<String, Float>() }

    val standardUnits = remember(isUkrainian) {
        if (isUkrainian) {
            listOf("г", "мл", "шт", "ст. л.", "ч. л.", "дрібка", "за смаком")
        } else {
            listOf("g", "ml", "pcs", "tbsp", "tsp", "pinch", "to taste")
        }
    }

    val swipeRevealPx = with(density) { (sizes.minTouchTarget + spacing.md).toPx() }
    val swipeDeleteThresholdPx = with(density) { (sizes.minTouchTarget * 2.4f).toPx() }
    val bringIntoViewBottomPadPx = with(density) { (sizes.primaryActionHeight + spacing.xl).toPx() }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .animateContentSize(
                spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
    ) {
        ingredients.forEachIndexed { idx, ing ->
            key(ing.id) {
                val isEditing = activeEditIndex == idx
                val isRenaming = renamingIndex == idx
                val isDragging = draggedId == ing.id
                val ingConflicts = conflictsByIngredientId[ing.id].orEmpty()
                val formattedQty = formatUnifiedIngredientQty(ing, isUkrainian)
                val currentUnitLabel = resolveUnitDisplayLabel(ing.unit, ing.customUnit, isUkrainian)
                val initialNumText = remember(ing.amount, ing.amountMax, ing.unit) {
                    if (ing.unit == MeasurementUnit.TO_TASTE || ing.amount == null) {
                        ""
                    } else {
                        PortionScaler.formatAmount(ing.amount, ing.amountMax, ing.unit)
                    }
                }

                var rawSwipeX by remember(ing.id) { mutableFloatStateOf(0f) }
                var isSwiping by remember(ing.id) { mutableStateOf(false) }
                val animatedSwipeX by animateFloatAsState(
                    targetValue = rawSwipeX,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "ing_swipe_x",
                )
                val effectiveSwipeX = if (isSwiping) rawSwipeX else animatedSwipeX

                val bringIntoViewRequester = remember(ing.id) { BringIntoViewRequester() }
                var rowWidthPx by remember(ing.id) { mutableFloatStateOf(0f) }
                var rowHeightPx by remember(ing.id) { mutableFloatStateOf(0f) }

                val activeRowBg = if (isEditing || isRenaming) {
                    colors.bannerBackground.copy(alpha = 0.45f)
                } else {
                    colors.surface
                }

                LaunchedEffect(isEditing, isRenaming) {
                    if (isEditing || isRenaming) {
                        delay(160L)
                        runCatching {
                            if (rowWidthPx > 0f && rowHeightPx > 0f) {
                                bringIntoViewRequester.bringIntoView(
                                    Rect(0f, 0f, rowWidthPx, rowHeightPx + bringIntoViewBottomPadPx),
                                )
                            } else {
                                bringIntoViewRequester.bringIntoView()
                            }
                        }
                    }
                }

                val dragScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.02f else 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                    label = "ing_drag_scale",
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (isDragging) dragOffsetY else 0f
                            scaleX = dragScale
                            scaleY = dragScale
                        }
                        .onGloballyPositioned { coords ->
                            val h = coords.size.height.toFloat()
                            rowWidthPx = coords.size.width.toFloat()
                            rowHeightPx = h
                            if (h > 0f) rowHeights[ing.id] = h
                        }
                        .clipToBounds()
                        .then(
                            if (onReorderIngredients != null && !isEditing && !isRenaming) {
                                Modifier.pointerInput(ing.id, ingredients.size) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            rawSwipeX = 0f
                                            draggedId = ing.id
                                            dragOffsetY = 0f
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            val currentIdx = ingredients.indexOfFirst { it.id == ing.id }
                                            if (currentIdx >= 0) {
                                                val currentH = rowHeights[ing.id] ?: 120f
                                                val swapThreshold = currentH * 0.55f
                                                if (dragOffsetY > swapThreshold && currentIdx < ingredients.lastIndex) {
                                                    onReorderIngredients(currentIdx, currentIdx + 1)
                                                    dragOffsetY -= currentH
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (dragOffsetY < -swapThreshold && currentIdx > 0) {
                                                    onReorderIngredients(currentIdx, currentIdx - 1)
                                                    dragOffsetY += currentH
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            draggedId = null
                                            dragOffsetY = 0f
                                        },
                                        onDragCancel = {
                                            draggedId = null
                                            dragOffsetY = 0f
                                        },
                                    )
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    // Right-side rounded delete slot revealed smoothly on horizontal swipe-left
                    if (effectiveSwipeX < -2f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(colors.surface)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.minTouchTarget)
                                    .clip(shapes.iconControl)
                                    .background(colors.accent)
                                    .clickable {
                                        rawSwipeX = 0f
                                        if (activeEditIndex == idx) onActiveEditIndexChange(null)
                                        if (renamingIndex == idx) renamingIndex = null
                                        onDeleteIngredient(idx, ing)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                        }
                    }

                    // Foreground row content
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(bringIntoViewRequester)
                            .graphicsLayer { translationX = effectiveSwipeX }
                            .background(activeRowBg)
                            .pointerInput(ing.id, idx, isEditing, isRenaming, isDragging) {
                                if (!isEditing && !isRenaming && !isDragging) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { isSwiping = true },
                                        onDragEnd = {
                                            isSwiping = false
                                            when {
                                                rawSwipeX <= -swipeDeleteThresholdPx -> {
                                                    rawSwipeX = 0f
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onDeleteIngredient(idx, ing)
                                                }
                                                rawSwipeX <= -(swipeRevealPx * 0.5f) -> {
                                                    rawSwipeX = -swipeRevealPx
                                                }
                                                else -> {
                                                    rawSwipeX = 0f
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            isSwiping = false
                                            rawSwipeX = 0f
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            rawSwipeX = (rawSwipeX + dragAmount).coerceIn(-swipeDeleteThresholdPx * 1.15f, 0f)
                                        },
                                    )
                                }
                            }
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                    ) {
                        var inlineNumValue by remember(ing.id, isEditing) {
                            mutableStateOf(
                                TextFieldValue(
                                    text = initialNumText,
                                    selection = TextRange(initialNumText.length),
                                ),
                            )
                        }
                        var inlineUnitText by remember(ing.id, isEditing) {
                            mutableStateOf(currentUnitLabel)
                        }
                        val qtyFocusRequester = remember(ing.id) { FocusRequester() }
                        var qtyHadFocus by remember(ing.id, isEditing) { mutableStateOf(false) }

                        var renameFieldValue by remember(ing.id, isRenaming) {
                            val initial = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name)
                            mutableStateOf(TextFieldValue(text = initial, selection = TextRange(initial.length)))
                        }
                        val renameFocusRequester = remember(ing.id) { FocusRequester() }
                        var renameHadFocus by remember(ing.id, isRenaming) { mutableStateOf(false) }

                        LaunchedEffect(isEditing) {
                            if (isEditing) {
                                rawSwipeX = 0f
                                runCatching { qtyFocusRequester.requestFocus() }
                            }
                        }
                        LaunchedEffect(isRenaming) {
                            if (isRenaming) {
                                rawSwipeX = 0f
                                runCatching { renameFocusRequester.requestFocus() }
                            }
                        }

                        fun commitInlineQty(numStr: String, unitStr: String) {
                            val combined = normalizeNumberUnitSpacing(
                                listOf(numStr.trim(), unitStr.trim()).filter { it.isNotEmpty() }.joinToString(" "),
                            )
                            val parsed = IngredientParser.parseQuantityOnly(combined)
                            val updated = UnitTokenNormalizer.sanitizeIngredient(
                                ing.copy(
                                    amount = parsed.amount,
                                    amountMax = parsed.amountMax,
                                    unit = parsed.unit,
                                    customUnit = parsed.customUnit,
                                ),
                            )
                            onUpdateIngredient(idx, updated)
                        }

                        fun commitInlineRename() {
                            val clean = SmartUnitSuggestionPolicy.capitalizeFirst(renameFieldValue.text)
                            if (clean.isNotEmpty() && clean != ing.name) {
                                onUpdateIngredient(
                                    idx,
                                    ing.copy(
                                        name = clean,
                                        normalizedName = IngredientParser.normalizeIngredientName(clean),
                                    ),
                                )
                            }
                            renamingIndex = null
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.minTouchTarget),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isRenaming) {
                                // Full-width inline renaming + circular primary blue ✓ confirm button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(shapes.button)
                                            .background(colors.surface)
                                            .border(sizes.borderAccent, colors.accent, shapes.button)
                                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    ) {
                                        BasicTextField(
                                            value = renameFieldValue,
                                            onValueChange = { renameFieldValue = it },
                                            singleLine = true,
                                            textStyle = typography.bodyMedium.copy(color = colors.ink),
                                            cursorBrush = SolidColor(colors.accent),
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Sentences,
                                                imeAction = ImeAction.Done,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = {
                                                    commitInlineRename()
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                },
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(renameFocusRequester)
                                                .onFocusChanged { state ->
                                                    if (state.isFocused) {
                                                        renameHadFocus = true
                                                    } else if (renameHadFocus && renamingIndex == idx) {
                                                        commitInlineRename()
                                                    }
                                                },
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .clickable {
                                                commitInlineRename()
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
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
                            } else {
                                // Left: Tappable ingredient name -> opens full-width inline rename (or linked recipe / section divider)
                                val linkedRecipeId = RecipeComponentAndSectionPolicy.extractLinkedRecipeId(ing)
                                val isSectionDividerRow = RecipeComponentAndSectionPolicy.isSectionDivider(ing)
                                if (isSectionDividerRow) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    ) {
                                        DashedLabelDivider(
                                            label = ing.name,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable {
                                                    onActiveEditIndexChange(null)
                                                    renamingIndex = idx
                                                },
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(sizes.stepBadge)
                                                .clip(CircleShape)
                                                .clickable {
                                                    onDeleteIngredient(idx, ing)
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
                                } else Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (rawSwipeX < -2f) {
                                                rawSwipeX = 0f
                                            } else if (linkedRecipeId != null && onOpenLinkedRecipe != null) {
                                                onOpenLinkedRecipe(linkedRecipeId)
                                            } else if (isEditing) {
                                                commitInlineQty(inlineNumValue.text, inlineUnitText)
                                                onActiveEditIndexChange(null)
                                                focusManager.clearFocus()
                                                keyboardController?.hide()
                                            } else {
                                                onActiveEditIndexChange(null)
                                                renamingIndex = idx
                                            }
                                        }
                                        .padding(end = spacing.sm, top = spacing.xxs, bottom = spacing.xxs),
                                ) {
                                    Text(
                                        text = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (linkedRecipeId != null) {
                                        Spacer(modifier = Modifier.height(spacing.xxs))
                                        Box(
                                            modifier = Modifier
                                                .clip(shapes.chip)
                                                .background(colors.mascotButtonBackground)
                                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.ingredient_from_zbirka_badge),
                                                style = typography.caption,
                                                color = colors.accent,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    if (ingConflicts.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(spacing.xxs))
                                        Row(
                                            modifier = Modifier
                                                .clip(shapes.badge)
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
                                                style = typography.caption,
                                                color = colors.onWarning,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }

                                // Right: Tappable quantity pill (read) OR active numeric + 4dp gap + unit pill (hidden on section headers)
                                if (isSectionDividerRow) {
                                    // Section divider rows display only the dashed header and remove icon.
                                } else if (isEditing) {
                                    Row(
                                        modifier = Modifier
                                            .widthIn(min = sizes.qtyPillMinWidth, max = sizes.qtyPillActiveMaxWidth)
                                            .heightIn(min = sizes.minTouchTarget)
                                            .clip(shapes.button)
                                            .background(colors.surface)
                                            .border(sizes.borderAccent, colors.accent, shapes.button)
                                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        BasicTextField(
                                            value = inlineNumValue,
                                            onValueChange = { nextVal ->
                                                inlineNumValue = nextVal
                                                baseGramsCache.remove(ing.id)
                                                commitInlineQty(nextVal.text, inlineUnitText)
                                            },
                                            singleLine = true,
                                            textStyle = typography.cardTitle.copy(
                                                color = colors.accent,
                                                textAlign = TextAlign.End,
                                            ),
                                            cursorBrush = SolidColor(colors.accent),
                                            keyboardOptions = KeyboardOptions(
                                                keyboardType = KeyboardType.Decimal,
                                                imeAction = ImeAction.Done,
                                            ),
                                            keyboardActions = KeyboardActions(
                                                onDone = {
                                                    commitInlineQty(inlineNumValue.text, inlineUnitText)
                                                    ingConflicts.forEach { onMarkConflictResolved(it.id) }
                                                    onActiveEditIndexChange(null)
                                                    focusManager.clearFocus()
                                                    keyboardController?.hide()
                                                },
                                            ),
                                            modifier = Modifier
                                                .width(IntrinsicSize.Min)
                                                .widthIn(min = sizes.stepBadge)
                                                .focusRequester(qtyFocusRequester)
                                                .onFocusChanged { state ->
                                                    if (state.isFocused) {
                                                        qtyHadFocus = true
                                                    } else if (qtyHadFocus && activeEditIndex == idx) {
                                                        commitInlineQty(inlineNumValue.text, inlineUnitText)
                                                    }
                                                },
                                        )
                                        if (inlineUnitText.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(spacing.xxs))
                                            Text(
                                                text = inlineUnitText,
                                                style = typography.cardTitle,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(min = sizes.qtyPillMinWidth, max = sizes.qtyPillMaxWidth)
                                            .heightIn(min = sizes.stepBadge)
                                            .clip(shapes.button)
                                            .background(colors.surfaceMuted)
                                            .clickable {
                                                rawSwipeX = 0f
                                                renamingIndex = null
                                                onActiveEditIndexChange(idx)
                                            }
                                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = formattedQty.ifBlank { "—" },
                                            style = typography.cardTitle,
                                            color = colors.ink,
                                            textAlign = TextAlign.Center,
                                            maxLines = 2,
                                            softWrap = true,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }

                        // Single horizontal scrollable row of unit chips (zero multi-line wrapping)
                        AnimatedVisibility(
                            visible = isEditing,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            val contextUnits = remember(ing.name, isUkrainian) {
                                val extra = if (SmartUnitSuggestionPolicy.isFryingOilOrFat(ing.name)) {
                                    if (isUkrainian) listOf("для смаження") else listOf("for frying")
                                } else {
                                    emptyList()
                                }
                                (standardUnits + extra).distinct()
                            }
                            val currentUnitNorm = inlineUnitText.lowercase()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(top = spacing.xs, bottom = spacing.xxs),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                contextUnits.forEach { unitChip ->
                                    val isSelected = currentUnitNorm == unitChip.lowercase()
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = sizes.stepBadge)
                                            .clip(shapes.chip)
                                            .background(if (isSelected) colors.accent else colors.mascotButtonBackground)
                                            .border(
                                                sizes.borderThin,
                                                if (isSelected) colors.accent else colors.mascotBadgeBorder,
                                                shapes.chip,
                                            )
                                            .clickable {
                                                val currentCombined = listOf(inlineNumValue.text.trim(), inlineUnitText.trim())
                                                    .filter { it.isNotEmpty() }
                                                    .joinToString(" ")
                                                val converted = CulinaryUnitConverter.convertOnUnitChipTap(
                                                    currentQtyText = currentCombined,
                                                    targetUnitChip = unitChip,
                                                    ingredientName = ing.name,
                                                    existingBaseGrams = baseGramsCache[ing.id],
                                                )
                                                converted.baseGramsOrMl?.let { baseGramsCache[ing.id] = it }
                                                    ?: baseGramsCache.remove(ing.id)
                                                val parsedConverted = IngredientParser.parseQuantityOnly(
                                                    normalizeNumberUnitSpacing(converted.formattedText),
                                                )
                                                val nextNum = if (parsedConverted.unit == MeasurementUnit.TO_TASTE || parsedConverted.amount == null) {
                                                    ""
                                                } else {
                                                    PortionScaler.formatAmount(parsedConverted.amount, parsedConverted.amountMax, parsedConverted.unit)
                                                }
                                                inlineNumValue = TextFieldValue(
                                                    text = nextNum,
                                                    selection = TextRange(nextNum.length),
                                                )
                                                inlineUnitText = unitChip
                                                commitInlineQty(nextNum, unitChip)
                                            }
                                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = unitChip,
                                            style = typography.chip,
                                            color = if (isSelected) colors.onAccent else colors.accent,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }

                        // Conflict callout card rendered cleanly underneath with "Перевірено" button
                        ingConflicts.forEach { conflict ->
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.badge)
                                    .background(colors.warningContainer)
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            ) {
                                Text(
                                    text = conflict.message,
                                    style = typography.caption,
                                    color = colors.onWarning,
                                    modifier = Modifier.weight(1f),
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .clickable { onMarkConflictResolved(conflict.id) }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.review_gate_accept_fix),
                                        style = typography.caption,
                                        color = colors.accent,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                val isCurrentSection = RecipeComponentAndSectionPolicy.isSectionDivider(ing)
                val isNextSection = ingredients.getOrNull(idx + 1)?.let(RecipeComponentAndSectionPolicy::isSectionDivider) == true
                if (!isCurrentSection && !isNextSection) {
                    HorizontalDivider(
                        thickness = sizes.borderThin,
                        color = colors.cardBorder,
                    )
                }
            }
        }

        // Unified bottom "+ Add ingredient" & optional "+ Section" bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.primaryActionHeight)
                .padding(horizontal = spacing.md, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(shapes.chip)
                    .clickable {
                        renamingIndex = null
                        onActiveEditIndexChange(null)
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onOpenAddIngredientSheet()
                    }
                    .padding(vertical = spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(sizes.iconMd),
                )
                Text(
                    text = stringResource(R.string.editor_add_ingredient),
                    style = typography.button,
                    color = colors.accent,
                )
            }
            if (onAddSection != null) {
                Row(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted)
                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                        .clickable {
                            renamingIndex = null
                            onActiveEditIndexChange(null)
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onAddSection()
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
                        text = stringResource(R.string.ingredient_add_section),
                        style = typography.caption,
                        color = colors.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun normalizeNumberUnitSpacing(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return trimmed.replace(Regex("(\\d)([\\p{L}])"), "$1 $2")
}

private fun formatUnifiedIngredientQty(ingredient: Ingredient, isUkrainian: Boolean): String {
    val unitLabel = resolveUnitDisplayLabel(ingredient.unit, ingredient.customUnit, isUkrainian)
    if (ingredient.unit == MeasurementUnit.TO_TASTE) return unitLabel
    val amt = ingredient.amount
    if (amt == null) return unitLabel
    val formattedAmt = PortionScaler.formatAmount(amt, ingredient.amountMax, ingredient.unit)
    return if (unitLabel.isBlank()) formattedAmt else "$formattedAmt $unitLabel"
}

private fun resolveUnitDisplayLabel(
    unit: MeasurementUnit?,
    customUnit: String?,
    isUkrainian: Boolean,
): String = when (unit) {
    MeasurementUnit.G -> if (isUkrainian) "г" else "g"
    MeasurementUnit.KG -> if (isUkrainian) "кг" else "kg"
    MeasurementUnit.ML -> if (isUkrainian) "мл" else "ml"
    MeasurementUnit.L -> if (isUkrainian) "л" else "l"
    MeasurementUnit.PCS -> if (isUkrainian) "шт" else "pcs"
    MeasurementUnit.TBSP -> if (isUkrainian) "ст. л." else "tbsp"
    MeasurementUnit.TSP -> if (isUkrainian) "ч. л." else "tsp"
    MeasurementUnit.CUP -> if (isUkrainian) "склянка" else "cup"
    MeasurementUnit.PINCH -> if (isUkrainian) "дрібка" else "pinch"
    MeasurementUnit.TO_TASTE -> if (isUkrainian) "за смаком" else "to taste"
    MeasurementUnit.CUSTOM -> customUnit.orEmpty()
    null -> customUnit.orEmpty()
}
