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

    private val liquidKeywords = listOf(
        "молок", "вод", "олі", "соус", "сік", "сок", "бульйон", "оцет", "вершк",
        "кефір", "йогурт", "вин", "сироп", "конья", "ром", "пив", "квас", "узвар",
        "milk", "water", "oil", "sauce", "juice", "broth", "stock", "vinegar", "cream", "wine",
    )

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

    private val dryWeightedKeywords = listOf(
        "борошн", "мук", "цукор", "цукр", "круп", "рис", "греч", "вівсян", "манк", "пшон",
        "м'яс", "м’яс", "філе", "курк", "куряч", "свинин", "яловичин", "телятин", "фарш",
        "сир", "творог", "овоч", "масл", "макарон", "паст", "спагет", "шоколад", "горіх",
        "какао", "крохмал", "дріждж", "сухар", "хліб", "риб", "лосос", "кревет",
        "flour", "sugar", "grain", "rice", "meat", "fillet", "chicken", "beef", "pork", "cheese", "butter", "pasta",
    )

    fun capitalizeFirst(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }

    /**
     * Hybrid unit suggestion strategy:
     * 1. Prefer non-empty AI-provided `suggestedUnits` (trimmed, deduplicated).
     * 2. Otherwise classify the ingredient name locally without network calls.
     */
    fun suggestUnitsForIngredient(
        ingredientName: String,
        aiSuggestedUnits: List<String> = emptyList(),
        isUkrainian: Boolean = true,
    ): List<String> {
        val cleanedAi = aiSuggestedUnits
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { UkrainianSearchNormalizer.normalize(it) }
            .take(5)
        if (cleanedAi.isNotEmpty()) return cleanedAi

        val norm = UkrainianSearchNormalizer.normalize(ingredientName)
        if (norm.isNotEmpty()) {
            if (liquidKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("мл", "л", "ст. л.", "ч. л.") else listOf("ml", "l", "tbsp", "tsp")
            }
            if (spiceAndHerbKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("дрібка", "ч. л.", "пучок", "за смаком") else listOf("pinch", "tsp", "bunch", "to taste")
            }
            if (countableKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("шт", "зубчик", "г") else listOf("pcs", "clove", "g")
            }
            if (dryWeightedKeywords.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) {
                return if (isUkrainian) listOf("г", "кг", "ст. л.") else listOf("g", "kg", "tbsp")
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
