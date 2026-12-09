package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Step

/**
 * Pure Kotlin policy determining whether a recipe step represents active thermal cooking
 * (boiling, frying, baking, simmering, stewing, roasting, grilling, steaming) versus
 * pure prep work (chopping, mixing, marinating, resting). Timers are shown only for
 * active cooking steps.
 */
object ActiveCookingTimerPolicy : DomainPolicy {

    private val activeCookingPatterns = listOf(
        // Ukrainian thermal cooking stems & phrases
        "вар", "кип", "тушк", "смаж", "підсмаж", "обсмаж",
        "запік", "запеч", "випік", "випеч", "печ", "пект", "том",
        "пасер", "бланшу", "карамеліз", "випаров", "гриль",
        "духовк", "духовц", "сковор", "пательн", "на вогн", "на плиті",
        "аерогриль", "мультиварк", "на пару", "прогрі", "розігрі", "готуй", "готува",
        // English thermal cooking verbs & equipment
        "cook", "boil", "simmer", "fry", "saute", "sauté", "bake", "roast",
        "stew", "braise", "grill", "steam", "poach", "broil", "sear",
        "toast", "caramelize", "blanch", "oven", "skillet", "air fryer", "stovetop",
    )

    private val purePrepOnlyPatterns = listOf(
        // Ukrainian prep / passive rest stems
        "наріж", "поріж", "наріза", "шинку", "натер", "натри",
        "зміша", "переміша", "збий", "збива", "марину", "замарину",
        "насто", "відпоч", "охолод", "остуд", "холодильн", "морозильн",
        "замоч", "промий", "очист", "почист", "посип", "прикрас", "подава",
        // English prep / passive rest stems
        "chop", "dice", "slice", "mince", "grate", "peel", "rinse", "wash",
        "mix", "stir", "whisk", "fold", "marinate", "rest", "chill",
        "refrigerate", "freeze", "soak", "garnish", "serve",
    )

    fun shouldShowTimer(step: Step): Boolean {
        val seconds = step.timerSeconds ?: return false
        if (seconds <= 0) return false
        return isActiveCookingText(listOfNotNull(step.title, step.instruction).joinToString(" "))
    }

    fun isActiveCookingText(rawText: String): Boolean {
        val text = rawText.trim().lowercase()
        if (text.isEmpty()) return false
        val hasCookingVerb = activeCookingPatterns.any { token -> text.contains(token) }
        if (hasCookingVerb) return true
        val hasPrepOnly = purePrepOnlyPatterns.any { token -> text.contains(token) }
        return !hasPrepOnly && false
    }
}
