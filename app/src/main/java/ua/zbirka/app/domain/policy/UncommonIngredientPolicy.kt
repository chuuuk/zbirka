package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient

/**
 * Pure Kotlin policy identifying uncommon or specialty ingredients in a recipe
 * (capped at 2-3 per recipe to avoid visual clutter) and locating inline mentions
 * inside step instructions.
 */
object UncommonIngredientPolicy {

    data class InlineMatch(
        val start: Int,
        val end: Int,
        val ingredientName: String,
    )

    private val commonStapleStems = setOf(
        "вода", "water", "сіль", "salt", "цукор", "sugar", "перець", "pepper",
        "олія", "масло", "oil", "butter", "молоко", "milk", "яйц", "egg",
        "борошно", "flour", "цибул", "onion", "часник", "garlic", "картопл", "potato",
        "моркв", "carrot", "помідор", "томат", "tomato", "огірок", "cucumber",
        "курк", "куряч", "chicken", "свинин", "pork", "яловичин", "beef",
        "хліб", "bread", "рис", "rice", "макарон", "pasta", "сметан", "sour cream",
        "кефір", "сир", "cheese", "лимон", "lemon", "зелень", "кріп", "петруш",
        "капуст", "cabbage", "буряк", "beet", "яблук", "apple", "мед", "honey",
    )

    private val specialtyKeywords = listOf(
        // Niche sauces, pastes & condiments
        "місо", "miso", "вустер", "worcester", "тахіні", "tahini", "гочуджан", "gochujang",
        "шрірач", "sriracha", "понзу", "ponzu", "мірін", "mirin", "устричн", "oyster sauce",
        "рибний соус", "рибного соусу", "fish sauce", "наршараб", "narsharab", "ткемалі", "tkemali",
        "харіс", "harissa", "тамаринд", "tamarind", "кімчі", "kimchi", "хойсін", "hoisin",
        "теріякі", "teriyaki", "бальзаміч", "balsamic", "песто", "pesto", "чімічурі", "chimichurri",
        "соєвий соус", "рисовий оцет", "rice vinegar", "яблучний оцет", "діжонськ", "dijon",
        "анчоус", "anchov", "каперс", "caper", "табаско", "tabasco", "самбал", "sambal",
        // Specialty spices & herbs
        "шафран", "saffron", "кардамон", "cardamom", "бадьян", "star anise", "сумах", "sumac",
        "куркум", "turmeric", "зіра", "кумін", "cumin", "пажитник", "fenugreek", "асафетид", "asafoetida",
        "гарам масала", "garam masala", "копчена паприк", "smoked paprika", "лемонграс", "lemongrass",
        "естрагон", "tarragon", "шавлі", "sage", "чебрец", "тим'ян", "тим’ян", "thyme",
        "розмарин", "rosemary", "фенхел", "fennel", "мускатн", "nutmeg", "коріандр", "coriander",
        "гвоздик", "clove", "каєнськ", "cayenne", "чіпотле", "chipotle", "заатар", "za'atar",
        // Specialty vegetables, cheeses, grains, proteins & baking items
        "батат", "sweet potato", "артишок", "artichoke", "порей", "leek", "шалот", "shallot",
        "пак-чой", "bok choy", "дайкон", "daikon", "нут", "chickpea", "булгур", "bulgur",
        "кускус", "couscous", "кіноа", "quinoa", "полент", "polenta", "арборіо", "arborio",
        "маскарпоне", "mascarpone", "рікот", "ricotta", "страчател", "stracciatella",
        "бурат", "burrata", "халумі", "halloumi", "горгонзол", "gorgonzola", "пекоріно", "pecorino",
        "брі", "камамбер", "camembert", "прошут", "prosciutto", "панчет", "pancetta",
        "гуанчал", "guanciale", "чорізо", "chorizo", "рібай", "ribeye", "фланк", "flank",
        "оссобуко", "osso buco", "філе-міньйон", "tenderloin", "тофу", "tofu", "темпе", "tempeh",
        "кокосове молоко", "кокосового молока", "coconut milk", "гхі", "ghee",
        "мигдальне борошно", "almond flour", "тапіок", "tapioca", "агар", "agar",
        "філо", "phyllo", "катаїфі", "рісова локшин", "соба", "удон", "udon",
        "едамаме", "edamame", "шиїтаке", "shiitake", "лисичк", "chanterelle", "трюфел", "truffle",
    )

    fun normalizeKey(ingredientName: String, languageTag: String): String {
        val lang = if (languageTag.startsWith("uk", ignoreCase = true)) "uk" else "en"
        val clean = ingredientName.trim().lowercase().replace(Regex("\\s+"), " ")
        return "${lang}_$clean"
    }

    fun isUncommonIngredient(rawName: String): Boolean {
        val lower = rawName.trim().lowercase()
        if (lower.length < 3) return false
        val matchesSpecialty = specialtyKeywords.any { keyword -> lower.contains(keyword) }
        if (!matchesSpecialty) return false
        val isPureStaple = commonStapleStems.any { staple -> lower == staple }
        return !isPureStaple
    }

    fun selectHighlightableIngredients(
        ingredients: List<Ingredient>,
        maxCount: Int = 3,
    ): List<String> {
        if (ingredients.isEmpty() || maxCount <= 0) return emptyList()
        val seen = linkedSetOf<String>()
        val result = mutableListOf<String>()
        for (ingredient in ingredients) {
            val clean = ingredient.name.trim()
            if (clean.isEmpty()) continue
            val normalized = clean.lowercase()
            if (normalized in seen) continue
            if (isUncommonIngredient(clean)) {
                seen += normalized
                result += clean
                if (result.size >= maxCount) break
            }
        }
        return result
    }

    private val genericHeadNounStems = setOf(
        "соус", "sauce", "олі", "oil", "масл", "butter", "сир", "cheese",
        "перец", "перц", "pepper", "оцет", "оцт", "vinegar", "паст", "paste",
        "молок", "milk", "борошн", "flour", "крем", "cream", "порош", "powder",
        "сік", "сок", "juice", "зелен", "herb", "спеці", "spice",
    )

    fun findInlineMatches(
        stepText: String,
        highlightedNames: List<String>,
    ): List<InlineMatch> {
        if (stepText.isBlank() || highlightedNames.isEmpty()) return emptyList()
        val lowerStep = stepText.lowercase()
        val rawMatches = mutableListOf<InlineMatch>()

        // Strict longest-match-first: sort ingredients by word count descending, then character length descending
        val orderedNames = highlightedNames.sortedWith(
            compareByDescending<String> { it.trim().split(Regex("\\s+")).size }
                .thenByDescending { it.length },
        )

        for (ingredientName in orderedNames) {
            val words = ingredientName.trim().lowercase()
                .split(Regex("[\\s,()/-]+"))
                .map { it.trim() }
                .filter { it.length >= 3 }
            if (words.isEmpty()) continue

            if (words.size >= 2) {
                // Multi-word compound ingredient: match full inflected phrase first (e.g. "соєвого соусу")
                val phrasePattern = words.joinToString("[\\s-]+") { w ->
                    val stem = stemForInflection(w)
                    Regex.escape(stem) + "[\\p{L}'’-]*"
                }
                val regex = Regex("(?<!\\p{L})$phrasePattern(?!\\p{L})")
                regex.findAll(lowerStep).forEach { m ->
                    rawMatches += InlineMatch(
                        start = m.range.first,
                        end = m.range.last + 1,
                        ingredientName = ingredientName,
                    )
                }
            } else {
                // Single-word ingredient: never match generic head nouns
                val word = words.first()
                if (word.length < 4 || isGenericOrCommonStaple(word)) continue
                val stem = stemForInflection(word)
                if (stem.length < 4) continue
                val regex = Regex("(?<!\\p{L})${Regex.escape(stem)}[\\p{L}'’-]*(?!\\p{L})")
                regex.findAll(lowerStep).forEach { m ->
                    rawMatches += InlineMatch(
                        start = m.range.first,
                        end = m.range.last + 1,
                        ingredientName = ingredientName,
                    )
                }
            }
        }

        if (rawMatches.isEmpty()) return emptyList()
        val sorted = rawMatches.sortedWith(compareBy<InlineMatch> { it.start }.thenByDescending { it.end - it.start })
        val merged = mutableListOf<InlineMatch>()
        var lastEnd = -1
        for (match in sorted) {
            if (match.start >= lastEnd) {
                merged += match
                lastEnd = match.end
            }
        }
        return merged
    }

    private fun isGenericOrCommonStaple(word: String): Boolean =
        genericHeadNounStems.any { word.startsWith(it) } ||
            commonStapleStems.any { word.startsWith(it) }

    private fun stemForInflection(word: String): String = when {
        word.length >= 6 -> word.dropLast(2)
        word.length >= 5 -> word.dropLast(1)
        else -> word
    }
}
