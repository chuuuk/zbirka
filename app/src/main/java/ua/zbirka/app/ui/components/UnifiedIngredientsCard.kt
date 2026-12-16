package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.ImportConflict
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.policy.CulinaryUnitConverter
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Shared, unified ingredients editor card used identically across:
 * 1) RecipeReviewScreen (ReviewGateScreen)
 * 2) EditRecipeScreen / ManualRecipeEditorScreen
 * 3) MenuDishDetailSheet
 *
 * Read state: clean left ingredient name (full weight), right neutral tappable quantity pill,
 * far-right 48dp `⋮` overflow menu (Rename / Delete) + swipe-left-to-delete with Undo.
 * Active state: tapping the quantity pill highlights it with a 2dp accent border, focuses inline
 * numeric editing, and expands a wrapping FlowRow of unit chips with automatic culinary conversion.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnifiedIngredientsCard(
    ingredients: List<Ingredient>,
    isUkrainian: Boolean,
    activeEditIndex: Int?,
    onActiveEditIndexChange: (Int?) -> Unit,
    onUpdateIngredient: (index: Int, updated: Ingredient) -> Unit,
    onDeleteIngredient: (index: Int, removed: Ingredient) -> Unit,
    onOpenAddIngredientSheet: () -> Unit,
    conflictsByIngredientId: Map<String, List<ImportConflict>> = emptyMap(),
    onMarkConflictResolved: (conflictId: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val baseGramsCache = remember { mutableStateMapOf<String, Double>() }
    var renameTarget by remember { mutableStateOf<Pair<Int, Ingredient>?>(null) }

    val standardUnits = remember(isUkrainian) {
        if (isUkrainian) {
            listOf("г", "мл", "шт", "ст. л.", "ч. л.", "дрібка", "за смаком")
        } else {
            listOf("g", "ml", "pcs", "tbsp", "tsp", "pinch", "to taste")
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
    ) {
        ingredients.forEachIndexed { idx, ing ->
            val isEditing = activeEditIndex == idx
            val ingConflicts = conflictsByIngredientId[ing.id].orEmpty()
            val formattedQty = formatUnifiedIngredientQty(ing, isUkrainian)
            var menuExpanded by remember(ing.id, idx) { mutableStateOf(false) }
            var swipeOffsetX by remember(ing.id, idx) { mutableFloatStateOf(0f) }

            val activeRowBg = if (isEditing) colors.bannerBackground.copy(alpha = 0.45f) else colors.surface

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(activeRowBg)
                    .graphicsLayer { translationX = swipeOffsetX }
                    .pointerInput(ing.id, idx, isEditing) {
                        if (!isEditing) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (swipeOffsetX < -180f) {
                                        swipeOffsetX = 0f
                                        onDeleteIngredient(idx, ing)
                                    } else {
                                        swipeOffsetX = 0f
                                    }
                                },
                                onDragCancel = { swipeOffsetX = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    val next = (swipeOffsetX + dragAmount).coerceIn(-260f, 0f)
                                    swipeOffsetX = next
                                },
                            )
                        }
                    }
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
            ) {
                var inlineQtyText by remember(ing.id, isEditing) {
                    mutableStateOf(formattedQty)
                }
                val qtyFocusRequester = remember(ing.id, idx) { FocusRequester() }

                LaunchedEffect(isEditing) {
                    if (isEditing) {
                        runCatching { qtyFocusRequester.requestFocus() }
                    }
                }

                fun commitInlineQty(raw: String) {
                    val parsed = IngredientParser.parseQuantityOnly(raw.trim())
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Left: Full-width ingredient name (never squeezed by warning badges)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (isEditing) {
                                    commitInlineQty(inlineQtyText)
                                    onActiveEditIndexChange(null)
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            }
                            .padding(end = spacing.sm),
                    ) {
                        Text(
                            text = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                            style = typography.bodyMedium,
                            color = colors.ink,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ingConflicts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(spacing.xxs))
                            Box(
                                modifier = Modifier
                                    .clip(shapes.badge)
                                    .background(colors.warningContainer)
                                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                            ) {
                                Text(
                                    text = stringResource(R.string.review_gate_badge_check),
                                    style = typography.caption,
                                    color = colors.onWarning,
                                    maxLines = 1,
                                )
                            }
                        }
                    }

                    // Right: Tappable quantity pill (read state) or highlighted inline numeric pill (active state)
                    if (isEditing) {
                        Box(
                            modifier = Modifier
                                .widthIn(min = sizes.qtyPillMinWidth, max = sizes.qtyPillMaxWidth)
                                .heightIn(min = sizes.minTouchTarget)
                                .clip(shapes.button)
                                .background(colors.surface)
                                .border(sizes.borderAccent, colors.accent, shapes.button)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            BasicTextField(
                                value = inlineQtyText,
                                onValueChange = { nextVal ->
                                    inlineQtyText = nextVal
                                    baseGramsCache.remove(ing.id)
                                    commitInlineQty(nextVal)
                                },
                                singleLine = true,
                                textStyle = typography.cardTitle.copy(
                                    color = colors.accent,
                                    textAlign = TextAlign.Center,
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        commitInlineQty(inlineQtyText)
                                        ingConflicts.forEach { onMarkConflictResolved(it.id) }
                                        onActiveEditIndexChange(null)
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(qtyFocusRequester),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .widthIn(min = sizes.qtyPillMinWidth, max = sizes.qtyPillMaxWidth)
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.button)
                                .background(colors.surfaceMuted)
                                .clickable {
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

                    // Far right: 48dp touch-target overflow menu button (⋮)
                    Box {
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(CircleShape)
                                .clickable { menuExpanded = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.action_edit_recipe),
                                tint = colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            shape = shapes.buttonLarge,
                            containerColor = colors.surface,
                            border = BorderStroke(sizes.borderThin, colors.cardBorder),
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.ingredient_action_rename),
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    renameTarget = idx to ing
                                },
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.action_delete),
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    if (activeEditIndex == idx) onActiveEditIndexChange(null)
                                    onDeleteIngredient(idx, ing)
                                },
                            )
                        }
                    }
                }

                // Expanded inline wrapping FlowRow of unit chips with automatic culinary conversion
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
                    val currentUnitNorm = remember(inlineQtyText, isUkrainian) {
                        val parsed = IngredientParser.parseQuantityOnly(inlineQtyText)
                        resolveUnitDisplayLabel(parsed.unit, parsed.customUnit, isUkrainian).lowercase()
                    }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xs, bottom = spacing.xxs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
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
                                        val converted = CulinaryUnitConverter.convertOnUnitChipTap(
                                            currentQtyText = inlineQtyText,
                                            targetUnitChip = unitChip,
                                            ingredientName = ing.name,
                                            existingBaseGrams = baseGramsCache[ing.id],
                                        )
                                        converted.baseGramsOrMl?.let { baseGramsCache[ing.id] = it }
                                            ?: baseGramsCache.remove(ing.id)
                                        inlineQtyText = converted.formattedText
                                        commitInlineQty(converted.formattedText)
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

            HorizontalDivider(
                thickness = sizes.borderThin,
                color = colors.cardBorder,
            )
        }

        // Unified bottom "+ Додати продукт" button triggering NewIngredientSheet
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = sizes.primaryActionHeight)
                .clickable {
                    onActiveEditIndexChange(null)
                    focusManager.clearFocus()
                    keyboardController?.hide()
                    onOpenAddIngredientSheet()
                }
                .padding(horizontal = spacing.md, vertical = spacing.sm),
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
    }

    // Rename Ingredient Dialog (triggered from ⋮ menu)
    renameTarget?.let { (targetIdx, targetIng) ->
        var renameDraft by remember(targetIng.id, targetIdx) { mutableStateOf(targetIng.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = stringResource(R.string.ingredient_rename_dialog_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.searchBarHeight)
                        .clip(shapes.button)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.accent, shapes.button)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    BasicTextField(
                        value = renameDraft,
                        onValueChange = { renameDraft = it },
                        singleLine = true,
                        textStyle = typography.body.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val clean = SmartUnitSuggestionPolicy.capitalizeFirst(renameDraft)
                        if (clean.isNotEmpty()) {
                            onUpdateIngredient(
                                targetIdx,
                                targetIng.copy(
                                    name = clean,
                                    normalizedName = IngredientParser.normalizeIngredientName(clean),
                                ),
                            )
                        }
                        renameTarget = null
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
                TextButton(onClick = { renameTarget = null }) {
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
