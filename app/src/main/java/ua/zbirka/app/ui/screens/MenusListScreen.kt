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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.filled.Settings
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
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.ui.components.HomeSegmentSwitcher
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.SwipeToDeleteRow
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_HERO_DISH_CHIPS = 3

/**
 * Redesigned Menu Hub screen matching refs/home-menu:
 * Upcoming hero card with countdown pill and dish chips, contextual mascot AI prompt card,
 * clean All Menus list with circular initial badges, and primary "+ New menu" CTA.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenusListScreen(
    menus: List<Menu>,
    recipesById: Map<RecipeId, Recipe>,
    totalRecipeCount: Int,
    menuDraft: Menu? = null,
    onResumeMenuDraft: (Menu) -> Unit = {},
    onDiscardMenuDraft: () -> Unit = {},
    deletedMenuForUndo: Menu? = null,
    onSelectRecipesSegment: () -> Unit,
    onOpenMenu: (Menu) -> Unit,
    onCreateMenu: () -> Unit,
    onCreateAiMenu: () -> Unit = onCreateMenu,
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

    val activeMenus = remember(menus) { menus.filterNot { it.isDraft } }
    val partitioned = remember(activeMenus, todayIso) {
        MenuSchedulePolicy.partitionMenus(activeMenus, todayIso)
    }
    val heroMenu = partitioned.upcoming.firstOrNull()
    val remainingMenus = remember(partitioned, heroMenu) {
        val restUpcoming = if (heroMenu != null) partitioned.upcoming.drop(1) else emptyList()
        restUpcoming + partitioned.past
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
                    item(key = "header") {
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
                                        .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                        .clickable(onClick = onSettingsClick),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Settings,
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
                                    if (segment == HomeSegment.RECIPES) onSelectRecipesSegment()
                                },
                            )
                        }
                    }
                }

                // 0. Unified Dashed Menu Draft Banner (matching RecipeDraftCard)
                if (menuDraft != null) {
                    item(key = "menu_draft_banner") {
                        Box(modifier = Modifier.animateItem()) {
                            MenuDraftCard(
                                draft = menuDraft,
                                onClick = { onResumeMenuDraft(menuDraft) },
                                onDiscard = onDiscardMenuDraft,
                            )
                        }
                    }
                }

                // 1. UPCOMING ("НАЙБЛИЖЧЕ") Hero Card
                if (heroMenu != null) {
                    item(key = "upcoming_label") {
                        Text(
                            text = stringResource(R.string.menus_section_upcoming),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
                    }

                    item(key = "hero_${heroMenu.id.value}") {
                        SwipeToDeleteRow(onDelete = { onDeleteMenu(heroMenu) }) {
                            UpcomingMenuHeroCard(
                                menu = heroMenu,
                                recipesById = recipesById,
                                todayIso = todayIso,
                                onClick = { onOpenMenu(heroMenu) },
                            )
                        }
                    }
                }

                // 2. Contextual Mascot Prompt Card ("Нічого не придумав? Назви свято — і я складу меню")
                item(key = "mascot_prompt_card") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .clickable(onClick = onCreateAiMenu)
                            .padding(horizontal = spacing.md, vertical = spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        StrawberryMascot(
                            mood = StrawberryMascotMood.CURIOUS,
                            size = sizes.iconControl,
                            useThemeAccent = true,
                            showHalo = false,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.menu_hub_mascot_title),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Text(
                                text = stringResource(R.string.menu_hub_mascot_subtitle),
                                style = typography.caption,
                                color = colors.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }

                // 3. ALL MENUS ("УСІ МЕНЮ") clean list with circular initial badges
                if (remainingMenus.isNotEmpty()) {
                    item(key = "all_menus_label") {
                        Text(
                            text = stringResource(R.string.menus_section_all),
                            style = typography.overline,
                            color = colors.inkMuted,
                        )
                    }

                    items(remainingMenus, key = { "menu_${it.id.value}" }) { menu ->
                        SwipeToDeleteRow(onDelete = { onDeleteMenu(menu) }) {
                            CompactMenuRowCard(
                                menu = menu,
                                onClick = { onOpenMenu(menu) },
                            )
                        }
                    }
                }
            }

            // Bottom Undo banner + Primary "+ New menu" CTA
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpcomingMenuHeroCard(
    menu: Menu,
    recipesById: Map<RecipeId, Recipe>,
    todayIso: String,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val daysUntil = remember(menu.eventDateIso, todayIso) {
        MenuSchedulePolicy.daysUntilEvent(menu.eventDateIso, todayIso)
    }
    val dishNames = remember(menu, recipesById) {
        menu.allDishes
            .map { MenuDishLinkPolicy.resolveDishTitle(it, recipesById) }
            .filter { it.isNotBlank() }
    }
    val formattedDate = remember(menu.eventDateIso) { formatReadableMenuDate(menu.eventDateIso) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.bannerBackground)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .clickable(onClick = onClick)
            .padding(spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        if (daysUntil != null && daysUntil >= 0) {
            val badgeText = when (daysUntil) {
                0 -> stringResource(R.string.menu_countdown_today)
                1 -> stringResource(R.string.menu_countdown_tomorrow)
                else -> stringResource(R.string.menu_countdown_in_days, daysUntil)
            }
            Box(
                modifier = Modifier
                    .clip(shapes.chip)
                    .background(colors.accent)
                    .padding(horizontal = spacing.sm, vertical = spacing.xxs),
            ) {
                Text(
                    text = badgeText,
                    style = typography.chip,
                    color = colors.onAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        Text(
            text = menu.title,
            style = typography.screenTitle,
            color = colors.bannerText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val dateSegment = formattedDate ?: stringResource(R.string.menu_no_date)
        Text(
            text = "$dateSegment · " + stringResource(
                R.string.menu_meta_guests_dishes,
                menu.guestCount,
                menu.allDishes.size,
            ),
            style = typography.bodyMedium,
            color = colors.bannerSubtext,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (dishNames.isNotEmpty()) {
            Spacer(modifier = Modifier.height(spacing.xs))
            val visibleChips = dishNames.take(MAX_HERO_DISH_CHIPS)
            val overflowCount = (dishNames.size - visibleChips.size).coerceAtLeast(0)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                visibleChips.forEach { dishTitle ->
                    Box(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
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
                if (overflowCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Text(
                            text = "+$overflowCount",
                            style = typography.chip,
                            color = colors.inkMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactMenuRowCard(
    menu: Menu,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val formattedDate = remember(menu.eventDateIso) { formatReadableMenuDate(menu.eventDateIso) }
    val dateLabel = formattedDate ?: stringResource(R.string.menu_no_date)
    val menuIcon = remember(menu.title, menu.eventDateIso) {
        val lower = menu.title.lowercase()
        when {
            lower.contains("різдв") || lower.contains("новий рік") || lower.contains("народж") ||
                lower.contains("свят") || lower.contains("christmas") || lower.contains("birthday") ||
                lower.contains("великд") || lower.contains("easter") -> Icons.Rounded.Celebration
            !menu.eventDateIso.isNullOrBlank() -> Icons.Rounded.Event
            else -> Icons.Rounded.RestaurantMenu
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.iconControl)
                .clip(CircleShape)
                .background(colors.mascotButtonBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = menuIcon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                text = menu.title.ifBlank { stringResource(R.string.menu_untitled_draft) },
                style = typography.cardTitle,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$dateLabel · " + stringResource(
                    R.string.menu_meta_guests_dishes,
                    menu.guestCount,
                    menu.allDishes.size,
                ),
                style = typography.caption,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(sizes.iconMd),
        )
    }
}

@Composable
private fun MenuDraftCard(
    draft: Menu,
    onClick: () -> Unit,
    onDiscard: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii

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
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f),
                    ),
                )
            }
            .clickable(onClick = onClick)
            .padding(start = spacing.md, top = spacing.sm, bottom = spacing.sm, end = spacing.xs),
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
                text = draft.title.ifBlank { stringResource(R.string.menu_create_cta) },
                style = typography.cardTitle,
                color = colors.ink.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .clickable(onClick = onDiscard),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_delete_draft),
                tint = colors.inkMuted,
                modifier = Modifier.size(sizes.iconSm),
            )
        }
    }
}

internal fun formatReadableMenuDate(isoDate: String?): String? {
    val clean = isoDate?.trim().orEmpty()
    if (clean.isEmpty()) return null
    return runCatching {
        val date = LocalDate.parse(clean)
        date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()))
    }.getOrDefault(clean)
}
