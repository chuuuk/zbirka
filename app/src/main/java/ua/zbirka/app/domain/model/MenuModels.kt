package ua.zbirka.app.domain.model

data class MenuDish(
    val recipeId: RecipeId,
    val order: Int,
    val servingsOverride: Int? = null,
    val note: String? = null,
    val isCooked: Boolean = false,
    val ingredients: List<Ingredient> = emptyList(),
    val isPortionedOverride: Boolean? = null,
)

data class MenuCourse(
    val id: String,
    val title: String,
    val order: Int,
    val dishes: List<MenuDish> = emptyList(),
)

data class Menu(
    val id: MenuId,
    val title: String,
    val eventDateIso: String? = null,
    val guestCount: Int = 4,
    val notes: String = "",
    val courses: List<MenuCourse> = emptyList(),
    val isDraft: Boolean = false,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    val allDishes: List<MenuDish>
        get() = courses.sortedBy { it.order }.flatMap { course -> course.dishes.sortedBy { it.order } }
}

enum class ShoppingScope {
    RECIPE,
    MENU,
}

data class ShoppingItem(
    val id: String,
    val scope: ShoppingScope,
    val scopeId: String,
    val name: String,
    val normalizedName: String,
    val amount: Double? = null,
    val amountMax: Double? = null,
    val unit: MeasurementUnit? = null,
    val customUnit: String? = null,
    val formattedAmount: String = "",
    val note: String? = null,
    val sourceRecipeIds: Set<RecipeId> = emptySet(),
    val isChecked: Boolean = false,
)
