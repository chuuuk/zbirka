package ua.zbirka.app.domain.usecase

import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.policy.PortionScaler

/**
 * Rescales a recipe's ingredients for the requested serving count.
 */
class RescaleRecipeUseCase : DomainUseCase {
    operator fun invoke(recipe: Recipe, targetServings: Int): Recipe {
        return PortionScaler.scaleRecipe(recipe, targetServings)
    }
}
