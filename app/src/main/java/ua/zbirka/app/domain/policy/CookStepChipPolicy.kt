package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Step

/**
 * Pure Kotlin policy generating step-specific quick-question chips for Cooking Mode's
 * embedded AI assistant ("Кулінарний помічник"). Adapts dynamically to the active step's
 * actions/techniques, timer presence, step position, and mentioned ingredients.
 * Zero Android/Compose imports.
 */
object CookStepChipPolicy {

    fun buildStepPrompts(
        step: Step,
        stepIndex: Int,
        totalSteps: Int,
        ingredients: List<Ingredient>,
        isUkrainian: Boolean,
    ): List<String> {
        val prompts = LinkedHashSet<String>()
        val rawStepText = "${step.title.orEmpty()} ${step.instruction}".trim()
        val normalizedStep = UkrainianSearchNormalizer.normalize(rawStepText)

        // 1. Mentioned ingredients in the current step (fuzzy stem match for Ukrainian & English inflections)
        val mentionedIngredients = findMentionedIngredients(normalizedStep, ingredients)
        mentionedIngredients.take(2).forEach { ingredient ->
            val shortName = shortenLabel(ingredient.name, maxChars = 16)
            if (isUkrainian) {
                val inflected = UkrainianCaseInflector.toAccusative(shortName)
                prompts.add("Чим замінити $inflected?")
            } else {
                prompts.add("Swap for $shortName?")
            }
        }

        // 2. Cooking technique / action detection for the current step
        if (containsAny(normalizedStep, "смаж", "обсмаж", "пательн", "сковорід", "fry", "saute", "sear", "skillet", "pan")) {
            if (isUkrainian) {
                prompts.add("Який вогонь для обсмаження?")
                prompts.add("Як не пересушити на пательні?")
            } else {
                prompts.add("What heat for searing?")
                prompts.add("How not to dry it out?")
            }
        }
        if (containsAny(normalizedStep, "запік", "духовк", "випік", "деко", "bake", "roast", "oven", "broil")) {
            if (isUkrainian) {
                prompts.add("Як перевірити готовність?")
                prompts.add("Температура без конвекції?")
            } else {
                prompts.add("How to check doneness?")
                prompts.add("Temp without convection?")
            }
        }
        if (containsAny(normalizedStep, "вар", "кип", "тушк", "бульйон", "каструл", "boil", "simmer", "stew", "braise", "pot")) {
            if (isUkrainian) {
                prompts.add("Чи накривати кришкою?")
                prompts.add("Який рівень кипіння потрібен?")
            } else {
                prompts.add("Should I cover with a lid?")
                prompts.add("Gentle simmer or boil?")
            }
        }
        if (containsAny(normalizedStep, "тіст", "збит", "збий", "міси", "переміш", "міксер", "dough", "knead", "whisk", "beat", "fold", "mix")) {
            if (isUkrainian) {
                prompts.add("Яка консистенція має бути?")
                prompts.add("Як не перебити масу?")
            } else {
                prompts.add("What texture should it be?")
                prompts.add("How not to overmix?")
            }
        }
        if (containsAny(normalizedStep, "наріж", "подрібн", "натр", "почист", "шатку", "chop", "dice", "slice", "mince", "grate", "peel")) {
            if (isUkrainian) {
                prompts.add("Наскільки дрібно нарізати?")
                prompts.add("Як швидше підготувати?")
            } else {
                prompts.add("How finely to chop?")
                prompts.add("Faster prep shortcut?")
            }
        }
        if (containsAny(normalizedStep, "соус", "спец", "сіль", "перець", "маринад", "полив", "sauce", "season", "marinade", "glaze", "dressing")) {
            if (isUkrainian) {
                prompts.add("Як збалансувати смак?")
                prompts.add("Як загустити без грудочок?")
            } else {
                prompts.add("How to balance flavor?")
                prompts.add("Thicken without lumps?")
            }
        }

        // 3. Timer or step-position contextual cues
        if ((step.timerSeconds ?: 0) > 0) {
            if (isUkrainian) {
                prompts.add("Як перевірити готовність раніше?")
            } else {
                prompts.add("How to check doneness early?")
            }
        }
        if (stepIndex == 0) {
            if (isUkrainian) {
                prompts.add("Що підготувати для цього кроку?")
            } else {
                prompts.add("What to prep for this step?")
            }
        } else if (totalSteps > 1 && stepIndex == totalSteps - 1) {
            if (isUkrainian) {
                prompts.add("Як краще подати страву?")
            } else {
                prompts.add("Best way to serve this?")
            }
        }

        // 4. Step-specific fallback prompts if the step text is very short
        val fallbacks = if (isUkrainian) {
            listOf(
                "Головний нюанс кроку ${stepIndex + 1}?",
                "Як уникнути помилки тут?",
                "Чи можна спростити цей крок?",
                "Як перевірити готовність?",
            )
        } else {
            listOf(
                "Key tip for step ${stepIndex + 1}?",
                "Common mistake to avoid?",
                "Can I simplify this step?",
                "How do I know it's ready?",
            )
        }
        prompts.addAll(fallbacks)

        return prompts.toList()
    }

    fun sliceForPage(
        pool: List<String>,
        page: Int,
        batchSize: Int = 3,
    ): List<String> {
        if (pool.isEmpty()) return emptyList()
        val safeBatch = batchSize.coerceAtLeast(1).coerceAtMost(pool.size)
        val safePage = page.coerceAtLeast(0)
        val start = (safePage * safeBatch) % pool.size
        return List(safeBatch) { idx -> pool[(start + idx) % pool.size] }
    }

    private fun findMentionedIngredients(
        normalizedStep: String,
        ingredients: List<Ingredient>,
    ): List<Ingredient> {
        if (normalizedStep.isBlank() || ingredients.isEmpty()) return emptyList()
        return ingredients.filter { ingredient ->
            val normalizedName = UkrainianSearchNormalizer.normalize(ingredient.name)
            val tokens = normalizedName.split(Regex("\\s+")).filter { it.length >= 3 }
            tokens.any { token ->
                val stem = if (token.length >= 5) token.dropLast(1) else token
                normalizedStep.contains(stem)
            }
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }

    private fun shortenLabel(raw: String, maxChars: Int): String {
        val trimmed = raw.trim()
        if (trimmed.length <= maxChars) return trimmed
        return trimmed.take(maxChars - 1).trimEnd() + "…"
    }
}
