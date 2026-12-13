package ua.zbirka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Redesigned Menu Detail screen matching refs/holiday-menu:
 * summary chips (date, dish count, estimated total time), auto-rescaling Guests stepper,
 * Shopping List progress card, context-aware mascot tip, course sections with initial avatars,
 * empty-section placeholders, compact drink chips, festive notes, and Start Cooking CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuDetailScreen(
    menu: Menu,
    availableRecipes: List<Recipe>,
    recipesById: Map<RecipeId, Recipe>,
    shoppingItems: List<ShoppingItem>,
    isUkrainian: Boolean = true,
    onBack: () -> Unit,
    onUpdateMenu: (Menu) -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenRecipe: (RecipeId) -> Unit,
    onStartCookingMenu: (Menu) -> Unit,
    onEditMenu: (Menu) -> Unit,
    onDuplicateMenu: (Menu) -> Unit,
    onDeleteMenu: (Menu) -> Unit = {},
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

    val realRecipes = remember(availableRecipes) { availableRecipes.filterNot { it.isEmptyStub } }
    var notesDraft by remember(menu.id, menu.notes) { mutableStateOf(menu.notes) }
    var pickerCourseId by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val formattedDate = remember(menu.eventDateIso) { formatReadableMenuDate(menu.eventDateIso) }
    val totalMinutes = remember(menu, recipesById) {
        MenuDishLinkPolicy.estimateTotalMinutes(menu, recipesById)
    }
    val approxDurationLabel = remember(totalMinutes, isUkrainian) {
        MenuDishLinkPolicy.formatApproxDuration(totalMinutes, isUkrainian)
    }
    val contextualTip = remember(menu, recipesById, isUkrainian) {
        MenuDishLinkPolicy.buildContextualMenuTip(menu, recipesById, isUkrainian)
    }
    val checkedShoppingCount = remember(shoppingItems) { shoppingItems.count { it.isChecked } }
    val hasLinkedCookableDishes = remember(menu, recipesById) {
        menu.allDishes.any { MenuDishLinkPolicy.isLinkedToExistingRecipe(it, recipesById) }
    }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                // Top Bar: Back + Overflow (...)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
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

                    Box {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.iconControl)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                .clickable { showOverflowMenu = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = colors.surface,
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_edit_recipe), style = typography.bodyMedium, color = colors.ink) },
                                onClick = {
                                    showOverflowMenu = false
                                    onEditMenu(menu)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_duplicate_menu), style = typography.bodyMedium, color = colors.ink) },
                                onClick = {
                                    showOverflowMenu = false
                                    onDuplicateMenu(menu)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.action_delete), style = typography.bodyMedium, color = colors.accent) },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                }

                // Scrollable body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(bottom = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    // 1. Title + compact summary chips (date, dish count, estimated total time)
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = menu.title,
                            style = typography.wordmark,
                            color = colors.ink,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (formattedDate != null) {
                                SummaryPill(text = formattedDate)
                            }
                            SummaryPill(
                                text = stringResource(R.string.menu_dishes_count_only, menu.allDishes.size),
                            )
                            SummaryPill(text = approxDurationLabel)
                        }
                    }

                    // 2. Guests stepper card (auto-recalculates portions)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(horizontal = spacing.md, vertical = spacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.menu_field_guests),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(R.string.menu_guests_auto_rescale_hint),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .background(colors.surfaceMuted)
                                    .clickable(enabled = menu.guestCount > 1) {
                                        val nextGuests = (menu.guestCount - 1).coerceAtLeast(1)
                                        onUpdateMenu(
                                            menu.copy(
                                                guestCount = nextGuests,
                                                updatedAtEpochMs = System.currentTimeMillis(),
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = null,
                                    tint = if (menu.guestCount > 1) colors.ink else colors.inkMuted,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                            Text(
                                text = menu.guestCount.toString(),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable {
                                        val nextGuests = menu.guestCount + 1
                                        onUpdateMenu(
                                            menu.copy(
                                                guestCount = nextGuests,
                                                updatedAtEpochMs = System.currentTimeMillis(),
                                            ),
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    }

                    // 3. Shopping List card with bought progress
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.bannerBackground)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .clickable(onClick = onOpenShoppingList)
                            .padding(horizontal = spacing.md, vertical = spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(CircleShape)
                                .background(colors.accent),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.shopping_title),
                                style = typography.cardTitle,
                                color = colors.bannerText,
                            )
                            Text(
                                text = stringResource(
                                    R.string.menu_shopping_progress,
                                    checkedShoppingCount,
                                    shoppingItems.size,
                                ),
                                style = typography.caption,
                                color = colors.bannerSubtext,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }

                    // 4. Context-aware mascot tip tailored to the menu's dishes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        StrawberryMascot(
                            mood = StrawberryMascotMood.SOUS_CHEF,
                            size = sizes.iconControl,
                            useThemeAccent = true,
                            showHalo = false,
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                        ) {
                            Text(
                                text = contextualTip,
                                style = typography.bodyMedium,
                                color = colors.ink,
                            )
                        }
                    }

                    // 5. Course sections with item counts, "+ Add", initial avatars, empty placeholders, & drink chips
                    menu.courses.sortedBy { it.order }.forEach { course ->
                        val isDrinkCourse = MenuDishLinkPolicy.isDrinksCourse(course)
                        val isDessertCourse = MenuDishLinkPolicy.isDessertsCourse(course)

                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    Text(
                                        text = course.title,
                                        style = typography.sectionHeading,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = course.dishes.size.toString(),
                                        style = typography.sectionHeading,
                                        color = colors.inkMuted,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.mascotButtonBackground)
                                        .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                        .clickable { pickerCourseId = course.id }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = "+ ${stringResource(R.string.menu_add_short)}",
                                        style = typography.chip,
                                        color = colors.accent,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }

                            if (course.dishes.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.card)
                                        .drawBehind {
                                            drawRoundRect(
                                                color = colors.outlineStrong.copy(alpha = 0.6f),
                                                cornerRadius = CornerRadius(radii.card.toPx(), radii.card.toPx()),
                                                style = Stroke(
                                                    width = sizes.borderThin.toPx(),
                                                    pathEffect = PathEffect.dashPathEffect(
                                                        floatArrayOf(
                                                            sizes.dashedBorderDashLength.toPx(),
                                                            sizes.dashedBorderGapLength.toPx(),
                                                        ),
                                                        0f,
                                                    ),
                                                ),
                                            )
                                        }
                                        .clickable { pickerCourseId = course.id }
                                        .padding(horizontal = spacing.md, vertical = spacing.lg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isDessertCourse) {
                                                R.string.menu_empty_course_dessert
                                            } else {
                                                R.string.menu_empty_course_generic
                                            },
                                        ),
                                        style = typography.bodyMedium,
                                        color = colors.inkMuted,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else if (isDrinkCourse) {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    course.dishes.sortedBy { it.order }.forEach { dish ->
                                        val dishTitle = MenuDishLinkPolicy.resolveDishTitle(dish, recipesById)
                                        val isLinked = MenuDishLinkPolicy.isLinkedToExistingRecipe(dish, recipesById)
                                        if (dishTitle.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(shapes.chip)
                                                    .background(colors.surface)
                                                    .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                                    .then(
                                                        if (isLinked) Modifier.clickable { onOpenRecipe(dish.recipeId) }
                                                        else Modifier,
                                                    )
                                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                                            ) {
                                                Text(
                                                    text = dishTitle,
                                                    style = typography.chip,
                                                    color = colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                var liveDishes by remember(course.id) {
                                    mutableStateOf(course.dishes.sortedBy { it.order })
                                }
                                var draggingDishId by remember(course.id) { mutableStateOf<String?>(null) }
                                var dishDragOffsetY by remember(course.id) { mutableFloatStateOf(0f) }
                                val dishHeightsPx = remember(course.id) { mutableStateMapOf<String, Int>() }
                                val dishSpacingPx = with(LocalDensity.current) { spacing.xs.toPx() }

                                LaunchedEffect(course.dishes) {
                                    if (draggingDishId == null) {
                                        liveDishes = course.dishes.sortedBy { it.order }
                                    }
                                }

                                liveDishes.forEachIndexed { dishIdx, dish ->
                                    key(dish.recipeId.value) {
                                        val dishTitle = MenuDishLinkPolicy.resolveDishTitle(dish, recipesById)
                                        val linkedRecipe = if (MenuDishLinkPolicy.isLinkedToExistingRecipe(dish, recipesById)) {
                                            recipesById[dish.recipeId]
                                        } else {
                                            null
                                        }
                                        val initial = dishTitle.firstOrNull()?.uppercaseChar()?.toString() ?: "D"
                                        val avatarBg = if (dishIdx % 2 == 0) colors.mascotButtonBackground else colors.cardTints.butter
                                        val portionsCount = (dish.servingsOverride ?: menu.guestCount).coerceAtLeast(1)
                                        val portionsText = pluralStringResource(
                                            R.plurals.servings_count_plural,
                                            portionsCount,
                                            portionsCount,
                                        )
                                        val durationPart = linkedRecipe?.totalTimeMinutes?.takeIf { it > 0 }?.let { mins ->
                                            " · " + stringResource(R.string.meta_minutes, mins)
                                        }.orEmpty()
                                        val isDragging = draggingDishId == dish.recipeId.value
                                        val animatedElevation by animateFloatAsState(
                                            targetValue = if (isDragging) 14f else 0f,
                                            animationSpec = tween(160),
                                            label = "dish_drag_elevation",
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .zIndex(if (isDragging) 10f else 0f)
                                                .onSizeChanged { dishHeightsPx[dish.recipeId.value] = it.height }
                                                .graphicsLayer {
                                                    translationY = if (isDragging) dishDragOffsetY else 0f
                                                    shadowElevation = animatedElevation
                                                    clip = false
                                                }
                                                .clip(shapes.card)
                                                .background(colors.surface)
                                                .border(
                                                    width = if (isDragging) sizes.borderAccent else sizes.borderThin,
                                                    color = if (isDragging) colors.accent else colors.cardBorder,
                                                    shape = shapes.card,
                                                )
                                                .then(
                                                    if (linkedRecipe != null) {
                                                        Modifier.clickable { onOpenRecipe(linkedRecipe.id) }
                                                    } else {
                                                        Modifier
                                                    },
                                                )
                                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(sizes.iconControl)
                                                    .clip(CircleShape)
                                                    .background(avatarBg),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = initial,
                                                    style = typography.sectionHeading,
                                                    color = colors.accent,
                                                )
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                            ) {
                                                Text(
                                                    text = dishTitle,
                                                    style = typography.cardTitle,
                                                    color = colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "$portionsText$durationPart",
                                                    style = typography.caption,
                                                    color = colors.inkMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            Icon(
                                                imageVector = Icons.Rounded.DragIndicator,
                                                contentDescription = null,
                                                tint = if (isDragging) colors.accent else colors.inkMuted,
                                                modifier = Modifier
                                                    .size(sizes.iconMd)
                                                    .pointerInput(course.id, dish.recipeId.value) {
                                                        detectVerticalDragGestures(
                                                            onDragStart = {
                                                                if (liveDishes.size <= 1) return@detectVerticalDragGestures
                                                                draggingDishId = dish.recipeId.value
                                                                dishDragOffsetY = 0f
                                                            },
                                                            onDragEnd = {
                                                                val finalOrder = liveDishes.mapIndexed { i, d -> d.copy(order = i + 1) }
                                                                draggingDishId = null
                                                                dishDragOffsetY = 0f
                                                                val updatedCourses = menu.courses.map { c ->
                                                                    if (c.id == course.id) c.copy(dishes = finalOrder) else c
                                                                }
                                                                onUpdateMenu(
                                                                    menu.copy(
                                                                        courses = updatedCourses,
                                                                        updatedAtEpochMs = System.currentTimeMillis(),
                                                                    ),
                                                                )
                                                            },
                                                            onDragCancel = {
                                                                draggingDishId = null
                                                                dishDragOffsetY = 0f
                                                                liveDishes = course.dishes.sortedBy { it.order }
                                                            },
                                                            onVerticalDrag = { change, dragAmount ->
                                                                if (liveDishes.size <= 1) return@detectVerticalDragGestures
                                                                change.consume()
                                                                dishDragOffsetY += dragAmount
                                                                val currentIdx = liveDishes.indexOfFirst { it.recipeId.value == dish.recipeId.value }
                                                                if (currentIdx != -1) {
                                                                    while (dishDragOffsetY > 0f && currentIdx < liveDishes.lastIndex) {
                                                                        val idxNow = liveDishes.indexOfFirst { it.recipeId.value == dish.recipeId.value }
                                                                        if (idxNow == -1 || idxNow >= liveDishes.lastIndex) break
                                                                        val nextDish = liveDishes[idxNow + 1]
                                                                        val stepH = (dishHeightsPx[nextDish.recipeId.value] ?: 140).toFloat() + dishSpacingPx
                                                                        if (dishDragOffsetY > stepH * 0.45f) {
                                                                            val mutable = liveDishes.toMutableList()
                                                                            val moved = mutable.removeAt(idxNow)
                                                                            mutable.add(idxNow + 1, moved)
                                                                            liveDishes = mutable
                                                                            dishDragOffsetY -= stepH
                                                                        } else {
                                                                            break
                                                                        }
                                                                    }
                                                                    while (dishDragOffsetY < 0f && currentIdx > 0) {
                                                                        val idxNow = liveDishes.indexOfFirst { it.recipeId.value == dish.recipeId.value }
                                                                        if (idxNow <= 0) break
                                                                        val prevDish = liveDishes[idxNow - 1]
                                                                        val stepH = (dishHeightsPx[prevDish.recipeId.value] ?: 140).toFloat() + dishSpacingPx
                                                                        if (dishDragOffsetY < -stepH * 0.45f) {
                                                                            val mutable = liveDishes.toMutableList()
                                                                            val moved = mutable.removeAt(idxNow)
                                                                            mutable.add(idxNow - 1, moved)
                                                                            liveDishes = mutable
                                                                            dishDragOffsetY += stepH
                                                                        } else {
                                                                            break
                                                                        }
                                                                    }
                                                                }
                                                            },
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Festive notes ("СВЯТКОВІ НОТАТКИ")
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = stringResource(R.string.menu_festive_notes_label),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.menuNotesMinHeight)
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(spacing.md),
                        ) {
                            if (notesDraft.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.menu_festive_notes_placeholder),
                                    style = typography.body,
                                    color = colors.inkMuted,
                                )
                            }
                            BasicTextField(
                                value = notesDraft,
                                onValueChange = { updated ->
                                    notesDraft = updated
                                    onUpdateMenu(
                                        menu.copy(
                                            notes = updated,
                                            updatedAtEpochMs = System.currentTimeMillis(),
                                        ),
                                    )
                                },
                                textStyle = typography.body.copy(color = colors.ink),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Bottom pinned "Start cooking" CTA with crisp top border
                HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background)
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(if (hasLinkedCookableDishes) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = hasLinkedCookableDishes) {
                                onStartCookingMenu(menu)
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (hasLinkedCookableDishes) colors.onAccent else colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                        Spacer(modifier = Modifier.width(spacing.xs))
                        Text(
                            text = stringResource(R.string.menu_start_cooking_cta),
                            style = typography.button,
                            color = if (hasLinkedCookableDishes) colors.onAccent else colors.inkMuted,
                        )
                    }
                }
            }

            // Dish picker overlay (links existing library recipes or adds clean unlinked menu entry — zero empty recipes!)
            val activeCourseId = pickerCourseId
            if (activeCourseId != null) {
                val activeCourse = menu.courses.firstOrNull { it.id == activeCourseId }
                if (activeCourse != null) {
                    DishPickerOverlay(
                        availableRecipes = realRecipes,
                        selectedRecipeIds = activeCourse.dishes.map { it.recipeId }.toSet(),
                        onToggleRecipe = { recipeId ->
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == activeCourseId) {
                                    val exists = c.dishes.any { it.recipeId == recipeId }
                                    val updatedDishes = if (exists) {
                                        c.dishes.filterNot { it.recipeId == recipeId }
                                    } else {
                                        c.dishes + MenuDish(
                                            recipeId = recipeId,
                                            order = c.dishes.size + 1,
                                            servingsOverride = menu.guestCount,
                                        )
                                    }
                                    c.copy(dishes = updatedDishes.mapIndexed { i, d -> d.copy(order = i + 1) })
                                } else {
                                    c
                                }
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onAddCustomDish = { customTitle ->
                            val matched = MenuDishLinkPolicy.findBestMatchingRecipe(customTitle, realRecipes)
                            val newDish = if (matched != null) {
                                MenuDish(recipeId = matched.id, order = activeCourse.dishes.size + 1, servingsOverride = menu.guestCount)
                            } else {
                                MenuDishLinkPolicy.createUnlinkedDish(
                                    title = customTitle,
                                    order = activeCourse.dishes.size + 1,
                                    servingsOverride = menu.guestCount,
                                )
                            }
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == activeCourseId) c.copy(dishes = c.dishes + newDish) else c
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onDismiss = { pickerCourseId = null },
                    )
                }
            }

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = menu.title,
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDeleteConfirm = false
                                onDeleteMenu(menu)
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
                        TextButton(onClick = { showDeleteConfirm = false }) {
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
private fun SummaryPill(text: String) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .clip(shapes.chip)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
    ) {
        Text(
            text = text,
            style = typography.chip,
            color = colors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}
