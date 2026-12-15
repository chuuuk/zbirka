package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.MeasurementUnit
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Pure Kotlin offline culinary unit converter using an ingredient-density table.
 * Converts numeric quantities automatically when tapping quick unit chips (г, кг, мл, л, ст. л., ч. л.)
 * while tracking an underlying [baseGramsOrMl] so toggling between units never accumulates rounding drift.
 * Zero Android/Compose imports.
 */
object CulinaryUnitConverter : DomainPolicy {

    data class DensityProfile(
        val gramsPerTbsp: Double,
        val gramsPerTsp: Double,
        val mlPerTbsp: Double = 15.0,
        val mlPerTsp: Double = 5.0,
        val gramsPerMl: Double = gramsPerTbsp / 15.0,
    )

    data class ConversionResult(
        val formattedText: String,
        val baseGramsOrMl: Double?,
    )

    private val nonNumericUnitChips = setOf(
        "за смаком", "to taste",
        "дрібка", "pinch",
        "для смаження", "for frying",
        "для змащування", "for greasing",
        "за потребою", "as needed",
    )

    private val liquidWaterLike = listOf("вод", "молок", "бульйон", "оцет", "соєв", "соус", "сік", "сок", "вин", "water", "milk", "broth", "vinegar", "soy", "juice")
    private val oils = listOf("олі", "оливков", "соняшников", "oil")
    private val honeySyrup = listOf("мед", "згущен", "сироп", "паток", "honey", "condensed", "syrup")
    private val thickDairySauces = listOf("сметан", "майонез", "томатна паст", "гірчиц", "вершк", "йогурт", "кефір", "sour cream", "mayo", "tomato paste", "mustard", "cream")
    private val sugars = listOf("цукор", "цукр", "sugar")
    private val salts = listOf("сіль", "сол", "salt")
    private val floursPowders = listOf("борошн", "мук", "крохмал", "какао", "пудр", "розпушувач", "flour", "starch", "cocoa", "powder")
    private val butters = listOf("масл", "butter")

    fun densityFor(ingredientName: String): DensityProfile {
        val norm = UkrainianSearchNormalizer.normalize(ingredientName)
        return when {
            oils.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 14.0, gramsPerTsp = 4.5, gramsPerMl = 0.92)
            honeySyrup.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 21.0, gramsPerTsp = 7.0, gramsPerMl = 1.40)
            thickDairySauces.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 19.0, gramsPerTsp = 6.5, gramsPerMl = 1.05)
            salts.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 22.0, gramsPerTsp = 7.0, gramsPerMl = 1.25)
            sugars.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 18.0, gramsPerTsp = 6.0, gramsPerMl = 0.85)
            floursPowders.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 12.0, gramsPerTsp = 4.0, gramsPerMl = 0.60)
            butters.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 15.0, gramsPerTsp = 5.0, gramsPerMl = 0.91)
            liquidWaterLike.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) } ->
                DensityProfile(gramsPerTbsp = 15.0, gramsPerTsp = 5.0, gramsPerMl = 1.0)
            else ->
                DensityProfile(gramsPerTbsp = 15.0, gramsPerTsp = 5.0, gramsPerMl = 1.0)
        }
    }

    /**
     * Converts [currentQtyText] to [targetUnitChip] using [ingredientName]'s density profile.
     * Pass [existingBaseGrams] from the active edit session to avoid drift across repeated taps.
     */
    fun convertOnUnitChipTap(
        currentQtyText: String,
        targetUnitChip: String,
        ingredientName: String,
        existingBaseGrams: Double? = null,
    ): ConversionResult {
        val cleanChip = targetUnitChip.trim()
        val normChip = cleanChip.lowercase()
        if (normChip in nonNumericUnitChips) {
            return ConversionResult(formattedText = cleanChip, baseGramsOrMl = null)
        }

        val parsedCurrent = IngredientParser.parseQuantityOnly(currentQtyText)
        val currentAmount = parsedCurrent.amount
        if (currentAmount == null || currentAmount <= 0.0) {
            return ConversionResult(formattedText = cleanChip, baseGramsOrMl = null)
        }

        val targetUnit = resolveChipUnit(normChip)
        val currentUnit = parsedCurrent.unit
        if (targetUnit == null) {
            return ConversionResult(
                formattedText = "${formatSimpleNumber(currentAmount)} $cleanChip",
                baseGramsOrMl = existingBaseGrams,
            )
        }

        val density = densityFor(ingredientName)
        val baseGrams = existingBaseGrams ?: toBaseGrams(currentAmount, currentUnit, density)
            ?: return ConversionResult(
                formattedText = "${formatSimpleNumber(currentAmount)} $cleanChip",
                baseGramsOrMl = null,
            )

        val convertedValue = fromBaseGrams(baseGrams, targetUnit, density)
            ?: return ConversionResult(
                formattedText = "${formatSimpleNumber(currentAmount)} $cleanChip",
                baseGramsOrMl = baseGrams,
            )

        val formattedNumber = formatConvertedValue(convertedValue, targetUnit)
        return ConversionResult(
            formattedText = "$formattedNumber $cleanChip",
            baseGramsOrMl = baseGrams,
        )
    }

    private fun resolveChipUnit(normChip: String): MeasurementUnit? = when (normChip) {
        "г", "g" -> MeasurementUnit.G
        "кг", "kg" -> MeasurementUnit.KG
        "мл", "ml" -> MeasurementUnit.ML
        "л", "l" -> MeasurementUnit.L
        "ст. л.", "ст.л.", "tbsp" -> MeasurementUnit.TBSP
        "ч. л.", "ч.л.", "tsp" -> MeasurementUnit.TSP
        else -> null
    }

    private fun toBaseGrams(amount: Double, unit: MeasurementUnit?, density: DensityProfile): Double? = when (unit) {
        MeasurementUnit.G -> amount
        MeasurementUnit.KG -> amount * 1000.0
        MeasurementUnit.ML -> amount * density.gramsPerMl
        MeasurementUnit.L -> amount * 1000.0 * density.gramsPerMl
        MeasurementUnit.TBSP -> amount * density.gramsPerTbsp
        MeasurementUnit.TSP -> amount * density.gramsPerTsp
        null -> null
        else -> null
    }

    private fun fromBaseGrams(baseGrams: Double, targetUnit: MeasurementUnit, density: DensityProfile): Double? = when (targetUnit) {
        MeasurementUnit.G -> baseGrams
        MeasurementUnit.KG -> baseGrams / 1000.0
        MeasurementUnit.ML -> baseGrams / density.gramsPerMl
        MeasurementUnit.L -> baseGrams / (1000.0 * density.gramsPerMl)
        MeasurementUnit.TBSP -> baseGrams / density.gramsPerTbsp
        MeasurementUnit.TSP -> baseGrams / density.gramsPerTsp
        else -> null
    }

    private fun formatConvertedValue(value: Double, unit: MeasurementUnit): String = when (unit) {
        MeasurementUnit.G, MeasurementUnit.ML -> {
            val rounded = if (value > 25.0) {
                (round(value / 5.0) * 5.0).coerceAtLeast(5.0)
            } else {
                round(value).coerceAtLeast(1.0)
            }
            rounded.toLong().toString()
        }
        MeasurementUnit.KG, MeasurementUnit.L -> {
            val rounded = (round(value * 100.0) / 100.0).coerceAtLeast(0.05)
            formatSimpleNumber(rounded)
        }
        MeasurementUnit.TBSP, MeasurementUnit.TSP -> {
            if (value < 5.0) {
                formatCulinaryFraction(value)
            } else {
                round(value).toLong().coerceAtLeast(1L).toString()
            }
        }
        else -> formatSimpleNumber(value)
    }

    private fun formatCulinaryFraction(value: Double): String {
        if (value <= 0.35) return "¼"
        val whole = floor(value).toLong()
        val frac = value - whole
        return when {
            frac < 0.15 -> if (whole == 0L) "¼" else whole.toString()
            frac < 0.38 -> if (whole == 0L) "¼" else "$whole ¼"
            frac < 0.68 -> if (whole == 0L) "½" else "$whole ½"
            frac < 0.88 -> if (whole == 0L) "¾" else "$whole ¾"
            else -> (whole + 1L).toString()
        }
    }

    private fun formatSimpleNumber(value: Double): String {
        val asLong = round(value).toLong()
        return if (abs(value - asLong) < 1e-4) {
            asLong.toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
