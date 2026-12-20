package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy
import ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.util.UUID

/**
 * Unified "Новий продукт" bottom sheet shared across Recipe Review, Recipe Editor, and Menu Dish Detail.
 * Supports:
 *  - Live autocomplete suggestion chips from existing library ingredients
 *  - Smart quick-parse ("борошно 200 г" -> name="Борошно", amount="200", unit="г")
 *  - Automatic sensible default unit by ingredient name (liquids -> мл, eggs -> шт, dry -> г)
 *  - Wrapping FlowRow of unit pills beside the numeric amount field
 *  - Two-button batch bar: "Додати ще" (append + reset + refocus) and "Додати" (append + dismiss)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewIngredientSheet(
    isUkrainian: Boolean,
    suggestedLibraryNames: List<String> = emptyList(),
    availableRecipes: List<Recipe> = emptyList(),
    onAddIngredient: (Ingredient) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val unitOptions = remember(isUkrainian) {
        if (isUkrainian) {
            listOf("г", "мл", "шт", "ст. л.", "ч. л.", "дрібка", "за смаком")
        } else {
            listOf("g", "ml", "pcs", "tbsp", "tsp", "pinch", "to taste")
        }
    }

    var nameInput by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var selectedUnit by remember(isUkrainian) { mutableStateOf(unitOptions.first()) }
    var userManuallyPickedUnit by remember { mutableStateOf(false) }

    val nameFocusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { nameFocusRequester.requestFocus() }
    }

    // Auto-select sensible default unit when user hasn't manually tapped a unit chip yet
    LaunchedEffect(nameInput) {
        if (!userManuallyPickedUnit && nameInput.trim().length >= 2) {
            val defaultUnit = inferDefaultUnitForNewIngredient(nameInput, isUkrainian)
            if (defaultUnit in unitOptions) {
                selectedUnit = defaultUnit
            }
        }
    }

    // Live autocomplete suggestions from existing library ingredients
    val autocompleteChips = remember(nameInput, suggestedLibraryNames) {
        val norm = UkrainianSearchNormalizer.normalize(nameInput)
        if (norm.length < 2) {
            emptyList()
        } else {
            suggestedLibraryNames
                .asSequence()
                .distinctBy { UkrainianSearchNormalizer.normalize(it) }
                .filter { candidate ->
                    val candNorm = UkrainianSearchNormalizer.normalize(candidate)
                    candNorm.contains(norm) && candNorm != norm
                }
                .take(4)
                .toList()
        }
    }

    fun trySmartSplitNameAndAmount(): Boolean {
        val raw = nameInput.trim()
        if (raw.isEmpty() || amountInput.isNotBlank()) return false
        val parsed = IngredientParser.parse(raw)
        if (parsed.amount != null && parsed.name.isNotBlank() && parsed.name != raw) {
            nameInput = SmartUnitSuggestionPolicy.capitalizeFirst(parsed.name)
            amountInput = if (parsed.amount % 1.0 == 0.0) {
                parsed.amount.toLong().toString()
            } else {
                parsed.amount.toString()
            }
            val inferredUnit = parsed.unit?.let { u ->
                SmartUnitSuggestionPolicy.normalizeUnitToUkrainian(u.name.lowercase())
            }
            if (inferredUnit != null && inferredUnit in unitOptions) {
                selectedUnit = inferredUnit
            }
            return true
        }
        return false
    }

    fun buildIngredientOrNull(): Ingredient? {
        trySmartSplitNameAndAmount()
        val cleanName = SmartUnitSuggestionPolicy.capitalizeFirst(nameInput)
        if (cleanName.isBlank()) return null

        val nonNumeric = selectedUnit.lowercase() in setOf("за смаком", "to taste", "дрібка", "pinch")
        val rawQty = if (nonNumeric) {
            selectedUnit
        } else {
            val cleanAmt = amountInput.trim()
            if (cleanAmt.isBlank()) selectedUnit else "$cleanAmt $selectedUnit"
        }
        val parsedQty = IngredientParser.parseQuantityOnly(rawQty)
        return UnitTokenNormalizer.sanitizeIngredient(
            Ingredient(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                amount = parsedQty.amount,
                amountMax = parsedQty.amountMax,
                unit = parsedQty.unit,
                customUnit = parsedQty.customUnit,
                originalRaw = if (rawQty.isBlank()) cleanName else "$cleanName $rawQty",
            ),
        )
    }

    val canSubmit = nameInput.trim().isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.surface,
        scrimColor = colors.scrim,
        contentWindowInsets = { WindowInsets.ime },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal)
                .padding(bottom = spacing.md)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Text(
                text = stringResource(R.string.ingredient_new_sheet_title),
                style = typography.sectionHeading,
                color = colors.ink,
            )

            // NAME section
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = stringResource(R.string.ingredient_field_name),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.searchBarHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.background)
                        .border(sizes.borderAccent, colors.accent, shapes.buttonLarge)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (nameInput.isEmpty()) {
                        Text(
                            text = stringResource(R.string.review_ingredient_name_hint),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    }
                    BasicTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        singleLine = true,
                        textStyle = typography.bodyMedium.copy(color = colors.ink),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                trySmartSplitNameAndAmount()
                                runCatching { amountFocusRequester.requestFocus() }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester),
                    )
                }

                if (autocompleteChips.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        autocompleteChips.forEach { suggestion ->
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .clickable {
                                        nameInput = SmartUnitSuggestionPolicy.capitalizeFirst(suggestion)
                                        runCatching { amountFocusRequester.requestFocus() }
                                    }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = suggestion,
                                    style = typography.chip,
                                    color = colors.ink,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // AMOUNT + wrapping unit chips section
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                Text(
                    text = stringResource(R.string.ingredient_field_amount),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .width(sizes.newIngredientAmountWidth)
                            .heightIn(min = sizes.searchBarHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.background)
                            .border(sizes.borderThin, colors.outlineStrong, shapes.buttonLarge)
                            .padding(horizontal = spacing.md, vertical = spacing.sm),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (amountInput.isEmpty()) {
                            Text(
                                text = "200",
                                style = typography.sectionHeading,
                                color = colors.inkMuted.copy(alpha = 0.5f),
                            )
                        }
                        BasicTextField(
                            value = amountInput,
                            onValueChange = { amountInput = it },
                            singleLine = true,
                            textStyle = typography.sectionHeading.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    buildIngredientOrNull()?.let { ing ->
                                        onAddIngredient(ing)
                                        onDismiss()
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(amountFocusRequester),
                        )
                    }

                    FlowRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        unitOptions.forEach { unitLabel ->
                            val selected = selectedUnit == unitLabel
                            Box(
                                modifier = Modifier
                                    .heightIn(min = sizes.stepBadge)
                                    .clip(shapes.chip)
                                    .background(if (selected) colors.accent else colors.mascotButtonBackground)
                                    .border(
                                        sizes.borderThin,
                                        if (selected) colors.accent else colors.mascotBadgeBorder,
                                        shapes.chip,
                                    )
                                    .clickable {
                                        selectedUnit = unitLabel
                                        userManuallyPickedUnit = true
                                    }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = unitLabel,
                                    style = typography.chip,
                                    color = if (selected) colors.onAccent else colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }

            // Optional: Link an existing recipe from the Zbirka library as an ingredient/component
            val matchingRecipes = remember(nameInput, availableRecipes) {
                val norm = UkrainianSearchNormalizer.normalize(nameInput)
                if (norm.length < 2 || availableRecipes.isEmpty()) {
                    emptyList()
                } else {
                    availableRecipes
                        .asSequence()
                        .filterNot { it.isEmptyStub }
                        .filter { UkrainianSearchNormalizer.normalize(it.title).contains(norm) }
                        .take(3)
                        .toList()
                }
            }
            if (matchingRecipes.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ingredient_pick_from_zbirka),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    matchingRecipes.forEach { linkedRecipe ->
                        Row(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.mascotButtonBackground)
                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                .clickable {
                                    onAddIngredient(RecipeComponentAndSectionPolicy.createLinkedRecipeIngredient(linkedRecipe))
                                    nameInput = ""
                                    amountInput = ""
                                    onDismiss()
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = linkedRecipe.title,
                                style = typography.chip,
                                color = colors.ink,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.ingredient_from_zbirka_badge),
                                style = typography.caption,
                                color = colors.accent,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(spacing.xs))

            // Bottom 2-button bar: "Додати ще" (outlined) + "Додати" (primary blue)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.outlineStrong, shapes.buttonLarge)
                        .clickable(enabled = canSubmit) {
                            buildIngredientOrNull()?.let { ing ->
                                onAddIngredient(ing)
                                nameInput = ""
                                amountInput = ""
                                userManuallyPickedUnit = false
                                selectedUnit = unitOptions.first()
                                runCatching { nameFocusRequester.requestFocus() }
                            }
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ingredient_action_add_more),
                        style = typography.button,
                        color = if (canSubmit) colors.ink else colors.inkMuted,
                        maxLines = 1,
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(if (canSubmit) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = canSubmit) {
                            buildIngredientOrNull()?.let { ing ->
                                onAddIngredient(ing)
                                onDismiss()
                            }
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.ingredient_action_add),
                        style = typography.button,
                        color = if (canSubmit) colors.onAccent else colors.inkMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun inferDefaultUnitForNewIngredient(name: String, isUkrainian: Boolean): String {
    val norm = UkrainianSearchNormalizer.normalize(name)
    return when {
        norm.contains("яйц") || norm.contains("яєц") || norm.contains("egg") ||
            norm.contains("цибул") || norm.contains("onion") ||
            norm.contains("лимон") || norm.contains("lemon") ||
            norm.contains("банан") || norm.contains("banana") ->
            if (isUkrainian) "шт" else "pcs"
        norm.contains("вод") || norm.contains("молок") || norm.contains("олі") ||
            norm.contains("вершк") || norm.contains("кефір") || norm.contains("бульйон") ||
            norm.contains("оцет") || norm.contains("соус") || norm.contains("сік") ||
            norm.contains("water") || norm.contains("milk") || norm.contains("oil") || norm.contains("cream") ->
            if (isUkrainian) "мл" else "ml"
        norm.contains("сіль") || norm.contains("перец") || norm.contains("спеці") ||
            norm.contains("salt") || norm.contains("pepper") ->
            if (isUkrainian) "за смаком" else "to taste"
        else -> if (isUkrainian) "г" else "g"
    }
}
