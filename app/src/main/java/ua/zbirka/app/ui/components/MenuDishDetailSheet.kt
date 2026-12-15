package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.util.UUID

/**
 * Interactive 2/3-height bottom sheet for inspecting and editing a dish inside a Menu:
 * inline title editing, dish-level AI strawberry ingredient autofill scaled to guest count,
 * Shopping-List-style ingredient card with handle-only 60/120fps drag-and-drop reordering,
 * inline row editing, quick add with Ukrainian unit chips, and live Shopping List sync.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuDishDetailSheet(
    dish: MenuDish,
    dishTitle: String,
    guestCount: Int,
    linkedRecipe: Recipe?,
    isUkrainian: Boolean,
    hasApiKey: Boolean,
    onDismiss: () -> Unit,
    onRenameDish: (newTitle: String) -> Unit,
    onUpdateIngredients: (List<Ingredient>) -> Unit,
    onUpdateDishMeta: ((isPortionedOverride: Boolean?, servingsOverride: Int?) -> Unit)? = null,
    onOpenLinkedRecipe: ((Recipe) -> Unit)?,
    onAddDishToGlobalShoppingList: ((dishTitle: String, ingredients: List<Ingredient>) -> Unit)? = null,
    onSaveDishToRecipes: ((dishTitle: String, ingredients: List<Ingredient>, servings: Int) -> Unit)? = null,
    onGenerateDishIngredients: (suspend (dishName: String, guests: Int) -> Result<List<Ingredient>>)?,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isPortionedDraft by remember(dish.recipeId) {
        mutableStateOf(
            dish.isPortionedOverride ?: MenuDishLinkPolicy.isPortionedDish(
                dish = dish,
                recipesById = linkedRecipe?.let { mapOf(it.id to it) }.orEmpty(),
            ),
        )
    }
    var portionCountDraft by remember(dish.recipeId) {
        mutableStateOf((dish.servingsOverride ?: guestCount).coerceAtLeast(1))
    }
    var freeTextIngredientsDraft by remember(dish.recipeId) { mutableStateOf("") }
    val effectiveGuests = if (isPortionedDraft) portionCountDraft.coerceAtLeast(1) else guestCount.coerceAtLeast(1)

    val resolvedInitialIngredients = remember(dish.recipeId, dish.ingredients, linkedRecipe, effectiveGuests) {
        val base = if (dish.ingredients.isNotEmpty()) {
            dish.ingredients
        } else if (linkedRecipe != null) {
            PortionScaler.scaleRecipe(linkedRecipe, effectiveGuests).allIngredients
        } else {
            emptyList()
        }
        base.map { ing ->
            val sanitized = UnitTokenNormalizer.sanitizeIngredient(ing)
            sanitized.copy(name = SmartUnitSuggestionPolicy.capitalizeFirst(sanitized.name))
        }
    }

    var liveIngredients by remember(dish.recipeId) { mutableStateOf(resolvedInitialIngredients) }
    var basePortions by remember(dish.recipeId) { mutableStateOf(effectiveGuests.coerceAtLeast(1)) }
    var baseIngredients by remember(dish.recipeId) { mutableStateOf(resolvedInitialIngredients) }
    var savedToRecipesFeedback by remember(dish.recipeId) { mutableStateOf(false) }

    LaunchedEffect(savedToRecipesFeedback) {
        if (savedToRecipesFeedback) {
            delay(2_000L)
            savedToRecipesFeedback = false
        }
    }

    fun smartRoundScaledAmount(raw: Double, unit: ua.zbirka.app.domain.model.MeasurementUnit?): Double {
        if (raw <= 0.0) return raw
        return when (unit) {
            ua.zbirka.app.domain.model.MeasurementUnit.G -> {
                if (raw >= 20.0) (kotlin.math.round(raw / 5.0) * 5.0).coerceAtLeast(5.0)
                else kotlin.math.round(raw).coerceAtLeast(1.0)
            }
            ua.zbirka.app.domain.model.MeasurementUnit.ML -> {
                if (raw >= 30.0) (kotlin.math.round(raw / 10.0) * 10.0).coerceAtLeast(10.0)
                else kotlin.math.round(raw).coerceAtLeast(1.0)
            }
            else -> PortionScaler.roundForUnit(raw, unit)
        }
    }

    fun rescaleLiveIngredientsForPortions(targetPortions: Int) {
        val safeTarget = targetPortions.coerceAtLeast(1)
        val safeBase = basePortions.coerceAtLeast(1)
        if (baseIngredients.isEmpty()) return
        val factor = safeTarget.toDouble() / safeBase.toDouble()
        val rescaled = baseIngredients.map { ing ->
            if (ing.amount == null || ing.unit == ua.zbirka.app.domain.model.MeasurementUnit.TO_TASTE || ing.unit == ua.zbirka.app.domain.model.MeasurementUnit.PINCH) {
                ing
            } else {
                val scaledAmt = smartRoundScaledAmount(ing.amount * factor, ing.unit)
                val scaledMax = ing.amountMax?.let { smartRoundScaledAmount(it * factor, ing.unit) }
                ing.copy(amount = scaledAmt, amountMax = scaledMax)
            }
        }
        liveIngredients = rescaled
        onUpdateIngredients(rescaled)
    }
    var draggingIngId by remember(dish.recipeId) { mutableStateOf<String?>(null) }
    var dragOffsetY by remember(dish.recipeId) { mutableFloatStateOf(0f) }
    val rowHeightsPx = remember(dish.recipeId) { mutableStateMapOf<String, Int>() }

    LaunchedEffect(resolvedInitialIngredients) {
        if (draggingIngId == null) {
            liveIngredients = resolvedInitialIngredients
        }
    }

    var isEditingTitle by remember(dish.recipeId) { mutableStateOf(false) }
    var titleDraft by remember(dish.recipeId, dishTitle) { mutableStateOf(dishTitle) }
    var expandedEditId by remember(dish.recipeId) { mutableStateOf<String?>(null) }
    var editNameDraft by remember { mutableStateOf("") }
    var editQtyDraft by remember { mutableStateOf("") }

    var newIngName by remember { mutableStateOf("") }
    var newIngQty by remember { mutableStateOf("") }

    var isAiLoading by remember { mutableStateOf(false) }
    var showAiOverwriteChoice by remember { mutableStateOf(false) }
    var aiErrorText by remember { mutableStateOf<String?>(null) }
    var dishShoppingToast by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(dishShoppingToast) {
        if (dishShoppingToast != null) {
            delay(2_400L)
            dishShoppingToast = null
        }
    }

    val quickAddUnits = remember(isUkrainian) {
        if (isUkrainian) {
            listOf("г", "кг", "мл", "л", "шт", "уп", "банка")
        } else {
            listOf("g", "kg", "ml", "l", "pcs", "pack", "can")
        }
    }
    val editUnits = remember(isUkrainian) {
        if (isUkrainian) {
            listOf("г", "кг", "мл", "л", "шт", "уп", "банка", "ст. л.", "ч. л.", "дрібка")
        } else {
            listOf("g", "kg", "ml", "l", "pcs", "pack", "can", "tbsp", "tsp", "pinch")
        }
    }

    var editUnitBaseGrams by remember(dish.recipeId) { mutableStateOf<Double?>(null) }
    var quickAddBaseGrams by remember(dish.recipeId) { mutableStateOf<Double?>(null) }
    val freeTextFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }

    fun applyUnitChip(
        currentQty: String,
        unitChip: String,
        ingredientName: String,
        existingBase: Double?,
        onUpdateBase: (Double?) -> Unit,
    ): String {
        val converted = ua.zbirka.app.domain.policy.CulinaryUnitConverter.convertOnUnitChipTap(
            currentQtyText = currentQty,
            targetUnitChip = unitChip,
            ingredientName = ingredientName,
            existingBaseGrams = existingBase,
        )
        onUpdateBase(converted.baseGramsOrMl)
        return converted.formattedText
    }

    fun commitIngredients(updated: List<Ingredient>) {
        val normalized = updated.map { ing ->
            val sanitized = UnitTokenNormalizer.sanitizeIngredient(ing)
            sanitized.copy(name = SmartUnitSuggestionPolicy.capitalizeFirst(sanitized.name))
        }
        liveIngredients = normalized
        baseIngredients = normalized
        basePortions = effectiveGuests.coerceAtLeast(1)
        onUpdateIngredients(normalized)
    }

    fun commitTitleEdit() {
        val clean = SmartUnitSuggestionPolicy.capitalizeFirst(titleDraft)
        if (clean.isNotBlank() && clean != dishTitle) {
            onRenameDish(clean)
        } else {
            titleDraft = dishTitle
        }
        isEditingTitle = false
    }

    fun runAiAutofill(replaceExisting: Boolean) {
        val generator = onGenerateDishIngredients ?: return
        if (isAiLoading) return
        showAiOverwriteChoice = false
        aiErrorText = null
        val activeDishName = titleDraft.trim().ifBlank { dishTitle }
        scope.launch {
            isAiLoading = true
            val result = generator(activeDishName, effectiveGuests)
            isAiLoading = false
            result.onSuccess { generated ->
                val merged = if (replaceExisting || liveIngredients.isEmpty()) {
                    generated
                } else {
                    SmartUnitSuggestionPolicy.deduplicateIngredients(liveIngredients + generated)
                }
                commitIngredients(merged)
            }.onFailure { err ->
                aiErrorText = err.message
            }
        }
    }

    fun addQuickIngredient() {
        val cleanName = SmartUnitSuggestionPolicy.capitalizeFirst(newIngName)
        if (cleanName.isBlank()) return
        val parsedQty = IngredientParser.parseQuantityOnly(newIngQty)
        val newIng = UnitTokenNormalizer.sanitizeIngredient(
            Ingredient(
                id = "menu_ing_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
                normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                amount = parsedQty.amount,
                amountMax = parsedQty.amountMax,
                unit = parsedQty.unit,
                customUnit = parsedQty.customUnit,
            ),
        )
        commitIngredients(liveIngredients + newIng.copy(name = SmartUnitSuggestionPolicy.capitalizeFirst(newIng.name)))
        newIngName = ""
        newIngQty = ""
    }

    val guestsText = pluralStringResource(R.plurals.menu_guests_genitive_plural, effectiveGuests, effectiveGuests)
    val ingredientsCountText = pluralStringResource(
        R.plurals.dish_ingredients_count_plural,
        liveIngredients.size,
        liveIngredients.size,
    )

    ModalBottomSheet(
        onDismissRequest = {
            if (isEditingTitle) commitTitleEdit()
            onDismiss()
        },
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = spacing.screenHorizontal)
                    .animateContentSize(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
            // 1. Top Dish Header + Dish-Level AI Strawberry Pill Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    if (isEditingTitle && linkedRecipe == null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.iconControl)
                                .background(colors.background)
                                .border(sizes.borderThin, colors.accent, shapes.iconControl)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            BasicTextField(
                                value = titleDraft,
                                onValueChange = { titleDraft = it },
                                singleLine = false,
                                maxLines = 2,
                                textStyle = typography.sectionHeading.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { commitTitleEdit() }),
                                modifier = Modifier.weight(1f),
                            )
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable { commitTitleEdit() },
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.badge)
                                .then(
                                    if (linkedRecipe == null) {
                                        Modifier.clickable {
                                            titleDraft = dishTitle
                                            isEditingTitle = true
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Text(
                                text = SmartUnitSuggestionPolicy.capitalizeFirst(titleDraft.ifBlank { dishTitle }),
                                style = typography.sectionHeading,
                                color = colors.ink,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (linkedRecipe == null) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = stringResource(R.string.menu_rename_item_title),
                                    tint = colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isPortionedDraft) {
                            stringResource(
                                R.string.menu_dish_subtitle_calc,
                                guestsText,
                                ingredientsCountText,
                            )
                        } else {
                            stringResource(
                                R.string.menu_dish_fixed_table_subtitle,
                                ingredientsCountText,
                            )
                        },
                        style = typography.caption,
                        color = colors.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // When ingredients exist, show compact strawberry icon pill in header;
                // when empty, dish title gets full width and "Підібрати класичний склад" sits below the toggle row.
                if (onGenerateDishIngredients != null && liveIngredients.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = sizes.minTouchTarget)
                            .clip(shapes.chip)
                            .background(colors.mascotButtonBackground)
                            .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                            .clickable(enabled = !isAiLoading) {
                                aiErrorText = null
                                if (!hasApiKey) {
                                    showAiOverwriteChoice = false
                                    aiErrorText = "NO_KEY"
                                } else {
                                    showAiOverwriteChoice = !showAiOverwriteChoice
                                }
                            }
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        contentAlignment = Alignment.Center,
                    ) {
                        SparkleStrawberryIcon(
                            tint = colors.accent,
                            size = sizes.iconLg,
                            isLoading = isAiLoading,
                        )
                    }
                }
            }

            // Shared vs Portioned dish toggle & compact count stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(if (!isPortionedDraft) colors.accent else colors.background)
                        .border(
                            sizes.borderThin,
                            if (!isPortionedDraft) colors.accent else colors.cardBorder,
                            shapes.chip,
                        )
                        .clickable {
                            isPortionedDraft = false
                            onUpdateDishMeta?.invoke(false, null)
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.menu_dish_type_shared),
                        style = typography.caption,
                        color = if (!isPortionedDraft) colors.onAccent else colors.inkMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(if (isPortionedDraft) colors.accent else colors.background)
                        .border(
                            sizes.borderThin,
                            if (isPortionedDraft) colors.accent else colors.cardBorder,
                            shapes.chip,
                        )
                        .clickable {
                            isPortionedDraft = true
                            onUpdateDishMeta?.invoke(true, portionCountDraft)
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.menu_dish_type_portioned),
                        style = typography.caption,
                        color = if (isPortionedDraft) colors.onAccent else colors.inkMuted,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (isPortionedDraft) {
                    Row(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.background)
                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                            .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconMd)
                                .clip(CircleShape)
                                .clickable(enabled = portionCountDraft > 1) {
                                    portionCountDraft = (portionCountDraft - 1).coerceAtLeast(1)
                                    rescaleLiveIngredientsForPortions(portionCountDraft)
                                    onUpdateDishMeta?.invoke(true, portionCountDraft)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = if (portionCountDraft > 1) colors.ink else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Text(
                            text = "×$portionCountDraft",
                            style = typography.chip,
                            color = colors.ink,
                        )
                        Box(
                            modifier = Modifier
                                .size(sizes.iconMd)
                                .clip(CircleShape)
                                .clickable {
                                    portionCountDraft = (portionCountDraft + 1).coerceAtMost(99)
                                    rescaleLiveIngredientsForPortions(portionCountDraft)
                                    onUpdateDishMeta?.invoke(true, portionCountDraft)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }
            }

            // Action pills row: optional "Відкрити рецепт ↗" + "+ Страву в покупки" + "+ В рецепти"
            val canOpenLinked = linkedRecipe != null && onOpenLinkedRecipe != null
            val canSendToShopping = onAddDishToGlobalShoppingList != null && liveIngredients.isNotEmpty()
            val canSaveToRecipes = linkedRecipe == null && onSaveDishToRecipes != null && liveIngredients.isNotEmpty() && titleDraft.ifBlank { dishTitle }.isNotBlank()
            if (canOpenLinked || canSendToShopping || canSaveToRecipes) {
                val activeDishLabel = SmartUnitSuggestionPolicy.capitalizeFirst(titleDraft.ifBlank { dishTitle })
                val dishAddedMsg = stringResource(R.string.menu_dish_added_to_shopping_toast, activeDishLabel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canOpenLinked && linkedRecipe != null && onOpenLinkedRecipe != null) {
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.bannerBackground)
                                .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                .clickable {
                                    onDismiss()
                                    onOpenLinkedRecipe(linkedRecipe)
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.menu_dish_open_recipe),
                                style = typography.chip,
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (canSendToShopping && onAddDishToGlobalShoppingList != null) {
                        Row(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.background)
                                .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                .clickable {
                                    onAddDishToGlobalShoppingList(activeDishLabel, liveIngredients)
                                    dishShoppingToast = dishAddedMsg
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Text(
                                text = stringResource(R.string.menu_dish_add_to_shopping_clear),
                                style = typography.chip,
                                color = colors.ink,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (canSaveToRecipes && onSaveDishToRecipes != null) {
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(if (savedToRecipesFeedback) colors.accent else colors.mascotButtonBackground)
                                .border(
                                    sizes.borderThin,
                                    if (savedToRecipesFeedback) colors.accent else colors.mascotBadgeBorder,
                                    shapes.chip,
                                )
                                .clickable(enabled = !savedToRecipesFeedback) {
                                    onSaveDishToRecipes(activeDishLabel, liveIngredients, effectiveGuests)
                                    savedToRecipesFeedback = true
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(
                                    if (savedToRecipesFeedback) R.string.menu_dish_saved_to_recipes
                                    else R.string.menu_dish_save_to_recipes,
                                ),
                                style = typography.chip,
                                color = if (savedToRecipesFeedback) colors.onAccent else colors.accent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Compact inline Replace / Append choice if ingredients already exist
            AnimatedVisibility(
                visible = showAiOverwriteChoice,
                enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeIn(),
                exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.iconControl)
                        .background(colors.bannerBackground)
                        .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                        .padding(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.menu_dish_ai_existing_prompt),
                        style = typography.caption,
                        color = colors.bannerText,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.chip)
                                .background(colors.accent)
                                .clickable { runAiAutofill(replaceExisting = true) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_dish_ai_replace),
                                style = typography.chip,
                                color = colors.onAccent,
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.chip)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                .clickable { runAiAutofill(replaceExisting = false) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_dish_ai_append),
                                style = typography.chip,
                                color = colors.ink,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Loading / Error feedback line
            AnimatedVisibility(
                visible = isAiLoading || aiErrorText != null,
                enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeIn(),
                exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeOut(),
            ) {
                val msg = when {
                    isAiLoading -> stringResource(R.string.menu_dish_ai_generating)
                    aiErrorText == "NO_KEY" -> stringResource(R.string.menu_dish_ai_no_key)
                    else -> aiErrorText.orEmpty()
                }
                Text(
                    text = msg,
                    style = typography.caption,
                    color = if (isAiLoading) colors.accent else colors.inkMuted,
                )
            }

            // 2. Signature Zbirka Horizontal Dashed Divider
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(sizes.borderThin),
            ) {
                drawLine(
                    color = colors.outlineStrong.copy(alpha = 0.45f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = sizes.borderThin.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(
                            sizes.dashedBorderDashLength.toPx(),
                            sizes.dashedBorderGapLength.toPx(),
                        ),
                        0f,
                    ),
                )
            }

            // 3. Scrollable Ingredients Card + Quick Add Row
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(
                        state = rememberScrollState(),
                        enabled = draggingIngId == null,
                    )
                    .padding(bottom = spacing.bottomBarClearance),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                if (liveIngredients.isEmpty()) {
                    // Place "Підібрати класичний склад" cleanly above the free-text box (below the Shared/Portioned toggle)
                    if (onGenerateDishIngredients != null) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = sizes.stepBadge)
                                .clip(shapes.chip)
                                .background(colors.mascotButtonBackground)
                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                .clickable(enabled = !isAiLoading) {
                                    aiErrorText = null
                                    if (!hasApiKey) {
                                        showAiOverwriteChoice = false
                                        aiErrorText = "NO_KEY"
                                    } else {
                                        runAiAutofill(replaceExisting = true)
                                    }
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_dish_classic_recipe_pill),
                                style = typography.chip,
                                color = colors.accent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    // Full-area clickable free-text ingredient description box with bottom-right blue AI strawberry button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.freeTextIngredientsMinHeight)
                            .clip(shapes.button)
                            .background(colors.background)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .clickable {
                                runCatching { freeTextFocusRequester.requestFocus() }
                            }
                            .padding(spacing.md),
                    ) {
                        if (freeTextIngredientsDraft.isEmpty()) {
                            Text(
                                text = stringResource(R.string.menu_dish_free_text_placeholder_v2),
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                        BasicTextField(
                            value = freeTextIngredientsDraft,
                            onValueChange = { freeTextIngredientsDraft = it },
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.freeTextIngredientsMinHeight)
                                .padding(end = sizes.iconControl, bottom = spacing.sm)
                                .focusRequester(freeTextFocusRequester)
                                .bringIntoViewWithChipsOnFocus {
                                    scope.launch { runCatching { sheetState.expand() } }
                                },
                        )

                        androidx.compose.animation.AnimatedVisibility(
                            visible = freeTextIngredientsDraft.trim().length >= 3 && onGenerateDishIngredients != null,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomEnd),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.iconControl)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(enabled = !isAiLoading) {
                                        val generator = onGenerateDishIngredients ?: return@clickable
                                        val rawDesc = freeTextIngredientsDraft.trim()
                                        if (!hasApiKey) {
                                            aiErrorText = "NO_KEY"
                                            return@clickable
                                        }
                                        scope.launch {
                                            isAiLoading = true
                                            aiErrorText = null
                                            val activeName = titleDraft.trim().ifBlank { dishTitle }
                                            val combinedPrompt = "$activeName. User ingredients description: $rawDesc"
                                            generator(combinedPrompt, effectiveGuests)
                                                .onSuccess { generated ->
                                                    val normalized = generated.map { ing ->
                                                        val sanitized = UnitTokenNormalizer.sanitizeIngredient(ing)
                                                        sanitized.copy(
                                                            id = sanitized.id.ifBlank { UUID.randomUUID().toString() },
                                                            name = SmartUnitSuggestionPolicy.capitalizeFirst(sanitized.name),
                                                        )
                                                    }
                                                    liveIngredients = normalized
                                                    freeTextIngredientsDraft = ""
                                                    onUpdateIngredients(normalized)
                                                }
                                                .onFailure { err ->
                                                    aiErrorText = err.message
                                                }
                                            isAiLoading = false
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                SparkleStrawberryIcon(
                                    tint = colors.onAccent,
                                    size = sizes.iconMd,
                                    isLoading = isAiLoading,
                                )
                            }
                        }
                    }
                } else {
                    // Single unified Shopping-List-style rounded card (20.dp) with thin horizontal dividers
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.background)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
                    ) {
                        liveIngredients.forEachIndexed { idx, ing ->
                            val rowKey = ing.id.ifBlank { "row_$idx" }
                            key(rowKey) {
                                val isDragging = draggingIngId == rowKey
                                val isEditingRow = expandedEditId == rowKey
                                val qtyText = formatIngredientQuantity(ing)
                                val animatedScale by animateFloatAsState(
                                    targetValue = if (isDragging) 1.02f else 1f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "drag_row_scale",
                                )

                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .onSizeChanged { rowHeightsPx[rowKey] = it.height }
                                        .graphicsLayer {
                                            scaleX = animatedScale
                                            scaleY = animatedScale
                                            translationY = if (isDragging) dragOffsetY else 0f
                                        }
                                        .background(
                                            if (isDragging) colors.bannerBackground else colors.background,
                                        ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(rowKey) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        if (liveIngredients.size <= 1) return@detectDragGesturesAfterLongPress
                                                        expandedEditId = null
                                                        draggingIngId = rowKey
                                                        dragOffsetY = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragEnd = {
                                                        draggingIngId = null
                                                        dragOffsetY = 0f
                                                        commitIngredients(liveIngredients)
                                                    },
                                                    onDragCancel = {
                                                        draggingIngId = null
                                                        dragOffsetY = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        if (liveIngredients.size <= 1) return@detectDragGesturesAfterLongPress
                                                        change.consume()
                                                        dragOffsetY += dragAmount.y
                                                        while (dragOffsetY > 0f) {
                                                            val curIdx = liveIngredients.indexOfFirst {
                                                                (it.id.ifBlank { "row_$idx" }) == rowKey
                                                            }
                                                            if (curIdx == -1 || curIdx >= liveIngredients.lastIndex) break
                                                            val nextItem = liveIngredients[curIdx + 1]
                                                            val nextKey = nextItem.id.ifBlank { "row_${curIdx + 1}" }
                                                            val stepH = (rowHeightsPx[nextKey] ?: 110).toFloat()
                                                            if (dragOffsetY > stepH * 0.45f) {
                                                                val mutable = liveIngredients.toMutableList()
                                                                val moved = mutable.removeAt(curIdx)
                                                                mutable.add(curIdx + 1, moved)
                                                                liveIngredients = mutable
                                                                dragOffsetY -= stepH
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                        while (dragOffsetY < 0f) {
                                                            val curIdx = liveIngredients.indexOfFirst {
                                                                (it.id.ifBlank { "row_$idx" }) == rowKey
                                                            }
                                                            if (curIdx <= 0) break
                                                            val prevItem = liveIngredients[curIdx - 1]
                                                            val prevKey = prevItem.id.ifBlank { "row_${curIdx - 1}" }
                                                            val stepH = (rowHeightsPx[prevKey] ?: 110).toFloat()
                                                            if (dragOffsetY < -stepH * 0.45f) {
                                                                val mutable = liveIngredients.toMutableList()
                                                                val moved = mutable.removeAt(curIdx)
                                                                mutable.add(curIdx - 1, moved)
                                                                liveIngredients = mutable
                                                                dragOffsetY += stepH
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            } else {
                                                                break
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                            .padding(start = spacing.md, end = spacing.sm, top = spacing.xs, bottom = spacing.xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(shapes.badge)
                                                .clickable {
                                                    if (isEditingRow) {
                                                        expandedEditId = null
                                                    } else {
                                                        expandedEditId = rowKey
                                                        editNameDraft = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name)
                                                        editQtyDraft = qtyText
                                                    }
                                                }
                                                .padding(vertical = spacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            Text(
                                                text = SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                                                style = typography.body,
                                                color = colors.ink,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (qtyText.isNotBlank()) {
                                                Text(
                                                    text = qtyText,
                                                    style = typography.cardTitle,
                                                    color = colors.ink,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .size(sizes.stepBadge)
                                                .clip(CircleShape)
                                                .clickable {
                                                    if (expandedEditId == rowKey) expandedEditId = null
                                                    commitIngredients(liveIngredients.filterIndexed { i, _ -> i != idx })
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

                                    // Smooth inline editing right inside the tapped row
                                    AnimatedVisibility(
                                        visible = isEditingRow,
                                        enter = expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeIn(),
                                        exit = shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) + fadeOut(),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(colors.surface)
                                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = sizes.minTouchTarget)
                                                        .clip(shapes.iconControl)
                                                        .background(colors.background)
                                                        .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    if (editNameDraft.isEmpty()) {
                                                        Text(
                                                            text = stringResource(R.string.review_ingredient_name_hint),
                                                            style = typography.body,
                                                            color = colors.inkMuted,
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = editNameDraft,
                                                        onValueChange = { editNameDraft = it },
                                                        singleLine = true,
                                                        textStyle = typography.body.copy(color = colors.ink),
                                                        cursorBrush = SolidColor(colors.accent),
                                                        keyboardOptions = KeyboardOptions(
                                                            capitalization = KeyboardCapitalization.Sentences,
                                                        ),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .width(sizes.reviewQtyFieldWidth)
                                                        .heightIn(min = sizes.minTouchTarget)
                                                        .clip(shapes.iconControl)
                                                        .background(colors.background)
                                                        .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                                    contentAlignment = Alignment.CenterStart,
                                                ) {
                                                    if (editQtyDraft.isEmpty()) {
                                                        Text(
                                                            text = stringResource(R.string.review_ingredient_qty_hint),
                                                            style = typography.caption,
                                                            color = colors.inkMuted,
                                                        )
                                                    }
                                                    BasicTextField(
                                                        value = editQtyDraft,
                                                        onValueChange = { editQtyDraft = it },
                                                        singleLine = true,
                                                        textStyle = typography.body.copy(color = colors.ink),
                                                        cursorBrush = SolidColor(colors.accent),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.minTouchTarget)
                                                        .clip(shapes.iconControl)
                                                        .background(colors.surfaceMuted)
                                                        .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                                                        .clickable {
                                                            editUnitBaseGrams = null
                                                            expandedEditId = null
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
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.minTouchTarget)
                                                        .clip(shapes.iconControl)
                                                        .background(colors.accent)
                                                        .clickable {
                                                            val cleanName = SmartUnitSuggestionPolicy.capitalizeFirst(editNameDraft)
                                                            if (cleanName.isNotBlank()) {
                                                                val parsedQty = IngredientParser.parseQuantityOnly(editQtyDraft)
                                                                val updated = UnitTokenNormalizer.sanitizeIngredient(
                                                                    ing.copy(
                                                                        name = cleanName,
                                                                        normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                                                                        amount = parsedQty.amount,
                                                                        amountMax = parsedQty.amountMax,
                                                                        unit = parsedQty.unit,
                                                                        customUnit = parsedQty.customUnit,
                                                                    ),
                                                                )
                                                                val nextList = liveIngredients.toMutableList()
                                                                if (idx in nextList.indices) {
                                                                    nextList[idx] = updated
                                                                    commitIngredients(nextList)
                                                                }
                                                            }
                                                            expandedEditId = null
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = stringResource(R.string.action_save),
                                                        tint = colors.onAccent,
                                                        modifier = Modifier.size(sizes.iconMd),
                                                    )
                                                }
                                            }

                                            // Ukrainian unit suggestion chips
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                            ) {
                                                editUnits.forEach { unitChip ->
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(shapes.chip)
                                                            .background(colors.background)
                                                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                                            .clickable {
                                                            editQtyDraft = applyUnitChip(
                                                                currentQty = editQtyDraft,
                                                                unitChip = unitChip,
                                                                ingredientName = editNameDraft,
                                                                existingBase = editUnitBaseGrams,
                                                                onUpdateBase = { editUnitBaseGrams = it },
                                                            )
                                                        }
                                                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                                    ) {
                                                        Text(
                                                            text = unitChip,
                                                            style = typography.caption,
                                                            color = colors.accent,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (idx < liveIngredients.lastIndex) {
                                        HorizontalDivider(
                                            thickness = sizes.borderThin,
                                            color = colors.blockBorder,
                                            modifier = Modifier.padding(horizontal = spacing.md),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Compact quick-add input row with balanced widths & Ukrainian unit chips
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.45f)
                                .heightIn(min = sizes.iconControl)
                                .clip(shapes.button)
                                .background(colors.background)
                                .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (newIngName.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.review_ingredient_name_hint),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = newIngName,
                                onValueChange = { newIngName = it },
                                singleLine = true,
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(onDone = { addQuickIngredient() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewWithChipsOnFocus {
                                        scope.launch { runCatching { sheetState.expand() } }
                                    },
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(0.95f)
                                .heightIn(min = sizes.iconControl)
                                .clip(shapes.button)
                                .background(colors.background)
                                .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            if (newIngQty.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.review_ingredient_qty_hint),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = newIngQty,
                                onValueChange = { newIngQty = it },
                                singleLine = true,
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { addQuickIngredient() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewWithChipsOnFocus {
                                        scope.launch { runCatching { sheetState.expand() } }
                                    },
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.button)
                                .background(if (newIngName.isNotBlank()) colors.accent else colors.surfaceMuted)
                                .clickable(enabled = newIngName.isNotBlank()) { addQuickIngredient() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.editor_add_ingredient),
                                tint = if (newIngName.isNotBlank()) colors.onAccent else colors.inkMuted,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                    }

                    // Ukrainian unit chips for quick add
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        quickAddUnits.forEach { unitChip ->
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.background)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                    .clickable {
                                        newIngQty = applyUnitChip(
                                            currentQty = newIngQty,
                                            unitChip = unitChip,
                                            ingredientName = newIngName,
                                            existingBase = quickAddBaseGrams,
                                            onUpdateBase = { quickAddBaseGrams = it },
                                        )
                                    }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                            ) {
                                Text(
                                    text = unitChip,
                                    style = typography.caption,
                                    color = colors.accent,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 5. Explicit pinned bottom "Зберегти" primary pill button
            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = spacing.sm)
                    .heightIn(min = sizes.primaryActionHeight)
                    .clip(shapes.buttonLarge)
                    .background(colors.accent)
                    .clickable {
                        if (isEditingTitle) {
                            commitTitleEdit()
                        }
                        if (newIngName.isNotBlank()) {
                            addQuickIngredient()
                        } else {
                            commitIngredients(liveIngredients)
                        }
                        scope.launch {
                            runCatching { sheetState.hide() }
                            onDismiss()
                        }
                    }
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

            // Subtle confirmation toast inside sheet when pushing a single dish to Shopping List
            androidx.compose.animation.AnimatedVisibility(
                visible = dishShoppingToast != null,
                enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.bottomBarClearance),
            ) {
                ZbirkaNotificationBanner(
                    message = dishShoppingToast.orEmpty(),
                    fillWidth = true,
                )
            }
        }
    }
}
