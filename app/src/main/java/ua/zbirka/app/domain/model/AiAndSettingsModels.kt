package ua.zbirka.app.domain.model

enum class ConfidenceLevel {
    HIGH,
    LOW,
}

enum class ImportConflictTarget {
    TITLE,
    INGREDIENT,
    STEP,
    SERVINGS,
    TIME,
    GENERAL,
}

data class ImportConflict(
    val id: String,
    val target: ImportConflictTarget,
    val targetIndex: Int? = null,
    val confidence: ConfidenceLevel,
    val message: String,
    val suggestedValue: String? = null,
)

data class ReviewDraft(
    val draft: RecipeDraft,
    val conflicts: List<ImportConflict> = emptyList(),
    val sourceSummary: String? = null,
) {
    val hasLowConfidenceItems: Boolean
        get() = conflicts.any { it.confidence == ConfidenceLevel.LOW }

    val extractedIngredientCount: Int
        get() = draft.ingredientGroups.sumOf { it.ingredients.size }

    val extractedStepCount: Int
        get() = draft.steps.size
}

data class DailyRecipeSelection(
    val dateIso: String,
    val recipeId: RecipeId,
    val reason: String? = null,
    val isAiPicked: Boolean = false,
)

enum class ThemeModePreference {
    LIGHT,
    LAVENDER,
    MINT,
    BURGUNDY,
    DARK,
    OLED,
    SYSTEM,
}

enum class AccentPreference {
    PERSIMMON,
    BLUE,
    LIME,
    LAVENDER,
    MINT,
    LEMON,
}

enum class RecipeViewMode {
    GRID,
    LIST,
}

enum class ListDensity {
    COMFORTABLE,
    COMPACT,
}

data class AppSettings(
    val themeMode: ThemeModePreference = ThemeModePreference.LIGHT,
    val accent: AccentPreference = AccentPreference.PERSIMMON,
    val viewMode: RecipeViewMode = RecipeViewMode.GRID,
    val gridColumns: Int = 2,
    val listDensity: ListDensity = ListDensity.COMFORTABLE,
    val language: AppLocale = AppLocale.System,
    val dailyRecipeEnabled: Boolean = true,
    val alwaysShowReview: Boolean = true,
    val aiModelName: String = "gemini-3.5-flash-lite",
    val recognitionLanguage: AppLocale = AppLocale.System,
    val aiOnboardingDismissed: Boolean = false,
    val sortOption: RecipeSortOption = RecipeSortOption.RECENT,
    val favoritesOnlyFilter: Boolean = false,
    val selectedTagFilter: String? = null,
    val selectedCustomListId: String? = null,
)
