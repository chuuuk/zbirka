package ua.zbirka.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.IngredientExplanation
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.IngredientGroupingPolicy
import ua.zbirka.app.domain.policy.PortionScaler
import ua.zbirka.app.domain.policy.RecipeTextFormatter
import ua.zbirka.app.domain.policy.UncommonIngredientPolicy
import ua.zbirka.app.ui.components.DashedIngredientNameText
import ua.zbirka.app.ui.components.HighlightedStepInstructionText
import ua.zbirka.app.ui.components.IngredientTooltipDialog
import ua.zbirka.app.ui.components.RecipeCoverArtwork
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.difficultyLabel
import ua.zbirka.app.ui.components.formatIngredientQuantity
import ua.zbirka.app.ui.components.formatShortTimerLabel
import ua.zbirka.app.ui.components.zbirkaMarquee
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Recipe Detail screen matching design_refs/recipe.png.
 * Features overlapping rounded content sheet, live portion rescaling via PortionScaler,
 * checkable grouped ingredients, numbered steps with timer chips, linked prep-recipes,
 * and Cook + Add to shopping list actions.
 */
@Composable
fun RecipeDetailScreen(
    recipe: Recipe,
    linkedRecipesResolved: Map<RecipeId, Recipe>,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onStartCookMode: (Recipe) -> Unit,
    onAddToShoppingList: (Recipe) -> Unit,
    onOpenShoppingList: () -> Unit = {},
    onManageListsForRecipe: () -> Unit = {},
    onDeleteRecipe: (Recipe) -> Unit = {},
    onGenerateRecipeWithAi: ((Recipe) -> Unit)? = null,
    onFillRecipeManually: ((Recipe) -> Unit)? = null,
    onEditRecipe: ((Recipe) -> Unit)? = onFillRecipeManually,
    onStartStepTimer: (label: String, seconds: Int) -> Unit,
    onOpenLinkedRecipe: (RecipeId) -> Unit,
    onSelectTag: (String) -> Unit = {},
    onResolveIngredientTooltip: (suspend (ingredientName: String, recipeTitle: String) -> Result<IngredientExplanation>)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var targetServings by remember(recipe.id) { mutableIntStateOf(recipe.servings.coerceAtLeast(1)) }
    val scaledRecipe = remember(recipe, targetServings) {
        val scaled = PortionScaler.scaleRecipe(recipe, targetServings)
        scaled.copy(ingredientGroups = IngredientGroupingPolicy.organizeGroups(scaled.ingredientGroups))
    }
    var checkedIngredientKeys by remember(recipe.id) { mutableStateOf(setOf<String>()) }
    var addedToShoppingFeedback by remember(recipe.id, targetServings) { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember(recipe.id) { mutableStateOf(false) }
    var showSourceConfirmDialog by remember(recipe.id) { mutableStateOf(false) }
    val sourceUrl = remember(recipe.sourceUrl) {
        recipe.sourceUrl?.trim()?.takeIf { it.isNotEmpty() }
    }
    val highlightedIngredients = remember(recipe) {
        UncommonIngredientPolicy.selectHighlightableIngredients(recipe.allIngredients, maxCount = 3)
    }
    val highlightedLower = remember(highlightedIngredients) {
        highlightedIngredients.map { it.lowercase() }.toSet()
    }
    var activeTooltipIngredient by remember(recipe.id) { mutableStateOf<String?>(null) }
    var tooltipExplanation by remember(recipe.id) { mutableStateOf<IngredientExplanation?>(null) }
    var tooltipLoading by remember(recipe.id) { mutableStateOf(false) }
    var tooltipError by remember(recipe.id) { mutableStateOf<String?>(null) }

    fun openIngredientTooltip(ingredientName: String) {
        val resolver = onResolveIngredientTooltip ?: return
        activeTooltipIngredient = ingredientName
        tooltipExplanation = null
        tooltipError = null
        tooltipLoading = true
        scope.launch {
            val result = resolver(ingredientName, recipe.title)
            if (activeTooltipIngredient == ingredientName) {
                tooltipLoading = false
                result.onSuccess { explanation ->
                    tooltipExplanation = explanation
                }.onFailure { err ->
                    tooltipError = err.message
                }
            }
        }
    }

    val scrollState = rememberScrollState()

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(bottom = spacing.bottomBarClearance),
            ) {
                // Hero cover with floating top bar (clickable when recipe has a source URL, without play overlay)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.detailHeroHeight),
                ) {
                    RecipeCoverArtwork(
                        recipe = recipe,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (sourceUrl != null) {
                                    Modifier.clickable { showSourceConfirmDialog = true }
                                } else {
                                    Modifier
                                },
                            ),
                    )

                    // Top gradient scrim under status bar so system clock & icons remain legible over bright/busy covers
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        colors.background.copy(alpha = 0.78f),
                                        colors.background.copy(alpha = 0.32f),
                                        androidx.compose.ui.graphics.Color.Transparent,
                                    ),
                                ),
                            )
                            .statusBarsPadding()
                            .height(sizes.iconControl),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.iconControl)
                                .background(colors.surface)
                                .clickable(onClick = onBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.action_back),
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }

                        val unitLabels = mapOf(
                            MeasurementUnit.G to stringResource(R.string.unit_g),
                            MeasurementUnit.KG to stringResource(R.string.unit_kg),
                            MeasurementUnit.ML to stringResource(R.string.unit_ml),
                            MeasurementUnit.L to stringResource(R.string.unit_l),
                            MeasurementUnit.TSP to stringResource(R.string.unit_tsp),
                            MeasurementUnit.TBSP to stringResource(R.string.unit_tbsp),
                            MeasurementUnit.CUP to stringResource(R.string.unit_cup),
                            MeasurementUnit.PCS to stringResource(R.string.unit_pcs),
                            MeasurementUnit.PINCH to stringResource(R.string.unit_pinch),
                            MeasurementUnit.TO_TASTE to stringResource(R.string.unit_to_taste),
                        )
                        val shareTimeLabel = stringResource(R.string.meta_minutes, scaledRecipe.totalTimeMinutes)
                        val shareServingsLabel = "${stringResource(R.string.stat_servings)}: $targetServings"
                        val shareIngredientsHeader = stringResource(R.string.section_ingredients)
                        val shareStepsHeader = stringResource(R.string.section_steps)

                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.iconControl)
                                    .clip(shapes.iconControl)
                                    .background(colors.surface)
                                    .clickable {
                                        val plainText = RecipeTextFormatter.formatForSharing(
                                            recipe = scaledRecipe,
                                            unitLabels = unitLabels,
                                            timeLabel = shareTimeLabel,
                                            servingsLabel = shareServingsLabel,
                                            ingredientsHeader = shareIngredientsHeader,
                                            stepsHeader = shareStepsHeader,
                                        )
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, scaledRecipe.title)
                                            putExtra(Intent.EXTRA_TEXT, plainText)
                                        }
                                        launchIntentSafely(context, Intent.createChooser(shareIntent, scaledRecipe.title))
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.action_share_recipe),
                                    tint = colors.ink,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(sizes.iconControl)
                                    .clip(shapes.iconControl)
                                    .background(colors.surface)
                                    .clickable(onClick = onManageListsForRecipe),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = stringResource(R.string.lists_assign_title),
                                    tint = colors.ink,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(sizes.iconControl)
                                    .clip(shapes.iconControl)
                                    .background(colors.surface)
                                    .clickable(onClick = onToggleFavorite),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = stringResource(R.string.action_favorite),
                                    tint = if (recipe.isFavorite) colors.favorite else colors.ink,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                            }
                        }
                    }
                }

                // Overlapping opaque rounded content sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset(y = -spacing.sheetOverlapOffset)
                        .clip(shapes.sheetTop)
                        .background(colors.background)
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg),
                ) {
                    // Tag chips (first chip in active accent)
                    if (recipe.tags.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            recipe.tags.forEachIndexed { idx, tag ->
                                val isPrimary = idx == 0
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(if (isPrimary) colors.accent else colors.background)
                                        .then(
                                            if (isPrimary) {
                                                Modifier
                                            } else {
                                                Modifier.border(sizes.borderThin, colors.outline, shapes.chip)
                                            },
                                        )
                                        .clickable { onSelectTag(tag.name) }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = tag.name,
                                        style = typography.chip,
                                        color = if (isPrimary) colors.onAccent else colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.zbirkaMarquee(),
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(spacing.sm))
                    }

                    Text(
                        text = recipe.title,
                        style = typography.screenTitle,
                        color = colors.ink,
                    )

                    Spacer(modifier = Modifier.height(spacing.md))

                    // 3 Stat cards: Time, Servings, Difficulty
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        RecipeStatCard(
                            icon = Icons.Rounded.Schedule,
                            value = stringResource(R.string.meta_minutes, recipe.totalTimeMinutes),
                            label = stringResource(R.string.stat_time),
                            modifier = Modifier.weight(1f),
                        )
                        RecipeStatCard(
                            icon = Icons.Rounded.Group,
                            value = targetServings.toString(),
                            label = stringResource(R.string.stat_servings),
                            modifier = Modifier.weight(1f),
                        )
                        RecipeStatCard(
                            icon = Icons.Rounded.LocalFireDepartment,
                            value = difficultyLabel(recipe.difficulty),
                            label = stringResource(R.string.stat_difficulty),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (recipe.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(spacing.md))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(spacing.md),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            StrawberryMascot(
                                mood = StrawberryMascotMood.SOUS_CHEF,
                                size = sizes.mascotSm,
                                useThemeAccent = true,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Text(
                                    text = stringResource(R.string.recipe_tip_label),
                                    style = typography.overline,
                                    color = colors.accent,
                                )
                                Text(
                                    text = recipe.description,
                                    style = typography.body,
                                    color = colors.ink,
                                )
                            }
                        }
                    }

                    // Prominent quick-create/build card for empty or menu-stub recipes
                    val isIncompleteRecipe = recipe.isEmptyStub ||
                        (recipe.allIngredients.isEmpty() && recipe.steps.isEmpty())
                    if (isIncompleteRecipe && (onGenerateRecipeWithAi != null || onFillRecipeManually != null)) {
                        Spacer(modifier = Modifier.height(spacing.lg))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.bannerBackground)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Text(
                                text = stringResource(R.string.recipe_incomplete_title),
                                style = typography.sectionHeading,
                                color = colors.bannerText,
                            )
                            Text(
                                text = stringResource(R.string.recipe_incomplete_body),
                                style = typography.body,
                                color = colors.bannerSubtext,
                            )
                            if (onGenerateRecipeWithAi != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(sizes.primaryActionHeight)
                                        .clip(shapes.buttonLarge)
                                        .background(colors.accent)
                                        .clickable { onGenerateRecipeWithAi(recipe) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Spacer(modifier = Modifier.width(spacing.xs))
                                    Text(
                                        text = stringResource(R.string.recipe_incomplete_generate_ai),
                                        style = typography.button,
                                        color = colors.onAccent,
                                    )
                                }
                            }
                            if (onFillRecipeManually != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(sizes.primaryActionHeight)
                                        .clip(shapes.buttonLarge)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                                        .clickable { onFillRecipeManually(recipe) },
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Spacer(modifier = Modifier.width(spacing.xs))
                                    Text(
                                        text = stringResource(R.string.recipe_incomplete_fill_manual),
                                        style = typography.button,
                                        color = colors.ink,
                                    )
                                }
                            }
                        }
                    }

                    // Ingredients section + interactive servings stepper
                    if (!isIncompleteRecipe || scaledRecipe.ingredientGroups.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(spacing.lg))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.section_ingredients),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                        ServingsStepper(
                            servings = targetServings,
                            onDecrease = { if (targetServings > 1) targetServings -= 1 },
                            onIncrease = { targetServings += 1 },
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.sm))

                    scaledRecipe.ingredientGroups.forEachIndexed { groupIdx, group ->
                        if (!group.title.isNullOrBlank()) {
                            Text(
                                text = group.title,
                                style = typography.overline,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(top = spacing.xs, bottom = spacing.xs),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateContentSize(animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS))
                                .clip(shapes.card)
                                .background(colors.surface)
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                        ) {
                            group.ingredients.forEachIndexed { ingIdx, ingredient ->
                                val key = "${groupIdx}_${ingIdx}_${ingredient.name}"
                                val isChecked = key in checkedIngredientKeys
                                val isSectionRow = ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy.isSectionDivider(ingredient)
                                val linkedIngRecipeId = ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy.extractLinkedRecipeId(ingredient)

                                if (isSectionRow) {
                                    ua.zbirka.app.ui.components.DashedLabelDivider(
                                        label = ingredient.name,
                                    )
                                } else Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.iconControl)
                                        .clickable {
                                            if (linkedIngRecipeId != null) {
                                                onOpenLinkedRecipe(linkedIngRecipeId)
                                            } else {
                                                checkedIngredientKeys = if (isChecked) {
                                                    checkedIngredientKeys - key
                                                } else {
                                                    checkedIngredientKeys + key
                                                }
                                            }
                                        }
                                        .padding(vertical = spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.checkboxSize)
                                            .clip(CircleShape)
                                            .background(if (isChecked) colors.accent else colors.surface)
                                            .then(
                                                if (isChecked) {
                                                    Modifier
                                                } else {
                                                    Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (isChecked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = colors.onAccent,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(spacing.sm))

                                    Column(modifier = Modifier.weight(1f)) {
                                        DashedIngredientNameText(
                                            text = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(ingredient.name),
                                            isChecked = isChecked,
                                            isHighlighted = onResolveIngredientTooltip != null &&
                                                ingredient.name.trim().lowercase() in highlightedLower,
                                            onTooltipClick = { openIngredientTooltip(ingredient.name) },
                                        )
                                        if (linkedIngRecipeId != null) {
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
                                    }

                                    Spacer(modifier = Modifier.width(spacing.sm))

                                    if (linkedIngRecipeId == null) {
                                        Text(
                                            text = formatIngredientQuantity(ingredient),
                                            style = typography.cardTitle,
                                            color = if (isChecked) colors.inkMuted else colors.ink,
                                        )
                                    }
                                }

                                val isNextSectionRow = group.ingredients.getOrNull(ingIdx + 1)
                                    ?.let(ua.zbirka.app.domain.policy.RecipeComponentAndSectionPolicy::isSectionDivider) == true
                                if (!isSectionRow && ingIdx < group.ingredients.lastIndex && !isNextSectionRow) {
                                    HorizontalDivider(
                                        thickness = sizes.borderThin,
                                        color = colors.outline,
                                    )
                                }
                            }
                        }

                        if (groupIdx < scaledRecipe.ingredientGroups.lastIndex) {
                            Spacer(modifier = Modifier.height(spacing.sm))
                        }
                    }

                    // Subtle hint when user marks ingredients they already have at home
                    if (checkedIngredientKeys.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(spacing.xs))
                        Text(
                            text = stringResource(R.string.recipe_already_at_home_hint),
                            style = typography.caption,
                            color = colors.inkMuted,
                        )
                    }

                    // Subtle, compact "Add to shopping list" action placed directly below ingredients
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.minTouchTarget)
                            .clip(shapes.button)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.button)
                            .clickable {
                                if (addedToShoppingFeedback) {
                                    onOpenShoppingList()
                                } else {
                                    val filteredGroups = scaledRecipe.ingredientGroups.mapIndexedNotNull { groupIdx, group ->
                                        val remaining = group.ingredients.filterIndexed { ingIdx, ingredient ->
                                            val key = "${groupIdx}_${ingIdx}_${ingredient.name}"
                                            key !in checkedIngredientKeys
                                        }
                                        if (remaining.isEmpty()) null else group.copy(ingredients = remaining)
                                    }
                                    val recipeForShopping = if (checkedIngredientKeys.isNotEmpty() && filteredGroups.isNotEmpty()) {
                                        scaledRecipe.copy(ingredientGroups = filteredGroups)
                                    } else {
                                        scaledRecipe
                                    }
                                    onAddToShoppingList(recipeForShopping)
                                    addedToShoppingFeedback = true
                                }
                            }
                            .padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (addedToShoppingFeedback) Icons.Rounded.Check else Icons.Rounded.ShoppingCart,
                            contentDescription = null,
                            tint = if (addedToShoppingFeedback) colors.accent else colors.inkMuted,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(
                                if (addedToShoppingFeedback) R.string.action_already_in_shopping else R.string.action_add_to_shopping,
                            ),
                            style = typography.chip,
                            color = if (addedToShoppingFeedback) colors.accent else colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    }

                    // Directions section
                    if (recipe.steps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(spacing.lg))
                        Text(
                            text = stringResource(R.string.section_steps),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                        Spacer(modifier = Modifier.height(spacing.sm))

                        Column(verticalArrangement = Arrangement.spacedBy(spacing.md)) {
                            recipe.steps.sortedBy { it.order }.forEachIndexed { idx, step ->
                                val stepNumber = if (step.order > 0) step.order else idx + 1
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                            text = stepNumber.toString(),
                                            style = typography.stepBadge,
                                            color = colors.onAccent,
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(spacing.sm))

                                    Column(modifier = Modifier.weight(1f)) {
                                        if (!step.title.isNullOrBlank()) {
                                            Text(
                                                text = step.title,
                                                style = typography.cardTitle,
                                                color = colors.ink,
                                            )
                                            Spacer(modifier = Modifier.height(spacing.xxs))
                                        }
                                        HighlightedStepInstructionText(
                                            instruction = step.instruction,
                                            highlightedIngredients = if (onResolveIngredientTooltip != null) {
                                                highlightedIngredients
                                            } else {
                                                emptyList()
                                            },
                                            style = typography.body,
                                            color = colors.ink,
                                            onIngredientClick = { openIngredientTooltip(it) },
                                        )

                                        val timerSec = step.timerSeconds
                                        if (timerSec != null && timerSec > 0) {
                                            Spacer(modifier = Modifier.height(spacing.xs))
                                            val timerLabel = step.title?.takeIf { it.isNotBlank() } ?: recipe.title
                                            Row(
                                                modifier = Modifier
                                                    .clip(shapes.chip)
                                                    .background(colors.surfaceMuted)
                                                    .border(sizes.borderThin, colors.outline, shapes.chip)
                                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Timer,
                                                    contentDescription = null,
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(sizes.iconSm),
                                                )
                                                Spacer(modifier = Modifier.width(spacing.xs))
                                                Text(
                                                    text = stringResource(
                                                        R.string.step_timer_chip,
                                                        formatShortTimerLabel(timerSec),
                                                    ),
                                                    style = typography.chip,
                                                    color = colors.ink,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Linked prep-recipes
                    if (recipe.linkedRecipes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(spacing.lg))
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                            recipe.linkedRecipes.forEach { link ->
                                val linkedTitle = linkedRecipesResolved[link.linkedRecipeId]?.title
                                    ?: link.label
                                    ?: link.linkedRecipeId.value
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.card)
                                        .background(colors.bannerBackground)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                        .clickable { onOpenLinkedRecipe(link.linkedRecipeId) }
                                        .padding(spacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.linked_recipe_label),
                                            style = typography.overline,
                                            color = colors.accent,
                                        )
                                        Spacer(modifier = Modifier.height(spacing.xxs))
                                        Text(
                                            text = linkedTitle,
                                            style = typography.cardTitle,
                                            color = colors.bannerText,
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.zbirkaMarquee(),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(spacing.sm))
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.minTouchTarget)
                                            .clip(shapes.iconControl)
                                            .background(colors.accent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(sizes.iconMd),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Original source attribution link (Instagram / video / web) at bottom of recipe
                    if (sourceUrl != null) {
                        Spacer(modifier = Modifier.height(spacing.lg))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.outline, shapes.card)
                                .clickable {
                                    showSourceConfirmDialog = true
                                }
                                .padding(spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.recipe_source_label),
                                    style = typography.overline,
                                    color = colors.inkMuted,
                                )
                                Spacer(modifier = Modifier.height(spacing.xxs))
                                Text(
                                    text = stringResource(R.string.recipe_open_source),
                                    style = typography.cardTitle,
                                    color = colors.ink,
                                )
                                Text(
                                    text = sourceUrl,
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(spacing.sm))
                            Box(
                                modifier = Modifier
                                    .size(sizes.minTouchTarget)
                                    .clip(shapes.iconControl)
                                    .background(colors.accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = stringResource(R.string.recipe_open_source),
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    }

                    // Delete recipe action placed cleanly at the bottom of scrollable content above sticky bar
                    Spacer(modifier = Modifier.height(spacing.lg))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                            .clickable { showDeleteConfirmDialog = true },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = colors.inkMuted,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = typography.button,
                            color = colors.inkMuted,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.md))
                }
            }

            // Protective status bar scrim on scroll so titles & step badges never collide with system status bar icons
            val statusScrimAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (scrollState.value > 40) 1f else 0f,
                animationSpec = androidx.compose.animation.core.tween(180),
                label = "detail_status_scrim_alpha",
            )
            if (statusScrimAlpha > 0.01f) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background.copy(alpha = statusScrimAlpha))
                            .statusBarsPadding(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(spacing.md)
                            .background(
                                androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        colors.background.copy(alpha = statusScrimAlpha),
                                        androidx.compose.ui.graphics.Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                }
            }

            if (showDeleteConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirmDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.recipe_delete_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.recipe_delete_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteConfirmDialog = false
                                onDeleteRecipe(recipe)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_delete),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteConfirmDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            if (showSourceConfirmDialog && sourceUrl != null) {
                AlertDialog(
                    onDismissRequest = { showSourceConfirmDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.recipe_source_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.recipe_source_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSourceConfirmDialog = false
                                launchIntentSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse(sourceUrl)))
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.action_ok),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSourceConfirmDialog = false }) {
                            Text(
                                text = stringResource(R.string.action_return),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            val tooltipName = activeTooltipIngredient
            if (tooltipName != null) {
                IngredientTooltipDialog(
                    ingredientName = tooltipName,
                    isLoading = tooltipLoading,
                    explanation = tooltipExplanation,
                    errorMessage = tooltipError,
                    onDismiss = { activeTooltipIngredient = null },
                )
            }

            // Sticky opaque bottom bar with crisp top border: neutral Edit + primary accent Cook (adapts for large font scales)
            val isLargeFontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(colors.background),
            ) {
                HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                if (isLargeFontScale) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.surfaceMuted)
                                .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                                .clickable(enabled = onEditRecipe != null) {
                                    onEditRecipe?.invoke(recipe)
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.action_edit_recipe),
                                style = typography.button,
                                color = colors.ink,
                                maxLines = 2,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable { onStartCookMode(scaledRecipe) }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                            Spacer(modifier = Modifier.width(spacing.xxs))
                            Text(
                                text = stringResource(R.string.action_cook),
                                style = typography.button,
                                color = colors.onAccent,
                                maxLines = 2,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.surfaceMuted)
                                .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                                .clickable(enabled = onEditRecipe != null) {
                                    onEditRecipe?.invoke(recipe)
                                }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Spacer(modifier = Modifier.width(spacing.xs))
                            Text(
                                text = stringResource(R.string.action_edit_recipe),
                                style = typography.button,
                                color = colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable { onStartCookMode(scaledRecipe) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                            Spacer(modifier = Modifier.width(spacing.xxs))
                            Text(
                                text = stringResource(R.string.action_cook),
                                style = typography.button,
                                color = colors.onAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeStatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
    Column(
        modifier = modifier
            .heightIn(min = sizes.minTouchTarget)
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .padding(spacing.sm),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(sizes.iconSm),
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = value,
            style = typography.cardTitle,
            color = colors.ink,
            maxLines = if (isLargeFont) 2 else 1,
            softWrap = isLargeFont,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(spacing.xxs))
        Text(
            text = label,
            style = typography.caption,
            color = colors.inkMuted,
            maxLines = if (isLargeFont) 2 else 1,
            softWrap = isLargeFont,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ServingsStepper(
    servings: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Row(
        modifier = Modifier
            .clip(shapes.chip)
            .background(colors.surface)
            .padding(spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .background(colors.surfaceMuted)
                .clickable(onClick = onDecrease),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = stringResource(R.string.action_decrease_servings),
                tint = colors.ink,
                modifier = Modifier.size(sizes.iconSm),
            )
        }

        Text(
            text = pluralStringResource(R.plurals.servings_count_plural, servings, servings),
            style = typography.chip,
            color = colors.ink,
            modifier = Modifier.padding(horizontal = spacing.sm),
        )

        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .background(colors.accent)
                .clickable(onClick = onIncrease),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_increase_servings),
                tint = colors.onAccent,
                modifier = Modifier.size(sizes.iconSm),
            )
        }
    }
}
