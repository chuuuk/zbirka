package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Step

/**
 * Pure Kotlin matcher that extracts the subset of scaled recipe ingredients referenced
 * in a specific cooking [Step], handling Ukrainian and English inflections via stem matching.
 * Zero Android/Compose imports.
 */
object StepIngredientMatcher : DomainPolicy {

    private val stopTokens = setOf(
        "для", "або", "під", "над", "без", "при", "про", "що", "який", "яка", "які",
        "the", "and", "for", "with", "into", "from", "some", "fresh", "large", "small",
        "свіжий", "свіжа", "свіжі", "свіжого", "великий", "велика", "маленький", "дрібний",
        "сухий", "суха", "сухі", "теплий", "тепла", "холодний", "холодна",
    )

    fun matchForStep(
        step: Step,
        scaledIngredients: List<Ingredient>,
        totalSteps: Int = 1,
    ): List<Ingredient> {
        if (scaledIngredients.isEmpty()) return emptyList()
        if (totalSteps <= 1) return scaledIngredients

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

            nameTokens.any { token ->
                val stem = when {
                    token.length >= 7 -> token.dropLast(2)
                    token.length >= 5 -> token.dropLast(1)
                    else -> token
                }
                stepWords.any { word ->
                    word == token ||
                        (stem.length >= 4 && word.startsWith(stem)) ||
                        (token.length >= 4 && word.startsWith(token))
                }
            }
        }
    }
}
