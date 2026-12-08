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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.ui.components.RecipeCoverArtwork
import ua.zbirka.app.ui.components.SwipeToDeleteRow
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.time.LocalDate

/**
 * Menu Detail screen showing countdown, live guest count stepper, Shared Shopping List card,
 * courses with reorderable/removable dishes, dashed "Add dish from library" button,
 * editable Festival notes, and Start cooking / Duplicate / Edit / Delete actions.
 */
@Composable
fun MenuDetailScreen(
    menu: Menu,
    availableRecipes: List<Recipe>,
    recipesById: Map<RecipeId, Recipe>,
    shoppingItems: List<ShoppingItem>,
    onBack: () -> Unit,
    onUpdateMenu: (Menu) -> Unit,
    onOpenShoppingList: () -> Unit,
    onOpenRecipe: (RecipeId) -> Unit,
    onStartCookingMenu: (Menu) -> Unit,
    onEditMenu: (Menu) -> Unit,
    onDuplicateMenu: (Menu) -> Unit,
    onDeleteMenu: (Menu) -> Unit,
    todayIso: String = LocalDate.now().toString(),
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

    val daysUntil = remember(menu.eventDateIso, todayIso) {
        MenuSchedulePolicy.daysUntilEvent(menu.eventDateIso, todayIso)
    }
    var pickingCourseId by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var notesDraft by remember(menu.id, menu.notes) { mutableStateOf(menu.notes) }

    val checkedCount = shoppingItems.count { it.isChecked }
    val totalDishes = menu.allDishes.size

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenHorizontal)
                    .padding(top = spacing.xs, bottom = spacing.bottomBarClearance),
            ) {
                // Top action bar: Back + Edit / Duplicate / Delete
                Row(
                    modifier = Modifier.fillMaxWidth(),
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

                    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        MenuTopIconButton(
                            icon = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit_menu),
                            onClick = { onEditMenu(menu) },
                        )
                        MenuTopIconButton(
                            icon = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.action_duplicate_menu),
                            onClick = { onDuplicateMenu(menu) },
                        )
                        MenuTopIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_menu),
                            onClick = { showDeleteConfirm = true },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                if (daysUntil != null) {
                    Box(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.accent)
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Text(
                            text = countdownLabel(daysUntil),
                            style = typography.chip,
                            color = colors.onAccent,
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.sm))
                }

                Text(
                    text = menu.title,
                    style = typography.screenTitle,
                    color = colors.ink,
                )

                Spacer(modifier = Modifier.height(spacing.xs))

                val datePrefix = menu.eventDateIso?.let { "$it · " }.orEmpty()
                Text(
                    text = datePrefix + stringResource(R.string.menu_dishes_count, totalDishes),
                    style = typography.caption,
                    color = colors.inkMuted,
                )

                Spacer(modifier = Modifier.height(spacing.md))

                // Interactive guest count stepper card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .padding(horizontal = spacing.md, vertical = spacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.menu_field_guests),
                        style = typography.bodyMedium,
                        color = colors.ink,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(CircleShape)
                                .background(colors.surfaceMuted)
                                .clickable {
                                    if (menu.guestCount > 1) {
                                        onUpdateMenu(
                                            menu.copy(
                                                guestCount = menu.guestCount - 1,
                                                updatedAtEpochMs = System.currentTimeMillis(),
                                            ),
                                        )
                                    }
                                },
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
                            text = stringResource(R.string.menu_guests_count, menu.guestCount),
                            style = typography.chip,
                            color = colors.ink,
                            modifier = Modifier.padding(horizontal = spacing.sm),
                        )

                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable {
                                    onUpdateMenu(
                                        menu.copy(
                                            guestCount = menu.guestCount + 1,
                                            updatedAtEpochMs = System.currentTimeMillis(),
                                        ),
                                    )
                                },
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

                Spacer(modifier = Modifier.height(spacing.md))

                // Shared Shopping List entry card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.bannerBackground)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .clickable(onClick = onOpenShoppingList)
                        .padding(spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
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
                                imageVector = Icons.Rounded.ShoppingCart,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                        }
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Column {
                            Text(
                                text = stringResource(R.string.menu_shopping_card_title),
                                style = typography.cardTitle,
                                color = colors.bannerText,
                            )
                            Text(
                                text = stringResource(
                                    R.string.menu_shopping_card_subtitle,
                                    checkedCount,
                                    shoppingItems.size,
                                ),
                                style = typography.caption,
                                color = colors.bannerSubtext,
                            )
                        }
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Courses & dish rows
                Column(verticalArrangement = Arrangement.spacedBy(spacing.lg)) {
                    menu.courses.sortedBy { it.order }.forEach { course ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = course.title,
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.sm))

                            val sortedDishes = course.dishes.sortedBy { it.order }
                            Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                sortedDishes.forEachIndexed { dishIdx, dish ->
                                    val recipe = recipesById[dish.recipeId]
                                    if (recipe != null) {
                                        val effectiveServings = dish.servingsOverride ?: menu.guestCount
                                        val removeDishAction = {
                                            val remaining = sortedDishes
                                                .filterNot { it.recipeId == dish.recipeId }
                                                .mapIndexed { i, d -> d.copy(order = i + 1) }
                                            onUpdateMenu(
                                                menu.copy(
                                                    courses = menu.courses.map { c ->
                                                        if (c.id == course.id) c.copy(dishes = remaining) else c
                                                    },
                                                    updatedAtEpochMs = System.currentTimeMillis(),
                                                ),
                                            )
                                        }
                                        SwipeToDeleteRow(onDelete = removeDishAction) {
                                            MenuDishRow(
                                                recipe = recipe,
                                                servings = effectiveServings,
                                                canMoveUp = dishIdx > 0,
                                                canMoveDown = dishIdx < sortedDishes.lastIndex,
                                                onOpen = { onOpenRecipe(recipe.id) },
                                                onMoveUp = {
                                                    val reordered = sortedDishes.toMutableList()
                                                    val moved = reordered.removeAt(dishIdx)
                                                    reordered.add(dishIdx - 1, moved)
                                                    onUpdateMenu(
                                                        menu.copy(
                                                            courses = menu.courses.map { c ->
                                                                if (c.id == course.id) {
                                                                    c.copy(dishes = reordered.mapIndexed { i, d -> d.copy(order = i + 1) })
                                                                } else c
                                                            },
                                                            updatedAtEpochMs = System.currentTimeMillis(),
                                                        ),
                                                    )
                                                },
                                                onMoveDown = {
                                                    val reordered = sortedDishes.toMutableList()
                                                    val moved = reordered.removeAt(dishIdx)
                                                    reordered.add(dishIdx + 1, moved)
                                                    onUpdateMenu(
                                                        menu.copy(
                                                            courses = menu.courses.map { c ->
                                                                if (c.id == course.id) {
                                                                    c.copy(dishes = reordered.mapIndexed { i, d -> d.copy(order = i + 1) })
                                                                } else c
                                                            },
                                                            updatedAtEpochMs = System.currentTimeMillis(),
                                                        ),
                                                    )
                                                },
                                                onRemove = removeDishAction,
                                            )
                                        }
                                    }
                                }

                                // Dashed "Add dish from library" button
                                val strokeColor = colors.outlineStrong
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(sizes.iconControl)
                                        .clip(shapes.button)
                                        .drawBehind {
                                            val stroke = Stroke(
                                                width = sizes.borderThin.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                                            )
                                            val radiusPx = radii.button.toPx()
                                            drawRoundRect(
                                                color = strokeColor,
                                                cornerRadius = CornerRadius(radiusPx, radiusPx),
                                                style = stroke,
                                            )
                                        }
                                        .clickable { pickingCourseId = course.id },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                        Spacer(modifier = Modifier.width(spacing.xs))
                                        Text(
                                            text = stringResource(R.string.menu_add_dish_from_library),
                                            style = typography.chip,
                                            color = colors.inkMuted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Editable Festival Notes card
                Spacer(modifier = Modifier.height(spacing.lg))
                Text(
                    text = stringResource(R.string.menu_field_notes),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.sm))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.menuNotesMinHeight)
                        .clip(shapes.card)
                        .background(colors.surface)
                        .padding(spacing.md),
                ) {
                    if (notesDraft.isEmpty()) {
                        Text(
                            text = stringResource(R.string.menu_field_notes_hint),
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

            // Sticky bottom bar: Start cooking across all menu dishes
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                val canCook = totalDishes > 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(if (canCook) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = canCook) { onStartCookingMenu(menu) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = if (canCook) colors.onAccent else colors.inkMuted,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.action_start_cooking_menu),
                        style = typography.button,
                        color = if (canCook) colors.onAccent else colors.inkMuted,
                    )
                }
            }

            // Inline Dish Picker overlay for adding dishes to a course
            val activeCourse = menu.courses.firstOrNull { it.id == pickingCourseId }
            if (activeCourse != null) {
                DishPickerOverlay(
                    availableRecipes = availableRecipes,
                    selectedRecipeIds = activeCourse.dishes.map { it.recipeId }.toSet(),
                    onToggleRecipe = { recipeId ->
                        val updatedCourses = menu.courses.map { course ->
                            if (course.id != activeCourse.id) {
                                course
                            } else {
                                val exists = course.dishes.any { it.recipeId == recipeId }
                                val updatedDishes = if (exists) {
                                    course.dishes.filterNot { it.recipeId == recipeId }
                                } else {
                                    course.dishes + MenuDish(
                                        recipeId = recipeId,
                                        order = course.dishes.size + 1,
                                    )
                                }
                                course.copy(dishes = updatedDishes.mapIndexed { i, d -> d.copy(order = i + 1) })
                            }
                        }
                        onUpdateMenu(
                            menu.copy(
                                courses = updatedCourses,
                                updatedAtEpochMs = System.currentTimeMillis(),
                            ),
                        )
                    },
                    onDismiss = { pickingCourseId = null },
                )
            }

            if (showDeleteConfirm) {
                AlertDialog(
                    onDismissRequest = { showDeleteConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_delete_confirm_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.menu_delete_confirm_body),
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
                                text = stringResource(R.string.action_delete_menu),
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
private fun MenuTopIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .size(sizes.iconControl)
            .clip(shapes.iconControl)
            .background(colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.ink,
            modifier = Modifier.size(sizes.iconSm),
        )
    }
}

@Composable
private fun MenuDishRow(
    recipe: Recipe,
    servings: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onOpen: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .clickable(onClick = onOpen)
            .padding(spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecipeCoverArtwork(
            recipe = recipe,
            modifier = Modifier
                .size(sizes.listThumbnailCompact)
                .clip(shapes.iconControl),
        )

        Spacer(modifier = Modifier.width(spacing.sm))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = recipe.title,
                style = typography.cardTitle,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(spacing.xxs))
            Text(
                text = stringResource(R.string.meta_time_servings, recipe.totalTimeMinutes, servings),
                style = typography.caption,
                color = colors.inkMuted,
            )
        }

        if (canMoveUp) {
            Box(
                modifier = Modifier
                    .size(sizes.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(onClick = onMoveUp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.cd_move_up),
                    tint = colors.inkMuted,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }
        if (canMoveDown) {
            Box(
                modifier = Modifier
                    .size(sizes.minTouchTarget)
                    .clip(CircleShape)
                    .clickable(onClick = onMoveDown),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = stringResource(R.string.cd_move_down),
                    tint = colors.inkMuted,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .clickable(onClick = onRemove),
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
