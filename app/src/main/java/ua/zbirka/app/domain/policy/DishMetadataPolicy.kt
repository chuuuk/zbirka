package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Tag

/**
 * Pure Kotlin policy for structured dish metadata (`dishCore` and `dishType`),
 * local heuristic extraction when AI metadata is absent, duplicate-free auto-tagging,
 * and spelling-variant normalization for recipe search (e.g. `різотто`/`ризотто`, `буябес`/`буйябес`).
 * Zero Android/Compose imports.
 */
object DishMetadataPolicy : DomainPolicy {

    private val genericAdjectives = setOf(
        // Ukrainian
        "домашній", "домашня", "домашнє", "домашні", "класичний", "класична", "класичне",
        "ніжний", "ніжна", "ніжне", "смачний", "смачна", "смачне", "швидкий", "швидка", "швидке",
        "кремовий", "кремова", "кремове", "вершковий", "вершкова", "вершкове", "легкий", "легка", "легке",
        "ароматний", "ароматна", "ароматне", "ідеальний", "ідеальна", "ідеальне", "святковий", "святкова",
        "український", "українська", "італійський", "італійська", "французький", "французька",
        "марсельський", "марсельська", "грузинський", "грузинська", "теплий", "тепла", "холодний", "холодна",
        "хрусткий", "хрустка", "хрустке", "соковитий", "соковита", "соковите", "пряний", "пряна",
        "золотистий", "золотиста", "свіжий", "свіжа", "літній", "зимовий", "осінній", "весняний",
        "простий", "проста", "просте", "традиційний", "традиційна", "рецепт",
        // English
        "homemade", "classic", "creamy", "easy", "quick", "best", "crispy", "juicy", "fresh",
        "delicious", "simple", "traditional", "authentic", "perfect", "warm", "cold", "spicy",
        "french", "italian", "ukrainian", "rustic", "healthy", "light", "rich", "recipe",
    ).map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    private val prepositions = setOf("з", "із", "зі", "у", "в", "на", "по", "під", "та", "і", "with", "in", "on", "of", "and", "a", "the")
        .map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    private val knownCategoryMatchers: List<Pair<List<String>, Pair<String, String>>> = listOf(
        listOf("суп", "борщ", "буябес", "солянк", "уха", "юшк", "окрошк", "гаспач", "рамен", "фо", "том ям", "крем-суп", "бульйон", "soup", "borscht", "bouillabaisse", "ramen", "chowder", "broth") to ("суп" to "soup"),
        listOf("паст", "спагет", "карбонар", "болоньєз", "лазань", "пенне", "фетучін", "тальятел", "макарон", "pasta", "spaghetti", "carbonara", "lasagna", "macaroni") to ("паста" to "pasta"),
        listOf("різот", "ризот", "плов", "паель", "risotto", "pilaf", "paella") to ("основне" to "main"),
        listOf("салат", "олів", "цезар", "грецьк", "вінегрет", "salad", "olivier", "caesar") to ("салат" to "salad"),
        listOf("торт", "тіраміс", "чизкейк", "чізкейк", "тарт", "мус", "пудинг", "панакот", "браун", "десерт", "кекс", "печив", "мафін", "штрудел", "cake", "tiramisu", "cheesecake", "tart", "brownie", "dessert", "cookie") to ("десерт" to "dessert"),
        listOf("пиріг", "піц", "фокач", "хліб", "булоч", "круасан", "сирник", "млинц", "оладк", "вафл", "pie", "pizza", "bread", "focaccia", "pancake", "waffle") to ("випічка" to "baking"),
        listOf("омлет", "шакшук", "яєчн", "вівсянк", "гранол", "сніданок", "omelette", "shakshuka", "oatmeal", "breakfast") to ("сніданок" to "breakfast"),
        listOf("брускет", "канап", "бутерброд", "паштет", "хумус", "тапас", "закуск", "bruschetta", "hummus", "appetizer", "starter") to ("закуска" to "starter"),
        listOf("узвар", "компот", "лимонад", "смузі", "коктейл", "глінтвейн", "латте", "чай", "кава", "lemonade", "smoothie", "cocktail", "drink") to ("напій" to "drink"),
    )

    /**
     * Extracts a clean, concise `dishCore` (e.g., "різотто", "буябес", "борщ") from an AI value
     * or by stripping generic adjectives and trailing qualifiers from the recipe title.
     */
    fun resolveDishCore(
        title: String,
        aiDishCore: String? = null,
    ): String {
        val fromAi = aiDishCore?.trim()?.takeIf { it.length in 2..28 }
        if (fromAi != null) return fromAi

        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return ""

        val rawWords = cleanTitle
            .replace("«", "")
            .replace("»", "")
            .split(Regex("[\\s,;:()–—]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        // Keep up to the first preposition ("з грибами", "with chicken") and skip generic adjectives
        val headWords = mutableListOf<String>()
        for (word in rawWords) {
            val norm = UkrainianSearchNormalizer.normalize(word)
            if (headWords.isNotEmpty() && norm in prepositions) break
            if (norm in genericAdjectives || norm in prepositions) continue
            headWords += word
            if (headWords.size >= 2) break
        }

        val chosen = headWords.firstOrNull()
            ?: rawWords.firstOrNull()
            ?: cleanTitle
        return chosen.lowercase().replaceFirstChar { it.lowercaseChar() }.take(24)
    }

    /**
     * Resolves a concise category `dishType` (e.g., "суп", "паста", "салат", "десерт")
     * from AI output or local heuristic classification over title/description/ingredients.
     */
    fun resolveDishType(
        title: String,
        description: String = "",
        aiDishType: String? = null,
        isUkrainian: Boolean = true,
    ): String? {
        val fromAi = aiDishType?.trim()?.lowercase()?.takeIf { it.length in 2..24 }
        if (fromAi != null) return fromAi

        val haystack = normalizeSpellingForSearch("$title $description")
        for ((keywords, labels) in knownCategoryMatchers) {
            if (keywords.any { kw -> haystack.contains(normalizeSpellingForSearch(kw)) }) {
                return if (isUkrainian) labels.first else labels.second
            }
        }
        return null
    }

    /**
     * Appends `dishType` (and concise `dishCore` if distinct and not already in tags)
     * without duplicates.
     */
    fun appendMetadataTags(
        existingTags: List<Tag>,
        dishType: String?,
        dishCore: String? = null,
    ): List<Tag> {
        val result = existingTags.toMutableList()
        val seen = existingTags
            .map { UkrainianSearchNormalizer.normalize(it.name) }
            .toMutableSet()

        fun addIfMissing(raw: String?) {
            val clean = raw?.trim()?.takeIf { it.length in 2..24 } ?: return
            val norm = UkrainianSearchNormalizer.normalize(clean)
            if (norm.isNotEmpty() && norm !in seen) {
                seen += norm
                result += Tag(
                    id = "tag_$norm",
                    name = clean.replaceFirstChar { it.uppercaseChar() },
                    normalizedName = norm,
                )
            }
        }

        addIfMissing(dishType)
        if (!dishCore.isNullOrBlank() && dishCore.split(Regex("\\s+")).size == 1 && result.size < 6) {
            addIfMissing(dishCore)
        }
        return result
    }

    /**
     * Normalizes common Ukrainian/loanword spelling variants for search matching:
     * e.g., `різотто` <-> `ризотто` <-> `різото`, `буябес` <-> `буйябес`, `тірамісу` <-> `тирамісу`.
     */
    fun normalizeSpellingForSearch(raw: String): String {
        val base = UkrainianSearchNormalizer.normalize(raw)
        if (base.isEmpty()) return ""
        return base
            .replace("йя", "я")
            .replace("ия", "я")
            .replace("йє", "є")
            .replace("иє", "є")
            .replace("йю", "ю")
            .replace("ию", "ю")
            .replace("ї", "і")
            .replace("и", "і")
            .replace(Regex("([а-яa-z])\\1+"), "$1")
    }

    fun matchesSpellingQuery(query: String, vararg fields: String): Boolean {
        val queryTokens = normalizeSpellingForSearch(query)
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (queryTokens.isEmpty()) return true
        val combined = normalizeSpellingForSearch(fields.joinToString(" "))
        return queryTokens.all { combined.contains(it) }
    }
}
