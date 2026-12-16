package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin policy generating short, scannable, context-aware suggestion chips
 * for Cooking Chat ("Кулінарний чат") based on recently viewed recipes, time of day,
 * season, and holiday context, with reliable general culinary fallbacks.
 * Designed for compact 3-row FlowRow layouts with zero mid-phrase truncation and
 * at most one prompt per recently viewed dish (never repeating the same dish in a set).
 * Zero Android/Compose imports.
 */
object ContextualChatChipPolicy {

    enum class MealPeriod {
        BREAKFAST,
        LUNCH,
        DINNER,
        LATE_PREP,
    }

    enum class CulinarySeason {
        WINTER,
        SPRING,
        SUMMER,
        AUTUMN,
    }

    fun resolveMealPeriod(hourOfDay: Int): MealPeriod = when (hourOfDay.coerceIn(0, 23)) {
        in 5..11 -> MealPeriod.BREAKFAST
        in 12..16 -> MealPeriod.LUNCH
        in 17..21 -> MealPeriod.DINNER
        else -> MealPeriod.LATE_PREP
    }

    fun resolveSeason(month: Int): CulinarySeason = when (month.coerceIn(1, 12)) {
        12, 1, 2 -> CulinarySeason.WINTER
        3, 4, 5 -> CulinarySeason.SPRING
        6, 7, 8 -> CulinarySeason.SUMMER
        else -> CulinarySeason.AUTUMN
    }

    fun isWinterHolidayWindow(month: Int, dayOfMonth: Int): Boolean =
        (month == 12 && dayOfMonth >= 15) || (month == 1 && dayOfMonth <= 10)

    fun buildPromptPool(
        recentRecipeTitles: List<String>,
        hourOfDay: Int,
        month: Int,
        dayOfMonth: Int,
        isUkrainian: Boolean,
    ): List<String> {
        val prompts = LinkedHashSet<String>()
        val mealPeriod = resolveMealPeriod(hourOfDay)
        val season = resolveSeason(month)

        // 1. Valid contextual prompts from recently viewed full dishes (skip doughs/desserts/broken adjectives like "бите")
        val nonSideDishes = listOf("бите", "тіст", "маринад", "соус", "заготовк", "основ", "торт", "десерт", "печив", "крем для", "вафл", "млинц")
        val cleanRecent = recentRecipeTitles
            .map { it.trim() }
            .filter { title ->
                title.isNotEmpty() && nonSideDishes.none { bad -> title.lowercase().contains(bad) }
            }
            .distinctBy { UkrainianSearchNormalizer.normalize(it) }
            .take(2)
        cleanRecent.forEachIndexed { index, title ->
            val shortTitle = shortenDishName(title)
            if (shortTitle.length >= 4 && !shortTitle.lowercase().endsWith("е")) {
                if (isUkrainian) {
                    val inflected = UkrainianCaseInflector.toGenitive(shortTitle)
                    val prompt = if (index == 0) "Гарнір до $inflected" else "Соус до $inflected"
                    prompts.add(prompt)
                } else {
                    val prompt = if (index == 0) "Side for $shortTitle" else "Sauce for $shortTitle"
                    prompts.add(prompt)
                }
            }
        }

        // Core natural Ukrainian starter chips
        if (isUkrainian) {
            prompts.addAll(listOf("Вечеря за 20 хв", "Соус до тіста", "Святкова страва", "Десерт до свята"))
        } else {
            prompts.addAll(listOf("20-min dinner", "Sauce for dough", "Holiday dish", "Festive dessert"))
        }

        // 2. Short time-of-day prompts
        val timePrompts = if (isUkrainian) {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf("Швидкий сніданок", "Ситний сніданок")
                MealPeriod.LUNCH -> listOf("Легкий обід", "Швидкий суп")
                MealPeriod.DINNER -> listOf("Ідея вечері", "Вечеря за 20 хв")
                MealPeriod.LATE_PREP -> listOf("Заготовка на завтра", "Легкий перекус")
            }
        } else {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf("Quick breakfast", "Hearty breakfast")
                MealPeriod.LUNCH -> listOf("Light lunch", "Quick soup")
                MealPeriod.DINNER -> listOf("Dinner idea", "20-min dinner")
                MealPeriod.LATE_PREP -> listOf("Prep for tomorrow", "Light snack")
            }
        }
        prompts.addAll(timePrompts)

        // 3. Short holiday & seasonal prompts
        if (isWinterHolidayWindow(month, dayOfMonth)) {
            if (isUkrainian) {
                prompts.add("Святкова страва")
                prompts.add("Десерт до свята")
            } else {
                prompts.add("Holiday dish")
                prompts.add("Festive dessert")
            }
        }

        val seasonalPrompts = if (isUkrainian) {
            when (season) {
                CulinarySeason.WINTER -> listOf("Зимовий суп", "Страва з цитрусів")
                CulinarySeason.SPRING -> listOf("Весняний салат", "Молоді овочі")
                CulinarySeason.SUMMER -> listOf("Літні ягоди", "Холодний суп")
                CulinarySeason.AUTUMN -> listOf("Страва з гарбуза", "Осіння випічка")
            }
        } else {
            when (season) {
                CulinarySeason.WINTER -> listOf("Cozy winter soup", "Citrus recipe")
                CulinarySeason.SPRING -> listOf("Spring salad", "Fresh veggies")
                CulinarySeason.SUMMER -> listOf("Summer berries", "Chilled soup")
                CulinarySeason.AUTUMN -> listOf("Pumpkin dish", "Autumn baking")
            }
        }
        prompts.addAll(seasonalPrompts)

        // 4. Short, varied-width general culinary fallbacks
        val fallbacks = if (isUkrainian) {
            listOf(
                "Заміна вершків",
                "Соковите м'ясо",
                "Соус до пасти",
                "Що до чаю?",
                "Баланс смаку",
                "Вечеря з куркою",
                "Швидкий салат",
                "Ідея з сиру",
            )
        } else {
            listOf(
                "Cream swap",
                "Juicy meat tip",
                "Quick pasta sauce",
                "Tea-time bake",
                "Balance flavor",
                "Chicken dinner",
                "Crisp salad",
                "Cheese idea",
            )
        }
        prompts.addAll(fallbacks)

        return prompts.toList()
    }

    fun sliceForPage(
        pool: List<String>,
        page: Int,
        batchSize: Int = 6,
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceAtLeast(1).coerceAtMost(pool.size)
        val safePage = page.coerceAtLeast(0)
        val start = (safePage * safeBatch) % pool.size
        return List(safeBatch) { idx -> pool[(start + idx) % pool.size] }.distinct()
    }

    private fun shortenDishName(raw: String): String {
        val core = DishMetadataPolicy.resolveDishCore(raw)
        val clean = core.ifBlank { raw.trim().split(Regex("\\s+")).firstOrNull().orEmpty() }
        return if (clean.length <= 14) clean else clean.take(14)
    }
}
