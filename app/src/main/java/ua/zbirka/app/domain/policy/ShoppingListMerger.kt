package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import kotlin.math.abs

/**
 * Merges ingredients across one or more recipes into a consolidated shopping list.
 * Converts compatible units (g <-> kg, ml <-> l, tsp <-> tbsp <-> cup) and keeps
 * incompatible units (e.g. pieces vs. grams) as separate lines.
 */
object ShoppingListMerger : DomainPolicy {

    private const val GRAMS_PER_KG = 1000.0
    private const val ML_PER_LITER = 1000.0
    private const val TSP_PER_TBSP = 3.0
    private const val TSP_PER_CUP = 48.0

    private val skippedHouseholdStaples: Set<String> = setOf(
        "вода",
        "питна вода",
        "холодна вода",
        "тепла вода",
        "гаряча вода",
        "чиста вода",
        "фільтрована вода",
        "кип ячена вода",
        "кипячена вода",
        "окроп",
        "окріп",
        "кипяток",
        "water",
        "drinking water",
        "cold water",
        "warm water",
        "hot water",
        "boiling water",
        "tap water",
        "filtered water",
    ).map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    fun isHouseholdStapleToSkip(normalizedName: String): Boolean {
        val clean = UkrainianSearchNormalizer.normalize(normalizedName)
        return clean in skippedHouseholdStaples
    }

    data class RecipeContribution(
        val recipe: Recipe,
        val targetServings: Int = recipe.servings,
    )

    private sealed interface UnitFamily {
        data object WeightGrams : UnitFamily
        data object VolumeMilliliters : UnitFamily
        data object VolumeTeaspoons : UnitFamily
        data object Pieces : UnitFamily
        data object Pinch : UnitFamily
        data object ToTaste : UnitFamily
        data class Custom(val normalizedUnit: String) : UnitFamily
        data object Unspecified : UnitFamily
    }

    private data class MergeKey(
        val normalizedName: String,
        val family: UnitFamily,
    )

    private data class Accumulator(
        val displayName: String,
        val normalizedName: String,
        val family: UnitFamily,
        var baseAmount: Double? = null,
        var baseAmountMax: Double? = null,
        val customUnitLabel: String? = null,
        val notes: LinkedHashSet<String> = linkedSetOf(),
        val sourceRecipeIds: LinkedHashSet<RecipeId> = linkedSetOf(),
    )

    fun merge(
        contributions: List<RecipeContribution>,
        scope: ShoppingScope,
        scopeId: String,
    ): List<ShoppingItem> {
        val buckets = linkedMapOf<MergeKey, Accumulator>()

        for (contribution in contributions) {
            val scaledRecipe = PortionScaler.scaleRecipe(contribution.recipe, contribution.targetServings)
            for (rawIngredient in scaledRecipe.allIngredients) {
                val ingredient = UnitTokenNormalizer.sanitizeIngredient(rawIngredient)
                if (ingredient.name.isBlank()) continue
                if (isHouseholdStapleToSkip(ingredient.normalizedName.ifBlank { ingredient.name })) continue
                accumulateIngredient(buckets, ingredient, scaledRecipe.id)
            }
        }

        return buckets.values.mapIndexed { index, acc ->
            val (displayAmount, displayMax, displayUnit) = resolveDisplayMeasurement(
                family = acc.family,
                baseAmount = acc.baseAmount,
                baseAmountMax = acc.baseAmountMax,
            )
            ShoppingItem(
                id = "${scope.name.lowercase()}_${scopeId}_${index}_${acc.normalizedName}",
                scope = scope,
                scopeId = scopeId,
                name = acc.displayName,
                normalizedName = acc.normalizedName,
                amount = displayAmount,
                amountMax = displayMax,
                unit = displayUnit,
                customUnit = acc.customUnitLabel,
                formattedAmount = PortionScaler.formatAmount(displayAmount, displayMax, displayUnit),
                note = acc.notes.takeIf { it.isNotEmpty() }?.joinToString("; "),
                sourceRecipeIds = acc.sourceRecipeIds.toSet(),
                isChecked = false,
            )
        }
    }

    private fun accumulateIngredient(
        buckets: MutableMap<MergeKey, Accumulator>,
        ingredient: Ingredient,
        recipeId: RecipeId,
    ) {
        val normalizedName = ingredient.normalizedName.ifBlank {
            IngredientParser.normalizeIngredientName(ingredient.name)
        }
        val family = resolveUnitFamily(ingredient.unit, ingredient.customUnit)
        val key = MergeKey(normalizedName = normalizedName, family = family)

        val acc = buckets.getOrPut(key) {
            Accumulator(
                displayName = ingredient.name.trim(),
                normalizedName = normalizedName,
                family = family,
                customUnitLabel = ingredient.customUnit?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        acc.sourceRecipeIds += recipeId
        ingredient.note?.trim()?.takeIf { it.isNotEmpty() }?.let { acc.notes += it }

        val addedBase = ingredient.amount?.let { toBaseValue(it, ingredient.unit) }
        val addedBaseMax = ingredient.amountMax?.let { toBaseValue(it, ingredient.unit) }

        if (addedBase != null) {
            acc.baseAmount = (acc.baseAmount ?: 0.0) + addedBase
            val maxContribution = addedBaseMax ?: addedBase
            if (acc.baseAmountMax != null || addedBaseMax != null) {
                acc.baseAmountMax = (acc.baseAmountMax ?: (acc.baseAmount!! - addedBase)) + maxContribution
            }
        }
    }

    private fun resolveUnitFamily(unit: MeasurementUnit?, customUnit: String?): UnitFamily = when (unit) {
        MeasurementUnit.G, MeasurementUnit.KG -> UnitFamily.WeightGrams
        MeasurementUnit.ML, MeasurementUnit.L -> UnitFamily.VolumeMilliliters
        MeasurementUnit.TSP, MeasurementUnit.TBSP, MeasurementUnit.CUP -> UnitFamily.VolumeTeaspoons
        MeasurementUnit.PCS -> UnitFamily.Pieces
        MeasurementUnit.PINCH -> UnitFamily.Pinch
        MeasurementUnit.TO_TASTE -> UnitFamily.ToTaste
        MeasurementUnit.CUSTOM -> UnitFamily.Custom(
            UkrainianSearchNormalizer.normalize(customUnit.orEmpty()),
        )
        null -> UnitFamily.Unspecified
    }

    private fun toBaseValue(amount: Double, unit: MeasurementUnit?): Double = when (unit) {
        MeasurementUnit.KG -> amount * GRAMS_PER_KG
        MeasurementUnit.L -> amount * ML_PER_LITER
        MeasurementUnit.TBSP -> amount * TSP_PER_TBSP
        MeasurementUnit.CUP -> amount * TSP_PER_CUP
        else -> amount
    }

    private fun resolveDisplayMeasurement(
        family: UnitFamily,
        baseAmount: Double?,
        baseAmountMax: Double?,
    ): Triple<Double?, Double?, MeasurementUnit?> {
        return when (family) {
            UnitFamily.WeightGrams -> {
                if (baseAmount != null && baseAmount >= GRAMS_PER_KG) {
                    val kg = PortionScaler.roundForUnit(baseAmount / GRAMS_PER_KG, MeasurementUnit.KG)
                    val kgMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / GRAMS_PER_KG, MeasurementUnit.KG) }
                    Triple(kg, kgMax, MeasurementUnit.KG)
                } else {
                    val g = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.G) }
                    val gMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.G) }
                    Triple(g, gMax, MeasurementUnit.G)
                }
            }
            UnitFamily.VolumeMilliliters -> {
                if (baseAmount != null && baseAmount >= ML_PER_LITER) {
                    val liters = PortionScaler.roundForUnit(baseAmount / ML_PER_LITER, MeasurementUnit.L)
                    val litersMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / ML_PER_LITER, MeasurementUnit.L) }
                    Triple(liters, litersMax, MeasurementUnit.L)
                } else {
                    val ml = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.ML) }
                    val mlMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.ML) }
                    Triple(ml, mlMax, MeasurementUnit.ML)
                }
            }
            UnitFamily.VolumeTeaspoons -> {
                if (baseAmount == null) {
                    Triple(null, null, MeasurementUnit.TSP)
                } else if (baseAmount >= TSP_PER_CUP) {
                    val cups = PortionScaler.roundForUnit(baseAmount / TSP_PER_CUP, MeasurementUnit.CUP)
                    val cupsMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / TSP_PER_CUP, MeasurementUnit.CUP) }
                    Triple(cups, cupsMax, MeasurementUnit.CUP)
                } else if (baseAmount >= TSP_PER_TBSP && isCleanTbspMultiple(baseAmount)) {
                    val tbsp = PortionScaler.roundForUnit(baseAmount / TSP_PER_TBSP, MeasurementUnit.TBSP)
                    val tbspMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / TSP_PER_TBSP, MeasurementUnit.TBSP) }
                    Triple(tbsp, tbspMax, MeasurementUnit.TBSP)
                } else {
                    val tsp = PortionScaler.roundForUnit(baseAmount, MeasurementUnit.TSP)
                    val tspMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.TSP) }
                    Triple(tsp, tspMax, MeasurementUnit.TSP)
                }
            }
            UnitFamily.Pieces -> {
                val pcs = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PCS) }
                val pcsMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PCS) }
                Triple(pcs, pcsMax, MeasurementUnit.PCS)
            }
            UnitFamily.Pinch -> {
                val pinch = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PINCH) }
                val pinchMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PINCH) }
                Triple(pinch, pinchMax, MeasurementUnit.PINCH)
            }
            UnitFamily.ToTaste -> Triple(null, null, MeasurementUnit.TO_TASTE)
            is UnitFamily.Custom -> {
                val custom = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.CUSTOM) }
                val customMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.CUSTOM) }
                Triple(custom, customMax, MeasurementUnit.CUSTOM)
            }
            UnitFamily.Unspecified -> {
                val raw = baseAmount?.let { PortionScaler.roundForUnit(it, null) }
                val rawMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, null) }
                Triple(raw, rawMax, null)
            }
        }
    }

    /**
     * Merges incoming shopping items (e.g. from a scaled recipe) into an existing shopping list,
     * summing compatible quantities, preserving unrelated existing items, and assigning collision-free IDs.
     */
    fun mergeIntoExisting(
        existing: List<ShoppingItem>,
        incoming: List<ShoppingItem>,
        scope: ShoppingScope,
        scopeId: String,
    ): List<ShoppingItem> {
        val byKey = linkedMapOf<String, ShoppingItem>()
        existing.forEach { item ->
            val key = "${item.normalizedName}|${item.unit?.name.orEmpty()}|${item.customUnit.orEmpty()}"
            byKey[key] = item
        }
        incoming.forEach { next ->
            val key = "${next.normalizedName}|${next.unit?.name.orEmpty()}|${next.customUnit.orEmpty()}"
            val prev = byKey[key]
            if (prev != null) {
                val summedAmount = if (prev.amount != null && next.amount != null) {
                    PortionScaler.roundForUnit(prev.amount + next.amount, prev.unit)
                } else {
                    prev.amount ?: next.amount
                }
                val summedMax = if (prev.amountMax != null && next.amountMax != null) {
                    PortionScaler.roundForUnit(prev.amountMax + next.amountMax, prev.unit)
                } else {
                    prev.amountMax ?: next.amountMax
                }
                byKey[key] = prev.copy(
                    amount = summedAmount,
                    amountMax = summedMax,
                    formattedAmount = PortionScaler.formatAmount(summedAmount, summedMax, prev.unit),
                    sourceRecipeIds = prev.sourceRecipeIds + next.sourceRecipeIds,
                    isChecked = false,
                )
            } else {
                byKey[key] = next
            }
        }
        return byKey.values.mapIndexed { idx, item ->
            val safeId = "${scope.name.lowercase()}_${scopeId}_${idx}_${item.normalizedName.hashCode().toUInt()}"
            item.copy(id = safeId, scope = scope, scopeId = scopeId)
        }
    }

    private fun isCleanTbspMultiple(tsp: Double): Boolean {
        val tbsp = tsp / TSP_PER_TBSP
        val quarterStep = tbsp * 4.0
        return abs(quarterStep - kotlin.math.round(quarterStep)) < 0.08
    }
}
