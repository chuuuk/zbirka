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
     */
    fun formatShoppingListPlainText(
        title: String,
        items: List<ShoppingItem>,
        unitLabels: Map<MeasurementUnit, String> = defaultUnitLabels,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(title.trim())
        if (items.isEmpty()) return sb.toString().trim()
        sb.appendLine()

        for (item in items) {
            val marker = if (item.isChecked) "[x]" else "[ ]"
            val qty = formatItemMeasurement(item, unitLabels)
            if (qty.isNotBlank()) {
                sb.appendLine("$marker ${item.name} — $qty")
            } else {
                sb.appendLine("$marker ${item.name}")
            }
        }
        return sb.toString().trim()
    }

    private fun formatItemMeasurement(
        item: ShoppingItem,
        unitLabels: Map<MeasurementUnit, String>,
    ): String {
        if (item.unit == MeasurementUnit.TO_TASTE) {
            return unitLabels[MeasurementUnit.TO_TASTE] ?: "to taste"
        }
        val unitText = when (item.unit) {
            MeasurementUnit.CUSTOM -> item.customUnit.orEmpty()
            null -> ""
            else -> unitLabels[item.unit].orEmpty()
        }
        return listOf(item.formattedAmount, unitText)
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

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
