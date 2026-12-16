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
    CUSTOM,
}

enum class CustomThemeBase {
    LIGHT,
    DARK,
    OLED,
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

enum class AiProvider(
    val id: String,
    val displayName: String,
    val defaultBaseUrl: String,
    val defaultPrimaryModel: String,
    val defaultFallbackModels: List<String>,
    val supportsFilesApi: Boolean = false,
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com",
        defaultPrimaryModel = "gemini-3.5-flash-lite",
        defaultFallbackModels = listOf("gemini-3.5-flash"),
        supportsFilesApi = true,
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultPrimaryModel = "google/gemma-4-31b-it:free",
        defaultFallbackModels = listOf("nvidia/nemotron-3.5-super-vl:free"),
    ),
    GROQ(
        id = "groq",
        displayName = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultPrimaryModel = "llama-3.3-70b-versatile",
        defaultFallbackModels = listOf("meta-llama/llama-4-scout-17b-16e-instruct"),
    ),
    MISTRAL(
        id = "mistral",
        displayName = "Mistral",
        defaultBaseUrl = "https://api.mistral.ai/v1",
        defaultPrimaryModel = "mistral-small-latest",
        defaultFallbackModels = listOf("pixtral-12b-2409"),
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultPrimaryModel = "gpt-4o-mini",
        defaultFallbackModels = listOf("gpt-4.1-mini"),
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultPrimaryModel = "claude-3-5-haiku-latest",
        defaultFallbackModels = listOf("claude-3-5-sonnet-latest"),
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom (OpenAI)",
        defaultBaseUrl = "",
        defaultPrimaryModel = "gpt-4o-mini",
        defaultFallbackModels = emptyList(),
    );

    companion object {
        fun fromIdOrName(raw: String?): AiProvider? {
            val clean = raw?.trim()?.lowercase().orEmpty()
            if (clean.isEmpty()) return null
            return entries.firstOrNull {
                it.id.equals(clean, ignoreCase = true) ||
                    it.name.equals(clean, ignoreCase = true) ||
                    it.displayName.equals(clean, ignoreCase = true)
            }
        }
    }
}

data class AiProviderProfile(
    val primaryModel: String,
    val fallbackModels: List<String> = emptyList(),
    val customBaseUrl: String = "",
    val isVerified: Boolean = false,
)

data class AppSettings(
    val themeMode: ThemeModePreference = ThemeModePreference.LIGHT,
    val accent: AccentPreference = AccentPreference.PERSIMMON,
    val viewMode: RecipeViewMode = RecipeViewMode.GRID,
    val gridColumns: Int = 2,
    val listDensity: ListDensity = ListDensity.COMFORTABLE,
    val language: AppLocale = AppLocale.System,
    val dailyRecipeEnabled: Boolean = true,
    val alwaysShowReview: Boolean = true,
    val aiProvider: AiProvider = AiProvider.GEMINI,
    val aiModelName: String = "gemini-3.5-flash-lite",
    val aiFallbackModels: List<String> = emptyList(),
    val aiCustomBaseUrl: String = "",
    val aiProviderProfiles: Map<AiProvider, AiProviderProfile> = emptyMap(),
    val recognitionLanguage: AppLocale = AppLocale.System,
    val aiOnboardingDismissed: Boolean = false,
    val sortOption: RecipeSortOption = RecipeSortOption.RECENT,
    val favoritesOnlyFilter: Boolean = false,
    val selectedTagFilter: String? = null,
    val selectedCustomListId: String? = null,
    val customAccentArgb: Long = 0xFF3355FFL,
    val customThemeBase: CustomThemeBase = CustomThemeBase.LIGHT,
) {
    fun profileFor(provider: AiProvider): AiProviderProfile {
        aiProviderProfiles[provider]?.let { return it }
        return if (provider == aiProvider) {
            AiProviderProfile(
                primaryModel = aiModelName.ifBlank { provider.defaultPrimaryModel },
                fallbackModels = aiFallbackModels.ifEmpty { provider.defaultFallbackModels },
                customBaseUrl = aiCustomBaseUrl,
                isVerified = false,
            )
        } else {
            AiProviderProfile(
                primaryModel = provider.defaultPrimaryModel,
                fallbackModels = provider.defaultFallbackModels,
                customBaseUrl = "",
                isVerified = false,
            )
        }
    }
}
