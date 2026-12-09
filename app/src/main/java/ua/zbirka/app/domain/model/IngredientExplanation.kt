package ua.zbirka.app.domain.model

/**
 * Plain-language explanation and practical substitutes for an uncommon/specialty ingredient.
 */
data class IngredientExplanation(
    val ingredientName: String,
    val whatItIs: String,
    val substitutes: String,
)
