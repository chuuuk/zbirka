package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import java.util.Locale

/**
 * Parses raw ingredient lines (including Ukrainian/English JSON-LD strings, fractions,
 * ranges, units, and preparation notes) into structured [Ingredient] values and normalizes
 * ingredient names for reliable deduplication.
 */
object IngredientParser : DomainPolicy {

    private val unicodeFractions = mapOf(
        '¼' to 0.25,
        '½' to 0.5,
        '¾' to 0.75,
        '⅓' to (1.0 / 3.0),
        '⅔' to (2.0 / 3.0),
        '⅛' to 0.125,
        '⅜' to 0.375,
        '⅝' to 0.625,
        '⅞' to 0.875,
    )

    private val parentheticalNoteRegex = Regex("\\(([^)]+)\\)")
    private val whitespaceRegex = Regex("\\s+")
    private val trailingDashSeparatorRegex = Regex("^(.+?)\\s*[–—:-]\\s+(.+)$")

    private val numberAtom = "(?:\\d+\\s+\\d+/\\d+|\\d+\\s*[¼½¾⅓⅔⅛⅜⅝⅞]|\\d+/\\d+|[¼½¾⅓⅔⅛⅜⅝⅞]|\\d+(?:[.,]\\d+)?)"
    private val leadingQuantityRegex = Regex("^($numberAtom)(?:\\s*[–—-]\\s*($numberAtom))?(?:\\s+(.*))?$")

    private val multiWordUnitAliases: List<Pair<String, MeasurementUnit>> = listOf(
        "за смаком" to MeasurementUnit.TO_TASTE,
        "до смаку" to MeasurementUnit.TO_TASTE,
        "to taste" to MeasurementUnit.TO_TASTE,
        "to_taste" to MeasurementUnit.TO_TASTE,
        "to-taste" to MeasurementUnit.TO_TASTE,
        "as needed" to MeasurementUnit.TO_TASTE,
        "as_needed" to MeasurementUnit.TO_TASTE,
        "by taste" to MeasurementUnit.TO_TASTE,
        "by_taste" to MeasurementUnit.TO_TASTE,
        "for taste" to MeasurementUnit.TO_TASTE,
        "for_taste" to MeasurementUnit.TO_TASTE,
        "ст. ложки" to MeasurementUnit.TBSP,
        "ст. ложка" to MeasurementUnit.TBSP,
        "ст. ложок" to MeasurementUnit.TBSP,
        "ст. л." to MeasurementUnit.TBSP,
        "ст. л" to MeasurementUnit.TBSP,
        "ст л" to MeasurementUnit.TBSP,
        "столова ложка" to MeasurementUnit.TBSP,
        "столові ложки" to MeasurementUnit.TBSP,
        "столових ложок" to MeasurementUnit.TBSP,
        "ч. ложки" to MeasurementUnit.TSP,
        "ч. ложка" to MeasurementUnit.TSP,
        "ч. ложок" to MeasurementUnit.TSP,
        "ч. л." to MeasurementUnit.TSP,
        "ч. л" to MeasurementUnit.TSP,
        "ч л" to MeasurementUnit.TSP,
        "чайна ложка" to MeasurementUnit.TSP,
        "чайні ложки" to MeasurementUnit.TSP,
        "чайних ложок" to MeasurementUnit.TSP,
    ).sortedByDescending { it.first.length }

    private val singleWordUnitAliases: Map<String, MeasurementUnit> = mapOf(
        "г" to MeasurementUnit.G,
        "гр" to MeasurementUnit.G,
        "грам" to MeasurementUnit.G,
        "грама" to MeasurementUnit.G,
        "грами" to MeasurementUnit.G,
        "грамів" to MeasurementUnit.G,
        "g" to MeasurementUnit.G,
        "gr" to MeasurementUnit.G,
        "gram" to MeasurementUnit.G,
        "grams" to MeasurementUnit.G,
        "кг" to MeasurementUnit.KG,
        "кілограм" to MeasurementUnit.KG,
        "кілограми" to MeasurementUnit.KG,
        "кілограмів" to MeasurementUnit.KG,
        "kg" to MeasurementUnit.KG,
        "kilogram" to MeasurementUnit.KG,
        "kilograms" to MeasurementUnit.KG,
        "мл" to MeasurementUnit.ML,
        "мілілітр" to MeasurementUnit.ML,
        "мілілітри" to MeasurementUnit.ML,
        "мілілітрів" to MeasurementUnit.ML,
        "ml" to MeasurementUnit.ML,
        "milliliter" to MeasurementUnit.ML,
        "milliliters" to MeasurementUnit.ML,
        "л" to MeasurementUnit.L,
        "літр" to MeasurementUnit.L,
        "літра" to MeasurementUnit.L,
        "літри" to MeasurementUnit.L,
        "літрів" to MeasurementUnit.L,
        "l" to MeasurementUnit.L,
        "liter" to MeasurementUnit.L,
        "liters" to MeasurementUnit.L,
        "litre" to MeasurementUnit.L,
        "litres" to MeasurementUnit.L,
        "ч.л" to MeasurementUnit.TSP,
        "tsp" to MeasurementUnit.TSP,
        "teaspoon" to MeasurementUnit.TSP,
        "teaspoons" to MeasurementUnit.TSP,
        "ст.л" to MeasurementUnit.TBSP,
        "tbsp" to MeasurementUnit.TBSP,
        "tablespoon" to MeasurementUnit.TBSP,
        "tablespoons" to MeasurementUnit.TBSP,
        "скл" to MeasurementUnit.CUP,
        "склянка" to MeasurementUnit.CUP,
        "склянки" to MeasurementUnit.CUP,
        "склянок" to MeasurementUnit.CUP,
        "стакан" to MeasurementUnit.CUP,
        "стакани" to MeasurementUnit.CUP,
        "cup" to MeasurementUnit.CUP,
        "cups" to MeasurementUnit.CUP,
        "шт" to MeasurementUnit.PCS,
        "штука" to MeasurementUnit.PCS,
        "штуки" to MeasurementUnit.PCS,
        "штук" to MeasurementUnit.PCS,
        "pc" to MeasurementUnit.PCS,
        "pcs" to MeasurementUnit.PCS,
        "piece" to MeasurementUnit.PCS,
        "pieces" to MeasurementUnit.PCS,
        "щіпка" to MeasurementUnit.PINCH,
        "щіпки" to MeasurementUnit.PINCH,
        "щіпок" to MeasurementUnit.PINCH,
        "дрібка" to MeasurementUnit.PINCH,
        "дрібки" to MeasurementUnit.PINCH,
        "дрібок" to MeasurementUnit.PINCH,
        "pinch" to MeasurementUnit.PINCH,
        "pinches" to MeasurementUnit.PINCH,
    )

    private val customUnitKeywords: Set<String> = setOf(
        "зубчик", "зубчики", "зубчиків", "зуб", "зубці",
        "пакетик", "пакетики", "пакетиків", "пачка", "пачки",
        "пучок", "пучки", "пучків", "гілочка", "гілочки",
        "банка", "банки", "банок", "листок", "листки", "листків", "листя",
        "clove", "cloves", "bunch", "bunches", "can", "cans", "pack", "packs",
        "slice", "slices", "sprig", "sprigs", "head", "heads",
    )

    private val singularizationMap: Map<String, String> by lazy {
        rawSingularizationMap.entries.associate { (plural, singular) ->
            UkrainianSearchNormalizer.normalize(plural) to UkrainianSearchNormalizer.normalize(singular)
        }
    }

    private val rawSingularizationMap: Map<String, String> = mapOf(
        // Ukrainian common culinary plurals / genitives
        "яйця" to "яйце",
        "яєць" to "яйце",
        "яблука" to "яблуко",
        "яблук" to "яблуко",
        "помідори" to "помідор",
        "помідорів" to "помідор",
        "томати" to "томат",
        "томатів" to "томат",
        "огірки" to "огірок",
        "огірків" to "огірок",
        "лимони" to "лимон",
        "лимонів" to "лимон",
        "зубчики" to "зубчик",
        "зубчиків" to "зубчик",
        "цибулини" to "цибулина",
        "цибулин" to "цибулина",
        "морквини" to "морквина",
        "морквин" to "морквина",
        "картоплини" to "картоплина",
        "картоплин" to "картоплина",
        "ягоди" to "ягода",
        "ягід" to "ягода",
        // English irregular/common culinary plurals
        "tomatoes" to "tomato",
        "potatoes" to "potato",
        "berries" to "berry",
        "cherries" to "cherry",
        "leaves" to "leaf",
        "cloves" to "clove",
        "eggs" to "egg",
        "apples" to "apple",
        "onions" to "onion",
        "carrots" to "carrot",
        "lemons" to "lemon",
        "mushrooms" to "mushroom",
    )

    data class ParsedQuantity(
        val amount: Double? = null,
        val amountMax: Double? = null,
        val unit: MeasurementUnit? = null,
        val customUnit: String? = null,
    )

    /**
     * Parses a standalone quantity/unit string (e.g. "200 г", "1шт", "1.5ст.л.", "для смаження", "за смаком")
     * WITHOUT touching or re-parsing the ingredient name — preventing space-deletion merging bugs.
     */
    fun parseQuantityOnly(rawQty: String): ParsedQuantity {
        val clean = rawQty.trim()
        if (clean.isEmpty()) return ParsedQuantity()
        val lower = clean.lowercase()
        if (UnitTokenNormalizer.isToTasteToken(lower)) {
            return ParsedQuantity(unit = MeasurementUnit.TO_TASTE)
        }
        if (lower == "для смаження" || lower == "for frying" ||
            lower == "для змащування" || lower == "for greasing" ||
            lower == "за потребою" || lower == "as needed"
        ) {
            return ParsedQuantity(unit = MeasurementUnit.CUSTOM, customUnit = clean)
        }
        // Match leading mixed Unicode/ASCII fraction, standalone Unicode/ASCII fraction, or decimal number
        // Examples: "1 ½ ст. л.", "½ ч. л.", "1 1/2 ст. л.", "1/2 склянки", "1шт", "200г", "1,5 ст. л."
        val unicodeFractions = mapOf(
            '½' to 0.5,
            '¼' to 0.25,
            '¾' to 0.75,
            '⅓' to (1.0 / 3.0),
            '⅔' to (2.0 / 3.0),
            '⅛' to 0.125,
            '⅜' to 0.375,
            '⅝' to 0.625,
            '⅞' to 0.875,
        )
        val mixedUnicodeRegex = Regex("^(\\d+)\\s*([½¼¾⅓⅔⅛⅜⅝⅞])\\s*(.*)$")
        val singleUnicodeRegex = Regex("^([½¼¾⅓⅔⅛⅜⅝⅞])\\s*(.*)$")
        val mixedAsciiFractionRegex = Regex("^(\\d+)\\s+(\\d+)\\s*/\\s*(\\d+)\\s*(.*)$")
        val singleAsciiFractionRegex = Regex("^(\\d+)\\s*/\\s*(\\d+)\\s*(.*)$")

        var parsedAmount: Double? = null
        var parsedAmountMax: Double? = null
        var unitPart = ""

        val mixedUni = mixedUnicodeRegex.find(clean)
        val singleUni = if (mixedUni == null) singleUnicodeRegex.find(clean) else null
        val mixedAscii = if (mixedUni == null && singleUni == null) mixedAsciiFractionRegex.find(clean) else null
        val singleAscii = if (mixedUni == null && singleUni == null && mixedAscii == null) singleAsciiFractionRegex.find(clean) else null

        when {
            mixedUni != null -> {
                val whole = mixedUni.groupValues[1].toDoubleOrNull() ?: 0.0
                val frac = unicodeFractions[mixedUni.groupValues[2].first()] ?: 0.0
                parsedAmount = whole + frac
                unitPart = mixedUni.groupValues[3].trim()
            }
            singleUni != null -> {
                parsedAmount = unicodeFractions[singleUni.groupValues[1].first()]
                unitPart = singleUni.groupValues[2].trim()
            }
            mixedAscii != null -> {
                val whole = mixedAscii.groupValues[1].toDoubleOrNull() ?: 0.0
                val num = mixedAscii.groupValues[2].toDoubleOrNull() ?: 0.0
                val den = mixedAscii.groupValues[3].toDoubleOrNull()?.takeIf { it > 0.0 }
                if (den != null) {
                    parsedAmount = whole + (num / den)
                    unitPart = mixedAscii.groupValues[4].trim()
                }
            }
            singleAscii != null -> {
                val num = singleAscii.groupValues[1].toDoubleOrNull() ?: 0.0
                val den = singleAscii.groupValues[2].toDoubleOrNull()?.takeIf { it > 0.0 }
                if (den != null) {
                    parsedAmount = num / den
                    unitPart = singleAscii.groupValues[3].trim()
                }
            }
            else -> {
                val compactRegex = Regex("^(\\d+(?:[.,]\\d+)?)(?:\\s*[–—-]\\s*(\\d+(?:[.,]\\d+)?))?\\s*(.*)$")
                val match = compactRegex.find(clean)
                if (match != null) {
                    parsedAmount = match.groupValues[1].replace(',', '.').toDoubleOrNull()
                    parsedAmountMax = match.groupValues[2].takeIf { it.isNotBlank() }?.replace(',', '.')?.toDoubleOrNull()
                    unitPart = match.groupValues[3].trim()
                }
            }
        }

        if (parsedAmount != null) {
            if (unitPart.isEmpty()) {
                return ParsedQuantity(amount = parsedAmount, amountMax = parsedAmountMax)
            }
            val canonical = UnitTokenNormalizer.resolveUnitToken(unitPart)
            return if (canonical != null) {
                ParsedQuantity(amount = parsedAmount, amountMax = parsedAmountMax, unit = canonical)
            } else {
                ParsedQuantity(amount = parsedAmount, amountMax = parsedAmountMax, unit = MeasurementUnit.CUSTOM, customUnit = unitPart)
            }
        }
        val canonicalUnitOnly = UnitTokenNormalizer.resolveUnitToken(clean)
        return if (canonicalUnitOnly != null) {
            ParsedQuantity(unit = canonicalUnitOnly)
        } else {
            ParsedQuantity(unit = MeasurementUnit.CUSTOM, customUnit = clean)
        }
    }

    fun parse(rawLine: String, id: String = ""): Ingredient {
        val original = rawLine.trim()
        if (original.isEmpty()) {
            return Ingredient(id = id, name = "", normalizedName = "", originalRaw = rawLine)
        }

        val notes = mutableListOf<String>()
        var working = parentheticalNoteRegex.replace(original) { match ->
            val extracted = match.groupValues[1].trim()
            if (extracted.isNotEmpty()) notes += extracted
            " "
        }
        working = whitespaceRegex.replace(working, " ").trim()

        // Case 1: "Name – 2,5 ст. ложки" or "Сіль — за смаком" (common in Ukrainian & JSON-LD)
        val dashMatch = trailingDashSeparatorRegex.matchEntire(working)
        if (dashMatch != null) {
            val leftPart = dashMatch.groupValues[1].trim()
            val rightPart = dashMatch.groupValues[2].trim()
            val rightParsed = parseQuantityAndUnit(rightPart)
            if (rightParsed.hasQuantityOrUnit) {
                val (cleanName, trailingNote) = splitTrailingNote(leftPart)
                if (trailingNote != null) notes += trailingNote
                if (rightParsed.remainder.isNotBlank()) notes += rightParsed.remainder
                return buildIngredient(
                    id = id,
                    name = cleanName,
                    amount = rightParsed.amount,
                    amountMax = rightParsed.amountMax,
                    unit = rightParsed.unit,
                    customUnit = rightParsed.customUnit,
                    notes = notes,
                    originalRaw = original,
                )
            }
        }

        // Case 2: Leading quantity "1/2 cup flour, sifted" or "400 г сир кисломолочний"
        val leadingParsed = parseQuantityAndUnit(working)
        if (leadingParsed.hasQuantityOrUnit && leadingParsed.remainder.isNotBlank()) {
            val (cleanName, trailingNote) = splitTrailingNote(leadingParsed.remainder)
            if (trailingNote != null) notes += trailingNote
            return buildIngredient(
                id = id,
                name = cleanName,
                amount = leadingParsed.amount,
                amountMax = leadingParsed.amountMax,
                unit = leadingParsed.unit,
                customUnit = leadingParsed.customUnit,
                notes = notes,
                originalRaw = original,
            )
        }

        // Case 3: Trailing "to taste" / "за смаком" after comma or space without dash
        val lowerWorking = working.lowercase(Locale.ROOT)
        for ((phrase, unit) in multiWordUnitAliases) {
            if (unit == MeasurementUnit.TO_TASTE && lowerWorking.endsWith(phrase)) {
                val before = working.dropLast(phrase.length).trim().trimEnd(',', '–', '—', '-', ':').trim()
                if (before.isNotEmpty()) {
                    return buildIngredient(
                        id = id,
                        name = before,
                        amount = null,
                        amountMax = null,
                        unit = MeasurementUnit.TO_TASTE,
                        customUnit = null,
                        notes = notes,
                        originalRaw = original,
                    )
                }
            }
        }

        // Fallback: treat entire line as name with optional trailing comma note
        val (cleanName, trailingNote) = splitTrailingNote(working)
        if (trailingNote != null) notes += trailingNote
        return buildIngredient(
            id = id,
            name = cleanName,
            amount = null,
            amountMax = null,
            unit = null,
            customUnit = null,
            notes = notes,
            originalRaw = original,
        )
    }

    fun normalizeIngredientName(rawName: String): String {
        val base = UkrainianSearchNormalizer.normalize(rawName)
        if (base.isEmpty()) return ""
        return base.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { token -> singularizeToken(token) }
    }

    private fun singularizeToken(token: String): String {
        singularizationMap[token]?.let { return it }
        if (token.length > 4 && token.endsWith("ies")) {
            return token.dropLast(3) + "y"
        }
        if (token.length > 3 && token.endsWith("s") && !token.endsWith("ss") && token.all { it in 'a'..'z' }) {
            return token.dropLast(1)
        }
        return token
    }

    private data class QuantityUnitParse(
        val amount: Double? = null,
        val amountMax: Double? = null,
        val unit: MeasurementUnit? = null,
        val customUnit: String? = null,
        val remainder: String = "",
    ) {
        val hasQuantityOrUnit: Boolean
            get() = amount != null || unit != null || customUnit != null
    }

    private fun parseQuantityAndUnit(text: String): QuantityUnitParse {
        val trimmed = text.trim()
        val lower = trimmed.lowercase(Locale.ROOT)

        // Check standalone "to taste" / "за смаком"
        for ((phrase, unit) in multiWordUnitAliases) {
            if (unit == MeasurementUnit.TO_TASTE && (lower == phrase || lower.startsWith("$phrase "))) {
                val remainder = trimmed.drop(phrase.length).trim().trimStart(',', ';').trim()
                return QuantityUnitParse(unit = MeasurementUnit.TO_TASTE, remainder = remainder)
            }
        }

        val match = leadingQuantityRegex.matchEntire(trimmed) ?: return QuantityUnitParse(remainder = trimmed)
        val minVal = parseNumberToken(match.groupValues[1]) ?: return QuantityUnitParse(remainder = trimmed)
        val maxVal = match.groupValues[2].takeIf { it.isNotBlank() }?.let { parseNumberToken(it) }
        val afterNumber = match.groupValues[3].trim()

        if (afterNumber.isEmpty()) {
            return QuantityUnitParse(amount = minVal, amountMax = maxVal)
        }

        val afterLower = afterNumber.lowercase(Locale.ROOT)

        // Check multi-word unit prefixes first (e.g., "ст. ложки", "ч. л.")
        for ((phrase, unit) in multiWordUnitAliases) {
            if (afterLower == phrase || afterLower.startsWith("$phrase ") || afterLower.startsWith("$phrase,")) {
                val remainder = afterNumber.drop(phrase.length).trim().trimStart('.', ',', ';').trim()
                return QuantityUnitParse(
                    amount = minVal,
                    amountMax = maxVal,
                    unit = unit,
                    remainder = remainder,
                )
            }
        }

        // Check single-word unit token
        val firstSpaceIdx = afterNumber.indexOf(' ')
        val rawFirstToken = if (firstSpaceIdx == -1) afterNumber else afterNumber.substring(0, firstSpaceIdx)
        val cleanFirstToken = rawFirstToken.trimEnd('.', ',', ';').lowercase(Locale.ROOT)
        val restAfterFirst = if (firstSpaceIdx == -1) "" else afterNumber.substring(firstSpaceIdx + 1).trim()

        singleWordUnitAliases[cleanFirstToken]?.let { matchedUnit ->
            return QuantityUnitParse(
                amount = minVal,
                amountMax = maxVal,
                unit = matchedUnit,
                remainder = restAfterFirst,
            )
        }

        if (cleanFirstToken in customUnitKeywords) {
            return QuantityUnitParse(
                amount = minVal,
                amountMax = maxVal,
                unit = MeasurementUnit.CUSTOM,
                customUnit = rawFirstToken.trimEnd(',', ';'),
                remainder = restAfterFirst,
            )
        }

        // Number without explicit unit (e.g. "2 eggs" or "3 яблука")
        return QuantityUnitParse(
            amount = minVal,
            amountMax = maxVal,
            unit = MeasurementUnit.PCS,
            remainder = afterNumber,
        )
    }

    internal fun parseNumberToken(token: String): Double? {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return null

        // Single Unicode fraction: "½"
        if (trimmed.length == 1 && trimmed[0] in unicodeFractions) {
            return unicodeFractions[trimmed[0]]
        }

        // Mixed Unicode fraction: "1 ½" or "1½"
        val lastChar = trimmed.last()
        if (lastChar in unicodeFractions) {
            val wholePart = trimmed.dropLast(1).trim().toDoubleOrNull() ?: return null
            return wholePart + unicodeFractions.getValue(lastChar)
        }

        // Mixed ASCII fraction: "1 1/2"
        val spaceParts = trimmed.split(whitespaceRegex)
        if (spaceParts.size == 2 && '/' in spaceParts[1]) {
            val whole = spaceParts[0].toDoubleOrNull() ?: return null
            val frac = parseAsciiFraction(spaceParts[1]) ?: return null
            return whole + frac
        }

        // Simple ASCII fraction: "1/2"
        if ('/' in trimmed) {
            return parseAsciiFraction(trimmed)
        }

        // Decimal with dot or comma: "2,5" or "2.5"
        return trimmed.replace(',', '.').toDoubleOrNull()
    }

    private fun parseAsciiFraction(raw: String): Double? {
        val parts = raw.split('/')
        if (parts.size != 2) return null
        val num = parts[0].trim().toDoubleOrNull() ?: return null
        val den = parts[1].trim().toDoubleOrNull() ?: return null
        if (den == 0.0) return null
        return num / den
    }

    private fun splitTrailingNote(text: String): Pair<String, String?> {
        val commaIdx = text.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= text.lastIndex) return text.trim() to null
        val namePart = text.substring(0, commaIdx).trim()
        val notePart = text.substring(commaIdx + 1).trim()
        return if (notePart.isNotEmpty()) namePart to notePart else namePart to null
    }

    private fun buildIngredient(
        id: String,
        name: String,
        amount: Double?,
        amountMax: Double?,
        unit: MeasurementUnit?,
        customUnit: String?,
        notes: List<String>,
        originalRaw: String,
    ): Ingredient {
        val cleanName = whitespaceRegex.replace(name.trim(), " ")
        return Ingredient(
            id = id,
            name = cleanName,
            normalizedName = normalizeIngredientName(cleanName),
            amount = amount,
            amountMax = amountMax,
            unit = unit,
            customUnit = customUnit,
            note = notes.filter { it.isNotBlank() }.joinToString("; ").ifBlank { null },
            originalRaw = originalRaw,
        )
    }
}
