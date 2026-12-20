package ua.zbirka.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.ListDensity
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeFilter
import ua.zbirka.app.domain.model.RecipeSortOption
import ua.zbirka.app.domain.model.RecipeViewMode
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.ui.components.HomeSegmentSwitcher
import ua.zbirka.app.ui.components.QuickPreviewSheet
import ua.zbirka.app.ui.components.RecipeCoverArtwork
import ua.zbirka.app.ui.components.SparkleStrawberryIcon
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.SwipeToDeleteRow
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.components.zbirkaMarquee
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

enum class HomeSegment {
    RECIPES,
    MENUS,
}

enum class HomeQuickActionMode {
    NONE,
    CREATE,
    AI,
}

data class RecipesHomeUiState(
    val activeSegment: HomeSegment = HomeSegment.RECIPES,
    val totalRecipeCount: Int = 0,
    val recipes: List<Recipe> = emptyList(),
    val recipeDrafts: List<RecipeDraft> = emptyList(),
    val availableTags: List<Tag> = emptyList(),
    val customLists: List<CustomList> = emptyList(),
    val selectedCustomListId: CustomListId? = null,
    val filter: RecipeFilter = RecipeFilter(),
    val settings: AppSettings = AppSettings(),
    val dailyRecipe: Recipe? = null,
    val quickPreviewRecipe: Recipe? = null,
    val deletedRecipeForUndo: Recipe? = null,
    val deletedDraftForUndo: RecipeDraft? = null,
    val showGeminiOnboarding: Boolean = false,
)

/**
 * Recipes Home screen supporting Grid and List views, smooth scroll-collapsing search/filter/daily header,
 * Ukrainian pluralization, custom lists, shopping list shortcut, circular heart ripple,
 * swipe-to-delete with Undo, search back-gesture handling, Quick Preview sheet,
 * and direct Manual creation + bottom AI Action Sheet trigger.
 */
@OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)
@Composable
fun RecipesHomeScreen(
    state: RecipesHomeUiState,
    onSelectSegment: (HomeSegment) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectAllFilter: () -> Unit,
    onSelectFavoritesFilter: () -> Unit,
    onSelectTagFilter: (String) -> Unit,
    onSelectCustomList: (CustomListId) -> Unit = {},
    onEditCustomList: (CustomListId) -> Unit = {},
    onAddRecipeToCollection: (Recipe) -> Unit = {},
    onToggleFavoriteRecipe: (Recipe) -> Unit = {},
    onManageCustomListsClick: () -> Unit = {},
    onOpenShoppingList: () -> Unit = {},
    onSelectSort: (RecipeSortOption) -> Unit,
    onSelectViewMode: (RecipeViewMode) -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onResumeRecipeDraft: (RecipeDraft) -> Unit = {},
    onDeleteRecipeDraft: (RecipeDraft) -> Unit = {},
    onUndoDeleteRecipeDraft: () -> Unit = {},
    onDeleteTag: (Tag) -> Unit = {},
    onDeleteCustomList: (CustomList) -> Unit = {},
    onOpenQuickPreview: (Recipe) -> Unit,
    onDismissQuickPreview: () -> Unit,
    onStartCookMode: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onDeleteRecipe: (Recipe) -> Unit,
    onUndoDeleteRecipe: () -> Unit,
    onNewRecipeClick: () -> Unit,
    onAiImportClick: () -> Unit,
    onOpenAiMenu: () -> Unit = onAiImportClick,
    hasApiKey: Boolean = true,
    onQuickManualClick: () -> Unit = onNewRecipeClick,
    onQuickVoiceClick: () -> Unit = onNewRecipeClick,
    onQuickPhotoClick: () -> Unit = onNewRecipeClick,
    onQuickVideoClick: () -> Unit = onNewRecipeClick,
    onQuickLinkClick: () -> Unit = onNewRecipeClick,
    onQuickAiMenuClick: () -> Unit = onAiImportClick,
    onSettingsClick: () -> Unit,
    onConnectGeminiClick: () -> Unit = {},
    onImportGeminiClick: (() -> Unit)? = null,
    onDismissGeminiOnboarding: () -> Unit = {},
    showHeader: Boolean = true,
    renderQuickPreviewOverlay: Boolean = true,
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var isSearchFocused by remember { mutableStateOf(false) }
    var isHeaderExpanded by remember { mutableStateOf(true) }
    var quickActionMode by remember { mutableStateOf(HomeQuickActionMode.NONE) }
    var pendingDeleteTag by remember { mutableStateOf<Tag?>(null) }
    var pendingDeleteCustomList by remember { mutableStateOf<CustomList?>(null) }
    var showTagFilterSheet by remember { mutableStateOf(false) }

    // Keep Home Draft banner cleanly visible at the top without clipping or snap-back bounce
    LaunchedEffect(state.recipeDrafts.size) {
        if (state.recipeDrafts.isNotEmpty()) {
            runCatching { listState.scrollToItem(0) }
            runCatching { gridState.scrollToItem(0) }
        }
    }

    // First back while searching dismisses keyboard/focus without exiting the app; second clears query.
    BackHandler(enabled = isSearchFocused || state.filter.query.isNotEmpty()) {
        if (isSearchFocused) {
            focusManager.clearFocus()
            keyboardController?.hide()
        } else if (state.filter.query.isNotEmpty()) {
            onQueryChange("")
        }
    }

    val isQuickPreviewOpen by rememberUpdatedState(state.quickPreviewRecipe != null)
    var lastPreviewRecipe by remember { mutableStateOf<Recipe?>(null) }
    if (state.quickPreviewRecipe != null) {
        lastPreviewRecipe = state.quickPreviewRecipe
    }

    // Smoothly scroll back to top when sort or filter changes (without resetting scroll when returning from Recipe Detail)
    val filterScrollKey = Triple(
        state.filter.sortOption,
        state.filter.favoritesOnly to state.filter.selectedTag,
        state.selectedCustomListId,
    )
    var previousFilterScrollKey by remember { mutableStateOf(filterScrollKey) }
    LaunchedEffect(filterScrollKey) {
        if (filterScrollKey != previousFilterScrollKey) {
            previousFilterScrollKey = filterScrollKey
            isHeaderExpanded = true
            runCatching { gridState.animateScrollToItem(0) }
            runCatching { listState.animateScrollToItem(0) }
        }
    }

    val collapseScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (isQuickPreviewOpen) return Offset.Zero
                if (available.y < -12f) {
                    isHeaderExpanded = false
                } else if (available.y > 12f) {
                    isHeaderExpanded = true
                }
                return Offset.Zero
            }
        }
    }

    val showCollapsibleSection = isHeaderExpanded || isSearchFocused || state.filter.query.isNotBlank()

    ZbirkaScreenSurface {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(collapseScrollConnection),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .let { if (showHeader) it.statusBarsPadding() else it },
            ) {
                // Sticky top header + segmented switch + smoothly collapsible Daily/Search/Chips
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(top = if (showHeader) spacing.xs else spacing.none),
                ) {
                    if (showHeader) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = typography.wordmark,
                                    color = colors.ink,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.recipes_count_plural,
                                        state.totalRecipeCount,
                                        state.totalRecipeCount,
                                    ),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.iconControl)
                                        .clip(shapes.iconControl)
                                        .background(colors.surface)
                                        .clickable(onClick = onOpenShoppingList),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ShoppingCart,
                                        contentDescription = stringResource(R.string.shopping_title),
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconMd),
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
                                        imageVector = Icons.Filled.Settings,
                                        contentDescription = stringResource(R.string.settings_title),
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(spacing.md))

                        HomeSegmentSwitcher(
                            activeSegment = state.activeSegment,
                            onSelectSegment = onSelectSegment,
                        )
                    }

                    // Collapsible section: Recipe of the Day + Search + Filter chips
                    AnimatedVisibility(
                        visible = showCollapsibleSection,
                        enter = expandVertically(
                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ) + fadeIn(
                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ),
                        exit = shrinkVertically(
                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ) + fadeOut(
                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                        ),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (state.settings.dailyRecipeEnabled && state.dailyRecipe != null && state.filter.query.isBlank()) {
                                Spacer(modifier = Modifier.height(spacing.sm))
                                DailyRecipeBanner(
                                    recipe = state.dailyRecipe,
                                    onClick = { onOpenRecipe(state.dailyRecipe) },
                                )
                            }

                            Spacer(modifier = Modifier.height(spacing.sm))

                            // Offline instant search bar + dedicated Tag Filter icon button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(sizes.searchBarHeight)
                                        .clip(shapes.iconControl)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                                        .padding(horizontal = spacing.md),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                    Spacer(modifier = Modifier.width(spacing.sm))
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart,
                                    ) {
                                        if (state.filter.query.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.search_placeholder),
                                                style = typography.body,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        BasicTextField(
                                            value = state.filter.query,
                                            onValueChange = onQueryChange,
                                            singleLine = true,
                                            textStyle = typography.body.copy(color = colors.ink),
                                            cursorBrush = SolidColor(colors.accent),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged { isSearchFocused = it.isFocused },
                                        )
                                    }
                                    if (state.filter.query.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .size(sizes.minTouchTarget)
                                                .clip(CircleShape)
                                                .clickable { onQueryChange("") },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.cd_clear_search),
                                                tint = colors.inkMuted,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )
                                        }
                                    }
                                }

                                // Dedicated square-rounded Tag Filter button beside search bar
                                if (state.availableTags.isNotEmpty()) {
                                    val hasActiveTag = state.filter.selectedTag != null
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.searchBarHeight)
                                            .clip(shapes.iconControl)
                                            .background(if (hasActiveTag) colors.accent else colors.surface)
                                            .border(
                                                sizes.borderThin,
                                                if (hasActiveTag) colors.accent else colors.blockBorder,
                                                shapes.iconControl,
                                            )
                                            .clickable { showTagFilterSheet = true },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FilterList,
                                            contentDescription = stringResource(R.string.filter_tags_title),
                                            tint = if (hasActiveTag) colors.onAccent else colors.ink,
                                            modifier = Modifier.size(sizes.iconMd),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.sm))

                    // Unified 48dp list control row: Compact Sort (↑↓) | Centered "Розділи" Capsule | Grid/List Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.minTouchTarget),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SortSelectorPill(
                            current = state.filter.sortOption,
                            onSelect = onSelectSort,
                        )
                        SectionsDropdownCapsule(
                            customLists = state.customLists,
                            selectedCustomListId = state.selectedCustomListId,
                            onSelectAll = onSelectAllFilter,
                            onSelectSection = onSelectCustomList,
                            onCreateSection = onManageCustomListsClick,
                            onEditSection = onEditCustomList,
                            modifier = Modifier.weight(1f),
                        )
                        ViewModeSwitcher(
                            current = state.settings.viewMode,
                            onSelect = onSelectViewMode,
                        )
                    }

                    Spacer(modifier = Modifier.height(spacing.xs))
                }

                // Recipe Grid / List content with smooth top gradient fade handoff under top controls
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    AnimatedContent(
                        targetState = state.settings.viewMode,
                        transitionSpec = {
                            fadeIn(
                                tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                            ) togetherWith fadeOut(
                                tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                        label = "recipes_view_mode_transition",
                    ) { mode ->
                        if (mode == RecipeViewMode.GRID) {
                            val columns = state.settings.gridColumns.coerceIn(2, 3)
                            LazyVerticalGrid(
                                state = gridState,
                                columns = GridCells.Fixed(columns),
                                userScrollEnabled = state.quickPreviewRecipe == null,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = spacing.sm,
                                    bottom = spacing.bottomBarClearance,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(spacing.md),
                            ) {
                                if (state.recipeDrafts.isNotEmpty() && state.filter.query.isBlank() && state.selectedCustomListId == null) {
                                    items(
                                        items = state.recipeDrafts,
                                        key = { "draft_${it.id.value}" },
                                        span = { GridItemSpan(maxLineSpan) },
                                    ) { draft ->
                                        Box(modifier = Modifier.animateItem()) {
                                            RecipeDraftCard(
                                                draft = draft,
                                                onClick = { onResumeRecipeDraft(draft) },
                                                onDelete = { onDeleteRecipeDraft(draft) },
                                            )
                                        }
                                    }
                                }
                                if (state.recipes.isEmpty() && state.recipeDrafts.isEmpty()) {
                                    item(span = { GridItemSpan(maxLineSpan) }) {
                                        EmptyRecipesState(
                                            totalCount = state.totalRecipeCount,
                                            activeCollectionId = state.selectedCustomListId,
                                            onAddDishesToCollection = onEditCustomList,
                                        )
                                    }
                                } else {
                                    items(state.recipes, key = { it.id.value }) { recipe ->
                                        Box(modifier = Modifier.animateItem()) {
                                            RecipeGridCard(
                                                recipe = recipe,
                                                onClick = { onOpenRecipe(recipe) },
                                                onQuickPreview = { onOpenQuickPreview(recipe) },
                                                onToggleFavorite = { onToggleFavorite(recipe) },
                                            )
                                        }
                                    }
                                }
                                item(key = "gemini_onboarding_grid", span = { GridItemSpan(maxLineSpan) }) {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = state.showGeminiOnboarding && state.filter.query.isBlank(),
                                        enter = expandVertically(
                                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ) + fadeIn(
                                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ),
                                        exit = shrinkVertically(
                                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ) + fadeOut(
                                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ),
                                    ) {
                                        GeminiApiOnboardingCard(
                                            onConnectClick = onConnectGeminiClick,
                                            onImportClick = onImportGeminiClick,
                                            onDismissClick = onDismissGeminiOnboarding,
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                userScrollEnabled = state.quickPreviewRecipe == null,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = spacing.screenHorizontal,
                                    end = spacing.screenHorizontal,
                                    top = spacing.md,
                                    bottom = spacing.bottomBarClearance,
                                ),
                                verticalArrangement = Arrangement.spacedBy(
                                    if (state.settings.listDensity == ListDensity.COMPACT) spacing.xs else spacing.sm,
                                ),
                            ) {
                                if (state.recipeDrafts.isNotEmpty() && state.filter.query.isBlank() && state.selectedCustomListId == null) {
                                    items(state.recipeDrafts, key = { "draft_list_${it.id.value}" }) { draft ->
                                        Box(modifier = Modifier.animateItem()) {
                                            RecipeDraftCard(
                                                draft = draft,
                                                onClick = { onResumeRecipeDraft(draft) },
                                                onDelete = { onDeleteRecipeDraft(draft) },
                                            )
                                        }
                                    }
                                }
                                if (state.recipes.isEmpty() && state.recipeDrafts.isEmpty()) {
                                    item {
                                        EmptyRecipesState(
                                            totalCount = state.totalRecipeCount,
                                            activeCollectionId = state.selectedCustomListId,
                                            onAddDishesToCollection = onEditCustomList,
                                        )
                                    }
                                } else {
                                    items(state.recipes, key = { it.id.value }) { recipe ->
                                        Box(modifier = Modifier.animateItem()) {
                                            SwipeToDeleteRow(
                                                onDelete = { onDeleteRecipe(recipe) },
                                            ) {
                                                RecipeListRowCard(
                                                    recipe = recipe,
                                                    compact = state.settings.listDensity == ListDensity.COMPACT,
                                                    onClick = { onOpenRecipe(recipe) },
                                                    onQuickPreview = { onOpenQuickPreview(recipe) },
                                                    onToggleFavorite = { onToggleFavorite(recipe) },
                                                )
                                            }
                                        }
                                    }
                                }
                                item(key = "gemini_onboarding_list") {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = state.showGeminiOnboarding && state.filter.query.isBlank(),
                                        enter = expandVertically(
                                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ) + fadeIn(
                                            tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ),
                                        exit = shrinkVertically(
                                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ) + fadeOut(
                                            tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                        ),
                                    ) {
                                        GeminiApiOnboardingCard(
                                            onConnectClick = onConnectGeminiClick,
                                            onImportClick = onImportGeminiClick,
                                            onDismissClick = onDismissGeminiOnboarding,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scroll-triggered crisp thin divider: completely hidden at top, fades in on scroll
                    val isListScrolled by remember(state.settings.viewMode, gridState, listState) {
                        derivedStateOf {
                            if (state.settings.viewMode == RecipeViewMode.GRID) {
                                gridState.canScrollBackward
                            } else {
                                listState.canScrollBackward
                            }
                        }
                    }
                    val dividerAlpha by animateFloatAsState(
                        targetValue = if (isListScrolled) 1f else 0f,
                        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                        label = "home_list_divider_alpha",
                    )
                    HorizontalDivider(
                        thickness = sizes.borderThin,
                        color = colors.blockBorder,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .alpha(dividerAlpha),
                    )
                }
            }

            // Dedicated Tag Filter bottom sheet ("Фільтр за тегами")
            if (showTagFilterSheet) {
                val tagSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
                androidx.compose.material3.ModalBottomSheet(
                    onDismissRequest = { showTagFilterSheet = false },
                    sheetState = tagSheetState,
                    shape = shapes.sheetMediumTop,
                    containerColor = colors.surface,
                    scrimColor = colors.scrim,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal)
                            .padding(bottom = spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(spacing.md),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.filter_tags_title),
                                style = typography.sectionHeading,
                                color = colors.ink,
                            )
                            if (state.filter.selectedTag != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.mascotButtonBackground)
                                        .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                                        .clickable {
                                            onSelectAllFilter()
                                            showTagFilterSheet = false
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = stringResource(R.string.filter_tags_reset),
                                        style = typography.chip,
                                        color = colors.accent,
                                    )
                                }
                            }
                        }
                        androidx.compose.foundation.layout.FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            state.availableTags.forEach { tag ->
                                val selected = state.filter.selectedTag == tag.name
                                FilterChipPill(
                                    label = tag.name,
                                    selected = selected,
                                    onClick = {
                                        if (selected) onSelectAllFilter() else onSelectTagFilter(tag.name)
                                        showTagFilterSheet = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Undo banner + Floating New recipe / AI sparkle bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                val showUndoRecipe = state.deletedRecipeForUndo != null
                val showUndoDraft = !showUndoRecipe && state.deletedDraftForUndo != null
                AnimatedVisibility(
                    visible = showUndoRecipe || showUndoDraft,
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
                        message = stringResource(
                            if (showUndoRecipe) R.string.recipe_deleted_undo else R.string.draft_deleted_undo,
                        ),
                        actionLabel = stringResource(R.string.action_undo),
                        onActionClick = if (showUndoRecipe) onUndoDeleteRecipe else onUndoDeleteRecipeDraft,
                        fillWidth = true,
                    )
                }

                // Compact Quick Action Chips revealed by bottom + New Recipe or AI Sparkle button
                AnimatedVisibility(
                    visible = quickActionMode != HomeQuickActionMode.NONE,
                    enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) +
                        expandVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                    exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS)) +
                        shrinkVertically(tween(ZbirkaMotion.MICRO_TRANSITION_MS)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = spacing.xxs),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        if (quickActionMode == HomeQuickActionMode.CREATE) {
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_manual),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickManualClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_voice),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickVoiceClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_photo),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickPhotoClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_video),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickVideoClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_link),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickLinkClick()
                                },
                            )
                        } else if (quickActionMode == HomeQuickActionMode.AI) {
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_ai_menu),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickAiMenuClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_voice),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickVoiceClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_photo),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onQuickPhotoClick()
                                },
                            )
                            QuickActionChip(
                                label = stringResource(R.string.quick_chip_ai_text),
                                onClick = {
                                    quickActionMode = HomeQuickActionMode.NONE
                                    onAiImportClick()
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .background(colors.accent)
                            .clickable(onClick = onAiImportClick),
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
                            text = stringResource(R.string.action_add_recipe),
                            style = typography.button,
                            color = colors.onAccent,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    if (hasApiKey) {
                        Box(
                            modifier = Modifier
                                .size(sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.mascotButtonBackground)
                                .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.buttonLarge)
                                .clickable(onClick = onOpenAiMenu),
                            contentAlignment = Alignment.Center,
                        ) {
                            SparkleStrawberryIcon(
                                tint = colors.accent,
                                size = sizes.iconLg,
                            )
                        }
                    }
                }
            }

            // Full-screen scrim fades cleanly in place; ONLY the bottom sheet container slides vertically
            if (renderQuickPreviewOverlay) {
            AnimatedVisibility(
                visible = state.quickPreviewRecipe != null,
                enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
            ) {
                lastPreviewRecipe?.let { previewRecipe ->
                    QuickPreviewSheet(
                        recipe = previewRecipe,
                        onDismiss = onDismissQuickPreview,
                        onOpenRecipe = { recipe ->
                            onDismissQuickPreview()
                            onOpenRecipe(recipe)
                        },
                        onStartCookMode = { recipe ->
                            onDismissQuickPreview()
                            onStartCookMode(recipe)
                        },
                        onAddToCollection = { recipe ->
                            onDismissQuickPreview()
                            onAddRecipeToCollection(recipe)
                        },
                        onToggleFavorite = onToggleFavoriteRecipe,
                        sheetModifier = Modifier.animateEnterExit(
                            enter = slideInVertically(
                                animationSpec = tween(ZbirkaMotion.ROUTE_TRANSITION_MS, easing = FastOutSlowInEasing),
                                initialOffsetY = { it },
                            ),
                            exit = slideOutVertically(
                                animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                                targetOffsetY = { it },
                            ),
                        ),
                    )
                }
            }
            }

            pendingDeleteTag?.let { tagToDelete ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteTag = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.tag_delete_confirm_title, tagToDelete.name),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.tag_delete_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingDeleteTag = null
                                onDeleteTag(tagToDelete)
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
                        TextButton(onClick = { pendingDeleteTag = null }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.ink,
                            )
                        }
                    },
                )
            }

            pendingDeleteCustomList?.let { listToDelete ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteCustomList = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.custom_list_delete_confirm_title, listToDelete.name),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(R.string.custom_list_delete_confirm_body),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingDeleteCustomList = null
                                onDeleteCustomList(listToDelete)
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
                        TextButton(onClick = { pendingDeleteCustomList = null }) {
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
private fun SegmentTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.surfaceMuted,
        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS),
        label = "segment_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.ink,
        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS),
        label = "segment_fg",
    )

    Row(
        modifier = modifier
            .fillMaxSize()
            .clip(shapes.iconControl)
            .background(bgColor)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(sizes.iconSm),
        )
        Spacer(modifier = Modifier.width(spacing.xs))
        Text(
            text = label,
            style = typography.button,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DailyRecipeBanner(
    recipe: Recipe,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.button)
            .background(colors.bannerBackground)
            .border(ZbirkaTheme.sizes.borderThin, colors.blockBorder, shapes.button)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.daily_recipe_label),
                style = typography.overline,
                color = colors.bannerSubtext,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(spacing.xxs))
            Text(
                text = recipe.title,
                style = typography.cardTitle,
                color = colors.bannerText,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier
                    .padding(end = spacing.xs)
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 1500,
                        repeatDelayMillis = 1500,
                        velocity = spacing.lg,
                        spacing = MarqueeSpacing(sizes.chatAvatarSize),
                    ),
            )
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        Text(
            text = stringResource(R.string.meta_minutes, recipe.totalTimeMinutes.coerceAtLeast(1)),
            style = typography.chip,
            color = colors.onAccent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(shapes.chip)
                .background(colors.accent)
                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val bgColor by animateColorAsState(
        targetValue = if (selected) colors.accent else colors.background,
        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS),
        label = "chip_bg",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.ink,
        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS),
        label = "chip_fg",
    )

    Row(
        modifier = Modifier
            .heightIn(min = sizes.minTouchTarget)
            .clip(shapes.chip)
            .background(bgColor)
            .then(
                if (selected) Modifier else Modifier.border(sizes.borderThin, colors.outline, shapes.chip),
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(
                start = spacing.md,
                end = if (onDelete != null) spacing.xs else spacing.md,
                top = spacing.xs,
                bottom = spacing.xs,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        Text(
            text = label,
            style = typography.chip,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .size(sizes.stepBadge)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_delete_chip),
                    tint = textColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }
    }
}

@Composable
private fun SectionsDropdownCapsule(
    customLists: List<CustomList>,
    selectedCustomListId: CustomListId?,
    onSelectAll: () -> Unit,
    onSelectSection: (CustomListId) -> Unit,
    onCreateSection: () -> Unit,
    onEditSection: (CustomListId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    var expanded by remember { mutableStateOf(false) }

    val activeSection = remember(customLists, selectedCustomListId) {
        selectedCustomListId?.let { id -> customLists.firstOrNull { it.id == id } }
    }
    val label = if (activeSection != null) {
        if (activeSection.recipeIds.isNotEmpty()) "${activeSection.name} (${activeSection.recipeIds.size})"
        else activeSection.name
    } else {
        stringResource(R.string.home_sections_button)
    }
    val isActive = activeSection != null

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(sizes.minTouchTarget)
                .clip(shapes.iconControl)
                .background(if (isActive) colors.accent.copy(alpha = 0.14f) else colors.surface)
                .border(
                    sizes.borderThin,
                    if (isActive) colors.accent else colors.cardBorder,
                    shapes.iconControl,
                )
                .clickable { expanded = true }
                .padding(horizontal = spacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = typography.chip,
                color = if (isActive) colors.accent else colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(spacing.xxs))
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                tint = if (isActive) colors.accent else colors.inkMuted,
                modifier = Modifier.size(sizes.iconSm),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = shapes.buttonLarge,
            containerColor = colors.surface,
            border = BorderStroke(sizes.borderThin, colors.cardBorder),
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.home_sections_create),
                        style = typography.bodyMedium,
                        color = colors.accent,
                    )
                },
                onClick = {
                    expanded = false
                    onCreateSection()
                },
            )
            HorizontalDivider(thickness = sizes.borderThin, color = colors.cardBorder)
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.home_sections_all),
                        style = typography.bodyMedium,
                        color = if (!isActive) colors.accent else colors.ink,
                    )
                },
                onClick = {
                    expanded = false
                    onSelectAll()
                },
            )
            customLists.forEach { section ->
                val isSelected = section.id == selectedCustomListId
                val suffix = if (section.recipeIds.isNotEmpty()) " (${section.recipeIds.size})" else ""
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${section.name}$suffix",
                                style = typography.bodyMedium,
                                color = if (isSelected) colors.accent else colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.collection_rename_title),
                                tint = colors.inkMuted,
                                modifier = Modifier
                                    .size(sizes.iconSm)
                                    .clickable {
                                        expanded = false
                                        onEditSection(section.id)
                                    },
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelectSection(section.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun SortSelectorPill(
    current: RecipeSortOption,
    onSelect: (RecipeSortOption) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    var expanded by remember { mutableStateOf(false) }

    val isNonDefaultSort = current != RecipeSortOption.RECENT

    Box {
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(shapes.iconControl)
                .background(if (isNonDefaultSort) colors.accent.copy(alpha = 0.14f) else colors.surface)
                .border(
                    sizes.borderThin,
                    if (isNonDefaultSort) colors.accent else colors.cardBorder,
                    shapes.iconControl,
                )
                .clickable { expanded = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = stringResource(R.string.sort_recent),
                tint = if (isNonDefaultSort) colors.accent else colors.ink,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = shapes.card,
            containerColor = colors.surface,
            tonalElevation = spacing.none,
            shadowElevation = sizes.dropdownElevation,
            border = BorderStroke(sizes.borderThin, colors.cardBorder),
        ) {
            RecipeSortOption.entries.forEach { option ->
                val isSelected = option == current
                val itemBg by animateColorAsState(
                    targetValue = if (isSelected) colors.accent.copy(alpha = 0.12f) else colors.surface,
                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                    label = "sort_item_bg",
                )
                val itemInk by animateColorAsState(
                    targetValue = if (isSelected) colors.accent else colors.ink,
                    animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing),
                    label = "sort_item_ink",
                )
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.iconControl)
                                .background(itemBg)
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = sortOptionLabel(option),
                                style = if (isSelected) typography.button else typography.bodyMedium,
                                color = itemInk,
                            )
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(spacing.sm))
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    contentPadding = PaddingValues(horizontal = spacing.xs, vertical = spacing.xxs),
                )
            }
        }
    }
}

@Composable
private fun sortOptionLabel(option: RecipeSortOption): String = when (option) {
    RecipeSortOption.RECENT -> stringResource(R.string.sort_recent)
    RecipeSortOption.ALPHABETICAL -> stringResource(R.string.sort_alphabetical)
    RecipeSortOption.TIME -> stringResource(R.string.sort_time)
    RecipeSortOption.FAVORITES_FIRST -> stringResource(R.string.sort_favorites_first)
}

@Composable
private fun ViewModeSwitcher(
    current: RecipeViewMode,
    onSelect: (RecipeViewMode) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Row(
        modifier = Modifier
            .clip(shapes.iconControl)
            .background(colors.surface)
            .border(sizes.borderThin, androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant, shapes.iconControl)
            .padding(spacing.xxs),
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
        ViewModeIconButton(
            icon = Icons.Rounded.GridView,
            contentDescription = stringResource(R.string.view_mode_grid),
            selected = current == RecipeViewMode.GRID,
            onClick = { onSelect(RecipeViewMode.GRID) },
        )
        ViewModeIconButton(
            icon = Icons.AutoMirrored.Rounded.FormatListBulleted,
            contentDescription = stringResource(R.string.view_mode_list),
            selected = current == RecipeViewMode.LIST,
            onClick = { onSelect(RecipeViewMode.LIST) },
        )
    }
}

@Composable
private fun ViewModeIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .size(sizes.minTouchTarget)
            .clip(shapes.badge)
            .background(if (selected) colors.accent else colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) colors.onAccent else colors.ink,
            modifier = Modifier.size(sizes.iconSm),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecipeGridCard(
    recipe: Recipe,
    onClick: () -> Unit,
    onQuickPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onQuickPreview,
            )
            .padding(bottom = spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shapes.card),
        ) {
            RecipeCoverArtwork(
                recipe = recipe,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.xs)
                    .size(sizes.minTouchTarget)
                    .clip(CircleShape)
                    .background(colors.surface.copy(alpha = 0.92f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onToggleFavorite,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = stringResource(R.string.action_favorite),
                    tint = if (recipe.isFavorite) colors.favorite else colors.ink,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        Spacer(modifier = Modifier.height(spacing.xs))

        Text(
            text = recipe.title,
            style = typography.cardTitle,
            color = colors.ink,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = spacing.xs),
        )

        Spacer(modifier = Modifier.height(spacing.xxs))

        val servingsText = pluralStringResource(R.plurals.servings_count_plural, recipe.servings, recipe.servings)
        Text(
            text = "${stringResource(R.string.meta_minutes, recipe.totalTimeMinutes)} · $servingsText",
            style = typography.caption,
            color = colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = spacing.xs),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecipeListRowCard(
    recipe: Recipe,
    compact: Boolean,
    onClick: () -> Unit,
    onQuickPreview: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val thumbSize = if (compact) sizes.listThumbnailCompact else sizes.listThumbnail

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onQuickPreview,
            )
            .padding(if (compact) spacing.sm else spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecipeCoverArtwork(
            recipe = recipe,
            modifier = Modifier
                .size(thumbSize)
                .clip(shapes.iconControl),
        )

        Spacer(modifier = Modifier.width(spacing.sm))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = recipe.title,
                style = typography.cardTitle,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.basicMarquee(
                    iterations = Int.MAX_VALUE,
                    initialDelayMillis = 1500,
                    repeatDelayMillis = 1500,
                    velocity = spacing.lg,
                    spacing = MarqueeSpacing(sizes.chatAvatarSize),
                ),
            )
            Spacer(modifier = Modifier.height(spacing.xxs))
            val servingsText = pluralStringResource(R.plurals.servings_count_plural, recipe.servings, recipe.servings)
            Text(
                text = "${stringResource(R.string.meta_minutes, recipe.totalTimeMinutes)} · $servingsText",
                style = typography.caption,
                color = colors.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val firstTag = recipe.tags.firstOrNull()
            if (firstTag != null) {
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = firstTag.name,
                    style = typography.chip,
                    color = colors.ink,
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted)
                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                )
            }
        }

        // Circular clipped ripple so pressing the favorite heart never draws a square
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .clickable(onClick = onToggleFavorite),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.action_favorite),
                tint = if (recipe.isFavorite) colors.favorite else colors.inkMuted,
                modifier = Modifier.size(sizes.iconMd),
            )
        }
    }
}

@Composable
private fun QuickActionChip(
    label: String,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .heightIn(min = sizes.minTouchTarget)
            .clip(shapes.chip)
            .background(colors.surface)
            .border(sizes.borderThin, colors.outline, shapes.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = typography.chip,
            color = colors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun RecipeDraftCard(
    draft: RecipeDraft,
    onClick: () -> Unit,
    onDelete: () -> Unit,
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
                text = draft.title.ifBlank { stringResource(R.string.create_recipe_title) },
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
                .clickable(onClick = onDelete),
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

@Composable
private fun EmptyRecipesState(
    totalCount: Int,
    activeCollectionId: CustomListId? = null,
    onAddDishesToCollection: (CustomListId) -> Unit = {},
) {
    if (totalCount == 0) {
        EmptyStateCard(
            title = stringResource(R.string.empty_recipes_title),
            body = stringResource(R.string.empty_recipes_body),
            showMascot = false,
        )
    } else if (activeCollectionId != null) {
        EmptyStateCard(
            title = stringResource(R.string.empty_search_mascot_title),
            body = stringResource(R.string.empty_search_body),
            showMascot = true,
            actionLabel = stringResource(R.string.collection_add_dishes_cta),
            onActionClick = { onAddDishesToCollection(activeCollectionId) },
        )
    } else {
        EmptyStateCard(
            title = stringResource(R.string.empty_search_mascot_title),
            body = stringResource(R.string.empty_search_body),
            showMascot = true,
        )
    }
}

@Composable
private fun EmptyStateCard(
    title: String,
    body: String,
    showMascot: Boolean = false,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .padding(spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showMascot) {
            StrawberryMascot(
                mood = StrawberryMascotMood.CURIOUS,
                size = sizes.mascotMd,
            )
            Spacer(modifier = Modifier.height(spacing.md))
        }
        Text(
            text = title,
            style = typography.sectionHeading,
            color = colors.ink,
        )
        Spacer(modifier = Modifier.height(spacing.xs))
        Text(
            text = body,
            style = typography.body,
            color = colors.inkMuted,
        )
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(spacing.md))
            Box(
                modifier = Modifier
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.button)
                    .background(colors.accent)
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = spacing.lg, vertical = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionLabel,
                    style = typography.button,
                    color = colors.onAccent,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Understated, softly styled onboarding card inviting users without a Gemini API key
 * to connect one for AI recipe import, with a compact Connect action and dismiss button.
 */
@Composable
private fun GeminiApiOnboardingCard(
    onConnectClick: () -> Unit,
    onImportClick: (() -> Unit)? = null,
    onDismissClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.cardBorder, shapes.card)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.stepBadge)
                    .clip(shapes.badge)
                    .background(colors.accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.home_gemini_onboarding_title),
                    style = typography.cardTitle,
                    color = colors.ink,
                )
                Text(
                    text = stringResource(R.string.home_gemini_onboarding_body),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
            }
            Box(
                modifier = Modifier
                    .size(sizes.stepBadge)
                    .clip(shapes.chip)
                    .clickable(onClick = onDismissClick),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_dismiss),
                    tint = colors.inkMuted,
                    modifier = Modifier.size(sizes.iconSm),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onImportClick != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.chip)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.outlineStrong, shapes.chip)
                        .clickable(onClick = onImportClick)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.home_gemini_onboarding_import),
                        style = typography.button,
                        color = colors.ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.chip)
                    .background(colors.accent)
                    .clickable(onClick = onConnectClick)
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.home_gemini_onboarding_action),
                    style = typography.button,
                    color = colors.onAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}
