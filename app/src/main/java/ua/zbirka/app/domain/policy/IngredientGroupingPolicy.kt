package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import java.util.Locale

/**
 * Pure domain policy for organizing recipe ingredients under dish component headers
 * (e.g., marinade, coating, sauce, dough, base) rather than repeating component prefixes
 * on every ingredient row.
 *
 * Supports:
 * 1) Structured [IngredientGroup] titles from manual or AI-imported recipes.
 * 2) Legacy / flat ingredients formatted as "Component: ingredient name".
 * 3) Clean pass-through for standard single-list recipes without extra header clutter.
 */
object IngredientGroupingPolicy : DomainPolicy {

    private const val MIN_PREFIX_LENGTH = 2
    private const val MAX_PREFIX_LENGTH = 40

    private val knownSectionKeywords: Set<String> = setOf(
        // Ukrainian culinary component terms
        "маринад", "для маринаду", "соус", "для соусу", "панірування", "для панірування",
        "тісто", "для тіста", "начинка", "для начинки", "крем", "для крему",
        "глазур", "для глазурі", "основа", "для основи", "подача", "для подачі",
        "заправка", "для заправки", "кляр", "для кляру", "бульйон", "для бульйону",
        "гарнір", "для гарніру", "декор", "для декору", "посипка", "для посипки",
        "топінг", "для топінгу", "сироп", "для сиропу", "салат", "для салату",
        "засмажка", "для засмажки", "обсмажування", "для смаження",
        // English culinary component terms
        "marinade", "for marinade", "for the marinade", "sauce", "for sauce", "for the sauce",
        "coating", "for coating", "breading", "dough", "for dough", "for the dough",
        "filling", "for filling", "for the filling", "cream", "frosting", "glaze", "icing",
        "base", "crust", "topping", "dressing", "batter", "broth", "stock",
        "garnish", "serving", "to serve", "for serving", "side", "syrup",
    )

    /**
     * Organizes ingredient groups so that:
     * - Existing structured group titles are preserved and duplicate group titles are merged in order.
     * - Flat "Section: ingredient" items are extracted into clean section groups with stripped item names.
     * - Redundant prefixes matching an already-assigned group title are stripped.
     * - Standard single-list recipes without sections remain a single untitled group.
     */
    fun organizeGroups(groups: List<IngredientGroup>): List<IngredientGroup> {
        if (groups.isEmpty()) return emptyList()

        val allFlat = groups.flatMap { it.ingredients }
        if (allFlat.isEmpty()) return emptyList()

        val hasExplicitTitles = groups.any { !it.title.isNullOrBlank() }

        // Determine whether colon prefixes in untitled groups should be extracted as dish sections.
        val untitledIngredients = groups.filter { it.title.isNullOrBlank() }.flatMap { it.ingredients }
        val prefixedCount = untitledIngredients.count { extractSectionPrefix(it.name) != null }
        val hasKnownSectionPrefix = untitledIngredients.any { ing ->
            val extracted = extractSectionPrefix(ing.name) ?: return@any false
            isKnownSectionTitle(extracted.first)
        }
        val shouldExtractPrefixes = hasExplicitTitles || prefixedCount >= 2 || hasKnownSectionPrefix

        val buckets = LinkedHashMap<String, Pair<String?, MutableList<Ingredient>>>()

        fun addToBucket(title: String?, ingredient: Ingredient) {
            val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
            val key = cleanTitle?.let { UkrainianSearchNormalizer.normalize(it) }.orEmpty()
            val entry = buckets.getOrPut(key) { cleanTitle to mutableListOf() }
            entry.second += ingredient
        }

        groups.forEach { group ->
            val explicitTitle = group.title?.trim()?.takeIf { it.isNotEmpty() }
            group.ingredients.forEach { ingredient ->
                if (explicitTitle != null) {
                    val cleanedIngredient = stripRedundantPrefix(ingredient, explicitTitle)
                    addToBucket(explicitTitle, cleanedIngredient)
                } else if (shouldExtractPrefixes) {
                    val split = extractSectionPrefix(ingredient.name)
                    if (split != null) {
                        val (sectionTitle, cleanItemName) = split
                        addToBucket(
                            title = sectionTitle,
                            ingredient = ingredient.copy(
                                name = cleanItemName,
                                normalizedName = IngredientParser.normalizeIngredientName(cleanItemName),
                            ),
                        )
                    } else {
                        addToBucket(null, ingredient)
                    }
                } else {
                    addToBucket(null, ingredient)
                }
            }
        }

        val result = buckets.values
            .filter { it.second.isNotEmpty() }
            .map { (title, items) -> IngredientGroup(title = title, ingredients = items) }

        return result
    }

    /**
     * Builds grouped [IngredientGroup] instances from pairs of (optional group title, ingredient),
     * preserving first-appearance order and applying prefix cleanup.
     */
    fun buildFromTaggedIngredients(items: List<Pair<String?, Ingredient>>): List<IngredientGroup> {
        if (items.isEmpty()) return emptyList()
        val initialGroups = items.map { (groupTitle, ingredient) ->
            IngredientGroup(
                title = groupTitle?.trim()?.takeIf { it.isNotEmpty() },
                ingredients = listOf(ingredient),
            )
        }
        return organizeGroups(initialGroups)
    }

    internal fun extractSectionPrefix(rawName: String): Pair<String, String>? {
        val trimmed = rawName.trim()
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx < MIN_PREFIX_LENGTH || colonIdx >= trimmed.lastIndex) return null

        val prefix = trimmed.substring(0, colonIdx).trim()
        val remainder = trimmed.substring(colonIdx + 1).trim()
        if (prefix.length !in MIN_PREFIX_LENGTH..MAX_PREFIX_LENGTH || remainder.isEmpty()) return null
        if (prefix.first().isDigit()) return null
        // Avoid splitting URLs or ratio expressions
        if (remainder.startsWith("//") || remainder.first().isDigit() && prefix.last().isDigit()) return null

        val formattedTitle = formatSectionTitle(prefix)
        val formattedItem = formatItemName(remainder)
        return formattedTitle to formattedItem
    }

    private fun stripRedundantPrefix(ingredient: Ingredient, groupTitle: String): Ingredient {
        val split = extractSectionPrefix(ingredient.name) ?: return ingredient
        val normGroup = UkrainianSearchNormalizer.normalize(groupTitle)
        val normPrefix = UkrainianSearchNormalizer.normalize(split.first)
        return if (normGroup.isNotEmpty() && normGroup == normPrefix) {
            ingredient.copy(
                name = split.second,
                normalizedName = IngredientParser.normalizeIngredientName(split.second),
            )
        } else {
            ingredient
        }
    }

    private fun isKnownSectionTitle(prefix: String): Boolean {
        val lower = prefix.trim().lowercase(Locale.ROOT)
        if (lower in knownSectionKeywords) return true
        return lower.startsWith("для ") || lower.startsWith("for ")
    }

    private fun formatSectionTitle(raw: String): String {
        val clean = raw.trim()
        return clean.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }

    private fun formatItemName(raw: String): String {
        val clean = raw.trim()
        return clean.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
        }
    }
}
