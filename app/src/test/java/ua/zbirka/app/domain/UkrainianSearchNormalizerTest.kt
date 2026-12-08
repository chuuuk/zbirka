package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeFilter
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeSortOption
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.usecase.FilterAndSortRecipesUseCase

class UkrainianSearchNormalizerTest {

    @Test
    fun normalizesApostrophesAndLenientG() {
        val variants = listOf("м'ясо", "мʼясо", "м’ясо", "мясо")
        val normalized = variants.map { UkrainianSearchNormalizer.normalize(it) }.toSet()
        assertEquals(1, normalized.size)

        assertEquals(
            UkrainianSearchNormalizer.normalize("Аґрус"),
            UkrainianSearchNormalizer.normalize("агрус"),
        )
        assertEquals(
            UkrainianSearchNormalizer.normalize("Crème brûlée"),
            UkrainianSearchNormalizer.normalize("creme brulee"),
        )
    }

    @Test
    fun buildsMultiTermFtsPrefixQuery() {
        assertEquals(
            "борщ* AND пампуш*",
            UkrainianSearchNormalizer.buildFtsPrefixQuery("Борщ, пампуш!"),
        )
    }

    @Test
    fun matchesAllTermsAcrossFieldsWithPrefixAndLenientG() {
        assertTrue(
            UkrainianSearchNormalizer.matchesAllTerms(
                query = "агрус мʼяс",
                "Качка з аґрусом",
                "Соковите м'ясо качки",
            ),
        )
        assertFalse(
            UkrainianSearchNormalizer.matchesAllTerms(
                query = "агрус сир",
                "Качка з аґрусом",
                "Соковите м'ясо качки",
            ),
        )
    }

    @Test
    fun filterAndSortRecipesUseCaseFiltersByQueryTagFavoritesAndSorts() {
        val borscht = Recipe(
            id = RecipeId("1"),
            title = "Борщ з пампушками",
            prepTimeMinutes = 20,
            cookTimeMinutes = 70,
            isFavorite = false,
            tags = listOf(Tag("t1", "Супи")),
            ingredientGroups = listOf(
                IngredientGroup(ingredients = listOf(Ingredient(name = "Буряк"))),
            ),
            updatedAtEpochMs = 100L,
        )
        val syrnyky = Recipe(
            id = RecipeId("2"),
            title = "Сирники з ягодами",
            prepTimeMinutes = 10,
            cookTimeMinutes = 15,
            isFavorite = true,
            tags = listOf(Tag("t2", "Сніданки")),
            ingredientGroups = listOf(
                IngredientGroup(ingredients = listOf(Ingredient(name = "Сир кисломолочний"))),
            ),
            updatedAtEpochMs = 200L,
        )

        val useCase = FilterAndSortRecipesUseCase()

        val byIngredient = useCase(listOf(borscht, syrnyky), RecipeFilter(query = "буряк"))
        assertEquals(listOf(borscht.id), byIngredient.map { it.id })

        val byFavorites = useCase(listOf(borscht, syrnyky), RecipeFilter(favoritesOnly = true))
        assertEquals(listOf(syrnyky.id), byFavorites.map { it.id })

        val byTime = useCase(listOf(borscht, syrnyky), RecipeFilter(sortOption = RecipeSortOption.TIME))
        assertEquals(listOf(syrnyky.id, borscht.id), byTime.map { it.id })

        val byTag = useCase(listOf(borscht, syrnyky), RecipeFilter(selectedTag = "сніданки"))
        assertEquals(listOf(syrnyky.id), byTag.map { it.id })
    }
}
