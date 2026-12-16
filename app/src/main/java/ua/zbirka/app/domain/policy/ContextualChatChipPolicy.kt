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
        recentRecipeTitles: List<String> = emptyList(),
        hourOfDay: Int,
        month: Int,
        dayOfMonth: Int,
        isUkrainian: Boolean,
        dayOfWeek: Int = 1,
    ): List<String> {
        val prompts = LinkedHashSet<String>()
        val mealPeriod = resolveMealPeriod(hourOfDay)
        val season = resolveSeason(month)
        val isWeekend = dayOfWeek == 6 || dayOfWeek == 7

        // 1. Time-of-day culinary prompts (purely contextual, never slicing user recipe titles)
        val timePrompts = if (isUkrainian) {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf("Швидкий сніданок", "Ситний сніданок")
                MealPeriod.LUNCH -> listOf("Ідея для обіду", "Зігріваючий суп")
                MealPeriod.DINNER -> listOf("Вечеря за 20 хв", "Ідея вечері")
                MealPeriod.LATE_PREP -> listOf("Заготовка на завтра", "Легкий перекус")
            }
        } else {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf("Quick breakfast", "Hearty breakfast")
                MealPeriod.LUNCH -> listOf("Lunch idea", "Warming soup")
                MealPeriod.DINNER -> listOf("20-min dinner", "Dinner idea")
                MealPeriod.LATE_PREP -> listOf("Prep for tomorrow", "Light snack")
            }
        }
        prompts.addAll(timePrompts)

        // 2. Weekend prompt
        if (isWeekend) {
            prompts.add(if (isUkrainian) "Випічка на вихідні" else "Weekend baking")
        }

        // 3. Holiday & seasonal prompts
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
                CulinarySeason.WINTER -> listOf("Зігріваючий суп", "Страва з цитрусів")
                CulinarySeason.SPRING -> listOf("Сезонний салат", "Молоді овочі")
                CulinarySeason.SUMMER -> listOf("Сезонний салат", "Літні ягоди")
                CulinarySeason.AUTUMN -> listOf("Страва з гарбуза", "Осіння випічка")
            }
        } else {
            when (season) {
                CulinarySeason.WINTER -> listOf("Warming soup", "Citrus recipe")
                CulinarySeason.SPRING -> listOf("Seasonal salad", "Fresh veggies")
                CulinarySeason.SUMMER -> listOf("Seasonal salad", "Summer berries")
                CulinarySeason.AUTUMN -> listOf("Pumpkin dish", "Autumn baking")
            }
        }
        prompts.addAll(seasonalPrompts)

        // 4. Short, varied-width general culinary fallbacks
        val fallbacks = if (isUkrainian) {
            listOf(
                "Вечеря за 20 хв",
                "Соус до пасти",
                "Соковите м'ясо",
                "Що до чаю?",
                "Заміна вершків",
                "Швидкий салат",
                "Ідея з сиру",
                "Святкова страва",
            )
        } else {
            listOf(
                "20-min dinner",
                "Quick pasta sauce",
                "Juicy meat tip",
                "Tea-time bake",
                "Cream swap",
                "Crisp salad",
                "Cheese idea",
                "Holiday dish",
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
}
