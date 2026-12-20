package ua.zbirka.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import kotlinx.coroutines.delay
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.GeminiMenuPlanDto
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.MenuDishLinkPolicy
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.ui.components.AiEdgeGlowOverlay
import ua.zbirka.app.ui.components.MenuDishDetailSheet
import ua.zbirka.app.ui.components.StrawberryMascot
import ua.zbirka.app.ui.components.StrawberryMascotMood
import ua.zbirka.app.ui.components.TitleOnlyAiHelperSheet
import ua.zbirka.app.ui.components.UnsavedChangesSheet
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.util.UUID

enum class HolidayMenuSeason {
    CHRISTMAS,
    NEW_YEAR,
    WINTER,
    EASTER,
    SUMMER,
    AUTUMN,
}

/**
 * Pure seasonal/holiday menu name suggestion helper (JVM unit-testable).
 */
object HolidayMenuSuggestionPolicy {
    fun resolveSeason(month: Int, dayOfMonth: Int): HolidayMenuSeason = when {
        month == 12 && dayOfMonth <= 25 -> HolidayMenuSeason.CHRISTMAS
        (month == 12 && dayOfMonth >= 26) || (month == 1 && dayOfMonth <= 14) -> HolidayMenuSeason.NEW_YEAR
        (month == 1 && dayOfMonth >= 15) || (month == 2 && dayOfMonth <= 20) -> HolidayMenuSeason.WINTER
        (month == 2 && dayOfMonth >= 21) || month in 3..4 || (month == 5 && dayOfMonth <= 15) -> HolidayMenuSeason.EASTER
        (month == 5 && dayOfMonth >= 16) || month in 6..8 -> HolidayMenuSeason.SUMMER
        else -> HolidayMenuSeason.AUTUMN
    }
}

/**
 * Pure helper detecting whether a menu course represents Drinks ("Напої" / "Drinks")
 * and encoding/decoding optional Additional Drinks text cleanly inside menu notes.
 */
object MenuDrinksHelper {
    private val drinksKeys = setOf("напої", "напоі", "drinks", "beverages", "напитки")
    private val extraDrinksPrefixes = listOf("Додаткові напої:", "Additional drinks:")

    fun isDrinksCourse(title: String): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(title)
        return norm in drinksKeys
    }

    fun splitNotesAndExtraDrinks(rawNotes: String): Pair<String, String> {
        if (rawNotes.isBlank()) return "" to ""
        val lines = rawNotes.lines()
        val extraLines = mutableListOf<String>()
        val regularLines = mutableListOf<String>()
        for (line in lines) {
            val matchedPrefix = extraDrinksPrefixes.firstOrNull { line.trim().startsWith(it, ignoreCase = true) }
            if (matchedPrefix != null) {
                extraLines += line.trim().substring(matchedPrefix.length).trim()
            } else {
                regularLines += line
            }
        }
        return regularLines.joinToString("\n").trim() to extraLines.filter { it.isNotBlank() }.joinToString(", ")
    }

    fun combineNotesAndExtraDrinks(notes: String, extraDrinks: String, label: String): String {
        val cleanNotes = notes.trim()
        val cleanDrinks = extraDrinks.trim()
        if (cleanDrinks.isEmpty()) return cleanNotes
        val drinksLine = "$label: $cleanDrinks"
        return if (cleanNotes.isEmpty()) drinksLine else "$cleanNotes\n$drinksLine"
    }
}

/**
 * Pure deduplication helper preventing duplicate courses by normalized title
 * when creating menus or applying AI-generated menu plans.
 */
object MenuCourseDeduplicator {
    fun deduplicate(courses: List<MenuCourse>): List<MenuCourse> {
        val merged = linkedMapOf<String, MenuCourse>()
        for (course in courses) {
            val key = UkrainianSearchNormalizer.normalize(course.title)
                .ifBlank { course.id }
            val existing = merged[key]
            if (existing == null) {
                merged[key] = course
            } else {
                val combinedDishes = (existing.dishes + course.dishes)
                    .distinctBy { it.recipeId }
                    .mapIndexed { idx, dish -> dish.copy(order = idx + 1) }
                merged[key] = existing.copy(dishes = combinedDishes)
            }
        }
        return merged.values.mapIndexed { idx, c -> c.copy(order = idx + 1) }
    }
}

/**
 * Redesigned Create / Edit Menu screen matching refs/create-menu:
 * mascot greeting bubble, title + quick occasion chips, combined Date & Guests card,
 * inline AI Menu Builder card, clean deduplicated course cards with inline dish/quantity inputs
 * and existing-recipe linker (never creating empty placeholder recipes).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MenuEditorScreen(
    existingMenu: Menu?,
    initialAiPlan: GeminiMenuPlanDto? = null,
    autoOpenAiFill: Boolean = false,
    availableRecipes: List<Recipe>,
    isUkrainian: Boolean = true,
    hasApiKey: Boolean = false,
    onGenerateDishIngredients: (suspend (dishName: String, guests: Int) -> Result<List<Ingredient>>)? = null,
    onBack: () -> Unit,
    onRequestDatePicker: ((currentIso: String, onPicked: (String) -> Unit) -> Unit)? = null,
    onAutoSaveDraft: (Menu) -> Unit = {},
    onDiscardDraft: () -> Unit = {},
    onAiFillMenu: suspend (rawText: String, photoUri: Uri?) -> Result<GeminiMenuPlanDto>,
    onSave: (Menu) -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val radii = ZbirkaTheme.radii
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val realRecipes = remember(availableRecipes) { availableRecipes.filterNot { it.isEmptyStub } }
    val recipesById = remember(realRecipes) { realRecipes.associateBy { it.id } }

    val defaultStarters = stringResource(R.string.menu_course_starters)
    val defaultMains = stringResource(R.string.menu_course_mains)
    val defaultDesserts = stringResource(R.string.menu_course_desserts)
    val defaultDrinks = stringResource(R.string.menu_course_drinks)

    val menuId = remember(existingMenu?.id) { existingMenu?.id ?: MenuId(UUID.randomUUID().toString()) }
    var title by remember(existingMenu?.id) { mutableStateOf(existingMenu?.title.orEmpty()) }
    var eventDateIso by remember(existingMenu?.id) { mutableStateOf(existingMenu?.eventDateIso.orEmpty()) }
    var guestCount by remember(existingMenu?.id) { mutableIntStateOf(existingMenu?.guestCount ?: 4) }
    var notes by remember(existingMenu?.id) { mutableStateOf(existingMenu?.notes.orEmpty()) }

    var courses by remember(existingMenu?.id) {
        mutableStateOf(
            MenuCourseDeduplicator.deduplicate(
                existingMenu?.courses?.sortedBy { it.order } ?: listOf(
                    MenuCourse(id = UUID.randomUUID().toString(), title = defaultStarters, order = 1),
                    MenuCourse(id = UUID.randomUUID().toString(), title = defaultMains, order = 2),
                    MenuCourse(id = UUID.randomUUID().toString(), title = defaultDesserts, order = 3),
                    MenuCourse(id = UUID.randomUUID().toString(), title = defaultDrinks, order = 4),
                ),
            ),
        )
    }

    var aiPromptText by remember(existingMenu?.id) { mutableStateOf("") }
    var isAiFilling by remember { mutableStateOf(false) }
    var aiFillError by remember { mutableStateOf<String?>(null) }

    val draftDishNames = remember { mutableStateMapOf<String, String>() }
    val draftDishQtys = remember { mutableStateMapOf<String, String>() }
    var pickerCourseId by remember { mutableStateOf<String?>(null) }
    var showAddSectionDialog by remember { mutableStateOf(false) }
    var newSectionName by remember { mutableStateOf("") }
    var draggingCourseId by remember { mutableStateOf<String?>(null) }
    var courseDragOffsetY by remember { mutableFloatStateOf(0f) }
    val courseHeightsPx = remember { mutableStateMapOf<String, Int>() }
    var draggingDishKey by remember { mutableStateOf<String?>(null) }
    var activeDishSheetTarget by remember { mutableStateOf<Pair<String, RecipeId>?>(null) }
    var showTitleOnlyAiSheet by remember { mutableStateOf(false) }
    var showUnsavedChangesSheet by remember { mutableStateOf(false) }
    val editorScrollState = rememberScrollState()

    fun buildCoursesSignature(list: List<MenuCourse>): String = list.joinToString("|") { c ->
        val dishSig = c.dishes.sortedBy { it.order }.joinToString(",") { d ->
            val ingSig = d.ingredients.joinToString(";") { "${it.name}:${it.amount}:${it.unit}:${it.customUnit}" }
            val resolvedTitle = MenuDishLinkPolicy.resolveDishTitle(d, recipesById)
            val resolvedQty = MenuDishLinkPolicy.resolveQuantityLabel(d, guestCount)
            "${d.recipeId.value}:$resolvedTitle:${d.servingsOverride}:$resolvedQty:$ingSig"
        }
        "${c.title.trim()}=[$dishSig]"
    }

    val initialTitle = remember(existingMenu?.id) { existingMenu?.title.orEmpty().trim() }
    val initialDate = remember(existingMenu?.id) { existingMenu?.eventDateIso.orEmpty().trim() }
    val initialGuests = remember(existingMenu?.id) { existingMenu?.guestCount ?: 4 }
    val initialNotes = remember(existingMenu?.id) { existingMenu?.notes.orEmpty().trim() }
    val initialCoursesSig = remember(existingMenu?.id) { buildCoursesSignature(courses) }

    val isDirty = title.trim() != initialTitle ||
        eventDateIso.trim() != initialDate ||
        guestCount != initialGuests ||
        notes.trim() != initialNotes ||
        buildCoursesSignature(courses) != initialCoursesSig

    fun resolveStandardCourseTitle(rawCourseTitle: String, dishTitle: String): String {
        val normCourse = UkrainianSearchNormalizer.normalize(rawCourseTitle)
        val normDish = UkrainianSearchNormalizer.normalize(dishTitle)
        val drinksHints = listOf("напо", "drink", "beverag", "компот", "узвар", "вино", "шампан", "сік", "сок", "чай", "кава", "лимонад", "коктейл", "глінтвейн", "морс", "вода")
        val dessertsHints = listOf("десерт", "солод", "dessert", "sweet", "торт", "пиріг", "пирог", "тістеч", "печив", "кекс", "чізкейк", "чизкейк", "морозив", "сирник", "штрудель", "тирам", "мус", "панакот", "цукерк", "еклер")
        val startersHints = listOf("закуск", "салат", "starter", "appetizer", "salad", "брускет", "канап", "тарталет", "рулет", "нарізк", "паштет", "олів", "шуба", "вінегрет", "цезар", "грецьк", "холодець", "ікра", "оселедець")
        val genericCourseHints = listOf("святков", "меню", "страви", "інше", "other", "general", "festive", "holiday", "dishes", "all")

        // First check explicit standard course title if it's not generic
        val isGenericCourse = normCourse.isBlank() || genericCourseHints.any { normCourse.contains(it) }
        if (!isGenericCourse) {
            if (drinksHints.any { normCourse.contains(it) }) return defaultDrinks
            if (dessertsHints.any { normCourse.contains(it) }) return defaultDesserts
            if (startersHints.any { normCourse.contains(it) }) return defaultStarters
            if (normCourse.contains("основн") || normCourse.contains("гаряч") || normCourse.contains("main") || normCourse.contains("суп") || normCourse.contains("гарнір")) {
                return defaultMains
            }
        }
        // Fallback: classify by dish title
        if (drinksHints.any { normDish.contains(it) }) return defaultDrinks
        if (dessertsHints.any { normDish.contains(it) }) return defaultDesserts
        if (startersHints.any { normDish.contains(it) }) return defaultStarters
        return defaultMains
    }

    fun applyAiPlan(plan: GeminiMenuPlanDto) {
        val planTitle = plan.title?.trim().orEmpty()
        if (title.isBlank() && planTitle.isNotEmpty()) {
            title = planTitle
        }
        plan.guestCount?.let { if (it > 0) guestCount = it }
        if (!plan.eventDateIso.isNullOrBlank() && eventDateIso.isBlank()) {
            eventDateIso = plan.eventDateIso.trim()
        }

        val existingNormalizedTitles = courses
            .flatMap { it.dishes }
            .map { UkrainianSearchNormalizer.normalize(MenuDishLinkPolicy.resolveDishTitle(it, recipesById)) }
            .filter { it.isNotBlank() }
            .toMutableSet()

        val bucketedDishes = linkedMapOf<String, MutableList<MenuDish>>()
        plan.courses.forEach { dto ->
            dto.resolvedDishes().forEach { dishDto ->
                val cleanName = dishDto.title.trim()
                if (cleanName.isEmpty()) return@forEach
                val normName = UkrainianSearchNormalizer.normalize(cleanName)
                if (normName.isNotBlank() && !existingNormalizedTitles.add(normName)) {
                    return@forEach
                }
                val targetCourseTitle = resolveStandardCourseTitle(dto.title, cleanName)
                val list = bucketedDishes.getOrPut(targetCourseTitle) { mutableListOf() }
                val parsedDishIngredients = dishDto.ingredients.mapIndexedNotNull { ingIdx, ingDto ->
                    val cleanIngName = ingDto.name.trim()
                    if (cleanIngName.isEmpty()) return@mapIndexedNotNull null
                    val unitStr = ingDto.unit?.trim()?.let { rawU ->
                        if (isUkrainian) ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.normalizeUnitToUkrainian(rawU) else rawU
                    }
                    val (normAmount, mappedUnit, customUnit) = ua.zbirka.app.data.ai.MetricUnitNormalizer.normalizeMeasurement(
                        amount = ingDto.amount,
                        rawUnit = unitStr,
                    )
                    Ingredient(
                        id = "menu_ai_${UUID.randomUUID().toString().take(8)}_$ingIdx",
                        name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(cleanIngName),
                        amount = normAmount,
                        unit = mappedUnit,
                        customUnit = customUnit,
                        note = ingDto.note?.trim()?.takeIf { it.isNotEmpty() },
                    )
                }
                val matchedById = dishDto.matchedRecipeId
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?.let { id -> realRecipes.firstOrNull { it.id.value == id } }
                val matched = matchedById ?: MenuDishLinkPolicy.findBestMatchingRecipe(cleanName, realRecipes)
                val dish = if (matched != null) {
                    MenuDish(
                        recipeId = matched.id,
                        order = list.size + 1,
                        servingsOverride = if (dishDto.isPortioned == true) guestCount else null,
                        ingredients = parsedDishIngredients.ifEmpty { matched.allIngredients },
                        isPortionedOverride = dishDto.isPortioned,
                    )
                } else {
                    MenuDishLinkPolicy.createUnlinkedDish(
                        title = cleanName,
                        order = list.size + 1,
                        servingsOverride = if (dishDto.isPortioned == true) guestCount else null,
                        quantityLabel = dishDto.portionHint,
                    ).copy(
                        ingredients = parsedDishIngredients,
                        isPortionedOverride = dishDto.isPortioned,
                    )
                }
                list += dish
            }
        }

        if (bucketedDishes.isNotEmpty()) {
            val mappedCourses = bucketedDishes.entries.mapIndexed { cIdx, (courseTitle, dishes) ->
                MenuCourse(
                    id = UUID.randomUUID().toString(),
                    title = courseTitle,
                    order = cIdx + 1,
                    dishes = dishes,
                )
            }
            courses = MenuCourseDeduplicator.deduplicate(courses + mappedCourses)
        }
    }

    LaunchedEffect(initialAiPlan) {
        if (initialAiPlan != null) {
            applyAiPlan(initialAiPlan)
        }
    }

    fun buildMenuSnapshot(isDraft: Boolean): Menu {
        val now = System.currentTimeMillis()
        return Menu(
            id = menuId,
            title = title.trim(),
            eventDateIso = eventDateIso.trim().ifEmpty { null },
            guestCount = guestCount.coerceAtLeast(1),
            notes = notes.trim(),
            courses = MenuCourseDeduplicator.deduplicate(courses),
            isDraft = isDraft,
            createdAtEpochMs = existingMenu?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
        )
    }

    fun handleBack() {
        val isEditingSaved = existingMenu != null && !existingMenu.isDraft
        val hasDishes = courses.any { it.dishes.isNotEmpty() }
        val hasExtraDetails = hasDishes || notes.isNotBlank()
        if (!isEditingSaved && title.isNotBlank() && !hasExtraDetails) {
            showTitleOnlyAiSheet = true
            return
        }
        if (isDirty) {
            showUnsavedChangesSheet = true
            return
        }
        onBack()
    }

    BackHandler(
        enabled = pickerCourseId == null &&
            activeDishSheetTarget == null &&
            !showTitleOnlyAiSheet &&
            !showUnsavedChangesSheet,
    ) { handleBack() }

    val quickOccasions = listOf(
        stringResource(R.string.menu_occasion_christmas),
        stringResource(R.string.menu_occasion_birthday),
        stringResource(R.string.menu_occasion_dinner),
    )

    ZbirkaScreenSurface {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            ) {
                // Top Header: Back + Title
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                            .clickable(onClick = ::handleBack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                    Text(
                        text = stringResource(
                            if (existingMenu == null || existingMenu.isDraft) {
                                R.string.menu_editor_new_title
                            } else {
                                R.string.menu_editor_edit_title
                            },
                        ),
                        style = typography.sectionHeading,
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Scrollable body (preserves scroll position during & after drag-and-drop)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(
                            state = editorScrollState,
                            enabled = draggingCourseId == null && draggingDishKey == null,
                        )
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(top = spacing.xs, bottom = spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.md),
                ) {
                    // 1. Title ("Назва" — prominent) + Quick occasion chips pulled upward
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Text(
                            text = stringResource(R.string.menu_field_title),
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                        EditorTextField(
                            value = title,
                            onValueChange = { title = it },
                            placeholder = stringResource(R.string.menu_field_title_hint),
                            singleLine = true,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            quickOccasions.forEach { occasion ->
                                val selected = title.equals(occasion, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(shapes.chip)
                                        .background(if (selected) colors.accent else colors.surface)
                                        .border(
                                            sizes.borderThin,
                                            if (selected) colors.accent else colors.blockBorder,
                                            shapes.chip,
                                        )
                                        .clickable { title = occasion }
                                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                                ) {
                                    Text(
                                        text = occasion,
                                        style = typography.chip,
                                        color = if (selected) colors.onAccent else colors.ink,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }

                    // 2. Combined Date & Guests card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = onRequestDatePicker != null) {
                                    onRequestDatePicker?.invoke(eventDateIso) { picked ->
                                        eventDateIso = picked
                                    }
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_field_date_label),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Text(
                                text = formatReadableMenuDate(eventDateIso)
                                    ?: stringResource(R.string.menu_field_date_optional),
                                style = typography.bodyMedium,
                                color = if (eventDateIso.isNotBlank()) colors.accent else colors.inkMuted,
                            )
                        }

                        HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.menu_field_guests),
                                style = typography.cardTitle,
                                color = colors.ink,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.stepBadge)
                                        .clip(CircleShape)
                                        .background(colors.surfaceMuted)
                                        .clickable(enabled = guestCount > 1) { guestCount -= 1 },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = null,
                                        tint = if (guestCount > 1) colors.ink else colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                                Text(
                                    text = guestCount.toString(),
                                    style = typography.sectionHeading,
                                    color = colors.ink,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(sizes.stepBadge)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .clickable { guestCount += 1 },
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
                    }

                    // 3. Inline "Menu assistance" ("Допомога з меню") card with strawberry mascot + hint inside
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.card)
                            .background(colors.bannerBackground)
                            .border(sizes.borderThin, colors.cardBorder, shapes.card)
                            .padding(spacing.md),
                        verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            StrawberryMascot(
                                mood = StrawberryMascotMood.WELCOME,
                                size = sizes.mascotSm,
                                useThemeAccent = true,
                                showHalo = false,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.menu_ai_builder_title),
                                    style = typography.cardTitle,
                                    color = colors.bannerText,
                                )
                                Text(
                                    text = stringResource(R.string.menu_editor_mascot_greeting),
                                    style = typography.caption,
                                    color = colors.bannerSubtext,
                                )
                            }
                        }

                        EditorTextField(
                            value = aiPromptText,
                            onValueChange = { aiPromptText = it },
                            placeholder = stringResource(R.string.menu_ai_builder_hint),
                            singleLine = false,
                        )

                        if (aiFillError != null) {
                            Text(
                                text = aiFillError.orEmpty(),
                                style = typography.caption,
                                color = colors.ink,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = sizes.minTouchTarget)
                                .clip(shapes.chip)
                                .background(colors.accent)
                                .clickable(enabled = !isAiFilling) {
                                    val query = listOf(title.trim(), aiPromptText.trim())
                                        .filter { it.isNotEmpty() }
                                        .joinToString(". ")
                                        .ifBlank { defaultMains }
                                    isAiFilling = true
                                    aiFillError = null
                                    scope.launch {
                                        val res = onAiFillMenu(query, null)
                                        isAiFilling = false
                                        res.onSuccess { plan ->
                                            applyAiPlan(plan)
                                            aiPromptText = ""
                                        }.onFailure { err ->
                                            aiFillError = err.message
                                        }
                                    }
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (isAiFilling) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(sizes.updateSpinnerSize),
                                    color = colors.onAccent,
                                    strokeWidth = sizes.borderAccent,
                                )
                            }
                            Text(
                                text = stringResource(R.string.menu_ai_builder_action),
                                style = typography.button,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    // 5. Dashed divider ("Ввести вручну")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        MenuDashedDividerLine(modifier = Modifier.weight(1f))
                        Text(
                            text = stringResource(R.string.menu_manual_divider),
                            style = typography.caption,
                            color = colors.inkMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                        MenuDashedDividerLine(modifier = Modifier.weight(1f))
                    }

                    // 6. Clean deduplicated Course Cards with smooth drag-and-drop handle (⋮⋮)
                    val courseSpacingPx = with(LocalDensity.current) { spacing.md.toPx() }
                    val dishRowSpacingPx = with(LocalDensity.current) { spacing.xs.toPx() }

                    courses.forEach { course ->
                        key(course.id) {
                        val dishNameInput = draftDishNames[course.id].orEmpty()
                        val dishQtyInput = draftDishQtys[course.id].orEmpty()
                        val isDraggingThisCourse = draggingCourseId == course.id
                        var debouncedDishSuggestions by remember(course.id) { mutableStateOf<List<Recipe>>(emptyList()) }
                        LaunchedEffect(dishNameInput, realRecipes) {
                            if (dishNameInput.trim().length < 2) {
                                debouncedDishSuggestions = emptyList()
                            } else {
                                delay(300L)
                                debouncedDishSuggestions = MenuDishLinkPolicy.findMatchingRecipesForQuery(
                                    query = dishNameInput,
                                    libraryRecipes = realRecipes,
                                    limit = 4,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDraggingThisCourse) 10f else 0f)
                                .onSizeChanged { courseHeightsPx[course.id] = it.height }
                                .graphicsLayer {
                                    translationY = if (isDraggingThisCourse) courseDragOffsetY else 0f
                                    shape = shapes.card
                                    clip = true
                                }
                                .animateContentSize(
                                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                                )
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(
                                    width = if (isDraggingThisCourse) sizes.borderAccent else sizes.borderThin,
                                    color = if (isDraggingThisCourse) colors.accent else colors.cardBorder,
                                    shape = shapes.card,
                                )
                                .padding(spacing.md),
                            verticalArrangement = Arrangement.spacedBy(spacing.sm),
                        ) {
                            // Course header (long-press drag to reorder, delete icon on right, no ⋮⋮ icon)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(course.id, courses.size) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                if (courses.size <= 1) return@detectDragGesturesAfterLongPress
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                draggingCourseId = course.id
                                                courseDragOffsetY = 0f
                                            },
                                            onDragEnd = {
                                                draggingCourseId = null
                                                courseDragOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggingCourseId = null
                                                courseDragOffsetY = 0f
                                            },
                                            onDrag = { change, dragAmount ->
                                                if (courses.size <= 1) return@detectDragGesturesAfterLongPress
                                                change.consume()
                                                courseDragOffsetY += dragAmount.y
                                                while (courseDragOffsetY > 0f) {
                                                    val idxNow = courses.indexOfFirst { it.id == course.id }
                                                    if (idxNow == -1 || idxNow >= courses.lastIndex) break
                                                    val nextCourse = courses[idxNow + 1]
                                                    val nextH = (courseHeightsPx[nextCourse.id] ?: 180).toFloat() + courseSpacingPx
                                                    if (courseDragOffsetY > nextH * 0.45f) {
                                                        val mutable = courses.toMutableList()
                                                        val moved = mutable.removeAt(idxNow)
                                                        mutable.add(idxNow + 1, moved)
                                                        courses = mutable.mapIndexed { i, c -> c.copy(order = i + 1) }
                                                        courseDragOffsetY -= nextH
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    } else {
                                                        break
                                                    }
                                                }
                                                while (courseDragOffsetY < 0f) {
                                                    val idxNow = courses.indexOfFirst { it.id == course.id }
                                                    if (idxNow <= 0) break
                                                    val prevCourse = courses[idxNow - 1]
                                                    val prevH = (courseHeightsPx[prevCourse.id] ?: 180).toFloat() + courseSpacingPx
                                                    if (courseDragOffsetY < -prevH * 0.45f) {
                                                        val mutable = courses.toMutableList()
                                                        val moved = mutable.removeAt(idxNow)
                                                        mutable.add(idxNow - 1, moved)
                                                        courses = mutable.mapIndexed { i, c -> c.copy(order = i + 1) }
                                                        courseDragOffsetY += prevH
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    } else {
                                                        break
                                                    }
                                                }
                                            },
                                        )
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = course.title,
                                    style = typography.sectionHeading,
                                    color = if (isDraggingThisCourse) colors.accent else colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (courses.size > 1) {
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.stepBadge)
                                            .clip(CircleShape)
                                            .clickable {
                                                courses = courses.filterNot { it.id == course.id }
                                                    .mapIndexed { i, c -> c.copy(order = i + 1) }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                            }

                            // Ordered dish list inside section with drag-and-drop reordering and quick delete (×)
                            if (course.dishes.isNotEmpty()) {
                                val sortedCourseDishes = course.dishes.sortedBy { it.order }
                                var courseDishOffsetY by remember(course.id) { mutableFloatStateOf(0f) }
                                val dishRowHeightsPx = remember(course.id) { mutableStateMapOf<String, Int>() }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                                ) {
                                    sortedCourseDishes.forEach { dish ->
                                        key(dish.recipeId.value) {
                                            val dishLabel = MenuDishLinkPolicy.resolveDishTitle(dish, recipesById)
                                            val qtyLabel = MenuDishLinkPolicy.resolveQuantityLabel(dish, guestCount)
                                            val rowKey = "${course.id}_${dish.recipeId.value}"
                                            val isDraggingDish = draggingDishKey == rowKey
                                            val dishScale by animateFloatAsState(
                                                targetValue = if (isDraggingDish) 1.02f else 1f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                                label = "editor_dish_drag_scale",
                                            )
                                            if (dishLabel.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .zIndex(if (isDraggingDish) 10f else 0f)
                                                        .onSizeChanged { dishRowHeightsPx[dish.recipeId.value] = it.height }
                                                        .graphicsLayer {
                                                            scaleX = dishScale
                                                            scaleY = dishScale
                                                            translationY = if (isDraggingDish) courseDishOffsetY else 0f
                                                            shape = shapes.iconControl
                                                            clip = true
                                                        }
                                                        .clip(shapes.iconControl)
                                                        .background(colors.mascotButtonBackground)
                                                        .border(
                                                            width = if (isDraggingDish) sizes.borderAccent else sizes.borderThin,
                                                            color = if (isDraggingDish) colors.accent else colors.mascotBadgeBorder,
                                                            shape = shapes.iconControl,
                                                        )
                                                        .pointerInput(course.id, dish.recipeId.value) {
                                                            detectDragGesturesAfterLongPress(
                                                                onDragStart = {
                                                                    if (sortedCourseDishes.size <= 1) return@detectDragGesturesAfterLongPress
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    draggingDishKey = rowKey
                                                                    courseDishOffsetY = 0f
                                                                },
                                                                onDragEnd = {
                                                                    draggingDishKey = null
                                                                    courseDishOffsetY = 0f
                                                                },
                                                                onDragCancel = {
                                                                    draggingDishKey = null
                                                                    courseDishOffsetY = 0f
                                                                },
                                                                onDrag = { change, dragAmount ->
                                                                    if (sortedCourseDishes.size <= 1) return@detectDragGesturesAfterLongPress
                                                                    change.consume()
                                                                    courseDishOffsetY += dragAmount.y
                                                                    val currentCourse = courses.firstOrNull { it.id == course.id }
                                                                        ?: return@detectDragGesturesAfterLongPress
                                                                    val listNow = currentCourse.dishes.sortedBy { it.order }.toMutableList()
                                                                    var idxNow = listNow.indexOfFirst { it.recipeId == dish.recipeId }
                                                                    if (idxNow == -1) return@detectDragGesturesAfterLongPress
                                                                    var changed = false
                                                                    while (courseDishOffsetY > 0f && idxNow < listNow.lastIndex) {
                                                                        val nextD = listNow[idxNow + 1]
                                                                        val stepH = (dishRowHeightsPx[nextD.recipeId.value] ?: 96).toFloat() + dishRowSpacingPx
                                                                        if (courseDishOffsetY > stepH * 0.45f) {
                                                                            val moved = listNow.removeAt(idxNow)
                                                                            listNow.add(idxNow + 1, moved)
                                                                            idxNow += 1
                                                                            courseDishOffsetY -= stepH
                                                                            changed = true
                                                                        } else break
                                                                    }
                                                                    while (courseDishOffsetY < 0f && idxNow > 0) {
                                                                        val prevD = listNow[idxNow - 1]
                                                                        val stepH = (dishRowHeightsPx[prevD.recipeId.value] ?: 96).toFloat() + dishRowSpacingPx
                                                                        if (courseDishOffsetY < -stepH * 0.45f) {
                                                                            val moved = listNow.removeAt(idxNow)
                                                                            listNow.add(idxNow - 1, moved)
                                                                            idxNow -= 1
                                                                            courseDishOffsetY += stepH
                                                                            changed = true
                                                                        } else break
                                                                    }
                                                                    if (changed) {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        val reordered = listNow.mapIndexed { idx, d -> d.copy(order = idx + 1) }
                                                                        courses = courses.map { c ->
                                                                            if (c.id == course.id) c.copy(dishes = reordered) else c
                                                                        }
                                                                    }
                                                                },
                                                            )
                                                        }
                                                        .clickable {
                                                            activeDishSheetTarget = course.id to dish.recipeId
                                                        }
                                                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                                ) {
                                                    val isPortioned = MenuDishLinkPolicy.isPortionedDish(dish, recipesById)
                                                    val linkedIngCount = recipesById[dish.recipeId]?.allIngredients?.size ?: 0
                                                    val effectiveIngCount = if (dish.ingredients.isNotEmpty()) dish.ingredients.size else linkedIngCount
                                                    val productsSubtitle = if (effectiveIngCount > 0) {
                                                        androidx.compose.ui.res.pluralStringResource(
                                                            R.plurals.menu_dish_products_count_plural,
                                                            effectiveIngCount,
                                                            effectiveIngCount,
                                                        )
                                                    } else {
                                                        stringResource(R.string.menu_dish_add_ingredients_hint)
                                                    }
                                                    val cardMetaLine = if (isPortioned) {
                                                        "$qtyLabel · $productsSubtitle"
                                                    } else {
                                                        productsSubtitle
                                                    }
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                                                    ) {
                                                        Text(
                                                            text = dishLabel,
                                                            style = typography.chip,
                                                            color = colors.ink,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = cardMetaLine,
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
                                                            .clickable {
                                                                courses = courses.map { c ->
                                                                    if (c.id == course.id) {
                                                                        c.copy(
                                                                            dishes = c.dishes
                                                                                .filterNot { it.recipeId == dish.recipeId }
                                                                                .mapIndexed { idx, d -> d.copy(order = idx + 1) },
                                                                        )
                                                                    } else {
                                                                        c
                                                                    }
                                                                }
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
                                            }
                                        }
                                    }
                                }
                            }

                            // Inline quick-add row: fast dot-split entry for Drinks, or dish + qty + recipe link for food
                            val isDrinksSection = MenuDrinksHelper.isDrinksCourse(course.title)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(sizes.minTouchTarget)
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted)
                                        .padding(horizontal = spacing.sm),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (dishNameInput.isEmpty()) {
                                        Text(
                                            text = stringResource(
                                                if (isDrinksSection) R.string.menu_drink_fast_placeholder else R.string.menu_dish_name_placeholder,
                                            ),
                                            style = typography.caption,
                                            color = colors.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    BasicTextField(
                                        value = dishNameInput,
                                        onValueChange = { draftDishNames[course.id] = it },
                                        singleLine = true,
                                        textStyle = typography.caption.copy(color = colors.ink),
                                        cursorBrush = SolidColor(colors.accent),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                if (!isDrinksSection) {
                                    Box(
                                        modifier = Modifier
                                            .width(sizes.listThumbnailCompact)
                                            .height(sizes.minTouchTarget)
                                            .clip(shapes.iconControl)
                                            .background(colors.surfaceMuted)
                                            .padding(horizontal = spacing.xs),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (dishQtyInput.isEmpty()) {
                                            Text(
                                                text = stringResource(R.string.menu_dish_qty_placeholder),
                                                style = typography.caption,
                                                color = colors.inkMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                        BasicTextField(
                                            value = dishQtyInput,
                                            onValueChange = { draftDishQtys[course.id] = it },
                                            singleLine = true,
                                            textStyle = typography.caption.copy(color = colors.ink),
                                            cursorBrush = SolidColor(colors.accent),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .clickable {
                                            val cleanName = dishNameInput.trim()
                                            if (cleanName.isNotEmpty()) {
                                                val entries = if (isDrinksSection) {
                                                    cleanName.split('.').map { it.trim() }.filter { it.isNotEmpty() }
                                                } else {
                                                    listOf(cleanName)
                                                }
                                                val parsedIntQty = dishQtyInput.trim().toIntOrNull()
                                                val customQtyLabel = if (parsedIntQty == null) dishQtyInput.trim().ifEmpty { null } else null
                                                var nextOrder = course.dishes.size + 1
                                                val addedDishes = entries.map { entryName ->
                                                    val matchedRecipe = MenuDishLinkPolicy.findBestMatchingRecipe(entryName, realRecipes)
                                                    val item = if (matchedRecipe != null && customQtyLabel == null) {
                                                        MenuDish(
                                                            recipeId = matchedRecipe.id,
                                                            order = nextOrder,
                                                            servingsOverride = parsedIntQty ?: guestCount,
                                                        )
                                                    } else {
                                                        MenuDishLinkPolicy.createUnlinkedDish(
                                                            title = entryName,
                                                            order = nextOrder,
                                                            servingsOverride = parsedIntQty ?: guestCount,
                                                            quantityLabel = customQtyLabel,
                                                        )
                                                    }
                                                    nextOrder += 1
                                                    item
                                                }
                                                courses = courses.map { c ->
                                                    if (c.id == course.id) {
                                                        val existingIds = c.dishes.map { it.recipeId }.toSet()
                                                        c.copy(dishes = c.dishes + addedDishes.filterNot { it.recipeId in existingIds })
                                                    } else {
                                                        c
                                                    }
                                                }
                                                draftDishNames[course.id] = ""
                                                draftDishQtys[course.id] = ""
                                            } else if (!isDrinksSection) {
                                                pickerCourseId = course.id
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.menu_add_dish_action),
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(sizes.iconMd),
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = debouncedDishSuggestions.isNotEmpty(),
                                enter = expandVertically(tween(durationMillis = 320, easing = FastOutSlowInEasing)) + fadeIn(tween(durationMillis = 260)),
                                exit = shrinkVertically(tween(durationMillis = 260, easing = FastOutSlowInEasing)) + fadeOut(tween(durationMillis = 200)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(shapes.iconControl)
                                        .background(colors.surfaceMuted.copy(alpha = 0.7f))
                                        .border(sizes.borderThin, colors.blockBorder, shapes.iconControl),
                                ) {
                                    debouncedDishSuggestions.forEachIndexed { idx, suggestion ->
                                        if (idx > 0) {
                                            HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                                        }
                                        val ingCountText = pluralStringResource(
                                            R.plurals.dish_ingredients_count_plural,
                                            suggestion.allIngredients.size,
                                            suggestion.allIngredients.size,
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    val parsedIntQty = dishQtyInput.trim().toIntOrNull()
                                                    val newDish = MenuDish(
                                                        recipeId = suggestion.id,
                                                        order = course.dishes.size + 1,
                                                        servingsOverride = parsedIntQty ?: guestCount,
                                                        ingredients = suggestion.allIngredients,
                                                    )
                                                    courses = courses.map { c ->
                                                        if (c.id == course.id) {
                                                            val existingIds = c.dishes.map { it.recipeId }.toSet()
                                                            if (newDish.recipeId in existingIds) c else c.copy(dishes = c.dishes + newDish)
                                                        } else {
                                                            c
                                                        }
                                                    }
                                                    draftDishNames[course.id] = ""
                                                    draftDishQtys[course.id] = ""
                                                    debouncedDishSuggestions = emptyList()
                                                }
                                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = suggestion.title,
                                                style = typography.caption,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Spacer(modifier = Modifier.width(spacing.xs))
                                            Text(
                                                text = ingCountText,
                                                style = typography.caption,
                                                color = colors.accent,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    // 7. Dashed "+ Add section" button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.primaryActionHeight)
                            .clip(shapes.buttonLarge)
                            .drawBehind {
                                val strokePx = sizes.borderThin.toPx()
                                drawRoundRect(
                                    color = colors.outlineStrong,
                                    cornerRadius = CornerRadius(radii.buttonLarge.toPx(), radii.buttonLarge.toPx()),
                                    style = Stroke(
                                        width = strokePx,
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
                            .clickable {
                                newSectionName = ""
                                showAddSectionDialog = true
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+ ${stringResource(R.string.menu_add_section_action)}",
                            style = typography.button,
                            color = colors.accent,
                        )
                    }
                }

                // Pinned bottom Save CTA: hidden while IME is open; guides user with a hint if title is empty
                val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                var showEmptyTitleHint by remember { mutableStateOf(false) }
                LaunchedEffect(title) {
                    if (title.isNotBlank()) showEmptyTitleHint = false
                }
                if (!isImeVisible) {
                    HorizontalDivider(thickness = sizes.borderThin, color = colors.blockBorder)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        if (showEmptyTitleHint && title.isBlank()) {
                            Text(
                                text = stringResource(R.string.menu_title_required_hint),
                                style = typography.caption,
                                color = colors.favorite,
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                        val canSave = title.isNotBlank() && guestCount >= 1
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(if (canSave) colors.accent else colors.surfaceMuted)
                                .clickable {
                                    if (title.isBlank()) {
                                        showEmptyTitleHint = true
                                    } else {
                                        showEmptyTitleHint = false
                                        onSave(buildMenuSnapshot(isDraft = false))
                                    }
                                }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(
                                    if (existingMenu == null || existingMenu.isDraft) {
                                        R.string.menu_create_cta
                                    } else {
                                        R.string.action_save
                                    },
                                ),
                                style = typography.button,
                                color = if (canSave) colors.onAccent else colors.inkMuted,
                            )
                        }
                    }
                }
            }

            AiEdgeGlowOverlay(active = isAiFilling)

            // Existing-recipe link picker overlay
            val activeCourseId = pickerCourseId
            if (activeCourseId != null) {
                val activeCourse = courses.firstOrNull { it.id == activeCourseId }
                if (activeCourse != null) {
                    val normalizedSection = activeCourse.title.lowercase()
                    val isDessertsSection = normalizedSection.contains("десерт") || normalizedSection.contains("dessert")
                    val isDrinksSection = normalizedSection.contains("напо") || normalizedSection.contains("drink")
                    val preferredTag = when {
                        isDessertsSection -> "Десерт"
                        isDrinksSection -> "Напій"
                        else -> null
                    }
                    DishPickerOverlay(
                        availableRecipes = realRecipes,
                        selectedRecipeIds = activeCourse.dishes.map { it.recipeId }.toSet(),
                        preferredTagFilter = preferredTag,
                        prioritizeManualEntry = isDessertsSection || isDrinksSection,
                        onToggleRecipe = { recipeId ->
                            courses = courses.map { c ->
                                if (c.id == activeCourseId) {
                                    val exists = c.dishes.any { it.recipeId == recipeId }
                                    val updated = if (exists) {
                                        c.dishes.filterNot { it.recipeId == recipeId }
                                    } else {
                                        c.dishes + MenuDish(
                                            recipeId = recipeId,
                                            order = c.dishes.size + 1,
                                            servingsOverride = guestCount,
                                        )
                                    }
                                    c.copy(dishes = updated.mapIndexed { i, d -> d.copy(order = i + 1) })
                                } else {
                                    c
                                }
                            }
                        },
                        onAddCustomDish = { customTitle ->
                            val matched = MenuDishLinkPolicy.findBestMatchingRecipe(customTitle, realRecipes)
                            val newDish = if (matched != null) {
                                MenuDish(recipeId = matched.id, order = activeCourse.dishes.size + 1, servingsOverride = guestCount)
                            } else {
                                MenuDishLinkPolicy.createUnlinkedDish(
                                    title = customTitle,
                                    order = activeCourse.dishes.size + 1,
                                    servingsOverride = guestCount,
                                )
                            }
                            courses = courses.map { c ->
                                if (c.id == activeCourseId) c.copy(dishes = c.dishes + newDish) else c
                            }
                        },
                        onDismiss = { pickerCourseId = null },
                    )
                }
            }

            // Interactive MenuDishDetailSheet parity on Create/Edit Menu
            val dishSheetTarget = activeDishSheetTarget
            if (dishSheetTarget != null) {
                val (targetCourseId, targetDishRecipeId) = dishSheetTarget
                val targetDish = courses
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
                        guestCount = guestCount,
                        linkedRecipe = linkedRecipe,
                        isUkrainian = isUkrainian,
                        hasApiKey = hasApiKey,
                        onDismiss = { activeDishSheetTarget = null },
                        onRenameDish = { newTitle ->
                            val updatedDish = MenuDishLinkPolicy.renameUnlinkedDish(targetDish, newTitle)
                            courses = courses.map { c ->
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
                        },
                        onUpdateIngredients = { updatedIngredients ->
                            courses = courses.map { c ->
                                if (c.id == targetCourseId) {
                                    c.copy(
                                        dishes = c.dishes.map { d ->
                                            if (d.recipeId == targetDish.recipeId) {
                                                d.copy(
                                                    ingredients = updatedIngredients,
                                                    servingsOverride = d.servingsOverride ?: guestCount,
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
                        },
                        onOpenLinkedRecipe = null,
                        onAddDishToGlobalShoppingList = null,
                        onGenerateDishIngredients = onGenerateDishIngredients,
                    )
                }
            }

            // 3-action Unsaved Changes Sheet when exiting with edits
            if (showUnsavedChangesSheet) {
                UnsavedChangesSheet(
                    bodyText = stringResource(R.string.unsaved_changes_menu_body),
                    canSaveDirectly = title.isNotBlank(),
                    onSave = {
                        showUnsavedChangesSheet = false
                        onSave(buildMenuSnapshot(isDraft = false))
                    },
                    onSaveDraft = {
                        showUnsavedChangesSheet = false
                        onAutoSaveDraft(buildMenuSnapshot(isDraft = true))
                        onBack()
                    },
                    onDiscard = {
                        showUnsavedChangesSheet = false
                        if (existingMenu?.isDraft == true) {
                            onDiscardDraft()
                        }
                        onBack()
                    },
                    onDismiss = { showUnsavedChangesSheet = false },
                )
            }

            // Gentle AI Strawberry suggestion sheet when exiting a title-only menu
            if (showTitleOnlyAiSheet) {
                TitleOnlyAiHelperSheet(
                    enteredTitle = title,
                    hasApiKey = hasApiKey,
                    onGenerateFromTitle = { optionalNote ->
                        showTitleOnlyAiSheet = false
                        val prompt = buildString {
                            append(title.trim())
                            append(" ($guestCount guests)")
                            if (optionalNote.isNotBlank()) {
                                append(". ")
                                append(optionalNote)
                            }
                        }
                        scope.launch {
                            isAiFilling = true
                            aiFillError = null
                            onAiFillMenu(prompt, null)
                                .onSuccess { plan -> applyAiPlan(plan) }
                                .onFailure { err -> aiFillError = err.message }
                            isAiFilling = false
                        }
                    },
                    onExitWithoutSaving = {
                        showTitleOnlyAiSheet = false
                        onDiscardDraft()
                        onBack()
                    },
                    onDismiss = { showTitleOnlyAiSheet = false },
                )
            }

            if (showAddSectionDialog) {
                AlertDialog(
                    onDismissRequest = { showAddSectionDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_add_section_action),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        EditorTextField(
                            value = newSectionName,
                            onValueChange = { newSectionName = it },
                            placeholder = stringResource(R.string.menu_add_section_hint_short),
                            singleLine = true,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = newSectionName.isNotBlank(),
                            onClick = {
                                val clean = newSectionName.trim()
                                if (clean.isNotEmpty()) {
                                    courses = MenuCourseDeduplicator.deduplicate(
                                        courses + MenuCourse(
                                            id = UUID.randomUUID().toString(),
                                            title = clean,
                                            order = courses.size + 1,
                                        ),
                                    )
                                }
                                showAddSectionDialog = false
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
                        TextButton(onClick = { showAddSectionDialog = false }) {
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
private fun MenuDashedDividerLine(modifier: Modifier = Modifier) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    Canvas(modifier = modifier.height(sizes.borderThin)) {
        drawLine(
            color = colors.outlineStrong,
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
}

@Composable
private fun EditorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (singleLine) Modifier.height(sizes.searchBarHeight)
                else Modifier.heightIn(min = sizes.menuNotesMinHeight),
            )
            .clip(shapes.button)
            .background(colors.surface)
            .border(sizes.borderThin, colors.blockBorder, shapes.button)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, style = typography.body, color = colors.inkMuted)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = typography.body.copy(color = colors.ink),
            cursorBrush = SolidColor(colors.accent),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishPickerOverlay(
    availableRecipes: List<Recipe>,
    selectedRecipeIds: Set<RecipeId>,
    preferredTagFilter: String? = null,
    prioritizeManualEntry: Boolean = false,
    onToggleRecipe: (RecipeId) -> Unit,
    onAddCustomDish: ((String) -> Unit)? = null,
    onAiParseDishesForSection: (suspend (rawText: String) -> Result<List<MenuDish>>)? = null,
    onAddParsedDishes: ((List<MenuDish>) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pickerScope = rememberCoroutineScope()
    var customDishInput by remember { mutableStateOf("") }
    var lastAddedCustomDish by remember { mutableStateOf<String?>(null) }
    var isAiParsingSection by remember { mutableStateOf(false) }
    var aiSectionError by remember { mutableStateOf<String?>(null) }
    var showAllRecipesOverride by remember(preferredTagFilter) { mutableStateOf(false) }
    var debouncedMatches by remember { mutableStateOf<List<Recipe>>(emptyList()) }
    LaunchedEffect(customDishInput, availableRecipes) {
        if (customDishInput.trim().length < 2) {
            debouncedMatches = emptyList()
        } else {
            delay(300L)
            debouncedMatches = MenuDishLinkPolicy.findMatchingRecipesForQuery(
                query = customDishInput,
                libraryRecipes = availableRecipes,
                limit = 4,
            )
        }
    }

    val filteredRecipes = remember(availableRecipes, preferredTagFilter, showAllRecipesOverride) {
        if (preferredTagFilter.isNullOrBlank() || showAllRecipesOverride) {
            availableRecipes
        } else {
            val normTarget = UkrainianSearchNormalizer.normalize(preferredTagFilter)
            val altTargets = when {
                normTarget.contains("десерт") || normTarget.contains("dessert") -> listOf("десерт", "випічк", "торт", "солодк", "dessert", "sweet", "cake")
                normTarget.contains("напі") || normTarget.contains("напо") || normTarget.contains("drink") -> listOf("напі", "напо", "drink", "cocktail", "beverage")
                else -> listOf(normTarget)
            }
            availableRecipes.filter { recipe ->
                val tagMatch = recipe.tags.any { tag ->
                    val n = UkrainianSearchNormalizer.normalize(tag.name)
                    altTargets.any { n.contains(it) }
                }
                val typeMatch = recipe.dishType?.let { dt ->
                    val n = UkrainianSearchNormalizer.normalize(dt)
                    altTargets.any { n.contains(it) }
                } == true
                tagMatch || typeMatch
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.background,
        scrimColor = colors.scrim,
        contentWindowInsets = { WindowInsets.ime },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing))
                .windowInsetsPadding(WindowInsets.ime)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.menu_pick_dishes_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.accent)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.cook_mode_finish),
                        style = typography.chip,
                        color = colors.onAccent,
                    )
                }
            }

            if (onAddCustomDish != null) {
                Spacer(modifier = Modifier.height(spacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.blockBorder, shapes.iconControl)
                            .padding(horizontal = spacing.sm),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (customDishInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.menu_picker_ai_multi_hint),
                                style = typography.body,
                                color = colors.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = customDishInput,
                            onValueChange = {
                                customDishInput = it
                                if (aiSectionError != null) aiSectionError = null
                            },
                            singleLine = true,
                            textStyle = typography.body.copy(color = colors.ink),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (onAiParseDishesForSection != null && onAddParsedDishes != null && customDishInput.trim().length >= 3) {
                        Box(
                            modifier = Modifier
                                .size(sizes.iconControl)
                                .clip(shapes.iconControl)
                                .background(colors.accent)
                                .clickable(enabled = !isAiParsingSection) {
                                    val raw = customDishInput.trim()
                                    if (raw.length >= 3) {
                                        pickerScope.launch {
                                            isAiParsingSection = true
                                            aiSectionError = null
                                            onAiParseDishesForSection(raw)
                                                .onSuccess { parsedList ->
                                                    if (parsedList.isNotEmpty()) {
                                                        onAddParsedDishes(parsedList)
                                                        lastAddedCustomDish = parsedList.joinToString(", ") {
                                                            MenuDishLinkPolicy.resolveDishTitle(it, emptyMap())
                                                        }
                                                        customDishInput = ""
                                                    }
                                                }
                                                .onFailure { err ->
                                                    aiSectionError = err.message
                                                }
                                            isAiParsingSection = false
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            ua.zbirka.app.ui.components.SparkleStrawberryIcon(
                                tint = colors.onAccent,
                                size = sizes.iconMd,
                                isLoading = isAiParsingSection,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(if (customDishInput.isNotBlank()) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = customDishInput.isNotBlank() && !isAiParsingSection) {
                                val parts = customDishInput
                                    .split(Regex("[,;\\n]+"))
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                if (parts.isNotEmpty()) {
                                    parts.forEach { dishName -> onAddCustomDish(dishName) }
                                    lastAddedCustomDish = parts.joinToString(", ")
                                    customDishInput = ""
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.menu_add_dish_action),
                            tint = if (customDishInput.isNotBlank()) colors.onAccent else colors.inkMuted,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }
                AnimatedVisibility(
                    visible = debouncedMatches.isNotEmpty(),
                    enter = expandVertically(tween(durationMillis = 320, easing = FastOutSlowInEasing)) + fadeIn(tween(durationMillis = 260)),
                    exit = shrinkVertically(tween(durationMillis = 260, easing = FastOutSlowInEasing)) + fadeOut(tween(durationMillis = 200)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        debouncedMatches.forEach { suggestion ->
                            val ingCountText = pluralStringResource(
                                R.plurals.dish_ingredients_count_plural,
                                suggestion.allIngredients.size,
                                suggestion.allIngredients.size,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shapes.iconControl)
                                    .background(colors.surface)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                                    .clickable {
                                        if (suggestion.id !in selectedRecipeIds) {
                                            onToggleRecipe(suggestion.id)
                                        }
                                        lastAddedCustomDish = suggestion.title
                                        customDishInput = ""
                                        debouncedMatches = emptyList()
                                    }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = suggestion.title,
                                    style = typography.caption,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(spacing.xs))
                                Text(
                                    text = ingCountText,
                                    style = typography.caption,
                                    color = colors.accent,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = !lastAddedCustomDish.isNullOrBlank(),
                    enter = expandVertically(tween(durationMillis = 260, easing = FastOutSlowInEasing)) + fadeIn(tween(durationMillis = 200)),
                    exit = shrinkVertically(tween(durationMillis = 200, easing = FastOutSlowInEasing)) + fadeOut(tween(durationMillis = 160)),
                ) {
                    Row(
                        modifier = Modifier
                            .padding(top = spacing.xs)
                            .clip(shapes.chip)
                            .background(colors.mascotButtonBackground)
                            .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.chip)
                            .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Text(
                            text = stringResource(R.string.menu_custom_dish_added, lastAddedCustomDish.orEmpty()),
                            style = typography.caption,
                            color = colors.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.xs))
                Text(
                    text = stringResource(R.string.menu_picker_ai_helper_caption),
                    style = typography.caption,
                    color = colors.inkMuted,
                    maxLines = 2,
                )
                if (!aiSectionError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(spacing.xs))
                    Text(
                        text = aiSectionError.orEmpty(),
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                }
            }

            Spacer(modifier = Modifier.height(spacing.md))

            if (!preferredTagFilter.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showAllRecipesOverride) {
                            stringResource(R.string.menu_picker_show_all_recipes)
                        } else {
                            stringResource(R.string.menu_picker_filtered_tag, preferredTagFilter)
                        },
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                    if (!showAllRecipesOverride) {
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.blockBorder, shapes.chip)
                                .clickable { showAllRecipesOverride = true }
                                .padding(horizontal = spacing.sm, vertical = spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.menu_picker_show_all_recipes),
                                style = typography.caption,
                                color = colors.accent,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(spacing.xs))
            }

            if (filteredRecipes.isEmpty()) {
                if (!prioritizeManualEntry) {
                    Text(
                        text = stringResource(R.string.empty_recipes_title),
                        style = typography.body,
                        color = colors.inkMuted,
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    filteredRecipes.forEach { recipe ->
                        val isSelected = recipe.id in selectedRecipeIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.button)
                                .background(if (isSelected) colors.accent else colors.surface)
                                .border(
                                    sizes.borderThin,
                                    if (isSelected) colors.accent else colors.cardBorder,
                                    shapes.button,
                                )
                                .clickable { onToggleRecipe(recipe.id) }
                                .padding(horizontal = spacing.md, vertical = spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = recipe.title,
                                style = typography.bodyMedium,
                                color = if (isSelected) colors.onAccent else colors.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
