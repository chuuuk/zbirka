package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import kotlin.math.roundToInt

/**
 * Pure Kotlin formatter producing clean, readable plain text for sharing a recipe
 * via the Android system share sheet.
 */
object RecipeTextFormatter {

    fun formatForSharing(
        recipe: Recipe,
        unitLabels: Map<MeasurementUnit, String>,
        timeLabel: String,
        servingsLabel: String,
        ingredientsHeader: String,
        stepsHeader: String,
    ): String {
        val sb = StringBuilder()
        sb.appendLine(recipe.title.trim())

        val meta = buildList {
            if (recipe.totalTimeMinutes > 0) add(timeLabel)
            if (recipe.servings > 0) add(servingsLabel)
        }
        if (meta.isNotEmpty()) {
            sb.appendLine(meta.joinToString(" • "))
        }

        if (recipe.description.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(recipe.description.trim())
        }

        val groups = IngredientGroupingPolicy.organizeGroups(recipe.ingredientGroups)
        if (groups.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("$ingredientsHeader:")
            groups.forEach { group ->
                if (!group.title.isNullOrBlank()) {
                    sb.appendLine("${group.title.trim()}:")
                }
                group.ingredients.forEach { ing ->
                    val qty = formatQuantity(ing.amount, ing.unit, ing.customUnit, unitLabels)
                    if (qty.isNotBlank()) {
                        sb.appendLine("• ${ing.name.trim()} — $qty")
                    } else {
                        sb.appendLine("• ${ing.name.trim()}")
                    }
                }
            }
        }

        val steps = recipe.steps.sortedBy { it.order }
        if (steps.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("$stepsHeader:")
            steps.forEachIndexed { idx, step ->
                val stepNum = if (step.order > 0) step.order else idx + 1
                val prefix = step.title?.takeIf { it.isNotBlank() }?.let { "${it.trim()}: " }.orEmpty()
                sb.appendLine("$stepNum. $prefix${step.instruction.trim()}")
            }
        }

        return sb.toString().trim()
    }

    private fun formatQuantity(
        amount: Double?,
        unit: MeasurementUnit?,
        customUnit: String?,
        unitLabels: Map<MeasurementUnit, String>,
    ): String {
        val (effectiveUnit, effectiveCustom) = UnitTokenNormalizer.resolveEffectiveUnit(unit, customUnit)
        if (effectiveUnit == MeasurementUnit.TO_TASTE) {
            return unitLabels[MeasurementUnit.TO_TASTE].orEmpty()
        }
        val unitText = when (effectiveUnit) {
            null -> effectiveCustom.orEmpty()
            MeasurementUnit.CUSTOM -> effectiveCustom.orEmpty()
            else -> unitLabels[effectiveUnit].orEmpty()
        }
        if (amount == null) return unitText
        val amountText = if (amount % 1.0 == 0.0) {
            amount.roundToInt().toString()
        } else {
            val rounded = (amount * 10.0).roundToInt() / 10.0
            if (rounded % 1.0 == 0.0) rounded.roundToInt().toString() else rounded.toString()
        }
        return if (unitText.isNotBlank()) "$amountText $unitText" else amountText
    }
}
