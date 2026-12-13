package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin Ukrainian grammatical case inflector (Genitive for "до ...", Accusative for "замінити ...")
 * used by contextual suggestion chips in Cooking Chat and Cook Mode.
 * Zero Android/Compose imports.
 */
object UkrainianCaseInflector : DomainPolicy {

    private val indeclinableNouns = setOf(
        "різотто", "ризотто", "тірамісу", "тирамісу", "рагу", "фондю", "суфле", "пюре",
        "філе", "соте", "суші", "сашимі", "каррі", "карі", "тофу", "манго", "авокадо",
        "ківі", "какао", "капучино", "латте", "еспресо", "фрі", "чілі", "чилі", "песто",
        "гаспачо", "буріто", "тако", "начос", "фо", "рамен", "кімчі", "місо", "табаско",
    )

    private val genitiveOverrides = mapOf(
        "борщ" to "борщу",
        "суп" to "супу",
        "крем-суп" to "крем-супу",
        "салат" to "салату",
        "плов" to "плову",
        "стейк" to "стейку",
        "шашлик" to "шашлику",
        "гуляш" to "гуляшу",
        "омлет" to "омлету",
        "пиріг" to "пирога",
        "хліб" to "хліба",
        "торт" to "торта",
        "кекс" to "кексу",
        "сир" to "сиру",
        "рис" to "рису",
        "бульйон" to "бульйону",
        "соус" to "соусу",
        "маринад" to "маринаду",
        "м'ясо" to "м'яса",
        "м’ясо" to "м’яса",
        "курча" to "курчати",
        "вареники" to "вареників",
        "сирники" to "сирників",
        "млинці" to "млинців",
        "оладки" to "оладків",
        "деруни" to "дерунів",
        "голубці" to "голубців",
        "котлети" to "котлет",
        "тефтелі" to "тефтель",
        "макарони" to "макаронів",
        "спагеті" to "спагеті",
        "пельмені" to "пельменів",
        "буябес" to "буябесу",
        "картопля" to "картоплі",
        "курка" to "курки",
        "грудка" to "грудки",
        "риба" to "риби",
        "паста" to "пасти",
        "піца" to "піци",
        "каша" to "каші",
        "гречка" to "гречки",
        "лазанья" to "лазаньї",
        "шакшука" to "шакшуки",
    )

    private val accusativeOverrides = mapOf(
        "картопля" to "картоплю",
        "цибуля" to "цибулю",
        "морква" to "моркву",
        "курка" to "курку",
        "грудка" to "грудку",
        "сметана" to "сметану",
        "олія" to "олію",
        "паста" to "пасту",
        "мука" to "муку",
        "капуста" to "капусту",
        "зелень" to "зелень",
        "сіль" to "сіль",
        "вершки" to "вершки",
        "вершкове масло" to "вершкове масло",
        "томатна паста" to "томатну пасту",
        "соєвий соус" to "соєвий соус",
        "оливкова олія" to "оливкову олію",
        "соняшникова олія" to "соняшникову олію",
        "куряча грудка" to "курячу грудку",
        "куряче філе" to "куряче філе",
        "біле вино" to "біле вино",
        "червоне вино" to "червоне вино",
        "лимонний сік" to "лимонний сік",
        "грецький йогурт" to "грецький йогурт",
    )

    /**
     * Converts a Ukrainian culinary noun (or short phrase) to Genitive case (Родовий відмінок)
     * for prompts like "Гарнір до ..." / "Соус до ...".
     */
    fun toGenitive(raw: String): String {
        val clean = raw.trim().lowercase()
        if (clean.isEmpty()) return ""
        if (clean in indeclinableNouns) return clean
        genitiveOverrides[clean]?.let { return it }

        // Handle hyphenated compounds like "крем-суп"
        if ('-' in clean) {
            val parts = clean.split('-')
            val lastInflected = toGenitiveWord(parts.last())
            return (parts.dropLast(1) + lastInflected).joinToString("-")
        }
        return toGenitiveWord(clean)
    }

    /**
     * Converts a Ukrainian ingredient name (single word or adjective + noun) to Accusative case
     * (Знахідний відмінок) for prompts like "Чим замінити картоплю?".
     */
    fun toAccusative(raw: String): String {
        val clean = raw.trim().lowercase()
        if (clean.isEmpty()) return ""
        if (clean in indeclinableNouns) return clean
        accusativeOverrides[clean]?.let { return it }

        val words = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.size == 1) {
            return toAccusativeWord(words[0])
        }
        if (words.size == 2) {
            val first = words[0]
            val second = words[1]
            // Feminine adjective + feminine noun (e.g. "томатна паста" -> "томатну пасту", "свіжа м'ята" -> "свіжу м'яту")
            val isFemNoun = second.endsWith("а") || second.endsWith("я")
            val inflectedFirst = if (isFemNoun && first.endsWith("а")) {
                first.dropLast(1) + "у"
            } else if (isFemNoun && first.endsWith("я")) {
                first.dropLast(1) + "ю"
            } else {
                first
            }
            val inflectedSecond = toAccusativeWord(second)
            return "$inflectedFirst $inflectedSecond"
        }
        return clean
    }

    private fun toGenitiveWord(word: String): String {
        if (word in indeclinableNouns || word.length < 3) return word
        genitiveOverrides[word]?.let { return it }
        return when {
            word.endsWith("ія") -> word.dropLast(1) + "ї"
            word.endsWith("я") -> word.dropLast(1) + "і"
            word.endsWith("ка") || word.endsWith("га") || word.endsWith("ха") -> word.dropLast(1) + "и"
            word.endsWith("ша") || word.endsWith("жа") || word.endsWith("ча") || word.endsWith("ща") -> word.dropLast(1) + "і"
            word.endsWith("а") -> word.dropLast(1) + "и"
            word.endsWith("о") -> word.dropLast(1) + "а"
            word.endsWith("е") -> word
            word.endsWith("и") || word.endsWith("і") -> word
            else -> "${word}у"
        }
    }

    private fun toAccusativeWord(word: String): String {
        if (word in indeclinableNouns || word.length < 3) return word
        accusativeOverrides[word]?.let { return it }
        return when {
            word.endsWith("я") -> word.dropLast(1) + "ю"
            word.endsWith("а") -> word.dropLast(1) + "у"
            // Inanimate masculine, neuter, and plural food nouns match nominative in accusative
            else -> word
        }
    }
}
