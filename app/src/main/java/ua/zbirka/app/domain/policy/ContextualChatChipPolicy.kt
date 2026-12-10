package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin policy generating dynamic, concise, context-aware suggestion chips
 * for Cooking Chat ("Кулінарний чат") based on recently opened recipes, time of day,
 * season, and holiday context, with reliable general culinary fallbacks.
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

        // 1. Recently opened recipe context (concise so chips never clip)
        val cleanRecent = recentRecipeTitles
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(2)
        cleanRecent.forEach { title ->
            val shortTitle = shortenLabel(title, maxChars = 18)
            if (isUkrainian) {
                prompts.add("Що подати до «$shortTitle»?")
                prompts.add("Чим урізноманітнити «$shortTitle»?")
            } else {
                prompts.add("Side dish for $shortTitle?")
                prompts.add("Quick twist on $shortTitle?")
            }
        }

        // 2. Time-of-day culinary prompts
        val timePrompts = if (isUkrainian) {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf(
                    "Сніданок за 15 хвилин",
                    "Ідея ситного сніданку",
                )
                MealPeriod.LUNCH -> listOf(
                    "Легкий обід на сьогодні",
                    "Ідея швидкого супу",
                )
                MealPeriod.DINNER -> listOf(
                    "Вечеря за 25 хвилин",
                    "Вечеря на одній пательні",
                )
                MealPeriod.LATE_PREP -> listOf(
                    "Що підготувати на завтра?",
                    "Легкий вечірній перекус",
                )
            }
        } else {
            when (mealPeriod) {
                MealPeriod.BREAKFAST -> listOf(
                    "15-minute breakfast idea",
                    "High-protein breakfast",
                )
                MealPeriod.LUNCH -> listOf(
                    "Light lunch for today",
                    "Quick soup idea",
                )
                MealPeriod.DINNER -> listOf(
                    "25-minute dinner idea",
                    "One-pan dinner tonight",
                )
                MealPeriod.LATE_PREP -> listOf(
                    "What to prep for tomorrow?",
                    "Light late-night snack",
                )
            }
        }
        prompts.addAll(timePrompts)

        // 3. Holiday & seasonal context
        if (isWinterHolidayWindow(month, dayOfMonth)) {
            if (isUkrainian) {
                prompts.add("Ідея до святкового столу")
                prompts.add("Святковий десерт без випічки")
            } else {
                prompts.add("Festive holiday dish idea")
                prompts.add("No-bake holiday dessert")
            }
        }

        val seasonalPrompts = if (isUkrainian) {
            when (season) {
                CulinarySeason.WINTER -> listOf(
                    "Зігріваючий зимовий суп",
                    "Страва з цитрусами чи гарбузом",
                )
                CulinarySeason.SPRING -> listOf(
                    "Весняний салат із зеленню",
                    "Страва з молодими овочами",
                )
                CulinarySeason.SUMMER -> listOf(
                    "Десерт із літніх ягід",
                    "Холодний суп на спеку",
                )
                CulinarySeason.AUTUMN -> listOf(
                    "Страва з гарбузом або грибами",
                    "Ароматна осіння випічка",
                )
            }
        } else {
            when (season) {
                CulinarySeason.WINTER -> listOf(
                    "Cozy winter soup idea",
                    "Citrus or squash recipe",
                )
                CulinarySeason.SPRING -> listOf(
                    "Fresh spring herb salad",
                    "Light spring veggies dish",
                )
                CulinarySeason.SUMMER -> listOf(
                    "Summer berry dessert",
                    "Chilled soup for hot days",
                )
                CulinarySeason.AUTUMN -> listOf(
                    "Pumpkin or mushroom dish",
                    "Warm autumn baking idea",
                )
            }
        }
        prompts.addAll(seasonalPrompts)

        // 4. Reliable general culinary fallbacks
        val fallbacks = if (isUkrainian) {
            listOf(
                "Чим замінити вершки у соусі?",
                "Як зробити м'ясо соковитим?",
                "Швидкий соус до пасти",
                "Що спекти до чаю?",
                "Як збалансувати смак страви?",
                "Ідея вечері з куркою",
            )
        } else {
            listOf(
                "Cream substitute in sauce?",
                "How to keep meat juicy?",
                "Quick pasta sauce idea",
                "Easy bake for tea time?",
                "How to balance dish flavors?",
                "Easy chicken dinner idea",
            )
        }
        prompts.addAll(fallbacks)

        return prompts.toList()
    }

    fun sliceForPage(
        pool: List<String>,
        page: Int,
        batchSize: Int = 5,
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceAtLeast(1).coerceAtMost(pool.size)
        val safePage = page.coerceAtLeast(0)
        val start = (safePage * safeBatch) % pool.size
        return List(safeBatch) { idx -> pool[(start + idx) % pool.size] }
    }

    private fun shortenLabel(raw: String, maxChars: Int): String {
        val trimmed = raw.trim()
        if (trimmed.length <= maxChars) return trimmed
        return trimmed.take(maxChars - 1).trimEnd() + "…"
    }
}
