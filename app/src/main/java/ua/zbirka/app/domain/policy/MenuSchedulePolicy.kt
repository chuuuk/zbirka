package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.Step
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class PartitionedMenus(
    val upcoming: List<Menu>,
    val past: List<Menu>,
)

/**
 * Pure Kotlin menu scheduling, partitioning, combined multi-dish cook-mode synthesis,
 * and plain-text shopping list export policy.
 */
object MenuSchedulePolicy : DomainPolicy {

    /**
     * Splits menus into Upcoming (today, future, or undated) and Past (strictly before today).
     * Past menus are never deleted and remain sorted most-recent-first.
     */
    fun partitionMenus(
        menus: List<Menu>,
        todayIso: String,
    ): PartitionedMenus {
        val today = parseIsoDate(todayIso)
        val upcoming = mutableListOf<Menu>()
        val past = mutableListOf<Menu>()

        for (menu in menus) {
            val eventDate = menu.eventDateIso?.let(::parseIsoDate)
            if (eventDate != null && today != null && eventDate.isBefore(today)) {
                past += menu
            } else {
                upcoming += menu
            }
        }

        val sortedUpcoming = upcoming.sortedWith(
            compareBy<Menu> { it.eventDateIso == null }
                .thenBy { it.eventDateIso ?: "" }
                .thenByDescending { it.updatedAtEpochMs },
        )
        val sortedPast = past.sortedWith(
            compareByDescending<Menu> { it.eventDateIso ?: "" }
                .thenByDescending { it.updatedAtEpochMs },
        )

        return PartitionedMenus(upcoming = sortedUpcoming, past = sortedPast)
    }

    /**
     * Returns calendar days from [todayIso] until [eventDateIso] (0 = today, negative = past, null = undated/invalid).
     */
    fun daysUntilEvent(eventDateIso: String?, todayIso: String): Int? {
        val eventDate = eventDateIso?.let(::parseIsoDate) ?: return null
        val today = parseIsoDate(todayIso) ?: return null
        return ChronoUnit.DAYS.between(today, eventDate).toInt()
    }

    /**
     * Creates a pure domain duplicate of [source] with new IDs and timestamps.
     */
    fun duplicateMenu(
        source: Menu,
        newId: MenuId,
        newTitle: String,
        newEventDateIso: String? = null,
        nowEpochMs: Long,
    ): Menu = source.copy(
        id = newId,
        title = newTitle.trim().ifEmpty { source.title },
        eventDateIso = newEventDateIso,
        courses = source.courses.mapIndexed { idx, course ->
            course.copy(id = "${newId.value}_course_$idx")
        },
        createdAtEpochMs = nowEpochMs,
        updatedAtEpochMs = nowEpochMs,
    )

    /**
     * Combines all dishes in a [Menu] into a single multi-dish [Recipe] for Cook Mode,
     * preserving course/dish order, rescaled ingredients per dish, and all step timers.
     */
    fun buildCombinedMenuCookRecipe(
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
    ): Recipe {
        val combinedGroups = mutableListOf<IngredientGroup>()
        val combinedSteps = mutableListOf<Step>()
        var stepOrder = 1

        for (dish in menu.allDishes) {
            val baseRecipe = recipesById[dish.recipeId] ?: continue
            val targetServings = (dish.servingsOverride ?: menu.guestCount).coerceAtLeast(1)
            val scaled = PortionScaler.scaleRecipe(baseRecipe, targetServings)

            if (scaled.allIngredients.isNotEmpty()) {
                combinedGroups += IngredientGroup(
                    title = scaled.title,
                    ingredients = scaled.allIngredients,
                )
            }

            val dishSteps = scaled.steps.sortedBy { it.order }
            if (dishSteps.isEmpty()) {
                combinedSteps += Step(
                    order = stepOrder++,
                    title = scaled.title,
                    instruction = scaled.description.ifBlank { scaled.title },
                    timerSeconds = null,
                )
            } else {
                dishSteps.forEach { step ->
                    val combinedTitle = if (step.title.isNullOrBlank()) {
                        scaled.title
                    } else {
                        "${scaled.title} · ${step.title}"
                    }
                    combinedSteps += Step(
                        order = stepOrder++,
                        title = combinedTitle,
                        instruction = step.instruction,
                        timerSeconds = step.timerSeconds,
                    )
                }
            }
        }

        return Recipe(
            id = RecipeId("menu_cook_${menu.id.value}"),
            title = menu.title,
            description = menu.notes,
            servings = menu.guestCount.coerceAtLeast(1),
            ingredientGroups = combinedGroups,
            steps = combinedSteps,
        )
    }

    /**
     * Formats a shopping list as clean plain text ready for clipboard copy or share intents.
     *
     * Rules (v1.2.7):
     * - 2-line header: title + date (`d MMMM yyyy`, e.g. `14 грудня 2026`).
     * - Clean item lines without bullet symbols, dashes, or checkboxes.
     * - Exports only unbought items (or all items if none/all are checked).
     * - Includes quantities (`Назва — 200 г`) only for practical retail purchase units
     *   (`г`, `кг`, `мл`, `л`, `шт`, `порція`, `порції`, `уп`, `банка`); omits culinary/pantry
     *   measurements (`ч. л.`, `ст. л.`, `дрібка`, `пучок`, `зубчик`, `скибочка`, `за смаком`, etc.).
     */
    fun formatShoppingListPlainText(
        title: String,
        items: List<ShoppingItem>,
        unitLabels: Map<MeasurementUnit, String> = defaultUnitLabels,
        date: LocalDate = LocalDate.now(),
        isUkrainian: Boolean = true,
    ): String {
        val headerTitle = title.trim().ifEmpty { "Список покупок" }
        val lines = mutableListOf(
            headerTitle,
            formatDateHeader(date, isUkrainian),
        )
        if (items.isEmpty()) return lines.joinToString("\n")

        val unbought = items.filterNot { it.isChecked }
        val exportItems = if (unbought.isNotEmpty()) unbought else items

        lines += ""
        for (item in exportItems) {
            val cleanName = SmartUnitSuggestionPolicy.capitalizeFirst(item.name.trim())
            if (cleanName.isBlank()) continue
            val qty = formatRetailPurchaseMeasurement(item, unitLabels)
            lines += if (qty.isNotBlank()) "$cleanName — $qty" else cleanName
        }
        return lines.joinToString("\n").trim()
    }

    private fun formatDateHeader(date: LocalDate, isUkrainian: Boolean): String {
        val monthName = if (isUkrainian) {
            ukrainianGenitiveMonths[date.monthValue - 1]
        } else {
            englishMonths[date.monthValue - 1]
        }
        return "${date.dayOfMonth} $monthName ${date.year}"
    }

    private fun formatRetailPurchaseMeasurement(
        item: ShoppingItem,
        unitLabels: Map<MeasurementUnit, String>,
    ): String {
        val (effectiveUnit, effectiveCustom) = UnitTokenNormalizer.resolveEffectiveUnit(
            unit = item.unit,
            customUnit = item.customUnit,
        )
        if (effectiveUnit == null || effectiveUnit == MeasurementUnit.TO_TASTE) return ""
        val amountText = item.formattedAmount.trim().ifBlank {
            item.amount?.let { v ->
                if (v % 1.0 == 0.0) v.toLong().toString() else v.toBigDecimal().stripTrailingZeros().toPlainString()
            }.orEmpty()
        }
        if (amountText.isBlank()) return ""

        val isRetailUnit = when (effectiveUnit) {
            MeasurementUnit.G,
            MeasurementUnit.KG,
            MeasurementUnit.ML,
            MeasurementUnit.L,
            MeasurementUnit.PCS,
            -> true
            MeasurementUnit.TSP,
            MeasurementUnit.TBSP,
            MeasurementUnit.CUP,
            MeasurementUnit.PINCH,
            MeasurementUnit.TO_TASTE,
            -> false
            MeasurementUnit.CUSTOM -> isPracticalRetailCustomUnit(effectiveCustom.orEmpty())
        }
        if (!isRetailUnit) return ""

        val unitText = when (effectiveUnit) {
            MeasurementUnit.CUSTOM -> effectiveCustom.orEmpty().trim()
            else -> unitLabels[effectiveUnit].orEmpty().trim()
        }
        if (unitText.isBlank()) return ""
        return "$amountText $unitText"
    }

    private fun isPracticalRetailCustomUnit(rawUnit: String): Boolean {
        val norm = rawUnit.trim().lowercase().trimEnd('.')
        if (norm.isBlank()) return false
        return norm in retailCustomUnits
    }

    private val retailCustomUnits: Set<String> = setOf(
        "г", "гр", "кг", "мл", "л", "шт",
        "порція", "порції", "порцій",
        "уп", "упаковка", "упаковки",
        "банка", "банки", "банок",
        "пачка", "пачки", "пачок",
        "пляшка", "пляшки",
        "g", "kg", "ml", "l", "pcs", "pc",
        "portion", "portions", "pack", "packs", "can", "cans", "jar", "jars", "bottle", "bottles",
    )

    private val ukrainianGenitiveMonths: List<String> = listOf(
        "січня", "лютого", "березня", "квітня", "травня", "червня",
        "липня", "серпня", "вересня", "жовтня", "листопада", "грудня",
    )

    private val englishMonths: List<String> = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private fun parseIsoDate(raw: String): LocalDate? =
        runCatching { LocalDate.parse(raw.trim()) }.getOrNull()

    private val defaultUnitLabels: Map<MeasurementUnit, String> = mapOf(
        MeasurementUnit.G to "g",
        MeasurementUnit.KG to "kg",
        MeasurementUnit.ML to "ml",
        MeasurementUnit.L to "l",
        MeasurementUnit.TSP to "tsp",
        MeasurementUnit.TBSP to "tbsp",
        MeasurementUnit.CUP to "cup",
        MeasurementUnit.PCS to "pcs",
        MeasurementUnit.PINCH to "pinch",
        MeasurementUnit.TO_TASTE to "to taste",
    )
}
