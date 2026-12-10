package ua.zbirka.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.ui.components.HomeSegmentSwitcher
import ua.zbirka.app.ui.components.RecipeCoverArtwork
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.SwipeToDeleteRow
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.time.LocalDate

private const val MAX_OVERLAP_THUMBS = 4

/**
 * Dedicated opaque Menus List screen displaying Upcoming (with prominent dark hero card)
 * and Past sections, plus New menu and Duplicate menu actions.
 */
@Composable
fun MenusListScreen(
    menus: List<Menu>,
    recipesById: Map<RecipeId, Recipe>,
    totalRecipeCount: Int,
    deletedMenuForUndo: Menu? = null,
    onSelectRecipesSegment: () -> Unit,
    onOpenMenu: (Menu) -> Unit,
    onCreateMenu: () -> Unit,
    onDuplicateMenu: (Menu) -> Unit,
    onDeleteMenu: (Menu) -> Unit = {},
    onUndoDeleteMenu: () -> Unit = {},
    onSettingsClick: () -> Unit,
    todayIso: String = LocalDate.now().toString(),
    showHeader: Boolean = true,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

    val draftMenus = remember(menus) { menus.filter { it.isDraft } }
    val activeMenus = remember(menus) { menus.filterNot { it.isDraft } }
    val partitioned = remember(activeMenus, todayIso) {
        MenuSchedulePolicy.partitionMenus(activeMenus, todayIso)
    }

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (showHeader) it.statusBarsPadding() else it },
                contentPadding = PaddingValues(
                    start = spacing.screenHorizontal,
                    end = spacing.screenHorizontal,
                    top = if (showHeader) spacing.xs else spacing.md,
                    bottom = spacing.bottomBarClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                if (showHeader) {
                    // Shared top header & Recipes | Menus segmented switch
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = typography.wordmark,
                                        color = colors.ink,
                                    )
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.recipes_count_plural,
                                            totalRecipeCount,
                                            totalRecipeCount,
                                        ),
                                        style = typography.caption,
                                        color = colors.inkMuted,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconControl)
                                        .clip(shapes.iconControl)
                                        .background(colors.surface)
                                        .clickable(onClick = onSettingsClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = stringResource(R.string.settings_title),
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(spacing.md))

                            HomeSegmentSwitcher(
                                activeSegment = HomeSegment.MENUS,
                                onSelectSegment = { segment ->
                                    if (segment == HomeSegment.RECIPES) {
                                        onSelectRecipesSegment()
                                    }
                                },
                            )
                        }
                    }
                }

                if (draftMenus.isNotEmpty()) {
                    items(draftMenus, key = { "draft_menu_${it.id.value}" }) { draftMenu ->
                        SwipeToDeleteRow(
                            onDelete = { onDeleteMenu(draftMenu) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.card)
                                    .background(colors.surface.copy(alpha = 0.72f))
                                    .drawBehind {
                                        val strokePx = sizes.borderThin.toPx()
                                        val dashPx = sizes.dashedBorderDashLength.toPx()
                                        val gapPx = sizes.dashedBorderGapLength.toPx()
                                        val cornerPx = radii.card.toPx()
                                        drawRoundRect(
                                            color = colors.outlineStrong,
                                            cornerRadius = CornerRadius(cornerPx, cornerPx),
                                            style = Stroke(
                                                width = strokePx,
                                                pathEffect = PathEffect.dashPathEffect(
                                                    floatArrayOf(dashPx, gapPx),
                                                    0f,
                                                ),
                                            ),
                                        )
                                    }
                                    .clickable { onOpenMenu(draftMenu) }
                                    .padding(spacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconControl)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.draft_badge_label),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.draft_badge_label),
                                        style = typography.overline,
                                        color = colors.inkMuted,
                                    )
                                    Spacer(modifier = Modifier.height(spacing.xxs))
                                    Text(
                                        text = draftMenu.title.ifBlank { stringResource(R.string.menu_editor_new_title) },
                                        style = typography.cardTitle,
                                        color = colors.ink.copy(alpha = 0.82f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                if (activeMenus.isEmpty() && draftMenus.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .padding(spacing.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            StrawberryMascot(
                                mood = StrawberryMascotMood.CURIOUS,
                                size = sizes.mascotMd,
                            )
                            Spacer(modifier = Modifier.height(spacing.md))
                            Text(
                                text = stringResource(R.string.empty_menus_mascot_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                            Spacer(modifier = Modifier.height(spacing.xs))
                            Text(
                                text = stringResource(R.string.menus_empty_body),
                                style = typography.body,
                                color = colors.inkMuted,
                            )
                        }
                    }
                } else {
                    if (partitioned.upcoming.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.menus_upcoming),
                                style = typography.overline,
                                color = colors.inkMuted,
                            )
                        }

                        val heroMenu = partitioned.upcoming.first()
                        item(key = "hero_${heroMenu.id.value}") {
                            SwipeToDeleteRow(
                                onDelete = { onDeleteMenu(heroMenu) },
                            ) {
                                UpcomingHeroMenuCard(
                                    menu = heroMenu,
                                    recipesById = recipesById,
                                    todayIso = todayIso,
                                    onClick = { onOpenMenu(heroMenu) },
                                    onDuplicate = { onDuplicateMenu(heroMenu) },
                                )
                            }
                        }

                        val otherUpcoming = partitioned.upcoming.drop(1)
                        items(otherUpcoming, key = { "up_${it.id.value}" }) { menu ->
                            SwipeToDeleteRow(
                                onDelete = { onDeleteMenu(menu) },
                            ) {
                                StandardMenuCard(
                                    menu = menu,
                                    recipesById = recipesById,
                                    todayIso = todayIso,
                                    onClick = { onOpenMenu(menu) },
                                    onDuplicate = { onDuplicateMenu(menu) },
                                )
                            }
                        }
                    }

                    if (partitioned.past.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.menus_past),
                                style = typography.overline,
                                color = colors.inkMuted,
                                modifier = Modifier.padding(top = spacing.xs),
                            )
                        }

                        items(partitioned.past, key = { "past_${it.id.value}" }) { menu ->
                            SwipeToDeleteRow(
                                onDelete = { onDeleteMenu(menu) },
                            ) {
                                StandardMenuCard(
                                    menu = menu,
                                    recipesById = recipesById,
                                    todayIso = todayIso,
                                    onClick = { onOpenMenu(menu) },
                                    onDuplicate = { onDuplicateMenu(menu) },
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Undo banner + Floating primary "New menu" button
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                AnimatedVisibility(
                    visible = deletedMenuForUndo != null,
                    enter = fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        slideInVertically(
                            animationSpec = tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                            initialOffsetY = { it / 2 },
                        ),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)) +
                        slideOutVertically(
                            animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            targetOffsetY = { it / 2 },
                        ),
                ) {
                    ZbirkaNotificationBanner(
                        message = stringResource(R.string.menu_deleted_undo),
                        actionLabel = stringResource(R.string.action_undo),
                        onActionClick = onUndoDeleteMenu,
                        fillWidth = true,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(colors.accent)
                        .clickable(onClick = onCreateMenu),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(sizes.iconMd),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.action_new_menu),
                        style = typography.button,
                        color = colors.onAccent,
                    )
                }
            }
        }
    }
}

@Composable
private fun UpcomingHeroMenuCard(
    menu: Menu,
    recipesById: Map<RecipeId, Recipe>,
    todayIso: String,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val daysUntil = remember(menu.eventDateIso, todayIso) {
        MenuSchedulePolicy.daysUntilEvent(menu.eventDateIso, todayIso)
    }
    val dishRecipes = remember(menu, recipesById) {
        menu.allDishes.mapNotNull { recipesById[it.recipeId] }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.bannerBackground)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .clickable(onClick = onClick)
            .padding(spacing.lg),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            } else {
                Spacer(modifier = Modifier.width(spacing.xs))
            }

            Box(
                modifier = Modifier
                    .size(sizes.minTouchTarget)
                    .clip(shapes.iconControl)
                    .background(colors.bannerText.copy(alpha = 0.12f))
                    .clickable(onClick = onDuplicate),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.action_duplicate_menu),
                    tint = colors.bannerText,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.md))

        Text(
            text = menu.title,
            style = typography.screenTitle,
            color = colors.bannerText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(spacing.xs))

        val datePrefix = menu.eventDateIso?.let { "$it · " }.orEmpty()
        Text(
            text = datePrefix + stringResource(
                R.string.menu_meta_guests_dishes,
                menu.guestCount,
                menu.allDishes.size,
            ),
            style = typography.caption,
            color = colors.bannerSubtext,
        )

        if (dishRecipes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(spacing.md))
            OverlappingDishThumbnails(
                recipes = dishRecipes.take(MAX_OVERLAP_THUMBS),
                borderColor = colors.bannerBackground,
            )
        }
    }
}

@Composable
private fun StandardMenuCard(
    menu: Menu,
    recipesById: Map<RecipeId, Recipe>,
    todayIso: String,
    onClick: () -> Unit,
    onDuplicate: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val daysUntil = remember(menu.eventDateIso, todayIso) {
        MenuSchedulePolicy.daysUntilEvent(menu.eventDateIso, todayIso)
    }
    val dishRecipes = remember(menu, recipesById) {
        menu.allDishes.mapNotNull { recipesById[it.recipeId] }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .clickable(onClick = onClick)
            .padding(spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = menu.title,
                    style = typography.sectionHeading,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                val datePart = menu.eventDateIso?.let { "$it · " }.orEmpty()
                Text(
                    text = datePart + stringResource(
                        R.string.menu_meta_guests_dishes,
                        menu.guestCount,
                        menu.allDishes.size,
                    ),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
            }

            Box(
                modifier = Modifier
                    .size(sizes.minTouchTarget)
                    .clip(shapes.iconControl)
                    .background(colors.surfaceMuted)
                    .clickable(onClick = onDuplicate),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.action_duplicate_menu),
                    tint = colors.ink,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        if (daysUntil != null || dishRecipes.isNotEmpty()) {
            Spacer(modifier = Modifier.height(spacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (dishRecipes.isNotEmpty()) {
                    OverlappingDishThumbnails(
                        recipes = dishRecipes.take(MAX_OVERLAP_THUMBS),
                        borderColor = colors.surface,
                    )
                } else {
                    Spacer(modifier = Modifier.width(spacing.xs))
                }

                if (daysUntil != null) {
                    Box(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.surfaceMuted)
                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                    ) {
                        Text(
                            text = countdownLabel(daysUntil),
                            style = typography.chip,
                            color = colors.ink,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverlappingDishThumbnails(
    recipes: List<Recipe>,
    borderColor: androidx.compose.ui.graphics.Color,
) {
    val sizes = ZbirkaTheme.sizes
    Box(
        modifier = Modifier.height(sizes.overlapThumbSize),
    ) {
        recipes.forEachIndexed { idx, recipe ->
            Box(
                modifier = Modifier
                    .offset(x = (sizes.overlapThumbSize - sizes.overlapThumbSpacing) * idx)
                    .size(sizes.overlapThumbSize)
                    .clip(CircleShape)
                    .border(sizes.borderAccent, borderColor, CircleShape),
            ) {
                RecipeCoverArtwork(
                    recipe = recipe,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
fun countdownLabel(daysUntil: Int): String = when {
    daysUntil == 0 -> stringResource(R.string.menu_countdown_today)
    daysUntil > 0 -> stringResource(R.string.menu_countdown_in_days, daysUntil)
    else -> stringResource(R.string.menu_countdown_past, -daysUntil)
}
