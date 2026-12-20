package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import java.util.UUID

/**
 * Pure Kotlin policy governing menu dish linking (strictly without creating empty stub recipes),
 * semantic matching against existing library recipes, duration estimation, and context-aware
 * mascot tips for the redesigned Menu Hub, Create/Edit Menu, and Menu Detail screens.
 * Zero Android/Compose imports.
 */
object MenuDishLinkPolicy : DomainPolicy {

    const val UNLINKED_PREFIX = "menu_item:"
    private const val META_SEPARATOR = "||"

    fun isUnlinkedId(recipeId: RecipeId): Boolean =
        recipeId.value.startsWith(UNLINKED_PREFIX)

    fun isLinkedToExistingRecipe(
        dish: MenuDish,
        recipesById: Map<RecipeId, Recipe>,
    ): Boolean {
        if (isUnlinkedId(dish.recipeId)) return false
        val recipe = recipesById[dish.recipeId] ?: return false
        return !recipe.isEmptyStub
    }

    fun capitalizeFirst(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return trimmed.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase() else ch.toString()
        }
    }

    fun createUnlinkedDish(
        title: String,
        order: Int,
        servingsOverride: Int? = null,
        quantityLabel: String? = null,
        isCooked: Boolean = false,
    ): MenuDish {
        val cleanTitle = capitalizeFirst(title)
        val cleanQty = quantityLabel?.trim()?.takeIf { it.isNotEmpty() }
        val encodedNote = if (cleanQty != null) "$cleanTitle$META_SEPARATOR$cleanQty" else cleanTitle
        return MenuDish(
            recipeId = RecipeId("$UNLINKED_PREFIX${UUID.randomUUID()}"),
            order = order,
            servingsOverride = servingsOverride,
            note = encodedNote,
            isCooked = isCooked,
        )
    }

    fun renameUnlinkedDish(dish: MenuDish, newTitle: String): MenuDish {
        val cleanTitle = capitalizeFirst(newTitle)
        if (cleanTitle.isEmpty()) return dish
        val rawNote = dish.note?.trim().orEmpty()
        val existingQty = if (rawNote.contains(META_SEPARATOR)) {
            rawNote.substringAfter(META_SEPARATOR).trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }
        val encoded = if (existingQty != null) "$cleanTitle$META_SEPARATOR$existingQty" else cleanTitle
        return dish.copy(note = encoded)
    }

    fun resolveDishTitle(
        dish: MenuDish,
        recipesById: Map<RecipeId, Recipe>,
    ): String {
        val linked = recipesById[dish.recipeId]
        if (linked != null && linked.title.isNotBlank()) return capitalizeFirst(linked.title)
        val rawNote = dish.note?.trim().orEmpty()
        if (rawNote.isNotEmpty()) {
            return capitalizeFirst(rawNote.substringBefore(META_SEPARATOR))
        }
        return ""
    }

    fun resolveQuantityLabel(
        dish: MenuDish,
        defaultGuestCount: Int,
    ): String {
        val rawNote = dish.note?.trim().orEmpty()
        if (rawNote.contains(META_SEPARATOR)) {
            val custom = rawNote.substringAfter(META_SEPARATOR).trim()
            if (custom.isNotEmpty()) return "×$custom"
        }
        val count = (dish.servingsOverride ?: defaultGuestCount).coerceAtLeast(1)
        return "×$count"
    }

    /**
     * Matches a dish title against existing non-empty recipes in the user's Zbirka library
     * using normalized exact match first, then high-confidence token overlap.
     * Returns null when no genuine library recipe matches (never creates a placeholder recipe).
     */
    fun findBestMatchingRecipe(
        dishTitle: String,
        libraryRecipes: List<Recipe>,
    ): Recipe? {
        val clean = dishTitle.trim()
        if (clean.isEmpty()) return null
        val normQuery = UkrainianSearchNormalizer.normalize(clean)
        val realRecipes = libraryRecipes.filterNot { it.isEmptyStub }
        if (realRecipes.isEmpty()) return null

        // 1. Exact normalized title match
        realRecipes.firstOrNull {
            UkrainianSearchNormalizer.normalize(it.title) == normQuery
        }?.let { return it }

        // 2. Substring / token-overlap match for concise dish names (e.g., "Олів'є" -> "Салат Олів'є")
        val queryTokens = tokenize(normQuery)
        if (queryTokens.isEmpty()) return null

        var bestMatch: Recipe? = null
        var bestScore = 0.0
        for (recipe in realRecipes) {
            val normTitle = UkrainianSearchNormalizer.normalize(recipe.title)
            val titleTokens = tokenize(normTitle)
            if (titleTokens.isEmpty()) continue

            val intersection = queryTokens.count { qt ->
                titleTokens.any { tt ->
                    tt == qt || (qt.length >= 4 && tt.startsWith(qt)) || (tt.length >= 4 && qt.startsWith(tt))
                }
            }
            val coverage = intersection.toDouble() / queryTokens.size.toDouble()
            val precision = intersection.toDouble() / titleTokens.size.toDouble()
            val score = (coverage * 0.7) + (precision * 0.3)
            if (coverage >= 0.8 && score > bestScore) {
                bestScore = score
                bestMatch = recipe
            }
        }
        return if (bestScore >= 0.65) bestMatch else null
    }

    /**
     * Returns up to [limit] matching non-empty library recipes for live manual dish search
     * (minimum 2 characters after normalization), ranked with exact/prefix matches first.
     */
    fun findMatchingRecipesForQuery(
        query: String,
        libraryRecipes: List<Recipe>,
        limit: Int = 4,
    ): List<Recipe> {
        val normQuery = UkrainianSearchNormalizer.normalize(query)
        if (normQuery.length < 2) return emptyList()
        return libraryRecipes
            .asSequence()
            .filterNot { it.isEmptyStub }
            .mapNotNull { recipe ->
                val normTitle = UkrainianSearchNormalizer.normalize(recipe.title)
                val rank = when {
                    normTitle == normQuery -> 0
                    normTitle.startsWith(normQuery) -> 1
                    normTitle.contains(normQuery) -> 2
                    else -> return@mapNotNull null
                }
                rank to recipe
            }
            .sortedWith(compareBy({ it.first }, { it.second.title.length }, { it.second.title.lowercase() }))
            .map { it.second }
            .take(limit)
            .toList()
    }

    fun isDrinksCourse(course: MenuCourse): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(course.title)
        return norm.contains("напо") || norm.contains("drink") || norm.contains("beverag")
    }

    fun isDessertsCourse(course: MenuCourse): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(course.title)
        return norm.contains("десерт") || norm.contains("солодк") || norm.contains("dessert") || norm.contains("sweet")
    }

    fun estimateTotalMinutes(
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
    ): Int {
        var total = 0
        for (course in menu.courses) {
            val isDrink = isDrinksCourse(course)
            for (dish in course.dishes) {
                val linked = recipesById[dish.recipeId]
                total += when {
                    linked != null && linked.totalTimeMinutes > 0 -> linked.totalTimeMinutes
                    isDrink -> 10
                    else -> 25
                }
            }
        }
        return total
    }

    fun formatApproxDuration(totalMinutes: Int, isUkrainian: Boolean): String {
        if (totalMinutes <= 0) return if (isUkrainian) "≈ 30 хв" else "≈ 30 min"
        if (totalMinutes < 60) {
            return if (isUkrainian) "≈ $totalMinutes хв" else "≈ $totalMinutes min"
        }
        val halfHours = ((totalMinutes + 15) / 30).coerceAtLeast(2)
        val hours = halfHours / 2
        val hasHalf = (halfHours % 2) == 1
        return if (isUkrainian) {
            if (hasHalf) "≈ $hours,5 год" else "≈ $hours год"
        } else {
            if (hasHalf) "≈ $hours.5 h" else "≈ $hours h"
        }
    }

    private val portionedDishHints = listOf(
        "по-француз", "стейк", "котлет", "бургер", "бутерброд", "брускет", "тарталет",
        "жульєн", "жульен", "канапе", "шашлик", "відбивн", "голубц", "сирник", "млинц",
        "налисник", "вареник", "пельмен", "еклер", "тістечк", "мафін", "кекс", "круасан",
        "steak", "cutlet", "burger", "sandwich", "bruschetta", "tartlet", "julienne",
        "canape", "skewer", "schnitzel", "pancake", "muffin", "cupcake", "eclair",
    )

    private val sharedDishHints = listOf(
        "салат", "олів", "шуб", "цезар", "вінегрет", "грецьк", "картопл", "пюре",
        "гарнір", "рис", "гречк", "курка ціл", "качка", "індичк", "пиріг", "торт",
        "холодец", "борщ", "суп", "узвар", "компот", "морс", "нарізк",
        "salad", "olivier", "potato", "mash", "side", "whole chicken", "duck", "pie", "cake", "soup",
    )

    /**
     * Classifies a dish as Portioned/Individual (shows ×N count badge) vs Shared Table Dish
     * (hides ×N badge while still scaling ingredients proportionally with guest count).
     */
    fun isPortionedDish(
        dish: MenuDish,
        recipesById: Map<RecipeId, Recipe>,
    ): Boolean {
        dish.isPortionedOverride?.let { return it }
        val title = resolveDishTitle(dish, recipesById)
        val norm = UkrainianSearchNormalizer.normalize(title)
        if (norm.isBlank()) return false
        if (portionedDishHints.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) return true
        if (sharedDishHints.any { norm.contains(UkrainianSearchNormalizer.normalize(it)) }) return false
        return false
    }

    private val ukGenitiveMonths = listOf(
        "січня", "лютого", "березня", "квітня", "травня", "червня",
        "липня", "серпня", "вересня", "жовтня", "листопада", "грудня",
    )

    private val enMonths = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /**
     * Formats an ISO date string (`YYYY-MM-DD`) into natural human-readable words:
     * `"2026-12-24"` -> `"24 грудня"` (UK) / `"December 24"` (EN).
     */
    fun formatEventDateHuman(eventDateIso: String, isUkrainian: Boolean): String {
        val parts = eventDateIso.trim().split("-")
        if (parts.size != 3) return eventDateIso
        val month = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return eventDateIso
        val day = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return eventDateIso
        return if (isUkrainian) {
            "$day ${ukGenitiveMonths[month - 1]}"
        } else {
            "${enMonths[month - 1]} $day"
        }
    }

    fun hasMeatOrFish(menu: Menu, recipesById: Map<RecipeId, Recipe>): Boolean {
        val normAll = menu.allDishes.joinToString(" ") { dish ->
            val title = resolveDishTitle(dish, recipesById)
            val ings = (dish.ingredients + (dish.recipeId?.let { recipesById[it]?.allIngredients }.orEmpty()))
                .joinToString(" ") { it.name }
            UkrainianSearchNormalizer.normalize("$title $ings")
        }
        return normAll.contains("м'яс") || normAll.contains("мяс") || normAll.contains("свинин") ||
            normAll.contains("яловичин") || normAll.contains("телятин") ||
            normAll.contains("курк") || normAll.contains("куряч") || normAll.contains("качк") ||
            normAll.contains("індичк") || normAll.contains("риб") || normAll.contains("лосос") ||
            normAll.contains("стейк") || normAll.contains("шашлик") || normAll.contains("котлет") ||
            normAll.contains("pork") || normAll.contains("chicken") || normAll.contains("beef") ||
            normAll.contains("fish") || normAll.contains("salmon") || normAll.contains("steak")
    }

    fun hasMakeAheadSaladsOrCakes(menu: Menu, recipesById: Map<RecipeId, Recipe>): Boolean {
        val normAll = menu.allDishes.joinToString(" ") { dish ->
            UkrainianSearchNormalizer.normalize(resolveDishTitle(dish, recipesById))
        }
        return normAll.contains("олів") || normAll.contains("шуб") || normAll.contains("вінегрет") ||
            normAll.contains("холод") || normAll.contains("тіраміс") || normAll.contains("торт") ||
            normAll.contains("медовик") || normAll.contains("наполеон") || normAll.contains("чізкейк") ||
            normAll.contains("olivier") || normAll.contains("tiramisu") || normAll.contains("cheesecake") ||
            normAll.contains("cake")
    }

    fun buildContextualMenuTip(
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
        isUkrainian: Boolean,
    ): String = buildContextualMenuTips(menu, recipesById, isUkrainian).first()

    /**
     * Generates a rich, context-aware list of rotating tips tailored to the menu's actual
     * dishes, categories, event date, and guest count (rotated every 75s on MenuDetailScreen).
     */
    fun buildContextualMenuTips(
        menu: Menu,
        recipesById: Map<RecipeId, Recipe>,
        isUkrainian: Boolean,
    ): List<String> {
        val titles = menu.allDishes.mapNotNull { dish ->
            resolveDishTitle(dish, recipesById).takeIf { it.isNotBlank() }
        }
        val normAll = titles.joinToString(" ") { UkrainianSearchNormalizer.normalize(it) }
        val tips = mutableListOf<String>()

        // 1. Crouton / crispy salads -> dress right before serving
        val croutonSalad = titles.firstOrNull { t ->
            val n = UkrainianSearchNormalizer.normalize(t)
            n.contains("цезар") || n.contains("сухар") || n.contains("caesar") || n.contains("crouton")
        }
        if (croutonSalad != null) {
            tips += if (isUkrainian) {
                "Заправляй «$croutonSalad» і додавай сухарики просто перед подачею, щоб листя й хруст залишились ідеальними."
            } else {
                "Dress “$croutonSalad” and add croutons right before serving so everything stays crisp."
            }
        }

        // 2. Make-ahead salads / layered cakes
        val makeAheadDish = titles.firstOrNull { t ->
            val n = UkrainianSearchNormalizer.normalize(t)
            n.contains("олів") || n.contains("шуб") || n.contains("холод") || n.contains("тіраміс") ||
                n.contains("торт") || n.contains("медовик") || n.contains("наполеон") ||
                n.contains("olivier") || n.contains("tiramisu") || n.contains("cheesecake")
        }
        if (makeAheadDish != null) {
            tips += if (isUkrainian) {
                "$makeAheadDish смачніше, якщо зробити за день — страва встигне настоятися. Почни з неї!"
            } else {
                "$makeAheadDish tastes even better made a day ahead. Start with it!"
            }
        }

        // 3. Sandwiches / bruschetta / tartlets -> assemble shortly before guests arrive
        if (normAll.contains("бутерброд") || normAll.contains("брускет") || normAll.contains("тарталет") ||
            normAll.contains("канапе") || normAll.contains("sandwich") || normAll.contains("bruschetta")
        ) {
            tips += if (isUkrainian) {
                "Збирай бутерброди й брускети за 15–20 хвилин до приходу гостей, щоб хліб не розмок."
            } else {
                "Assemble sandwiches and bruschetta 15–20 minutes before guests arrive so the bread stays crisp."
            }
        }

        // 4. Meat-heavy menu + event date -> thaw a day ahead / suggest fresh veg or drinks
        val hasMeat = normAll.contains("м'яс") || normAll.contains("мяс") || normAll.contains("свинин") ||
            normAll.contains("курк") || normAll.contains("качк") || normAll.contains("стейк") ||
            normAll.contains("шашлик") || normAll.contains("котлет") || normAll.contains("запеч") ||
            normAll.contains("pork") || normAll.contains("chicken") || normAll.contains("beef") || normAll.contains("steak")
        if (hasMeat && !menu.eventDateIso.isNullOrBlank()) {
            val humanDate = formatEventDateHuman(menu.eventDateIso, isUkrainian)
            tips += if (isUkrainian) {
                "Переклади м’ясо з морозилки в холодильник за добу до свята ($humanDate) — так воно розморозиться рівномірно."
            } else {
                "Move meat from the freezer to the fridge a day before the event ($humanDate) for even thawing."
            }
        } else if (hasMeat) {
            tips += if (isUkrainian) {
                "Замаринуй м’ясо з вечора — так основна страва вийде значно соковитішою."
            } else {
                "Marinate the main meat dish the night before for deeper flavor and juicier texture."
            }
        }

        // 5. Missing drinks or fresh greens on meat-heavy menu
        val hasDrinks = menu.courses.any { isDrinksCourse(it) && it.dishes.isNotEmpty() }
        if (hasMeat && !hasDrinks) {
            tips += if (isUkrainian) {
                "Меню ситне й м’ясне — не забудь додати легкі напої або свіжу овочеву нарізку для балансу."
            } else {
                "This is a hearty meat-focused menu — consider adding refreshing drinks or fresh vegetables for balance."
            }
        } else if (hasDrinks) {
            tips += if (isUkrainian) {
                "Постав напої охолоджуватися заздалегідь, щоб перед подачею не шукати лід."
            } else {
                "Chill your drinks well in advance so everything is ready before guests arrive."
            }
        }

        // 6. Larger guest count tip
        if (menu.guestCount >= 6) {
            tips += if (isUkrainian) {
                "На ${menu.guestCount} гостей зручно підготувати всю нарізку та соуси заздалегідь у контейнерах — кухня залишиться чистою."
            } else {
                "For ${menu.guestCount} guests, prep chopping and sauces ahead in containers to keep cooking stress-free."
            }
        }

        // 7. Always include a calm general fallback tip so rotation always has variety
        tips += if (isUkrainian) {
            "Підготуй закуски й нарізку заздалегідь — тоді основні страви вдадуться без метушні."
        } else {
            "Prep starters and chopping ahead of time so the main courses stay stress-free."
        }

        return tips.distinct()
    }

    private fun tokenize(normalized: String): List<String> =
        normalized.split(Regex("[^\\p{L}\\p{Nd}]+")).filter { it.length >= 3 }
}
