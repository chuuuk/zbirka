package ua.zbirka.app.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.GeminiMenuPlanDto
import ua.zbirka.app.data.ai.ImportErrorMapper
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.policy.MenuDishTextNormalizer
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.ui.components.AiEdgeGlowOverlay
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.time.LocalDate
import java.time.ZoneId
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
 * Create / Edit Menu screen supporting Android DatePicker, system Calendar event creation,
 * "Меню" dish builder ("Додати страву" from library or custom dish text, servings stepper, remove),
 * clean Back navigation from "Обери страви", multimodal AI menu fill with photo attachment,
 * real generated recipe creation for AI dishes, and automatic draft saving on Back.
 */
@Composable
fun MenuEditorScreen(
    existingMenu: Menu?,
    initialAiPlan: GeminiMenuPlanDto? = null,
    autoOpenAiFill: Boolean = false,
    availableRecipes: List<Recipe>,
    onBack: () -> Unit,
    onRequestDatePicker: ((currentIso: String, onPicked: (String) -> Unit) -> Unit)? = null,
    onAutoSaveDraft: (Menu) -> Unit = {},
    onEnsureDishRecipe: suspend (dishTitle: String, servings: Int) -> Recipe = { name, serv ->
        Recipe(id = RecipeId(UUID.randomUUID().toString()), title = name, servings = serv)
    },
    onAiFillMenu: suspend (rawText: String, photoUri: Uri?) -> Result<GeminiMenuPlanDto>,
    onSave: (Menu) -> Unit,
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()

    val defaultStarters = stringResource(R.string.menu_course_starters)
    val defaultMains = stringResource(R.string.menu_course_mains)
    val defaultDesserts = stringResource(R.string.menu_course_desserts)
    val defaultDrinks = stringResource(R.string.menu_course_drinks)

    val menuId = remember(existingMenu?.id) { existingMenu?.id ?: MenuId(UUID.randomUUID().toString()) }
    var title by remember(existingMenu?.id) { mutableStateOf(existingMenu?.title.orEmpty()) }
    var eventDateIso by remember(existingMenu?.id) { mutableStateOf(existingMenu?.eventDateIso.orEmpty()) }
    var guestCount by remember(existingMenu?.id) { mutableIntStateOf(existingMenu?.guestCount ?: 4) }
    val initialNotesAndDrinks = remember(existingMenu?.id) {
        MenuDrinksHelper.splitNotesAndExtraDrinks(existingMenu?.notes.orEmpty())
    }
    var notes by remember(existingMenu?.id) { mutableStateOf(initialNotesAndDrinks.first) }
    var extraDrinks by remember(existingMenu?.id) { mutableStateOf(initialNotesAndDrinks.second) }
    val extraDrinksLabel = stringResource(R.string.menu_extra_drinks_label)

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

    var pickingCourseId by remember { mutableStateOf<String?>(null) }
    var showAddSectionDialog by remember { mutableStateOf(false) }
    var showAiFillDialog by remember(autoOpenAiFill) { mutableStateOf(autoOpenAiFill) }
    var isAiFilling by remember { mutableStateOf(false) }
    var aiFillError by remember { mutableStateOf<String?>(null) }
    var aiAttachedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingAiPlan by remember(initialAiPlan) { mutableStateOf(initialAiPlan) }
    var hasExplicitlySaved by remember { mutableStateOf(false) }

    val aiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) aiAttachedPhotoUri = uri
    }

    val recipesById = remember(availableRecipes) { availableRecipes.associateBy { it.id } }
    val canSave = title.isNotBlank()

    fun buildMenuSnapshot(isDraft: Boolean): Menu {
        val now = System.currentTimeMillis()
        val cleanDate = eventDateIso.trim().takeIf { it.isNotEmpty() }
        return Menu(
            id = menuId,
            title = title.trim().ifBlank { defaultMains },
            eventDateIso = cleanDate,
            guestCount = guestCount.coerceAtLeast(1),
            notes = MenuDrinksHelper.combineNotesAndExtraDrinks(notes, extraDrinks, extraDrinksLabel),
            courses = courses.mapIndexed { idx, c ->
                c.copy(
                    order = idx + 1,
                    title = c.title.trim().ifEmpty { defaultMains },
                    dishes = c.dishes.mapIndexed { dIdx, d -> d.copy(order = dIdx + 1) },
                )
            },
            isDraft = isDraft,
            createdAtEpochMs = existingMenu?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
        )
    }

    fun handleBackWithAutoDraft() {
        val hasMeaningfulContent = title.isNotBlank() ||
            notes.isNotBlank() ||
            extraDrinks.isNotBlank() ||
            eventDateIso.isNotBlank() ||
            courses.any { it.dishes.isNotEmpty() }
        if (!hasExplicitlySaved && hasMeaningfulContent && (existingMenu == null || existingMenu.isDraft)) {
            onAutoSaveDraft(buildMenuSnapshot(isDraft = true))
        }
        onBack()
    }

    // Intercept system Back: close Dish Picker first, otherwise auto-save draft and return
    BackHandler {
        when {
            pickingCourseId != null -> pickingCourseId = null
            pendingAiPlan != null -> pendingAiPlan = null
            showAiFillDialog && !isAiFilling -> showAiFillDialog = false
            else -> handleBackWithAutoDraft()
        }
    }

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
                // Full-width header so "Нове меню" never clips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.iconControl)
                            .clip(shapes.iconControl)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                            .clickable { handleBackWithAutoDraft() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                    Spacer(modifier = Modifier.width(spacing.sm))
                    Text(
                        text = stringResource(
                            if (existingMenu == null || existingMenu.isDraft) {
                                R.string.menu_editor_new_title
                            } else {
                                R.string.menu_editor_edit_title
                            },
                        ),
                        style = typography.screenTitle,
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(spacing.sm))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.button)
                        .background(colors.bannerBackground)
                        .border(sizes.borderThin, colors.cardBorder, shapes.button)
                        .clickable {
                            aiFillError = null
                            showAiFillDialog = true
                        }
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.sparkleIcon,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xs))
                    Text(
                        text = stringResource(R.string.menu_ai_fill_button),
                        style = typography.button,
                        color = colors.bannerText,
                        maxLines = 1,
                        softWrap = false,
                    )
                }

                Spacer(modifier = Modifier.height(spacing.lg))

                // Title input with dynamic holiday/season-aware placeholder based on selected date or today
                val hintDate = remember(eventDateIso) {
                    runCatching { LocalDate.parse(eventDateIso) }.getOrElse { LocalDate.now() }
                }
                val dynamicTitlePlaceholder = when (
                    HolidayMenuSuggestionPolicy.resolveSeason(hintDate.monthValue, hintDate.dayOfMonth)
                ) {
                    HolidayMenuSeason.CHRISTMAS -> stringResource(R.string.menu_holiday_christmas)
                    HolidayMenuSeason.NEW_YEAR -> stringResource(R.string.menu_holiday_new_year)
                    HolidayMenuSeason.WINTER -> stringResource(R.string.menu_holiday_winter)
                    HolidayMenuSeason.EASTER -> stringResource(R.string.menu_holiday_easter)
                    HolidayMenuSeason.SUMMER -> stringResource(R.string.menu_holiday_summer)
                    HolidayMenuSeason.AUTUMN -> stringResource(R.string.menu_holiday_autumn)
                }
                EditorFieldLabel(stringResource(R.string.menu_field_name))
                Spacer(modifier = Modifier.height(spacing.xs))
                EditorTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = dynamicTitlePlaceholder,
                    singleLine = true,
                )

                Spacer(modifier = Modifier.height(spacing.md))

                // Android DatePicker & System Calendar Event Creation
                EditorFieldLabel(stringResource(R.string.menu_field_date))
                Spacer(modifier = Modifier.height(spacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(sizes.searchBarHeight)
                            .clip(shapes.button)
                            .background(colors.surface)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .clickable {
                                if (onRequestDatePicker != null) {
                                    onRequestDatePicker(eventDateIso) { pickedIso ->
                                        eventDateIso = pickedIso
                                    }
                                } else {
                                    openAndroidDatePicker(context, eventDateIso) { pickedIso ->
                                        eventDateIso = pickedIso
                                    }
                                }
                            }
                            .padding(horizontal = spacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.sm))
                        Text(
                            text = eventDateIso.ifBlank { stringResource(R.string.menu_pick_date_action) },
                            style = typography.body,
                            color = if (eventDateIso.isNotBlank()) colors.ink else colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (eventDateIso.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.menu_clear_date_action),
                                style = typography.caption,
                                color = colors.inkMuted,
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .clickable { eventDateIso = "" }
                                    .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(sizes.searchBarHeight)
                            .clip(shapes.button)
                            .background(colors.surfaceMuted)
                            .border(sizes.borderThin, colors.cardBorder, shapes.button)
                            .clickable {
                                val dishTitles = courses.flatMap { c ->
                                    c.dishes.map { d -> recipesById[d.recipeId]?.title ?: d.note.orEmpty() }
                                }.filter { it.isNotBlank() }
                                launchSystemCalendarEvent(
                                    context = context,
                                    title = title.ifBlank { context.getString(R.string.menu_editor_new_title) },
                                    eventDateIso = eventDateIso.ifBlank { null },
                                    guestCount = guestCount,
                                    dishTitles = dishTitles,
                                    notes = notes,
                                )
                            }
                            .padding(horizontal = spacing.sm),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = stringResource(R.string.menu_add_to_calendar),
                            tint = colors.ink,
                            modifier = Modifier.size(sizes.iconMd),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.md))

                // Guest count stepper
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.surface)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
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
                                .clickable { if (guestCount > 1) guestCount -= 1 },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = null,
                                tint = colors.ink,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                        Text(
                            text = guestCount.toString(),
                            style = typography.statValue,
                            color = colors.ink,
                            modifier = Modifier.padding(horizontal = spacing.md),
                        )
                        Box(
                            modifier = Modifier
                                .size(sizes.minTouchTarget)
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

                Spacer(modifier = Modifier.height(spacing.md))

                // Notes
                EditorFieldLabel(stringResource(R.string.menu_field_notes))
                Spacer(modifier = Modifier.height(spacing.xs))
                EditorTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = stringResource(R.string.menu_field_notes_hint),
                    singleLine = false,
                )

                Spacer(modifier = Modifier.height(spacing.lg))

                // "Меню" / "Menu" section with custom section creation ("Додати розділ")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.menu_section_menu),
                        style = typography.sectionHeading,
                        color = colors.ink,
                    )
                    Row(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(colors.accent)
                            .clickable { showAddSectionDialog = true }
                            .padding(horizontal = spacing.md, vertical = spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(sizes.iconSm),
                        )
                        Spacer(modifier = Modifier.width(spacing.xxs))
                        Text(
                            text = stringResource(R.string.menu_add_section_action),
                            style = typography.chip,
                            color = colors.onAccent,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.sm))

                Column(verticalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    courses.forEachIndexed { idx, course ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.card)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                                .padding(spacing.md),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                BasicTextField(
                                    value = course.title,
                                    onValueChange = { updatedTitle ->
                                        courses = courses.map {
                                            if (it.id == course.id) it.copy(title = updatedTitle) else it
                                        }
                                    },
                                    singleLine = true,
                                    textStyle = typography.cardTitle.copy(color = colors.ink),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.weight(1f),
                                )

                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable(enabled = idx > 0) {
                                            val mutable = courses.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx - 1, moved)
                                            courses = mutable.mapIndexed { i, c -> c.copy(order = i + 1) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = stringResource(R.string.cd_move_up),
                                        tint = if (idx > 0) colors.ink else colors.outlineStrong,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable(enabled = idx < courses.lastIndex) {
                                            val mutable = courses.toMutableList()
                                            val moved = mutable.removeAt(idx)
                                            mutable.add(idx + 1, moved)
                                            courses = mutable.mapIndexed { i, c -> c.copy(order = i + 1) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = stringResource(R.string.cd_move_down),
                                        tint = if (idx < courses.lastIndex) colors.ink else colors.outlineStrong,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(sizes.minTouchTarget)
                                        .clip(CircleShape)
                                        .clickable {
                                            courses = courses
                                                .filterNot { it.id == course.id }
                                                .mapIndexed { i, c -> c.copy(order = i + 1) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_course),
                                        tint = colors.inkMuted,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }

                            if (course.dishes.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(spacing.xs))
                                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                                    course.dishes.forEach { dish ->
                                        val baseDishName = recipesById[dish.recipeId]?.title ?: dish.note ?: dish.recipeId.value
                                        val hintSuffix = dish.note
                                            ?.trim()
                                            ?.takeIf { it.isNotEmpty() && !it.equals(baseDishName, ignoreCase = true) }
                                            ?.let { " · $it" }
                                            .orEmpty()
                                        val dishName = baseDishName + hintSuffix
                                        val currentServings = dish.servingsOverride ?: guestCount
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(shapes.iconControl)
                                                .background(colors.background)
                                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = dishName,
                                                style = typography.bodyMedium,
                                                color = colors.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.stepBadge)
                                                        .clip(CircleShape)
                                                        .background(colors.surfaceMuted)
                                                        .clickable {
                                                            val next = (currentServings - 1).coerceAtLeast(1)
                                                            courses = courses.map { c ->
                                                                if (c.id != course.id) c
                                                                else c.copy(
                                                                    dishes = c.dishes.map { d ->
                                                                        if (d.recipeId == dish.recipeId) d.copy(servingsOverride = next) else d
                                                                    },
                                                                )
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Remove,
                                                        contentDescription = null,
                                                        tint = colors.ink,
                                                        modifier = Modifier.size(sizes.iconSm),
                                                    )
                                                }
                                                Text(
                                                    text = currentServings.toString(),
                                                    style = typography.chip,
                                                    color = colors.ink,
                                                    modifier = Modifier.padding(horizontal = spacing.xxs),
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.stepBadge)
                                                        .clip(CircleShape)
                                                        .background(colors.surfaceMuted)
                                                        .clickable {
                                                            val next = currentServings + 1
                                                            courses = courses.map { c ->
                                                                if (c.id != course.id) c
                                                                else c.copy(
                                                                    dishes = c.dishes.map { d ->
                                                                        if (d.recipeId == dish.recipeId) d.copy(servingsOverride = next) else d
                                                                    },
                                                                )
                                                            }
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
                                                Box(
                                                    modifier = Modifier
                                                        .size(sizes.stepBadge)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            courses = courses.map { c ->
                                                                if (c.id != course.id) c
                                                                else c.copy(
                                                                    dishes = c.dishes
                                                                        .filterNot { it.recipeId == dish.recipeId }
                                                                        .mapIndexed { i, d -> d.copy(order = i + 1) },
                                                                )
                                                            }
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = stringResource(R.string.action_delete),
                                                        tint = colors.inkMuted,
                                                        modifier = Modifier.size(sizes.iconSm),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(spacing.xs))
                            val isDrinksCourse = MenuDrinksHelper.isDrinksCourse(course.title)
                            if (isDrinksCourse) {
                                var inlineDrinkInput by remember(course.id) { mutableStateOf("") }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        EditorTextField(
                                            value = inlineDrinkInput,
                                            onValueChange = { inlineDrinkInput = it },
                                            placeholder = stringResource(R.string.menu_drink_input_hint),
                                            singleLine = true,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(sizes.searchBarHeight)
                                            .clip(shapes.button)
                                            .background(if (inlineDrinkInput.isNotBlank()) colors.accent else colors.surfaceMuted)
                                            .clickable(enabled = inlineDrinkInput.isNotBlank()) {
                                                val rawDrink = inlineDrinkInput.trim()
                                                if (rawDrink.isNotEmpty()) {
                                                    inlineDrinkInput = ""
                                                    scope.launch {
                                                        val normalized = MenuDishTextNormalizer.normalize(rawDrink)
                                                        val created = onEnsureDishRecipe(normalized.title, guestCount)
                                                        val scaledServings = normalized.resolveServings(guestCount)
                                                        courses = courses.map { c ->
                                                            if (c.id != course.id) c
                                                            else if (c.dishes.any { it.recipeId == created.id }) c
                                                            else c.copy(
                                                                dishes = (c.dishes + MenuDish(
                                                                    recipeId = created.id,
                                                                    order = c.dishes.size + 1,
                                                                    servingsOverride = scaledServings,
                                                                    note = normalized.portionHint ?: created.title,
                                                                )).mapIndexed { i, d -> d.copy(order = i + 1) },
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = stringResource(R.string.menu_add_dish_action),
                                            tint = if (inlineDrinkInput.isNotBlank()) colors.onAccent else colors.inkMuted,
                                            modifier = Modifier.size(sizes.iconMd),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(spacing.xs))
                            }
                            Box(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .clickable { pickingCourseId = course.id }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            ) {
                                Text(
                                    text = "+ ${stringResource(R.string.menu_add_dish_action)}",
                                    style = typography.chip,
                                    color = colors.ink,
                                )
                            }
                        }
                    }
                }

                // Dedicated Additional Drinks field
                Spacer(modifier = Modifier.height(spacing.lg))
                EditorFieldLabel(stringResource(R.string.menu_extra_drinks_label))
                Spacer(modifier = Modifier.height(spacing.xs))
                EditorTextField(
                    value = extraDrinks,
                    onValueChange = { extraDrinks = it },
                    placeholder = stringResource(R.string.menu_extra_drinks_hint),
                    singleLine = false,
                )
            }

            // Bottom Save bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(colors.background)
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.primaryActionHeight)
                        .clip(shapes.buttonLarge)
                        .background(if (canSave) colors.accent else colors.surfaceMuted)
                        .clickable(enabled = canSave) {
                            hasExplicitlySaved = true
                            onSave(buildMenuSnapshot(isDraft = false))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_save),
                        style = typography.button,
                        color = if (canSave) colors.onAccent else colors.inkMuted,
                    )
                }
            }

            // Multi-select dish picker overlay (supports both Zbirka recipes and custom dish entry)
            val activeCourse = courses.firstOrNull { it.id == pickingCourseId }
            if (activeCourse != null) {
                DishPickerOverlay(
                    availableRecipes = availableRecipes,
                    selectedRecipeIds = activeCourse.dishes.map { it.recipeId }.toSet(),
                    onToggleRecipe = { recipeId ->
                        courses = courses.map { course ->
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
                    },
                    onAddCustomDish = { customDishName ->
                        scope.launch {
                            val normalized = MenuDishTextNormalizer.normalize(customDishName)
                            val created = onEnsureDishRecipe(normalized.title, guestCount)
                            val scaledServings = normalized.resolveServings(guestCount)
                            courses = courses.map { course ->
                                if (course.id != activeCourse.id) {
                                    course
                                } else if (course.dishes.any { it.recipeId == created.id }) {
                                    course
                                } else {
                                    course.copy(
                                        dishes = (course.dishes + MenuDish(
                                            recipeId = created.id,
                                            order = course.dishes.size + 1,
                                            servingsOverride = scaledServings,
                                            note = normalized.portionHint ?: created.title,
                                        )).mapIndexed { i, d -> d.copy(order = i + 1) },
                                    )
                                }
                            }
                        }
                    },
                    onDismiss = { pickingCourseId = null },
                )
            }

            if (showAddSectionDialog) {
                var newSectionName by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = { showAddSectionDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_add_section_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        EditorTextField(
                            value = newSectionName,
                            onValueChange = { newSectionName = it },
                            placeholder = stringResource(R.string.menu_add_section_hint),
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

            AiEdgeGlowOverlay(active = isAiFilling)

            // AI Fill Menu input dialog with optional photo attachment and loading progress
            if (showAiFillDialog) {
                var rawMenuText by remember(title) { mutableStateOf(title) }
                AlertDialog(
                    onDismissRequest = { if (!isAiFilling) showAiFillDialog = false },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_ai_fill_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            EditorTextField(
                                value = rawMenuText,
                                onValueChange = { rawMenuText = it },
                                placeholder = stringResource(R.string.menu_ai_fill_hint),
                                singleLine = false,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.surfaceMuted)
                                    .clickable(enabled = !isAiFilling) {
                                        runCatching { aiPhotoPicker.launch("image/*") }
                                            .onFailure { aiFillError = it.message ?: "Photo picker unavailable." }
                                    }
                                    .padding(horizontal = spacing.md, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoCamera,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    Spacer(modifier = Modifier.width(spacing.xs))
                                    Text(
                                        text = stringResource(
                                            if (aiAttachedPhotoUri != null) {
                                                R.string.menu_ai_photo_attached
                                            } else {
                                                R.string.menu_ai_attach_photo
                                            },
                                        ),
                                        style = typography.chip,
                                        color = colors.ink,
                                    )
                                }
                                if (aiAttachedPhotoUri != null) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.action_clear),
                                        tint = colors.inkMuted,
                                        modifier = Modifier
                                            .size(sizes.iconSm)
                                            .clickable { aiAttachedPhotoUri = null },
                                    )
                                }
                            }
                            if (isAiFilling) {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = colors.accent,
                                    trackColor = colors.surfaceMuted,
                                )
                                Text(
                                    text = stringResource(R.string.menu_ai_generating),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            }
                            aiFillError?.let { err ->
                                Text(
                                    text = err,
                                    style = typography.caption,
                                    color = colors.accent,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        val canSubmit = (rawMenuText.isNotBlank() || aiAttachedPhotoUri != null) && !isAiFilling
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(colors.surfaceMuted)
                                    .clickable(enabled = !isAiFilling) { showAiFillDialog = false }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_cancel),
                                    style = typography.button,
                                    color = colors.ink,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = sizes.minTouchTarget)
                                    .clip(shapes.button)
                                    .background(if (canSubmit) colors.accent else colors.surfaceMuted)
                                    .clickable(enabled = canSubmit) {
                                        scope.launch {
                                            isAiFilling = true
                                            aiFillError = null
                                            val result = onAiFillMenu(rawMenuText.trim(), aiAttachedPhotoUri)
                                            isAiFilling = false
                                            result.onSuccess { plan ->
                                                showAiFillDialog = false
                                                aiAttachedPhotoUri = null
                                                pendingAiPlan = plan
                                            }.onFailure { err ->
                                                aiFillError = ImportErrorMapper.toUserMessage(context, err)
                                            }
                                        }
                                    }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.menu_ai_fill_parse),
                                    style = typography.button,
                                    color = if (canSubmit) colors.onAccent else colors.inkMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    },
                    dismissButton = null,
                )
            }

            // AI Menu Plan review confirmation dialog -> populates real dish entries across courses
            val aiPlan = pendingAiPlan
            if (aiPlan != null) {
                AlertDialog(
                    onDismissRequest = { pendingAiPlan = null },
                    containerColor = colors.surface,
                    title = {
                        Text(
                            text = stringResource(R.string.menu_ai_fill_review_title),
                            style = typography.sectionHeading,
                            color = colors.ink,
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            aiPlan.title?.takeIf { it.isNotBlank() }?.let { suggested ->
                                Text(text = suggested, style = typography.cardTitle, color = colors.ink)
                            }
                            aiPlan.courses.forEach { c ->
                                val summary = c.resolvedDishes().joinToString(", ") { dish ->
                                    if (!dish.portionHint.isNullOrBlank()) "${dish.title} (${dish.portionHint})" else dish.title
                                }
                                Text(
                                    text = "${c.title}: $summary",
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    if (title.isBlank() && !aiPlan.title.isNullOrBlank()) {
                                        title = aiPlan.title
                                    }
                                    if (eventDateIso.isBlank() && !aiPlan.eventDateIso.isNullOrBlank()) {
                                        eventDateIso = aiPlan.eventDateIso
                                    }
                                    val resolvedGuests = aiPlan.guestCount?.takeIf { it > 0 } ?: guestCount
                                    guestCount = resolvedGuests

                                    val normalizedLibrary = availableRecipes.associateBy {
                                        UkrainianSearchNormalizer.normalize(it.title)
                                    }
                                    val aiCourses = aiPlan.courses
                                        .filter { it.title.isNotBlank() }
                                        .mapIndexed { idx, c ->
                                            val resolvedDishes = c.resolvedDishes()
                                                .mapIndexed { dIdx, dishDto ->
                                                    val normalizedDish = MenuDishTextNormalizer.normalize(
                                                        rawDishText = dishDto.title,
                                                        explicitHint = dishDto.portionHint,
                                                        explicitMultiplier = dishDto.portionMultiplier,
                                                    )
                                                    val norm = UkrainianSearchNormalizer.normalize(normalizedDish.title)
                                                    val matched = normalizedLibrary[norm]
                                                        ?: availableRecipes.firstOrNull {
                                                            UkrainianSearchNormalizer.matchesAllTerms(normalizedDish.title, it.title)
                                                        }
                                                    val recipeForDish = matched ?: onEnsureDishRecipe(normalizedDish.title, resolvedGuests)
                                                    MenuDish(
                                                        recipeId = recipeForDish.id,
                                                        order = dIdx + 1,
                                                        servingsOverride = normalizedDish.resolveServings(resolvedGuests),
                                                        note = normalizedDish.portionHint ?: recipeForDish.title,
                                                    )
                                                }
                                            MenuCourse(
                                                id = UUID.randomUUID().toString(),
                                                title = c.title.trim(),
                                                order = idx + 1,
                                                dishes = resolvedDishes,
                                            )
                                        }
                                    aiPlan.notes?.takeIf { it.isNotBlank() }?.let { aiNote ->
                                        notes = if (notes.isBlank()) aiNote else "$notes\n$aiNote"
                                    }
                                    courses = MenuCourseDeduplicator.deduplicate(courses + aiCourses)
                                    pendingAiPlan = null
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(R.string.menu_ai_fill_apply),
                                style = typography.button,
                                color = colors.accent,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingAiPlan = null }) {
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

private fun openAndroidDatePicker(
    context: Context,
    currentIso: String,
    onPicked: (String) -> Unit,
) {
    runCatching {
        val initial = runCatching { LocalDate.parse(currentIso) }.getOrElse { LocalDate.now() }
        DatePickerDialog(
            context,
            { _, year, monthZeroBased, dayOfMonth ->
                val picked = LocalDate.of(year, monthZeroBased + 1, dayOfMonth)
                onPicked(picked.toString())
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        ).show()
    }
}

private fun launchSystemCalendarEvent(
    context: Context,
    title: String,
    eventDateIso: String?,
    guestCount: Int,
    dishTitles: List<String>,
    notes: String,
) {
    val targetDate = eventDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
    val startMs = targetDate.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val endMs = targetDate.atTime(21, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val descParts = buildList {
        add("${context.getString(R.string.menu_field_guests)}: $guestCount")
        if (dishTitles.isNotEmpty()) {
            add(dishTitles.joinToString("\n") { "• $it" })
        }
        if (notes.isNotBlank()) add(notes)
    }
    val intent = Intent(Intent.ACTION_INSERT).apply {
        data = CalendarContract.Events.CONTENT_URI
        putExtra(CalendarContract.Events.TITLE, title)
        putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
        putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
        putExtra(CalendarContract.Events.DESCRIPTION, descParts.joinToString("\n\n"))
    }
    launchIntentSafely(context, intent)
}

@Composable
fun DishPickerOverlay(
    availableRecipes: List<Recipe>,
    selectedRecipeIds: Set<RecipeId>,
    onToggleRecipe: (RecipeId) -> Unit,
    onAddCustomDish: ((String) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    var customDishInput by remember { mutableStateOf("") }

    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shapes.sheetTop)
                .background(colors.background)
                .border(sizes.borderThin, colors.cardBorder, shapes.sheetTop)
                .clickable(enabled = false, onClick = {})
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.lg)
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
                    Box(modifier = Modifier.weight(1f)) {
                        EditorTextField(
                            value = customDishInput,
                            onValueChange = { customDishInput = it },
                            placeholder = stringResource(R.string.menu_add_custom_dish_hint),
                            singleLine = true,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(sizes.searchBarHeight)
                            .clip(shapes.button)
                            .background(if (customDishInput.isNotBlank()) colors.accent else colors.surfaceMuted)
                            .clickable(enabled = customDishInput.isNotBlank()) {
                                val clean = customDishInput.trim()
                                if (clean.isNotEmpty()) {
                                    onAddCustomDish(clean)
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
            }

            Spacer(modifier = Modifier.height(spacing.md))

            if (availableRecipes.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_recipes_title),
                    style = typography.body,
                    color = colors.inkMuted,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    availableRecipes.forEach { recipe ->
                        val selected = recipe.id in selectedRecipeIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shapes.button)
                                .background(colors.surface)
                                .border(sizes.borderThin, colors.cardBorder, shapes.button)
                                .clickable { onToggleRecipe(recipe.id) }
                                .padding(spacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(sizes.checkboxSize)
                                    .clip(CircleShape)
                                    .background(if (selected) colors.accent else colors.surface)
                                    .then(
                                        if (selected) Modifier else Modifier.border(sizes.borderThin, colors.outlineStrong, CircleShape),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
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
                                Text(
                                    text = recipe.title,
                                    style = typography.cardTitle,
                                    color = colors.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(R.string.meta_time_servings, recipe.totalTimeMinutes, recipe.servings),
                                    style = typography.caption,
                                    color = colors.inkMuted,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorFieldLabel(text: String) {
    Text(
        text = text,
        style = ZbirkaTheme.typography.overline,
        color = ZbirkaTheme.colors.inkMuted,
    )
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
            .border(sizes.borderThin, colors.cardBorder, shapes.button)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = typography.body,
                color = colors.inkMuted,
            )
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
