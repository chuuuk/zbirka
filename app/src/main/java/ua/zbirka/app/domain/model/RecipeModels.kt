package ua.zbirka.app.domain.model

enum class RecipeType {
    DISH,
    PREP,
}

enum class Difficulty {
    EASY,
    MEDIUM,
    HARD,
}

enum class SourceType {
    MANUAL,
    PHOTO,
    VIDEO,
    LINK,
    TEXT,
    VOICE,
    COMBO,
}

enum class MeasurementUnit {
    G,
    KG,
    ML,
    L,
    TSP,
    TBSP,
    CUP,
    PCS,
    PINCH,
    TO_TASTE,
    CUSTOM,
}

data class Ingredient(
    val id: String = "",
    val name: String,
    val normalizedName: String = "",
    val amount: Double? = null,
    val amountMax: Double? = null,
    val unit: MeasurementUnit? = null,
    val customUnit: String? = null,
    val note: String? = null,
    val originalRaw: String? = null,
    val suggestedUnits: List<String> = emptyList(),
)

data class IngredientGroup(
    val title: String? = null,
    val ingredients: List<Ingredient> = emptyList(),
)

data class Step(
    val order: Int,
    val title: String? = null,
    val instruction: String,
    val timerSeconds: Int? = null,
)

data class Tag(
    val id: String,
    val name: String,
    val normalizedName: String = "",
)

data class RecipeLink(
    val parentRecipeId: RecipeId,
    val linkedRecipeId: RecipeId,
    val label: String? = null,
)

data class Recipe(
    val id: RecipeId,
    val title: String,
    val description: String = "",
    val dishCore: String? = null,
    val dishType: String? = null,
    val type: RecipeType = RecipeType.DISH,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val servings: Int = 2,
    val coverImagePath: String? = null,
    val sourceType: SourceType = SourceType.MANUAL,
    val sourceUrl: String? = null,
    val sourceLabel: String? = null,
    val isFavorite: Boolean = false,
    val ingredientGroups: List<IngredientGroup> = emptyList(),
    val steps: List<Step> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val linkedRecipes: List<RecipeLink> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    val totalTimeMinutes: Int
        get() = (prepTimeMinutes.coerceAtLeast(0) + cookTimeMinutes.coerceAtLeast(0))

    val allIngredients: List<Ingredient>
        get() = ingredientGroups.flatMap { it.ingredients }

    /**
     * True when the recipe is a bare menu-added placeholder with no ingredients, steps, or description.
     */
    val isEmptyStub: Boolean
        get() = allIngredients.isEmpty() && steps.isEmpty() && description.isBlank()

    /**
     * True when the recipe has both ingredients and a general description, making it eligible
     * for "Recipe of the Day" selection and threshold counting.
     */
    val isCompleteForDailyRecipe: Boolean
        get() = allIngredients.isNotEmpty() && description.isNotBlank()
}

data class RecipeDraft(
    val id: DraftId,
    val title: String = "",
    val description: String = "",
    val dishCore: String? = null,
    val dishType: String? = null,
    val type: RecipeType = RecipeType.DISH,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val prepTimeMinutes: Int? = null,
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val servingsEstimated: Boolean = false,
    val coverImagePath: String? = null,
    val sourceType: SourceType = SourceType.MANUAL,
    val sourceUrl: String? = null,
    val rawInputText: String? = null,
    val ingredientGroups: List<IngredientGroup> = emptyList(),
    val steps: List<Step> = emptyList(),
    val tags: List<Tag> = emptyList(),
    val linkedRecipeIds: List<RecipeId> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)

enum class RecipeSortOption {
    RECENT,
    ALPHABETICAL,
    TIME,
    FAVORITES_FIRST,
}

data class RecipeFilter(
    val query: String = "",
    val favoritesOnly: Boolean = false,
    val selectedTag: String? = null,
    val recipeType: RecipeType? = null,
    val sortOption: RecipeSortOption = RecipeSortOption.RECENT,
)
