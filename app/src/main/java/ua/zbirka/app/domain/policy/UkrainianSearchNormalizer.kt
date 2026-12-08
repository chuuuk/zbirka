package ua.zbirka.app.domain.policy

import java.text.Normalizer
import java.util.Locale

/**
 * Ukrainian-aware offline search normalizer.
 * Handles apostrophe variants, lenient 'ґ' -> 'г' folding, diacritic stripping,
 * multi-term AND matching, and FTS prefix query generation.
 */
object UkrainianSearchNormalizer : DomainPolicy {

    private val apostropheRegex = Regex("['ʼ’`ʻ′]")
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonWordRegex = Regex("[^\\p{L}\\p{Nd}\\s]+")
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val lower = input.lowercase(Locale.ROOT)
        val withoutApostrophes = apostropheRegex.replace(lower, "")
        val foldedG = withoutApostrophes.replace('ґ', 'г')
        val decomposed = Normalizer.normalize(foldedG, Normalizer.Form.NFD)
        val withoutDiacritics = diacriticsRegex.replace(decomposed, "")
        val cleaned = nonWordRegex.replace(withoutDiacritics, " ")
        return whitespaceRegex.replace(cleaned.trim(), " ")
    }

    fun tokenize(query: String): List<String> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return normalized.split(' ').filter { it.isNotBlank() }
    }

    /**
     * Builds an FTS prefix AND query string (e.g. "борщ* AND пампуш*") for Room FTS.
     */
    fun buildFtsPrefixQuery(query: String): String {
        val tokens = tokenize(query)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(separator = " AND ") { token -> "$token*" }
    }

    /**
     * Returns true when every query term prefix-matches at least one word across [fields].
     */
    fun matchesAllTerms(query: String, vararg fields: String): Boolean {
        val queryTokens = tokenize(query)
        if (queryTokens.isEmpty()) return true

        val fieldTokens = fields
            .asSequence()
            .flatMap { tokenize(it).asSequence() }
            .toList()

        if (fieldTokens.isEmpty()) return false

        return queryTokens.all { qToken ->
            fieldTokens.any { fToken -> fToken.startsWith(qToken) }
        }
    }
}
