package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Rescales recipe and ingredient quantities smoothly when servings or menu guest counts change,
 * rounding weights/volumes sensibly, keeping whole counts for pieces, and formatting friendly
 * Unicode fractions where appropriate.
 */
object PortionScaler : DomainPolicy {

    private val friendlyFractions: List<Pair<Double, String>> = listOf(
        0.25 to "¼",
        (1.0 / 3.0) to "⅓",
        0.5 to "½",
        (2.0 / 3.0) to "⅔",
        0.75 to "¾",
    )

    fun scaleFactor(baseServings: Int, targetServings: Int): Double {
        val safeBase = baseServings.coerceAtLeast(1)
        val safeTarget = targetServings.coerceAtLeast(1)
        return safeTarget.toDouble() / safeBase.toDouble()
    }

    fun scaleRecipe(recipe: Recipe, targetServings: Int): Recipe {
        val safeTarget = targetServings.coerceAtLeast(1)
        if (safeTarget == recipe.servings) return recipe

        val scaledGroups = recipe.ingredientGroups.map { group ->
            group.copy(
                ingredients = group.ingredients.map { ingredient ->
                    scaleIngredient(ingredient, recipe.servings, safeTarget)
                },
            )
        }
        return recipe.copy(
            servings = safeTarget,
            ingredientGroups = scaledGroups,
        )
    }

    fun scaleIngredient(
        ingredient: Ingredient,
        baseServings: Int,
        targetServings: Int,
    ): Ingredient {
        val (effectiveUnit, _) = UnitTokenNormalizer.resolveEffectiveUnit(ingredient.unit, ingredient.customUnit)
        if (effectiveUnit == MeasurementUnit.TO_TASTE) {
            return ingredient.copy(
                amount = null,
                amountMax = null,
                unit = MeasurementUnit.TO_TASTE,
                customUnit = null,
            )
        }
        if (ingredient.amount == null) {
            return ingredient
        }
        val factor = scaleFactor(baseServings, targetServings)
        val scaledAmount = roundForUnit(ingredient.amount * factor, effectiveUnit)
        val scaledMax = ingredient.amountMax?.let { max ->
            roundForUnit(max * factor, effectiveUnit).coerceAtLeast(scaledAmount)
        }
        return ingredient.copy(
            amount = scaledAmount,
            amountMax = scaledMax,
            unit = effectiveUnit,
        )
    }

    fun roundForUnit(value: Double, unit: MeasurementUnit?): Double {
        if (value <= 0.0) return 0.0
        return when (unit) {
            MeasurementUnit.PCS -> {
                round(value).coerceAtLeast(1.0)
            }
            MeasurementUnit.G, MeasurementUnit.ML -> {
                when {
                    value >= 100.0 -> round(value / 5.0) * 5.0
                    value >= 20.0 -> round(value)
                    else -> round(value * 2.0) / 2.0
                }
            }
            MeasurementUnit.KG, MeasurementUnit.L -> {
                round(value * 100.0) / 100.0
            }
            MeasurementUnit.TSP,
            MeasurementUnit.TBSP,
            MeasurementUnit.CUP,
            MeasurementUnit.PINCH,
            MeasurementUnit.CUSTOM,
            null,
            -> {
                snapToFriendlyFraction(value)
            }
            MeasurementUnit.TO_TASTE -> value
        }
    }

    fun formatAmount(
        amount: Double?,
        amountMax: Double? = null,
        unit: MeasurementUnit? = null,
    ): String {
        if (amount == null) return ""
        val minText = formatSingleNumber(amount, unit)
        if (amountMax == null || abs(amountMax - amount) < 1e-6) {
            return minText
        }
        val maxText = formatSingleNumber(amountMax, unit)
        return "$minText–$maxText"
    }

    private fun snapToFriendlyFraction(value: Double): Double {
        val whole = floor(value)
        val frac = value - whole
        if (frac < 0.12) {
            return if (whole == 0.0) 0.25 else whole
        }
        if (frac > 0.88) {
            return whole + 1.0
        }
        val closest = friendlyFractions.minBy { abs(it.first - frac) }
        return if (abs(closest.first - frac) <= 0.12) {
            whole + closest.first
        } else {
            round(value * 10.0) / 10.0
        }
    }

    private fun formatSingleNumber(value: Double, unit: MeasurementUnit?): String {
        if (value <= 0.0) return ""
        if (unit == MeasurementUnit.PCS) {
            if (value < 1.0) {
                val snapped = snapToFriendlyFraction(value)
                friendlyFractions.firstOrNull { abs(it.first - snapped) <= 0.04 }?.let { return it.second }
                return String.format(java.util.Locale.US, "%.2f", snapped.coerceAtLeast(0.25))
                    .trimEnd('0')
                    .trimEnd('.')
            }
            val whole = floor(value)
            val frac = value - whole
            if (abs(frac - 0.5) <= 0.12) {
                return "${whole.toLong()} ½"
            }
            return round(value).toLong().coerceAtLeast(1L).toString()
        }

        val nearestWhole = round(value)
        if (abs(value - nearestWhole) < 0.02) {
            return nearestWhole.toLong().toString()
        }

        val allowFractions = unit == null || unit in setOf(
            MeasurementUnit.TSP,
            MeasurementUnit.TBSP,
            MeasurementUnit.CUP,
            MeasurementUnit.PINCH,
            MeasurementUnit.CUSTOM,
        )

        if (allowFractions) {
            val whole = floor(value).toLong()
            val frac = value - whole
            val matched = friendlyFractions.firstOrNull { abs(it.first - frac) < 0.04 }
            if (matched != null) {
                return if (whole == 0L) matched.second else "$whole ${matched.second}"
            }
        }

        val roundedTwo = round(value * 100.0) / 100.0
        return if (abs(roundedTwo - round(roundedTwo * 10.0) / 10.0) < 1e-6) {
            val oneDecimal = round(roundedTwo * 10.0) / 10.0
            if (abs(oneDecimal - round(oneDecimal)) < 1e-6) {
                round(oneDecimal).toLong().toString()
            } else {
                oneDecimal.toString()
            }
        } else {
            roundedTwo.toString()
        }
    }
}
