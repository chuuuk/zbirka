package ua.zbirka.app.domain.model

/**
 * Pure Kotlin custom user list model supporting many-to-many recipe membership.
 */
@JvmInline
value class CustomListId(val value: String) {
    init {
        require(value.isNotBlank()) { "CustomListId must not be blank." }
    }
}

data class CustomList(
    val id: CustomListId,
    val name: String,
    val normalizedName: String = "",
    val recipeIds: Set<RecipeId> = emptySet(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
)
