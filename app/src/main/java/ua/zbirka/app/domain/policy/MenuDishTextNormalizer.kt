package ua.zbirka.app.domain.policy

import kotlin.math.roundToInt

/**
 * Result of normalizing a raw menu dish entry (e.g. "Олів'є трошки", "Курка запеч", "Цезарь").
 */
data class NormalizedMenuDish(
    val title: String,
    val portionHint: String? = null,
    val portionMultiplier: Double = 1.0,
) {
    fun resolveServings(baseGuestCount: Int): Int? {
        if (portionMultiplier == 1.0) return null
        return (baseGuestCount.coerceAtLeast(1) * portionMultiplier).roundToInt().coerceAtLeast(1)
    }
}

/**
 * Pure Kotlin context-aware normalizer for Menu AI dish entries.
 * Strips natural volume/portion qualifiers into a structured portion hint + multiplier
 * and expands common Ukrainian/English culinary shorthand and typos without inventing new dishes.
 */
object MenuDishTextNormalizer : DomainPolicy {

    private data class QualifierRule(
        val regex: Regex,
        val hintLabel: String,
        val multiplier: Double,
    )

    private val qualifierRules = listOf(
        QualifierRule(
            regex = Regex("(?iu)(?:^|\\s|[-–—,(])(трошки|трішки|трохи|чуть-чуть|чуть|небагато|зовсім\\s+трохи|маленьк[уаої]\\s+порці[юї]|пів\\s*порції|на\\s+пробу)(?:$|\\s|[.,)!])"),
            hintLabel = "трошки",
            multiplier = 0.5,
        ),
        QualifierRule(
            regex = Regex("(?iu)(?:^|\\s|[-–—,(])(a\\s+little|small\\s+portion|half\\s+portion|light\\s+portion|just\\s+a\\s+bit)(?:$|\\s|[.,)!])"),
            hintLabel = "small portion",
            multiplier = 0.5,
        ),
        QualifierRule(
            regex = Regex("(?iu)(?:^|\\s|[-–—,(])(подвійн[уаої]\\s+порці[юї]|x2|2x|double\\s+portion)(?:$|\\s|[.,)!])"),
            hintLabel = "×2",
            multiplier = 2.0,
        ),
        QualifierRule(
            regex = Regex("(?iu)(?:^|\\s|[-–—,(])(багато|побільше|велику\\s+порці[юї]|велика\\s+порція|extra\\s+portion|large\\s+portion)(?:$|\\s|[.,)!])"),
            hintLabel = "більше",
            multiplier = 1.5,
        ),
    )

    private val exactTypoReplacements = mapOf(
        "цезарь" to "Цезар",
        "салат цезарь" to "Салат Цезар",
        "олівє" to "Олів'є",
        "оливье" to "Олів'є",
        "олівʼє" to "Олів'є",
        "оліве" to "Олів'є",
        "шуба" to "Оселедець під шубою",
        "грецький" to "Грецький салат",
        "шашлик" to "Шашлик",
        "тірамісу" to "Тірамісу",
        "тирамису" to "Тірамісу",
    )

    private val wordTypoReplacements = listOf(
        Regex("(?iu)(?<![\\p{L}\\p{N}])цезарь(?![\\p{L}\\p{N}])") to "Цезар",
        Regex("(?iu)(?<![\\p{L}\\p{N}])оливье(?![\\p{L}\\p{N}])") to "Олів'є",
        Regex("(?iu)(?<![\\p{L}\\p{N}])олівє(?![\\p{L}\\p{N}])") to "Олів'є",
        Regex("(?iu)(?<![\\p{L}\\p{N}])олівʼє(?![\\p{L}\\p{N}])") to "Олів'є",
        Regex("(?iu)(?<![\\p{L}\\p{N}])тирамису(?![\\p{L}\\p{N}])") to "Тірамісу",
    )

    private val abbreviationRules = listOf(
        // Feminine/general dishes: "Курка запеч" -> "Курка запечена", "Картопля запеч" -> "Картопля запечена"
        Regex("(?iu)(?<![\\p{L}\\p{N}])(курк[аи]|картопл[яі]|риб[аи]|качк[аи]|свинин[аи]|індичк[аи]|яловичин[аи])\\s+запеч\\.?(?![\\p{L}\\p{N}])") to "$1 запечена",
        Regex("(?iu)(?<![\\p{L}\\p{N}])запеч\\.?\\s+(курк[аи]|картопл[яі]|риб[аи]|качк[аи]|свинин[аи]|індичк[аи])(?![\\p{L}\\p{N}])") to "Запечена $1",
        // Masculine dishes: "Лосось запеч" -> "Лосось запечений"
        Regex("(?iu)(?<![\\p{L}\\p{N}])(лосось|короп|судак|перець|баклажан|сир|картофель)\\s+запеч\\.?(?![\\p{L}\\p{N}])") to "$1 запечений",
        // Plural dishes: "Овочі запеч" -> "Овочі запечені"
        Regex("(?iu)(?<![\\p{L}\\p{N}])(овочі|крильця|реберця|яблука|баклажани|перці|гриби)\\s+запеч\\.?(?![\\p{L}\\p{N}])") to "$1 запечені",
        // Fallback standalone "запеч." / "запеч"
        Regex("(?iu)(?<![\\p{L}\\p{N}])запеч\\.?(?![\\p{L}\\p{N}])") to "запечена",
        Regex("(?iu)(?<![\\p{L}\\p{N}])смаж\\.?(?![\\p{L}\\p{N}])") to "смажена",
        Regex("(?iu)(?<![\\p{L}\\p{N}])тушк\\.?(?![\\p{L}\\p{N}])") to "тушкована",
        Regex("(?iu)(?<![\\p{L}\\p{N}])марин\\.?(?![\\p{L}\\p{N}])") to "мариновані",
        Regex("(?iu)(?<![\\p{L}\\p{N}])фарш\\.?(?![\\p{L}\\p{N}])") to "фаршировані",
    )

    fun normalize(rawDishText: String, explicitHint: String? = null, explicitMultiplier: Double? = null): NormalizedMenuDish {
        var working = rawDishText.trim()
            .replace('’', '\'')
            .replace('ʼ', '\'')
            .replace(Regex("\\s+"), " ")

        var detectedHint = explicitHint?.trim()?.takeIf { it.isNotEmpty() }
        var detectedMultiplier = explicitMultiplier?.takeIf { it > 0.0 } ?: 1.0

        for (rule in qualifierRules) {
            val match = rule.regex.find(working)
            if (match != null) {
                val matchedPhrase = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (detectedHint == null && matchedPhrase.isNotEmpty()) {
                    detectedHint = matchedPhrase.lowercase()
                }
                if (detectedMultiplier == 1.0) {
                    detectedMultiplier = rule.multiplier
                }
                working = working.removeRange(match.range)
                    .replace(Regex("\\s+"), " ")
                    .trim(' ', '-', '–', '—', ',', '.', '(', ')')
            }
        }

        // Apply exact typo replacements when entire dish matches
        val exactMatch = exactTypoReplacements[working.lowercase()]
        if (exactMatch != null) {
            working = exactMatch
        } else {
            for ((regex, replacement) in wordTypoReplacements) {
                working = regex.replace(working, replacement)
            }
            for ((regex, replacement) in abbreviationRules) {
                working = regex.replace(working, replacement)
            }
        }

        working = working
            .replace(Regex("\\s+"), " ")
            .trim(' ', '-', '–', '—', ',', '.')
            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }

        val finalTitle = working.ifBlank { rawDishText.trim() }
        return NormalizedMenuDish(
            title = finalTitle,
            portionHint = detectedHint,
            portionMultiplier = detectedMultiplier,
        )
    }
}
