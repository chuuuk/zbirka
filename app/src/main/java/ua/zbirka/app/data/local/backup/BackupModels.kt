package ua.zbirka.app.data.local.backup

import kotlinx.serialization.Serializable

/**
 * Versioned backup schema for JSON and ZIP export/restore.
 * Strictly excludes API keys and any secret credentials.
 */
@Serializable
data class ZbirkaBackupPackage(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMs: Long,
    val recipes: List<BackupRecipe> = emptyList(),
    val menus: List<BackupMenu> = emptyList(),
    val settings: BackupNonSecretSettings? = null,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@Serializable
data class BackupNonSecretSettings(
    val themeMode: String,
    val accent: String,
    val viewMode: String,
    val gridColumns: Int,
    val listDensity: String,
    val language: String,
    val dailyRecipeEnabled: Boolean,
    val alwaysShowReview: Boolean,
    val aiModelName: String,
    val recognitionLanguage: String,
)

@Serializable
data class BackupRecipe(
    val id: String,
    val title: String,
    val description: String = "",
    val type: String = "DISH",
    val difficulty: String = "MEDIUM",
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val servings: Int = 2,
    val coverImagePath: String? = null,
    val sourceType: String = "MANUAL",
    val sourceUrl: String? = null,
    val sourceLabel: String? = null,
    val isFavorite: Boolean = false,
    val ingredientGroups: List<BackupIngredientGroup> = emptyList(),
    val steps: List<BackupStep> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val linkedRecipes: List<BackupRecipeLink> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupIngredientGroup(
    val title: String? = null,
    val ingredients: List<BackupIngredient> = emptyList(),
)

@Serializable
data class BackupIngredient(
    val id: String = "",
    val name: String,
    val normalizedName: String = "",
    val amount: Double? = null,
    val amountMax: Double? = null,
    val unit: String? = null,
    val customUnit: String? = null,
    val note: String? = null,
    val originalRaw: String? = null,
)

@Serializable
data class BackupStep(
    val order: Int,
    val title: String? = null,
    val instruction: String,
    val timerSeconds: Int? = null,
)

@Serializable
data class BackupTag(
    val id: String,
    val name: String,
    val normalizedName: String = "",
)

@Serializable
data class BackupRecipeLink(
    val linkedRecipeId: String,
    val label: String? = null,
)

@Serializable
data class BackupMenu(
    val id: String,
    val title: String,
    val eventDateIso: String? = null,
    val guestCount: Int = 4,
    val notes: String = "",
    val courses: List<BackupMenuCourse> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupMenuCourse(
    val id: String,
    val title: String,
    val order: Int,
    val dishes: List<BackupMenuDish> = emptyList(),
)

@Serializable
data class BackupMenuDish(
    val recipeId: String,
    val order: Int,
    val servingsOverride: Int? = null,
    val note: String? = null,
    val ingredients: List<BackupIngredient> = emptyList(),
)

@Serializable
data class DraftPayloadDto(
    val id: String,
    val title: String = "",
    val description: String = "",
    val type: String = "DISH",
    val difficulty: String = "MEDIUM",
    val prepTimeMinutes: Int? = null,
    val cookTimeMinutes: Int? = null,
    val servings: Int? = null,
    val coverImagePath: String? = null,
    val sourceType: String = "MANUAL",
    val sourceUrl: String? = null,
    val rawInputText: String? = null,
    val ingredientGroups: List<BackupIngredientGroup> = emptyList(),
    val steps: List<BackupStep> = emptyList(),
    val tags: List<BackupTag> = emptyList(),
    val linkedRecipeIds: List<String> = emptyList(),
    val updatedAtEpochMs: Long = 0L,
)
