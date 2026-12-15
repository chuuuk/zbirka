package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Step

/**
 * Pure Kotlin matcher that extracts the subset of scaled recipe ingredients referenced
 * in a specific cooking [Step], handling Ukrainian and English inflections via stem matching,
 * avoiding redundant repetition of already-prepped primary ingredients on later thermal/assembly
 * steps, while always including reusable staples (oils, butter, water, salt, herbs) when explicitly
 * referenced in the step text.
 * Zero Android/Compose imports.
 */
object StepIngredientMatcher : DomainPolicy {

    private val stopTokens = setOf(
        "для", "або", "під", "над", "без", "при", "про", "що", "який", "яка", "які",
        "the", "and", "for", "with", "into", "from", "some", "fresh", "large", "small",
        "свіжий", "свіжа", "свіжі", "свіжого", "великий", "велика", "маленький", "дрібний",
        "сухий", "суха", "сухі", "теплий", "тепла", "холодний", "холодна",
        "зелений", "зелена", "зелене", "оливковий", "оливкова", "рослинний", "рослинна",
        "соняшниковий", "соняшникова", "вершковий", "вершкове", "чорний", "червоний",
    )

    private val reusableStapleStems = setOf(
        "олі", "масл", "сіл", "сол", "перц", "перец", "вод", "зелен", "кроп", "петруш",
        "базилік", "часник", "цукр", "цукор", "оцет", "оцт", "лимон", "вершк", "бульйон",
        "oil", "butter", "salt", "pepper", "water", "herb", "parsley", "dill", "basil",
        "garlic", "sugar", "vinegar", "lemon", "cream", "broth", "stock",
    )

    private val prepActionKeywords = setOf(
        "наріж", "поріж", "подрібн", "натр", "почист", "очист", "промий", "замоч", "відмір",
        "зміш", "збий", "заміс", "марин", "chop", "dice", "slice", "mince", "peel", "grate",
        "wash", "rinse", "soak", "marinate", "mix", "whisk", "knead",
    )

    fun matchForStep(
        step: Step,
        scaledIngredients: List<Ingredient>,
        totalSteps: Int = 1,
    ): List<Ingredient> {
        val uniqueIngredients = SmartUnitSuggestionPolicy.deduplicateIngredients(scaledIngredients)
        if (uniqueIngredients.isEmpty()) return emptyList()
        if (totalSteps <= 1) return uniqueIngredients
        return matchExplicitlyReferenced(step, uniqueIngredients)
    }

    /**
     * Sequence-aware step ingredient matching: prevents already-prepped primary ingredients
     * (e.g., meat/vegetables chopped or marinated in an earlier prep step) from repeating
     * redundantly on later thermal/assembly steps, while keeping oils, liquids, herbs, and
     * newly introduced ingredients whenever explicitly referenced in the current step.
     */
    fun matchForStepInSequence(
        steps: List<Step>,
        stepIndex: Int,
        scaledIngredients: List<Ingredient>,
    ): List<Ingredient> {
        val uniqueIngredients = SmartUnitSuggestionPolicy.deduplicateIngredients(scaledIngredients)
        if (uniqueIngredients.isEmpty() || steps.isEmpty()) return emptyList()
        if (steps.size <= 1) return uniqueIngredients
        val safeIdx = stepIndex.coerceIn(0, steps.lastIndex)
        val currentStep = steps[safeIdx]
        val currentMatched = matchExplicitlyReferenced(currentStep, uniqueIngredients)
        if (safeIdx == 0) return currentMatched

        // Collect non-staple ingredients already introduced in earlier steps
        val previouslyPreppedPrimary = mutableSetOf<String>()
        for (i in 0 until safeIdx) {
            val earlierStep = steps[i]
            val earlierNorm = UkrainianSearchNormalizer.normalize("${earlierStep.title.orEmpty()} ${earlierStep.instruction}")
            val isPrepOrEarlierUse = i == 0 || prepActionKeywords.any { earlierNorm.contains(it) }
            if (isPrepOrEarlierUse) {
                matchExplicitlyReferenced(earlierStep, uniqueIngredients).forEach { ing ->
                    if (!isReusableStaple(ing.name)) {
                        previouslyPreppedPrimary += UkrainianSearchNormalizer.normalize(ing.name)
                    }
                }
            }
        }

        return currentMatched.filter { ing ->
            isReusableStaple(ing.name) ||
                UkrainianSearchNormalizer.normalize(ing.name) !in previouslyPreppedPrimary
        }
    }

    private fun isReusableStaple(ingredientName: String): Boolean {
        val norm = UkrainianSearchNormalizer.normalize(ingredientName)
        return reusableStapleStems.any { norm.contains(it) }
    }

    private val genericCompoundHeadStems = setOf(
        "соус", "sauce", "олі", "oil", "масл", "butter", "сир", "cheese",
        "перец", "перц", "pepper", "оцет", "оцт", "vinegar", "паст", "paste",
    )

    private fun matchExplicitlyReferenced(
        step: Step,
        scaledIngredients: List<Ingredient>,
    ): List<Ingredient> {
        val rawStepText = "${step.title.orEmpty()} ${step.instruction}".trim()
        if (rawStepText.isBlank()) return emptyList()

        val normalizedStep = UkrainianSearchNormalizer.normalize(rawStepText)
        val stepWords = normalizedStep
            .split(Regex("[^\\p{L}\\p{Nd}]+"))
            .filter { it.length >= 3 }

        return scaledIngredients.filter { ingredient ->
            val normalizedName = UkrainianSearchNormalizer.normalize(ingredient.name)
            if (normalizedName.isBlank()) return@filter false
            if (normalizedStep.contains(normalizedName)) return@filter true

            val nameTokens = normalizedName
                .split(Regex("[^\\p{L}\\p{Nd}]+"))
                .filter { it.length >= 3 && it !in stopTokens }
            if (nameTokens.isEmpty()) return@filter false

            // For compound ingredients (e.g. "Соєвий соус", "Соус чилі"), never match on a generic head noun alone
            val distinctiveTokens = if (nameTokens.size >= 2) {
                nameTokens.filter { tok -> genericCompoundHeadStems.none { tok.startsWith(it) } }
                    .ifEmpty { nameTokens }
            } else {
                nameTokens
            }

            distinctiveTokens.any { token ->
                val stem = when {
                    token.length >= 7 -> token.dropLast(2)
                    token.length >= 4 -> token.dropLast(1)
                    else -> token
                }
                stepWords.any { word ->
                    word == token ||
                        (stem.length >= 3 && word.startsWith(stem)) ||
                        (token.length >= 3 && word.startsWith(token))
                }
            }
        }
    }
}
