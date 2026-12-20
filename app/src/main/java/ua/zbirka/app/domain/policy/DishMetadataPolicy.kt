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
        "домашній", "домашня", "домашнє", "домашні", "класичний", "класична", "класичне", "класичні",
        "ніжний", "ніжна", "ніжне", "ніжні", "смачний", "смачна", "смачне", "смачні",
        "швидкий", "швидка", "швидке", "швидкі", "кремовий", "кремова", "кремове",
        "вершковий", "вершкова", "вершкове", "легкий", "легка", "легке",
        "ароматний", "ароматна", "ароматне", "ідеальний", "ідеальна", "ідеальне",
        "святковий", "святкова", "святкове", "фірмовий", "фірмова", "особливий", "особлива",
        "український", "українська", "українське", "італійський", "італійська", "французький", "французька",
        "марсельський", "марсельська", "грузинський", "грузинська", "теплий", "тепла", "холодний", "холодна",
        "хрусткий", "хрустка", "хрустке", "соковитий", "соковита", "соковите", "пряний", "пряна",
        "золотистий", "золотиста", "свіжий", "свіжа", "літній", "зимовий", "осінній", "весняний",
        "простий", "проста", "просте", "традиційний", "традиційна", "рецепт",
        "гарбузовий", "гарбузова", "гарбузове", "курячий", "куряча", "куряче", "курячі",
        "яловичий", "яловича", "свинячий", "свиняча", "картопляний", "картопляна", "картопляне",
        "сирний", "сирна", "сирне", "шоколадний", "шоколадна", "шоколадне",
        "яблучний", "яблучна", "банановий", "бананова", "томатний", "томатна",
        "грибний", "грибна", "овочевий", "овочева", "рибний", "рибна", "м'ясний", "м'ясна",
        "запечений", "запечена", "смажений", "смажена", "тушкований", "тушкована", "варений", "варена",
        "бабусин", "бабусина", "старовинний", "старовинна", "справжній", "справжня",
        // English
        "good", "great", "amazing", "awesome", "ultimate", "super", "yummy", "tasty", "real", "original",
        "old-fashioned", "old", "fashioned", "grandma's", "grandmas", "mom's", "moms", "world's", "famous",
        "favorite", "favourite", "fluffy", "hearty", "southern", "american", "german", "polish", "mexican",
        "greek", "thai", "asian", "homemade", "classic", "creamy", "easy", "quick", "best", "crispy",
        "juicy", "fresh", "delicious", "simple", "traditional", "authentic", "perfect", "warm", "cold",
        "spicy", "french", "italian", "ukrainian", "rustic", "healthy", "light", "rich", "recipe",
        "baked", "roasted", "grilled", "fried", "glazed", "stuffed", "loaded", "slow-cooker",
    ).map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    private val ukrainianAdjectiveEndings = listOf("ий", "ій", "ая", "ова", "ева", "єва", "ний", "на", "не", "ні")

    private val prepositions = setOf("з", "із", "зі", "у", "в", "на", "по", "під", "та", "і", "with", "in", "on", "of", "and", "a", "the", "for")
        .map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    private val knownCategoryMatchers: List<Pair<List<String>, Pair<String, String>>> = listOf(
        listOf("суп", "борщ", "буябес", "солянк", "уха", "юшк", "окрошк", "гаспач", "рамен", "фо", "том ям", "крем-суп", "бульйон", "soup", "borscht", "bouillabaisse", "ramen", "chowder", "broth") to ("суп" to "soup"),
        listOf("паст", "спагет", "карбонар", "болоньєз", "лазань", "пенне", "фетучін", "тальятел", "макарон", "pasta", "spaghetti", "carbonara", "lasagna", "macaroni") to ("паста" to "pasta"),
        listOf("різот", "ризот", "плов", "паель", "risotto", "pilaf", "paella") to ("основне" to "main"),
        listOf("салат", "олів", "цезар", "грецьк", "вінегрет", "salad", "olivier", "caesar") to ("салат" to "salad"),
        listOf("торт", "тіраміс", "чизкейк", "чізкейк", "тарт", "мус", "пудинг", "панакот", "браун", "десерт", "кекс", "печив", "мафін", "штрудел", "cake", "tiramisu", "cheesecake", "tart", "brownie", "dessert", "cookie") to ("десерт" to "dessert"),
        listOf("пиріг", "піц", "фокач", "хліб", "булоч", "круасан", "сирник", "вафл", "pie", "pizza", "bread", "focaccia", "pancake", "waffle") to ("випічка" to "baking"),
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

        // Keep up to the first preposition ("з грибами", "with chicken") and skip generic/leading adjectives
        val headWords = mutableListOf<String>()
        for (word in rawWords) {
            val norm = UkrainianSearchNormalizer.normalize(word)
            if (headWords.isNotEmpty() && norm in prepositions) break
            if (norm in genericAdjectives || norm in prepositions) continue
            headWords += word
            if (headWords.size >= 3) break
        }

        // If the first head word still looks like a Ukrainian adjective and a second word (noun) exists, prefer the noun
        val chosen = if (headWords.size >= 2 && isLikelyUkrainianAdjective(headWords[0])) {
            headWords[1]
        } else {
            headWords.firstOrNull()
                ?: rawWords.lastOrNull { UkrainianSearchNormalizer.normalize(it) !in prepositions }
                ?: rawWords.firstOrNull()
                ?: cleanTitle
        }
        return chosen.lowercase().replaceFirstChar { it.lowercaseChar() }.take(24)
    }

    private fun isLikelyUkrainianAdjective(word: String): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(word)
        if (norm.length < 5) return false
        return ukrainianAdjectiveEndings.any { norm.endsWith(it) }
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
     * Normalizes all tags to capitalized first letter with case-insensitive deduplication.
     */
    fun normalizeAndCapitalizeTags(tags: List<Tag>): List<Tag> {
        val seen = LinkedHashSet<String>()
        val result = mutableListOf<Tag>()
        for (tag in tags) {
            val clean = SmartUnitSuggestionPolicy.capitalizeFirst(tag.name)
            if (clean.length < 2) continue
            val norm = UkrainianSearchNormalizer.normalize(clean)
            if (norm.isNotEmpty() && seen.add(norm)) {
                result += Tag(
                    id = "tag_$norm",
                    name = clean,
                    normalizedName = norm,
                )
            }
        }
        return result
    }

    /**
     * Generates 2–4 practical, capitalized auto-tags combining course category, cooking method,
     * and dietary/occasion trait while stripping redundant tags that merely repeat title words.
     * Always assigns "Десерт" / "Dessert" to sweet dishes, pastries, cakes, or desserts.
     */
    fun buildLogicalAutoTags(
        title: String,
        description: String = "",
        stepsText: String = "",
        existingTags: List<Tag> = emptyList(),
        dishType: String? = null,
        isUkrainian: Boolean = true,
        totalTimeMinutes: Int = 0,
    ): List<Tag> {
        val haystack = normalizeSpellingForSearch("$title $description $stepsText")
        val titleTokens = UkrainianSearchNormalizer.normalize(title)
            .split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.length >= 4 }
            .toSet()

        val hasBakingInstructions = listOf("випікат", "випікан", "духовк", "bake", "baking", "oven")
            .any { kw -> haystack.contains(normalizeSpellingForSearch(kw)) }

        val isNonBakedDoughDish = listOf(
            "вареник", "пельмен", "паст", "макарон", "млинц", "оладк", "галушк", "хінкал", "равіолі", "лапш", "локшин",
            "varenyky", "pelmeni", "pasta", "crepes", "pancakes", "dumplings", "ravioli", "noodles",
        ).any { kw -> haystack.contains(normalizeSpellingForSearch(kw)) }

        val longRestingKeywords = listOf(
            "відпочит", "настоят", "бродінн", "розстоюван", "на ніч", "кілька годин", "кількох годин",
            "rest", "proof", "overnight", "hours", "hour",
        )
        val hasLongResting = longRestingKeywords.any { kw ->
            haystack.contains(normalizeSpellingForSearch(kw))
        }
        val isQuickEligible = totalTimeMinutes in 1..30 && !hasLongResting

        val result = mutableListOf<Tag>()
        val seen = LinkedHashSet<String>()

        fun addTag(raw: String?, allowTitleOverlap: Boolean = false) {
            if (result.size >= 4) return
            var clean = SmartUnitSuggestionPolicy.capitalizeFirst(raw.orEmpty())
            if (clean.length !in 2..28) return
            var norm = UkrainianSearchNormalizer.normalize(clean)

            // 4a: Restrict "На швидку руку" / "Quick"
            if ((norm == "нашвидкуруку" || norm == "quick") && !isQuickEligible) {
                return
            }

            // 4b: Restrict "Випічка" / "Bakery" / "Baking" for non-baked doughs
            if ((norm == "випічка" || norm == "baking" || norm == "bakery") && isNonBakedDoughDish && !hasBakingInstructions) {
                clean = if (isUkrainian) "Тісто" else "Dough"
                norm = UkrainianSearchNormalizer.normalize(clean)
            }

            if (norm.isEmpty() || norm in seen) return
            if (!allowTitleOverlap && titleTokens.any { it == norm }) return
            seen += norm
            result += Tag(id = "tag_$norm", name = clean, normalizedName = norm)
        }

        // 1. Always assign "Десерт" for any sweet dish, pastry, cake, or dessert
        val sweetKeywords = listOf(
            "торт", "тіраміс", "чизкейк", "чізкейк", "тарт", "мус", "пудинг", "панакот", "браун",
            "десерт", "кекс", "печив", "мафін", "штрудел", "еклер", "зефір", "медовик", "наполеон",
            "солодк", "шоколадн", "пиріж", "сирник", "круасан", "пончик", "панкейк", "вафл",
            "cake", "tiramisu", "cheesecake", "tart", "brownie", "dessert", "cookie", "muffin", "pastry", "sweet",
        )
        val isSweet = sweetKeywords.any { haystack.contains(normalizeSpellingForSearch(it)) }
        if (isSweet) {
            addTag(if (isUkrainian) "Десерт" else "Dessert", allowTitleOverlap = true)
        }

        // 2. Course / meal category from dishType or title/description
        val canonicalCourse = mapDishTypeToCanonicalCourse(dishType, isUkrainian, hasBakingInstructions, isNonBakedDoughDish)
            ?: mapDishTypeToCanonicalCourse(resolveDishType(title, description, null, isUkrainian), isUkrainian, hasBakingInstructions, isNonBakedDoughDish)
        if (canonicalCourse != null) {
            addTag(canonicalCourse, allowTitleOverlap = true)
        }

        // 3. Cooking method (when applicable)
        val methodMatchers = listOf(
            listOf("на пар", "паровар", "steam", "steamer") to (if (isUkrainian) "На пару" else "Steamed"),
            listOf("аерогриль", "аерофритюр", "air fryer", "airfryer") to (if (isUkrainian) "Аерогриль" else "Air fryer"),
            listOf("духовк", "запіка", "випіка", "oven", "bake", "roast") to (if (isUkrainian) "Духовка" else "Oven"),
            listOf("сковорід", "пательн", "обсмаж", "skillet", "pan-fry", "saute") to (if (isUkrainian) "На сковорідці" else "Skillet"),
            listOf("без випікан", "без випічк", "no-bake", "no bake") to (if (isUkrainian) "Без випікання" else "No-bake"),
        )
        for ((kws, label) in methodMatchers) {
            if (kws.any { haystack.contains(normalizeSpellingForSearch(it)) }) {
                addTag(label, allowTitleOverlap = false)
                break
            }
        }

        // 4. Dietary / occasion trait (when applicable)
        val traitMatchers = listOf(
            listOf("пісн", "lenten", "vegan") to (if (isUkrainian) "Пісне" else "Vegan"),
            listOf("вегетаріан", "vegetarian") to (if (isUkrainian) "Вегетаріанське" else "Vegetarian"),
            listOf(
                "чілі", "чилі", "халапень", "каєн", "гострий соус", "гострого соус",
                "табаско", "шрірач", "васабі", "хрін", "гірчиц",
                "chili", "jalapeno", "cayenne", "hot sauce", "sriracha", "wasabi", "horseradish", "mustard",
            ) to (if (isUkrainian) "Гостре" else "Spicy"),
            listOf(
                "святков стіл", "святков вечер", "святков обід", "різдв", "новий рік", "новорічн", "великд", "великодн",
                "holiday table", "holiday dinner", "christmas", "new year", "easter", "thanksgiving",
            ) to (if (isUkrainian) "До святкового столу" else "Holiday"),
        )
        for ((kws, label) in traitMatchers) {
            if (kws.any { haystack.contains(normalizeSpellingForSearch(it)) }) {
                addTag(label, allowTitleOverlap = false)
                break
            }
        }

        // 5. Quick tag if eligible and space available
        if (isQuickEligible && result.size < 4) {
            addTag(if (isUkrainian) "На швидку руку" else "Quick", allowTitleOverlap = false)
        }

        // 6. Fill remaining slots (up to 4) from cleaned AI/user tags without repeating title words
        for (tag in existingTags) {
            addTag(tag.name, allowTitleOverlap = false)
        }

        return result.take(4)
    }

    private fun mapDishTypeToCanonicalCourse(
        rawType: String?,
        isUkrainian: Boolean,
        hasBakingInstructions: Boolean = true,
        isNonBakedDoughDish: Boolean = false,
    ): String? {
        val norm = UkrainianSearchNormalizer.normalize(rawType.orEmpty())
        if (norm.isEmpty()) return null
        return when {
            norm.contains("суп") || norm.contains("перш") || norm.contains("soup") -> if (isUkrainian) "Перша страва" else "Soup"
            norm.contains("десерт") || norm.contains("dessert") -> if (isUkrainian) "Десерт" else "Dessert"
            norm.contains("випічк") || norm.contains("bak") -> {
                if (isNonBakedDoughDish && !hasBakingInstructions) {
                    if (isUkrainian) "Тісто" else "Dough"
                } else {
                    if (isUkrainian) "Випічка" else "Baking"
                }
            }
            norm.contains("тіст") || norm.contains("dough") -> if (isUkrainian) "Тісто" else "Dough"
            norm.contains("заготовк") || norm.contains("prep") -> if (isUkrainian) "Заготовка" else "Prep"
            norm.contains("напі") || norm.contains("drink") -> if (isUkrainian) "Напій" else "Drink"
            norm.contains("салат") || norm.contains("salad") -> if (isUkrainian) "Салат" else "Salad"
            norm.contains("снідан") || norm.contains("breakfast") -> if (isUkrainian) "Сніданок" else "Breakfast"
            norm.contains("закуск") || norm.contains("starter") -> if (isUkrainian) "Закуска" else "Starter"
            norm.contains("гарнір") || norm.contains("side") -> if (isUkrainian) "Гарнір" else "Side dish"
            norm.contains("соус") || norm.contains("sauce") -> if (isUkrainian) "Соус" else "Sauce"
            norm.contains("основн") || norm.contains("паст") || norm.contains("main") || norm.contains("pasta") -> if (isUkrainian) "Основне" else "Main"
            else -> SmartUnitSuggestionPolicy.capitalizeFirst(rawType.orEmpty())
        }
    }

    /**
     * Appends `dishType` (and concise `dishCore` if distinct and not already in tags)
     * without duplicates, capitalizing every tag consistently.
     */
    fun appendMetadataTags(
        existingTags: List<Tag>,
        dishType: String?,
        dishCore: String? = null,
    ): List<Tag> {
        val result = normalizeAndCapitalizeTags(existingTags).toMutableList()
        val seen = result
            .map { UkrainianSearchNormalizer.normalize(it.name) }
            .toMutableSet()

        fun addIfMissing(raw: String?) {
            val clean = SmartUnitSuggestionPolicy.capitalizeFirst(raw.orEmpty()).takeIf { it.length in 2..24 } ?: return
            val norm = UkrainianSearchNormalizer.normalize(clean)
            if (norm.isNotEmpty() && norm !in seen) {
                seen += norm
                result += Tag(
                    id = "tag_$norm",
                    name = clean,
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
