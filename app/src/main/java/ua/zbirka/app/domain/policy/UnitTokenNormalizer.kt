package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import java.util.Locale

/**
 * Pure Kotlin normalizer that maps raw internal or AI-emitted unit identifiers
 * (such as `to_taste`, `to-taste`, `as_needed`, `TO_TASTE`, `pcs`, `tsp`, `tbsp`, `pinch`, etc.)
 * into canonical [MeasurementUnit] values so raw internal tokens never leak into the UI.
 */
object UnitTokenNormalizer : DomainPolicy {

    private val separatorCollapseRegex = Regex("[_\\-\\s]+")
    private val trailingToTasteRegex = Regex(
        "(?:\\s*[–—,:;-]\\s*|\\s+)\\(?(?:to[_\\s-]+taste|as[_\\s-]+needed|as[_\\s-]+desired|by[_\\s-]+taste|for[_\\s-]+taste|at[_\\s-]+taste|to[_\\s-]+serve|for[_\\s-]+serving|for[_\\s-]+garnish|optional|a[_\\s-]+little)\\)?\\s*$",
        RegexOption.IGNORE_CASE,
    )

    private val toTasteTokens: Set<String> = setOf(
        "to taste",
        "as needed",
        "as desired",
        "by taste",
        "for taste",
        "at taste",
        "to serve",
        "for serving",
        "for garnish",
        "optional",
        "a little",
        "some",
        "за смаком",
        "до смаку",
        "для подачі",
    )

    private val canonicalTokenMap: Map<String, MeasurementUnit> = mapOf(
        "to taste" to MeasurementUnit.TO_TASTE,
        "as needed" to MeasurementUnit.TO_TASTE,
        "as desired" to MeasurementUnit.TO_TASTE,
        "by taste" to MeasurementUnit.TO_TASTE,
        "for taste" to MeasurementUnit.TO_TASTE,
        "at taste" to MeasurementUnit.TO_TASTE,
        "to serve" to MeasurementUnit.TO_TASTE,
        "for serving" to MeasurementUnit.TO_TASTE,
        "for garnish" to MeasurementUnit.TO_TASTE,
        "optional" to MeasurementUnit.TO_TASTE,
        "a little" to MeasurementUnit.TO_TASTE,
        "some" to MeasurementUnit.TO_TASTE,
        "за смаком" to MeasurementUnit.TO_TASTE,
        "до смаку" to MeasurementUnit.TO_TASTE,
        "для подачі" to MeasurementUnit.TO_TASTE,
        "g" to MeasurementUnit.G,
        "gr" to MeasurementUnit.G,
        "gram" to MeasurementUnit.G,
        "grams" to MeasurementUnit.G,
        "г" to MeasurementUnit.G,
        "гр" to MeasurementUnit.G,
        "грам" to MeasurementUnit.G,
        "грама" to MeasurementUnit.G,
        "грами" to MeasurementUnit.G,
        "грамів" to MeasurementUnit.G,
        "kg" to MeasurementUnit.KG,
        "kilogram" to MeasurementUnit.KG,
        "kilograms" to MeasurementUnit.KG,
        "кг" to MeasurementUnit.KG,
        "кілограм" to MeasurementUnit.KG,
        "кілограми" to MeasurementUnit.KG,
        "кілограмів" to MeasurementUnit.KG,
        "ml" to MeasurementUnit.ML,
        "milliliter" to MeasurementUnit.ML,
        "milliliters" to MeasurementUnit.ML,
        "мл" to MeasurementUnit.ML,
        "мілілітр" to MeasurementUnit.ML,
        "мілілітри" to MeasurementUnit.ML,
        "мілілітрів" to MeasurementUnit.ML,
        "l" to MeasurementUnit.L,
        "liter" to MeasurementUnit.L,
        "liters" to MeasurementUnit.L,
        "litre" to MeasurementUnit.L,
        "litres" to MeasurementUnit.L,
        "л" to MeasurementUnit.L,
        "літр" to MeasurementUnit.L,
        "літра" to MeasurementUnit.L,
        "літри" to MeasurementUnit.L,
        "літрів" to MeasurementUnit.L,
        "tsp" to MeasurementUnit.TSP,
        "teaspoon" to MeasurementUnit.TSP,
        "teaspoons" to MeasurementUnit.TSP,
        "ч. л" to MeasurementUnit.TSP,
        "ч.л" to MeasurementUnit.TSP,
        "ч л" to MeasurementUnit.TSP,
        "tbsp" to MeasurementUnit.TBSP,
        "tablespoon" to MeasurementUnit.TBSP,
        "tablespoons" to MeasurementUnit.TBSP,
        "ст. л" to MeasurementUnit.TBSP,
        "ст.л" to MeasurementUnit.TBSP,
        "ст л" to MeasurementUnit.TBSP,
        "cup" to MeasurementUnit.CUP,
        "cups" to MeasurementUnit.CUP,
        "скл" to MeasurementUnit.CUP,
        "склянка" to MeasurementUnit.CUP,
        "склянки" to MeasurementUnit.CUP,
        "склянок" to MeasurementUnit.CUP,
        "pcs" to MeasurementUnit.PCS,
        "pc" to MeasurementUnit.PCS,
        "piece" to MeasurementUnit.PCS,
        "pieces" to MeasurementUnit.PCS,
        "шт" to MeasurementUnit.PCS,
        "штука" to MeasurementUnit.PCS,
        "штуки" to MeasurementUnit.PCS,
        "штук" to MeasurementUnit.PCS,
        "pinch" to MeasurementUnit.PINCH,
        "pinches" to MeasurementUnit.PINCH,
        "щіпка" to MeasurementUnit.PINCH,
        "щіпки" to MeasurementUnit.PINCH,
        "щіпок" to MeasurementUnit.PINCH,
        "дрібка" to MeasurementUnit.PINCH,
        "дрібки" to MeasurementUnit.PINCH,
        "дрібок" to MeasurementUnit.PINCH,
    )

    /**
     * Resolves a raw unit token (including snake_case / UPPERCASE internal identifiers like
     * `to_taste`, `TO_TASTE`, `as_needed`, `PCS`, `TBSP`, etc.) into a canonical [MeasurementUnit],
     * or returns null if the token is genuinely a free-form custom unit (e.g. "зубчик", "пучок").
     */
    fun resolveUnitToken(rawToken: String?): MeasurementUnit? {
        val normalized = normalizeRawToken(rawToken)
        if (normalized.isEmpty()) return null
        return canonicalTokenMap[normalized]
    }

    fun isToTasteToken(rawToken: String?): Boolean {
        val normalized = normalizeRawToken(rawToken)
        return normalized in toTasteTokens
    }

    /**
     * Resolves the effective [MeasurementUnit] and cleaned `customUnit` for display/formatting,
     * guaranteeing that a raw token stored in [customUnit] (e.g. `"to_taste"`) is always promoted
     * to its canonical [MeasurementUnit].
     */
    fun resolveEffectiveUnit(
        unit: MeasurementUnit?,
        customUnit: String?,
    ): Pair<MeasurementUnit?, String?> {
        if (unit == MeasurementUnit.TO_TASTE) {
            return MeasurementUnit.TO_TASTE to null
        }
        if (unit == null || unit == MeasurementUnit.CUSTOM) {
            val resolved = resolveUnitToken(customUnit)
            if (resolved != null) {
                return resolved to null
            }
            val cleanCustom = customUnit?.trim()?.takeIf { it.isNotEmpty() }
            return (if (cleanCustom != null) MeasurementUnit.CUSTOM else null) to cleanCustom
        }
        return unit to null
    }

    /**
     * Sanitizes an [Ingredient] so raw `to_taste` or other internal unit tokens in `unit`,
     * `customUnit`, `note`, or trailing `name` are normalized into [MeasurementUnit.TO_TASTE]
     * or the appropriate canonical [MeasurementUnit].
     */
    fun sanitizeIngredient(ingredient: Ingredient): Ingredient {
        var name = ingredient.name.trim()
        var amount = ingredient.amount
        var amountMax = ingredient.amountMax
        var (unit, customUnit) = resolveEffectiveUnit(ingredient.unit, ingredient.customUnit)
        var note = ingredient.note?.trim()?.takeIf { it.isNotEmpty() }

        if (note != null && isToTasteToken(note)) {
            if (unit == null && amount == null) {
                unit = MeasurementUnit.TO_TASTE
            }
            note = null
        }

        if (trailingToTasteRegex.containsMatchIn(name)) {
            name = trailingToTasteRegex.replace(name, "").trim()
            if (unit == null && amount == null) {
                unit = MeasurementUnit.TO_TASTE
            }
        }

        if (unit == MeasurementUnit.TO_TASTE) {
            amount = null
            amountMax = null
            customUnit = null
        }

        val capitalizedName = SmartUnitSuggestionPolicy.capitalizeFirst(name)

        return ingredient.copy(
            name = capitalizedName,
            normalizedName = ingredient.normalizedName.ifBlank {
                IngredientParser.normalizeIngredientName(capitalizedName)
            },
            amount = amount,
            amountMax = amountMax,
            unit = unit,
            customUnit = customUnit,
            note = note,
        )
    }

    private fun normalizeRawToken(rawToken: String?): String {
        val trimmed = rawToken?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        return separatorCollapseRegex
            .replace(trimmed.lowercase(Locale.ROOT).trim('(', ')'), " ")
            .trim()
            .trimEnd('.', ',', ';', ':')
            .trim()
    }
}
