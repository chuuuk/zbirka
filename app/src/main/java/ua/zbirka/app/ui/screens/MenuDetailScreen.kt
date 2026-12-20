package ua.zbirka.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.core.content.ContextCompat
import ua.zbirka.app.data.media.MenuReminderScheduler
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import ua.zbirka.app.ui.components.MenuDishDetailSheet
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.ZbirkaNotificationBanner
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaMotion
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
    hasApiKey: Boolean = false,
    onGenerateDishIngredients: (suspend (dishName: String, guests: Int) -> Result<List<Ingredient>>)? = null,
    onGenerateMenuTips: (suspend (menuTitle: String, guests: Int, dishTitles: List<String>) -> Result<List<String>>)? = null,
    onBack: () -> Unit,
    onUpdateMenu: (Menu) -> Unit,
    onOpenShoppingList: () -> Unit,
    onAddMenuToGlobalShoppingList: (Menu) -> Int = { 0 },
    onAddDishIngredientsToGlobalShoppingList: (dishTitle: String, ingredients: List<Ingredient>) -> Unit = { _, _ -> },
    onSaveDishToRecipes: ((dishTitle: String, ingredients: List<Ingredient>, servings: Int) -> Unit)? = null,
    onAiParseDishesForSection: (suspend (rawText: String, guestCount: Int) -> Result<List<MenuDish>>)? = null,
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
    val haptic = LocalHapticFeedback.current

    val realRecipes = remember(availableRecipes) { availableRecipes.filterNot { it.isEmptyStub } }
    var notesDraft by remember(menu.id, menu.notes) { mutableStateOf(menu.notes) }
    var pickerCourseId by remember { mutableStateOf<String?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDuplicateConfirm by remember { mutableStateOf(false) }
    var activeGlobalDraggingDishId by remember { mutableStateOf<String?>(null) }
    var activeDishSheetTarget by remember { mutableStateOf<Pair<String, RecipeId>?>(null) }
    var shoppingToastMessage by remember { mutableStateOf<String?>(null) }
    var shoppingToastCanOpen by remember { mutableStateOf(false) }
    var addedCountPill by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(shoppingToastMessage) {
        if (shoppingToastMessage != null) {
            delay(3_200L)
            shoppingToastMessage = null
            shoppingToastCanOpen = false
        }
    }

    LaunchedEffect(addedCountPill) {
        if (addedCountPill != null) {
            delay(2_000L)
            addedCountPill = null
        }
    }

    fun toggleDishCooked(courseId: String, dishRecipeId: RecipeId) {
        val updatedCourses = menu.courses.map { c ->
            if (c.id == courseId) {
                c.copy(
                    dishes = c.dishes.map { d ->
                        if (d.recipeId == dishRecipeId) d.copy(isCooked = !d.isCooked) else d
                    },
                )
            } else {
                c
            }
        }
        onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
    }

    fun resetAllCookedMarks() {
        val updatedCourses = menu.courses.map { c ->
            c.copy(dishes = c.dishes.map { d -> d.copy(isCooked = false) })
        }
        onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
    }

    fun removeDishFromCourse(courseId: String, dishRecipeId: RecipeId) {
        val updatedCourses = menu.courses.map { c ->
            if (c.id == courseId) {
                c.copy(
                    dishes = c.dishes
                        .filterNot { it.recipeId == dishRecipeId }
                        .mapIndexed { idx, d -> d.copy(order = idx + 1) },
                )
            } else {
                c
            }
        }
        onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
    }

    fun moveDishInCourse(courseId: String, fromIndex: Int, toIndex: Int) {
        val updatedCourses = menu.courses.map { c ->
            if (c.id == courseId) {
                val sorted = c.dishes.sortedBy { it.order }.toMutableList()
                if (fromIndex in sorted.indices && toIndex in sorted.indices && fromIndex != toIndex) {
                    val moved = sorted.removeAt(fromIndex)
                    sorted.add(toIndex, moved)
                    c.copy(dishes = sorted.mapIndexed { idx, d -> d.copy(order = idx + 1) })
                } else {
                    c
                }
            } else {
                c
            }
        }
        onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
    }

    val anyCookedDish = remember(menu) { menu.allDishes.any { it.isCooked } }

    val formattedDate = remember(menu.eventDateIso) { formatReadableMenuDate(menu.eventDateIso) }
    val totalMinutes = remember(menu, recipesById) {
        MenuDishLinkPolicy.estimateTotalMinutes(menu, recipesById)
    }
    val approxDurationLabel = remember(totalMinutes, isUkrainian) {
        MenuDishLinkPolicy.formatApproxDuration(totalMinutes, isUkrainian)
    }
    val menuTipsContext = androidx.compose.ui.platform.LocalContext.current
    val tipsCache = remember(menuTipsContext) { ua.zbirka.app.data.local.MenuTipsCache(menuTipsContext) }
    val dishTitlesForTips = remember(menu, recipesById) {
        menu.allDishes.map { d -> MenuDishLinkPolicy.resolveDishTitle(d, recipesById) }.filter { it.isNotBlank() }
    }
    val dishListHash = remember(menu.title, menu.guestCount, dishTitlesForTips) {
        (menu.title + "|" + menu.guestCount + "|" + dishTitlesForTips.joinToString("|")).hashCode()
    }
    val tipLangTag = if (isUkrainian) "uk" else "en"
    val fallbackTips = remember(menu, recipesById, isUkrainian) {
        MenuDishLinkPolicy.buildContextualMenuTips(menu, recipesById, isUkrainian)
    }
    var aiCachedTips by remember(menu.id, dishListHash, tipLangTag) {
        mutableStateOf(tipsCache.getTips(menu.id.value, dishListHash, tipLangTag))
    }
    LaunchedEffect(menu.id, dishListHash, tipLangTag, hasApiKey) {
        if (hasApiKey && onGenerateMenuTips != null && aiCachedTips == null && dishTitlesForTips.isNotEmpty()) {
            onGenerateMenuTips(menu.title, menu.guestCount, dishTitlesForTips).onSuccess { generated ->
                if (generated.isNotEmpty()) {
                    tipsCache.saveTips(menu.id.value, dishListHash, tipLangTag, generated)
                    aiCachedTips = generated
                }
            }
        }
    }
    val contextualTips = aiCachedTips?.takeIf { it.isNotEmpty() } ?: fallbackTips
    var tipIndex by remember(menu.id) { mutableIntStateOf(0) }
    var tipResetToken by remember(menu.id) { mutableIntStateOf(0) }
    LaunchedEffect(menu.id, contextualTips.size, tipResetToken) {
        if (contextualTips.size <= 1) return@LaunchedEffect
        while (true) {
            delay(75_000L)
            tipIndex = (tipIndex + 1) % contextualTips.size
        }
    }
    val activeContextualTip = contextualTips[tipIndex.coerceIn(0, (contextualTips.size - 1).coerceAtLeast(0))]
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

                    val menuAddedToast = stringResource(R.string.menu_added_to_shopping_toast)
                    val menuEmptyToast = stringResource(R.string.menu_dish_nothing_to_add_toast)
                    val totalIngredientsCount = remember(menu, recipesById) {
                        menu.allDishes.sumOf { dish ->
                            if (dish.ingredients.isNotEmpty()) {
                                dish.ingredients.size
                            } else {
                                dish.recipeId?.let { recipesById[it]?.allIngredients?.size } ?: 0
                            }
                        }
                    }
                    val emptyDishNames = remember(menu, recipesById) {
                        menu.allDishes.mapNotNull { dish ->
                            val hasIngs = dish.ingredients.isNotEmpty() ||
                                (dish.recipeId?.let { recipesById[it]?.allIngredients?.isNotEmpty() } == true)
                            if (hasIngs) null else MenuDishLinkPolicy.resolveDishTitle(dish, recipesById).takeIf { it.isNotBlank() }
                        }
                    }
                    val partialToastTemplate = stringResource(
                        R.string.menu_shopping_partial_toast,
                        emptyDishNames.take(3).joinToString(", "),
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (totalIngredientsCount > 0) {
                            val buttonShape = RoundedCornerShape(16.dp)
                            val isAlreadyInShopping = addedCountPill != null
                            Row(
                                modifier = Modifier
                                    .heightIn(min = sizes.iconControl)
                                    .clip(buttonShape)
                                    .background(if (isAlreadyInShopping) colors.accent else colors.mascotButtonBackground)
                                    .border(
                                        sizes.borderThin,
                                        if (isAlreadyInShopping) colors.accent else colors.mascotBadgeBorder,
                                        buttonShape,
                                    )
                                    .clickable {
                                        if (isAlreadyInShopping) {
                                            onOpenShoppingList()
                                        } else {
                                            val count = onAddMenuToGlobalShoppingList(menu)
                                            if (count > 0) {
                                                addedCountPill = count
                                                shoppingToastMessage = if (emptyDishNames.isNotEmpty()) {
                                                    partialToastTemplate
                                                } else {
                                                    menuAddedToast
                                                }
                                                shoppingToastCanOpen = true
                                            } else {
                                                shoppingToastMessage = menuEmptyToast
                                                shoppingToastCanOpen = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Icon(
                                    imageVector = if (isAlreadyInShopping) Icons.Rounded.Check else Icons.Rounded.ShoppingCart,
                                    contentDescription = null,
                                    tint = if (isAlreadyInShopping) colors.onAccent else colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Text(
                                    text = stringResource(
                                        if (isAlreadyInShopping) R.string.action_already_in_shopping else R.string.action_add_to_shopping,
                                    ),
                                    style = typography.chip,
                                    color = if (isAlreadyInShopping) colors.onAccent else colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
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
                                shape = shapes.buttonLarge,
                                containerColor = colors.surface,
                                border = BorderStroke(sizes.borderThin, colors.cardBorder),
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
                                        showDuplicateConfirm = true
                                    },
                                )
                                if (anyCookedDish) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.menu_reset_cooked_marks), style = typography.bodyMedium, color = colors.ink) },
                                        onClick = {
                                            showOverflowMenu = false
                                            resetAllCookedMarks()
                                        },
                                    )
                                }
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
                }

                // Scrollable body (scroll pauses while dragging a dish to prevent viewport glitches)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(
                            state = rememberScrollState(),
                            enabled = activeGlobalDraggingDishId == null,
                        )
                        .imePadding()
                        .navigationBarsPadding()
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

                            val reminderContext = LocalContext.current
                            val isFutureMenu = remember(menu.eventDateIso) {
                                MenuReminderScheduler.isFutureEventDate(menu.eventDateIso)
                            }
                            if (isFutureMenu) {
                                var reminderEnabled by remember(menu.id) {
                                    mutableStateOf(MenuReminderScheduler.isEnabled(reminderContext, menu.id))
                                }
                                val reminderScheduledMsg = stringResource(
                                    R.string.menu_reminder_scheduled_toast,
                                    formattedDate ?: menu.eventDateIso.orEmpty(),
                                )
                                val reminderCancelledMsg = stringResource(R.string.menu_reminder_cancelled_toast)
                                val notifPermissionLauncher = rememberLauncherForActivityResult(
                                    ActivityResultContracts.RequestPermission(),
                                ) { granted ->
                                    if (granted) {
                                        MenuReminderScheduler.setEnabled(reminderContext, menu, recipesById, true)
                                        reminderEnabled = true
                                        shoppingToastMessage = reminderScheduledMsg
                                        shoppingToastCanOpen = false
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(if (reminderEnabled) colors.accent else colors.surface)
                                        .border(
                                            sizes.borderThin,
                                            if (reminderEnabled) colors.accent else colors.cardBorder,
                                            shapes.chip,
                                        )
                                        .clickable {
                                            if (reminderEnabled) {
                                                MenuReminderScheduler.setEnabled(reminderContext, menu, recipesById, false)
                                                reminderEnabled = false
                                                shoppingToastMessage = reminderCancelledMsg
                                                shoppingToastCanOpen = false
                                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                ContextCompat.checkSelfPermission(
                                                    reminderContext,
                                                    Manifest.permission.POST_NOTIFICATIONS,
                                                ) != PackageManager.PERMISSION_GRANTED
                                            ) {
                                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                MenuReminderScheduler.setEnabled(reminderContext, menu, recipesById, true)
                                                reminderEnabled = true
                                                shoppingToastMessage = reminderScheduledMsg
                                                shoppingToastCanOpen = false
                                            }
                                        }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = if (reminderEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = null,
                                        tint = if (reminderEnabled) colors.onAccent else colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = stringResource(
                                            if (reminderEnabled) R.string.menu_reminder_toggle_on else R.string.menu_reminder_toggle_off,
                                        ),
                                        style = typography.caption,
                                        color = if (reminderEnabled) colors.onAccent else colors.ink,
                                        maxLines = 1,
                                    )
                                }
                            }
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
                            fun rescaleMenuForGuests(nextGuests: Int): Menu {
                                val oldGuests = menu.guestCount.coerceAtLeast(1)
                                val safeNext = nextGuests.coerceAtLeast(1)
                                val factor = safeNext.toDouble() / oldGuests.toDouble()
                                val updatedCourses = menu.courses.map { course ->
                                    course.copy(
                                        dishes = course.dishes.map { dish ->
                                            val isPortioned = MenuDishLinkPolicy.isPortionedDish(dish, recipesById)
                                            // Strict rule: Shared table dishes NEVER auto-scale when Guest count changes
                                            if (!isPortioned) {
                                                dish
                                            } else {
                                                val hasManualOverride = dish.servingsOverride != null && dish.servingsOverride != oldGuests
                                                if (hasManualOverride) {
                                                    dish
                                                } else {
                                                    val rescaledIngredients = dish.ingredients.map { ing ->
                                                        if (ing.amount == null || ing.unit == ua.zbirka.app.domain.model.MeasurementUnit.TO_TASTE || ing.unit == ua.zbirka.app.domain.model.MeasurementUnit.PINCH) {
                                                            ing
                                                        } else {
                                                            val rawAmt = ing.amount * factor
                                                            val rounded = when (ing.unit) {
                                                                ua.zbirka.app.domain.model.MeasurementUnit.G ->
                                                                    if (rawAmt >= 20.0) (kotlin.math.round(rawAmt / 5.0) * 5.0).coerceAtLeast(5.0) else kotlin.math.round(rawAmt).coerceAtLeast(1.0)
                                                                ua.zbirka.app.domain.model.MeasurementUnit.ML ->
                                                                    if (rawAmt >= 30.0) (kotlin.math.round(rawAmt / 10.0) * 10.0).coerceAtLeast(10.0) else kotlin.math.round(rawAmt).coerceAtLeast(1.0)
                                                                else -> ua.zbirka.app.domain.policy.PortionScaler.roundForUnit(rawAmt, ing.unit)
                                                            }
                                                            ing.copy(amount = rounded)
                                                        }
                                                    }
                                                    dish.copy(
                                                        servingsOverride = safeNext,
                                                        ingredients = rescaledIngredients,
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                                return menu.copy(
                                    guestCount = safeNext,
                                    courses = updatedCourses,
                                    updatedAtEpochMs = System.currentTimeMillis(),
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(sizes.stepBadge)
                                    .clip(CircleShape)
                                    .background(colors.surfaceMuted)
                                    .clickable(enabled = menu.guestCount > 1) {
                                        onUpdateMenu(rescaleMenuForGuests((menu.guestCount - 1).coerceAtLeast(1)))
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
                                        onUpdateMenu(rescaleMenuForGuests(menu.guestCount + 1))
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

                    // 3. Context-aware dynamic AI mascot tips (hidden when AI is not configured; clean sequential fade transition)
                    if (hasApiKey) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            StrawberryMascot(
                                mood = StrawberryMascotMood.SOUS_CHEF,
                                size = sizes.iconControl,
                                useThemeAccent = true,
                                showHalo = false,
                                modifier = Modifier.padding(top = spacing.sm),
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(shapes.card)
                                    .background(colors.surface)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                    .clickable(enabled = contextualTips.size > 1) {
                                        tipIndex = (tipIndex + 1) % contextualTips.size
                                        tipResetToken += 1
                                    }
                                    .padding(horizontal = spacing.md, vertical = spacing.sm),
                            ) {
                                AnimatedContent(
                                    targetState = activeContextualTip,
                                    transitionSpec = {
                                        fadeIn(tween(200, delayMillis = 120, easing = FastOutSlowInEasing)) togetherWith
                                            fadeOut(tween(120, easing = FastOutSlowInEasing))
                                    },
                                    label = "menu_dynamic_tip",
                                ) { tipText ->
                                    Text(
                                        text = tipText,
                                        style = typography.bodyMedium,
                                        color = colors.ink,
                                    )
                                }
                            }
                        }
                    }

                    // 5. Course sections: populated sections first; collapse empty sections into compact quick-add chips once any section has dishes
                    val orderedCourses = remember(menu.courses) {
                        menu.courses.sortedBy { it.order }
                    }
                    val populatedCourses = remember(orderedCourses) {
                        orderedCourses.filter { it.dishes.isNotEmpty() }
                    }
                    val emptyCourses = remember(orderedCourses) {
                        orderedCourses.filter { it.dishes.isEmpty() }
                    }
                    val visibleFullCourses = if (populatedCourses.isNotEmpty()) populatedCourses else orderedCourses

                    visibleFullCourses.forEach { course ->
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
                                val sortedDrinks = course.dishes.sortedBy { it.order }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    sortedDrinks.forEachIndexed { drinkIdx, dish ->
                                        val dishTitle = MenuDishLinkPolicy.resolveDishTitle(dish, recipesById)
                                        val isLinked = MenuDishLinkPolicy.isLinkedToExistingRecipe(dish, recipesById)
                                        if (dishTitle.isNotBlank()) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(shapes.chip)
                                                    .background(if (dish.isCooked) colors.surfaceMuted else colors.surface)
                                                    .border(
                                                        sizes.borderThin,
                                                        if (dish.isCooked) colors.accent.copy(alpha = 0.45f) else colors.cardBorder,
                                                        shapes.chip,
                                                    )
                                                    .clickable {
                                                        activeDishSheetTarget = course.id to dish.recipeId
                                                    }
                                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                            ) {
                                                // Interactive "Cooked / Ready" checkmark toggle
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.iconMd)
                                                        .clip(CircleShape)
                                                        .background(if (dish.isCooked) colors.accent else colors.surface)
                                                        .then(
                                                            if (dish.isCooked) Modifier
                                                            else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                                        )
                                                        .clickable { toggleDishCooked(course.id, dish.recipeId) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    if (dish.isCooked) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = stringResource(R.string.menu_item_cooked_cd),
                                                            tint = colors.onAccent,
                                                            modifier = Modifier.size(sizes.iconSm),
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = dishTitle,
                                                    style = if (dish.isCooked) {
                                                        typography.chip.copy(textDecoration = TextDecoration.LineThrough)
                                                    } else {
                                                        typography.chip
                                                    },
                                                    color = if (dish.isCooked) colors.inkMuted else colors.ink,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (sortedDrinks.size > 1 && drinkIdx > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(sizes.iconMd)
                                                            .clip(CircleShape)
                                                            .clickable { moveDishInCourse(course.id, drinkIdx, drinkIdx - 1) },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                                            contentDescription = null,
                                                            tint = colors.inkMuted,
                                                            modifier = Modifier.size(sizes.iconSm),
                                                        )
                                                    }
                                                }
                                                if (sortedDrinks.size > 1 && drinkIdx < sortedDrinks.lastIndex) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(sizes.iconMd)
                                                            .clip(CircleShape)
                                                            .clickable { moveDishInCourse(course.id, drinkIdx, drinkIdx + 1) },
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                            contentDescription = null,
                                                            tint = colors.inkMuted,
                                                            modifier = Modifier.size(sizes.iconSm),
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.iconMd)
                                                        .clip(CircleShape)
                                                        .clickable { removeDishFromCourse(course.id, dish.recipeId) },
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
                                        val animatedScale by animateFloatAsState(
                                            targetValue = if (isDragging) 1.02f else 1f,
                                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                            label = "menu_dish_drag_scale",
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .zIndex(if (isDragging) 10f else 0f)
                                                .onSizeChanged { dishHeightsPx[dish.recipeId.value] = it.height }
                                                .graphicsLayer {
                                                    scaleX = animatedScale
                                                    scaleY = animatedScale
                                                    translationY = if (isDragging) dishDragOffsetY else 0f
                                                    shape = shapes.card
                                                    clip = true
                                                }
                                                .clip(shapes.card)
                                                .background(if (dish.isCooked) colors.surfaceMuted else colors.surface)
                                                .border(
                                                    width = if (isDragging) sizes.borderAccent else sizes.borderThin,
                                                    color = if (isDragging) colors.accent else colors.cardBorder,
                                                    shape = shapes.card,
                                                )
                                                .pointerInput(course.id, dish.recipeId.value) {
                                                    detectDragGesturesAfterLongPress(
                                                        onDragStart = {
                                                            if (liveDishes.size <= 1) return@detectDragGesturesAfterLongPress
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            draggingDishId = dish.recipeId.value
                                                            activeGlobalDraggingDishId = dish.recipeId.value
                                                            dishDragOffsetY = 0f
                                                        },
                                                        onDragEnd = {
                                                            val finalOrder = liveDishes.mapIndexed { i, d -> d.copy(order = i + 1) }
                                                            draggingDishId = null
                                                            activeGlobalDraggingDishId = null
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
                                                            activeGlobalDraggingDishId = null
                                                            dishDragOffsetY = 0f
                                                            liveDishes = course.dishes.sortedBy { it.order }
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            if (liveDishes.size <= 1) return@detectDragGesturesAfterLongPress
                                                            change.consume()
                                                            dishDragOffsetY += dragAmount.y
                                                            while (dishDragOffsetY > 0f) {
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
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                } else {
                                                                    break
                                                                }
                                                            }
                                                            while (dishDragOffsetY < 0f) {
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
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                } else {
                                                                    break
                                                                }
                                                            }
                                                        },
                                                    )
                                                }
                                                .clickable {
                                                    activeDishSheetTarget = course.id to dish.recipeId
                                                }
                                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                                        ) {
                                            // Interactive "Cooked" checkbox
                                            Box(
                                                modifier = Modifier
                                                    .size(sizes.checkboxSize)
                                                    .clip(CircleShape)
                                                    .background(if (dish.isCooked) colors.accent else colors.surface)
                                                    .then(
                                                        if (dish.isCooked) Modifier
                                                        else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                                    )
                                                    .clickable { toggleDishCooked(course.id, dish.recipeId) },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (dish.isCooked) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = stringResource(R.string.menu_item_cooked_cd),
                                                        tint = colors.onAccent,
                                                        modifier = Modifier.size(sizes.iconSm),
                                                    )
                                                }
                                            }

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                            ) {
                                                val isPortioned = MenuDishLinkPolicy.isPortionedDish(dish, recipesById)
                                                val effectiveIngCount = if (dish.ingredients.isNotEmpty()) {
                                                    dish.ingredients.size
                                                } else {
                                                    linkedRecipe?.allIngredients?.size ?: 0
                                                }
                                                val productsLabel = if (effectiveIngCount > 0) {
                                                    pluralStringResource(
                                                        R.plurals.menu_dish_products_count_plural,
                                                        effectiveIngCount,
                                                        effectiveIngCount,
                                                    )
                                                } else {
                                                    stringResource(R.string.menu_dish_add_ingredients_hint)
                                                }
                                                Text(
                                                    text = dishTitle,
                                                    style = if (dish.isCooked) {
                                                        typography.cardTitle.copy(textDecoration = TextDecoration.LineThrough)
                                                    } else {
                                                        typography.cardTitle
                                                    },
                                                    color = if (dish.isCooked) colors.inkMuted else colors.ink,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                val subtitleText = buildString {
                                                    if (isPortioned) {
                                                        append("×$portionsCount · ")
                                                    }
                                                    append(productsLabel)
                                                    val cleanDur = durationPart.removePrefix(" · ")
                                                    if (cleanDur.isNotBlank()) {
                                                        append(" · ")
                                                        append(cleanDur)
                                                    }
                                                }
                                                Text(
                                                    text = subtitleText,
                                                    style = typography.caption,
                                                    color = if (effectiveIngCount > 0) colors.inkMuted else colors.accent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = colors.inkMuted,
                                                modifier = Modifier.size(sizes.iconSm),
                                            )

                                            Box(
                                                modifier = Modifier
                                                    .size(sizes.stepBadge)
                                                    .clip(CircleShape)
                                                    .clickable { removeDishFromCourse(course.id, dish.recipeId) },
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
                                }
                            }
                        }
                    }

                    // Compact quick-add pill chips for empty categories when at least one section already has dishes
                    if (populatedCourses.isNotEmpty() && emptyCourses.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            emptyCourses.forEach { emptyCourse ->
                                Row(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                        .clickable { pickerCourseId = emptyCourse.id }
                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Text(
                                        text = emptyCourse.title,
                                        style = typography.chip,
                                        color = colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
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
            }

            // Dish picker overlay (with smart tag filtering for Desserts & Drinks)
            val activeCourseId = pickerCourseId
            if (activeCourseId != null) {
                val activeCourse = menu.courses.firstOrNull { it.id == activeCourseId }
                if (activeCourse != null) {
                    val preferredTag = when {
                        MenuDishLinkPolicy.isDessertsCourse(activeCourse) -> "Десерт"
                        MenuDishLinkPolicy.isDrinksCourse(activeCourse) -> "Напій"
                        else -> null
                    }
                    DishPickerOverlay(
                        availableRecipes = realRecipes,
                        selectedRecipeIds = activeCourse.dishes.map { it.recipeId }.toSet(),
                        preferredTagFilter = preferredTag,
                        prioritizeManualEntry = MenuDishLinkPolicy.isDrinksCourse(activeCourse),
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
                                MenuDish(recipeId = matched.id, order = activeCourse.dishes.size + 1, servingsOverride = null)
                            } else {
                                MenuDishLinkPolicy.createUnlinkedDish(
                                    title = customTitle,
                                    order = activeCourse.dishes.size + 1,
                                    servingsOverride = null,
                                )
                            }
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == activeCourseId) c.copy(dishes = c.dishes + newDish) else c
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onAiParseDishesForSection = onAiParseDishesForSection?.let { parser ->
                            { rawText -> parser(rawText, menu.guestCount) }
                        },
                        onAddParsedDishes = { parsedDishes ->
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == activeCourseId) {
                                    val combined = (c.dishes + parsedDishes).mapIndexed { idx, d -> d.copy(order = idx + 1) }
                                    c.copy(dishes = combined)
                                } else {
                                    c
                                }
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onDismiss = { pickerCourseId = null },
                    )
                }
            }

            // Interactive 2/3-height dish detail & ingredient sheet (replaces rename dialog)
            val sheetTarget = activeDishSheetTarget
            if (sheetTarget != null) {
                val (targetCourseId, targetDishRecipeId) = sheetTarget
                val targetDish = menu.courses
                    .firstOrNull { it.id == targetCourseId }
                    ?.dishes
                    ?.firstOrNull { it.recipeId == targetDishRecipeId }
                if (targetDish != null) {
                    val linkedRecipe = if (MenuDishLinkPolicy.isLinkedToExistingRecipe(targetDish, recipesById)) {
                        recipesById[targetDish.recipeId]
                    } else {
                        null
                    }
                    val resolvedTitle = MenuDishLinkPolicy.resolveDishTitle(targetDish, recipesById)
                    MenuDishDetailSheet(
                        dish = targetDish,
                        dishTitle = resolvedTitle,
                        guestCount = menu.guestCount,
                        linkedRecipe = linkedRecipe,
                        isUkrainian = isUkrainian,
                        hasApiKey = hasApiKey,
                        onDismiss = { activeDishSheetTarget = null },
                        onRenameDish = { newTitle ->
                            val updatedDish = MenuDishLinkPolicy.renameUnlinkedDish(targetDish, newTitle)
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == targetCourseId) {
                                    c.copy(
                                        dishes = c.dishes.map { d ->
                                            if (d.recipeId == targetDish.recipeId) updatedDish else d
                                        },
                                    )
                                } else {
                                    c
                                }
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onUpdateIngredients = { updatedIngredients ->
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == targetCourseId) {
                                    c.copy(
                                        dishes = c.dishes.map { d ->
                                            if (d.recipeId == targetDish.recipeId) {
                                                d.copy(
                                                    ingredients = updatedIngredients,
                                                    servingsOverride = d.servingsOverride ?: menu.guestCount,
                                                )
                                            } else {
                                                d
                                            }
                                        },
                                    )
                                } else {
                                    c
                                }
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onUpdateDishMeta = { portionedOverride, servingsOverride ->
                            val updatedCourses = menu.courses.map { c ->
                                if (c.id == targetCourseId) {
                                    c.copy(
                                        dishes = c.dishes.map { d ->
                                            if (d.recipeId == targetDish.recipeId) {
                                                d.copy(
                                                    isPortionedOverride = portionedOverride,
                                                    servingsOverride = servingsOverride,
                                                )
                                            } else {
                                                d
                                            }
                                        },
                                    )
                                } else {
                                    c
                                }
                            }
                            onUpdateMenu(menu.copy(courses = updatedCourses, updatedAtEpochMs = System.currentTimeMillis()))
                        },
                        onOpenLinkedRecipe = linkedRecipe?.let { recipe ->
                            { onOpenRecipe(recipe.id) }
                        },
                        onAddDishToGlobalShoppingList = { finalTitle, finalIngredients ->
                            onAddDishIngredientsToGlobalShoppingList(finalTitle, finalIngredients)
                            shoppingToastMessage = null
                        },
                        onSaveDishToRecipes = onSaveDishToRecipes,
                        onGenerateDishIngredients = onGenerateDishIngredients,
                    )
                }
            }

            // Confirmation toast when menu ingredients are added to the global Shopping List
            AnimatedVisibility(
                visible = shoppingToastMessage != null,
                enter = fadeIn(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md),
            ) {
                ZbirkaNotificationBanner(
                    message = shoppingToastMessage.orEmpty(),
                    actionLabel = if (shoppingToastCanOpen) stringResource(R.string.action_open) else null,
                    onActionClick = if (shoppingToastCanOpen) {
                        {
                            shoppingToastMessage = null
                            onOpenShoppingList()
                        }
                    } else {
                        null
                    },
                    fillWidth = true,
                )
            }

            if (showDuplicateConfirm) {
                AlertDialog(
                    onDismissRequest = { showDuplicateConfirm = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_duplicate_confirm_title, menu.title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Text(
                            text = stringResource(
                                R.string.menu_duplicate_confirm_body,
                                menu.allDishes.size,
                                menu.guestCount,
                            ),
                            style = typography.body,
                            color = colors.inkMuted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showDuplicateConfirm = false
                                onDuplicateMenu(menu)
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.menu_duplicate_confirm_action),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDuplicateConfirm = false }) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                style = typography.button,
                                color = colors.inkMuted,
                            )
                        }
                    },
                )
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
