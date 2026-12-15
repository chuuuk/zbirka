package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit

/**
 * Pure Kotlin policy for:
 * 1) Hybrid unit chip suggestions (AI-provided `suggestedUnits` -> instant local keyword classifier -> fallback).
 * 2) Ingredient deduplication (merging identical ingredients across parser and Cook Mode).
 * 3) Unified first-letter capitalization helper.
 * Zero Android/Compose imports.
 */
object SmartUnitSuggestionPolicy : DomainPolicy {

    private val fryingOilAndFatKeywords = listOf(
        "олі", "соняшников", "оливков", "вершкове масло", "масло", "смалец", "топлене масло",
        "oil", "butter", "ghee", "lard",
    )

    private val cannedAndPackagedKeywords = listOf(
        "горош", "кукурудз", "ікр", "шпрот", "томатна паст", "томатну паст", "консерв",
        "оливк", "маслин", "тунец", "тунц", "квасол", "фасол", "сардин", "згущен",
        "canned", "peas", "corn", "caviar", "sprats", "tomato paste", "olives", "tuna",
    )

    private val liquidKeywords = listOf(
        "молок", "вод", "соус", "сік", "сок", "бульйон", "оцет", "вершк",
        "кефір", "йогурт", "вин", "сироп", "конья", "ром", "пив", "квас", "узвар",
        "milk", "water", "sauce", "juice", "broth", "stock", "vinegar", "cream", "wine",
    )

    fun isFryingOilOrFat(ingredientName: String): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(ingredientName)
        if (norm.isEmpty()) return false
        return fryingOilAndFatKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }
    }

    private val spiceAndHerbKeywords = listOf(
        "сіль", "сол", "перец", "перц", "паприк", "шафран", "кориц", "кріп", "кроп",
        "петруш", "зелен", "базилік", "орегано", "тим'ян", "чебрец", "розмарин",
        "куркум", "імбир", "ваніл", "мускат", "гвоздик", "лавро", "коріандр", "кмин",
        "м'ят", "м’ят", "кінз", "спеці", "приправ",
        "salt", "pepper", "paprika", "saffron", "cinnamon", "dill", "parsley", "herb", "basil", "oregano", "spice",
    )

    private val countableKeywords = listOf(
        "яйц", "яєц", "цибул", "часник", "яблук", "банан", "лимон", "лайм", "апельсин",
        "помідор", "томат", "огірок", "огірк", "моркв", "картопл", "авокад", "булоч",
        "перець болгар", "баклажан", "кабач", "груш", "персик", "слив", "буряк",
        "egg", "onion", "garlic", "apple", "banana", "lemon", "lime", "tomato", "cucumber", "carrot", "potato",
    )

    private val powderyAndThickKeywords = listOf(
        "крохмал", "борошн", "мук", "цукор", "цукр", "какао", "пудр", "розпушувач",
        "мед", "сметан", "майонез", "гірчиц", "згущен", "сод", "ванільн",
        "starch", "flour", "sugar", "cocoa", "powder", "honey", "sour cream", "mayo", "mustard",
    )

    private val dryWeightedKeywords = listOf(
        "круп", "рис", "греч", "вівсян", "манк", "пшон",
        "м'яс", "м’яс", "філе", "курк", "куряч", "свинин", "яловичин", "телятин", "фарш",
        "сир", "творог", "овоч", "масл", "макарон", "паст", "спагет", "шоколад", "горіх",
        "дріждж", "сухар", "хліб", "риб", "лосос", "кревет",
        "grain", "rice", "meat", "fillet", "chicken", "beef", "pork", "cheese", "butter", "pasta",
    )

    fun capitalizeFirst(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }

    /**
     * Deterministic normalizer translating English or raw AI unit tokens into clean Ukrainian units.
     * Preserves already-Ukrainian units cleanly.
     */
    fun normalizeUnitToUkrainian(rawUnit: String): String {
        val trimmed = rawUnit.trim()
        if (trimmed.isEmpty()) return ""
        val key = trimmed.lowercase().replace(Regex("\\s+"), " ").trimEnd('.')
        return when (key) {
            "g", "gr", "gram", "grams", "гр", "грам", "грами", "грамів" -> "г"
            "kg", "kilogram", "kilograms", "кілограм", "кілограми" -> "кг"
            "ml", "milliliter", "milliliters", "millilitre", "millilitres", "мілілітр", "мілілітри" -> "мл"
            "l", "liter", "liters", "litre", "litres", "літр", "літри" -> "л"
            "tsp", "teaspoon", "teaspoons", "ч.л", "ч л", "ч. л" -> "ч. л."
            "tbsp", "tablespoon", "tablespoons", "tbs", "ст.л", "ст л", "ст. л" -> "ст. л."
            "pinch", "pinches", "dash", "щіпка", "дрібка" -> "дрібка"
            "to_taste", "to taste", "as needed", "as_needed", "optional", "за смаком" -> "за смаком"
            "pcs", "pc", "piece", "pieces", "unit", "units", "item", "items", "шт", "штука", "штуки" -> "шт"
            "clove", "cloves", "зубчик", "зубчики", "зуб" -> "зубчик"
            "bunch", "bunches", "sprig", "sprigs", "пучок", "пучки" -> "пучок"
            "cup", "cups", "glass", "склянка", "склянки" -> "склянка"
            "slice", "slices", "скибочка", "скибка" -> "скибочка"
            "pack", "packs", "package", "pkg", "уп", "упаковка", "пачка" -> "уп"
            "can", "cans", "jar", "jars", "tin", "банка", "банки" -> "банка"
            "portion", "portions", "serving", "servings", "порція", "порції" -> "порція"
            else -> trimmed
        }
    }

    /**
     * Hybrid unit suggestion strategy:
     * 1. Prefer non-empty AI-provided `suggestedUnits` (normalized to Ukrainian when [isUkrainian], trimmed, deduplicated).
     * 2. Otherwise classify the ingredient name locally without network calls.
     */
    fun suggestUnitsForIngredient(
        ingredientName: String,
        aiSuggestedUnits: List<String> = emptyList(),
        isUkrainian: Boolean = true,
    ): List<String> {
        val norm = UkrainianSearchNormalizer.normalize(ingredientName)
        val isPowderyOrThick = norm.isNotEmpty() &&
            powderyAndThickKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }
        val cleanedAi = aiSuggestedUnits
            .map { raw -> if (isUkrainian) normalizeUnitToUkrainian(raw) else raw.trim() }
            .filter { unit ->
                unit.isNotEmpty() && (!isPowderyOrThick || (unit != "шт" && unit != "pcs" && unit != "зубчик" && unit != "clove"))
            }
            .distinctBy { UkrainianSearchNormalizer.normalize(it) }
            .take(5)
        if (cleanedAi.isNotEmpty()) return cleanedAi

        if (norm.isNotEmpty()) {
            if (isFryingOilOrFat(ingredientName)) {
                return if (isUkrainian) {
                    listOf("для смаження", "для змащування", "ст. л.", "ч. л.", "мл", "г")
                } else {
                    listOf("for frying", "for greasing", "tbsp", "tsp", "ml", "g")
                }
            }
            if (isPowderyOrThick) {
                return if (isUkrainian) listOf("г", "ст. л.", "ч. л.", "кг") else listOf("g", "tbsp", "tsp", "kg")
            }
            if (cannedAndPackagedKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("банка", "уп", "г", "ст. л.") else listOf("jar", "pack", "g", "tbsp")
            }
            if (liquidKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("мл", "л", "ст. л.", "ч. л.") else listOf("ml", "l", "tbsp", "tsp")
            }
            if (spiceAndHerbKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("за смаком", "дрібка", "ч. л.", "г") else listOf("to taste", "pinch", "tsp", "g")
            }
            if (countableKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("шт", "зубчик", "г") else listOf("pcs", "clove", "g")
            }
            if (dryWeightedKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("г", "кг", "ст. л.", "ч. л.", "шт") else listOf("g", "kg", "tbsp", "tsp", "pcs")
            }
        }
        return if (isUkrainian) {
            listOf("г", "мл", "шт", "ст. л.", "ч. л.", "за смаком")
        } else {
            listOf("g", "ml", "pcs", "tbsp", "tsp", "to taste")
        }
    }

    /**
     * Merges duplicate identical ingredients by normalized name (summing numeric amounts when
     * units match, or preserving the richer quantity when one entry lacks an amount).
     */
    fun deduplicateIngredients(ingredients: List<Ingredient>): List<Ingredient> {
        if (ingredients.size <= 1) return ingredients
        val merged = LinkedHashMap<String, Ingredient>()
        for (raw in ingredients) {
            val item = UnitTokenNormalizer.sanitizeIngredient(raw)
            val key = item.normalizedName.ifBlank { IngredientParser.normalizeIngredientName(item.name) }
            if (key.isEmpty()) continue
            val existing = merged[key]
            if (existing == null) {
                merged[key] = item
            } else {
                val combined = when {
                    existing.unit == item.unit && existing.amount != null && item.amount != null -> {
                        existing.copy(
                            amount = existing.amount + item.amount,
                            amountMax = if (existing.amountMax != null || item.amountMax != null) {
                                (existing.amountMax ?: existing.amount) + (item.amountMax ?: item.amount)
                            } else {
                                null
                            },
                            suggestedUnits = (existing.suggestedUnits + item.suggestedUnits).distinct(),
                        )
                    }
                    existing.amount == null && item.amount != null -> {
                        item.copy(
                            id = existing.id,
                            suggestedUnits = (existing.suggestedUnits + item.suggestedUnits).distinct(),
                        )
                    }
                    existing.unit == null && item.unit == MeasurementUnit.TO_TASTE -> {
                        existing.copy(
                            unit = MeasurementUnit.TO_TASTE,
                            suggestedUnits = (existing.suggestedUnits + item.suggestedUnits).distinct(),
                        )
                    }
                    else -> existing.copy(
                        suggestedUnits = (existing.suggestedUnits + item.suggestedUnits).distinct(),
                    )
                }
                merged[key] = combined
            }
        }
        return merged.values.toList()
    }
}
