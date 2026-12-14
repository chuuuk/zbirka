package ua.zbirka.app.data.local.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val type: String,
    val difficulty: String,
    val prepTimeMinutes: Int,
    val cookTimeMinutes: Int,
    val servings: Int,
    val coverImagePath: String?,
    val sourceType: String,
    val sourceUrl: String?,
    val sourceLabel: String?,
    val isFavorite: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "ingredient_groups",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class IngredientGroupEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val title: String?,
    val sortOrder: Int,
)

@Entity(
    tableName = "ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = IngredientGroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId"), Index("groupId")],
)
data class IngredientEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val groupId: String,
    val name: String,
    val normalizedName: String,
    val amount: Double?,
    val amountMax: Double?,
    val unit: String?,
    val customUnit: String?,
    val note: String?,
    val originalRaw: String?,
    val sortOrder: Int,
)

@Entity(
    tableName = "steps",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class StepEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    val stepOrder: Int,
    val title: String?,
    val instruction: String,
    val timerSeconds: Int?,
)

@Entity(
    tableName = "tags",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class TagEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
)

@Entity(
    tableName = "recipe_tags",
    primaryKeys = ["recipeId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId"), Index("tagId")],
)
data class RecipeTagCrossRef(
    val recipeId: String,
    val tagId: String,
)

@Entity(
    tableName = "recipe_links",
    primaryKeys = ["parentRecipeId", "linkedRecipeId"],
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["parentRecipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedRecipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("parentRecipeId"), Index("linkedRecipeId")],
)
data class RecipeLinkEntity(
    val parentRecipeId: String,
    val linkedRecipeId: String,
    val label: String?,
)

/**
 * FTS4 virtual table synchronized with recipe mutations.
 * All searchable columns store UkrainianSearchNormalizer-folded tokens for fast prefix/AND MATCH.
 */
@Fts4
@Entity(tableName = "recipes_fts")
data class RecipeFtsEntity(
    val recipeId: String,
    val normalizedTitle: String,
    val normalizedIngredients: String,
    val normalizedTags: String,
    val normalizedDescription: String,
    val normalizedNotes: String,
)

@Entity(tableName = "menus")
data class MenuEntity(
    @PrimaryKey val id: String,
    val title: String,
    val eventDateIso: String?,
    val guestCount: Int,
    val notes: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "menu_courses",
    foreignKeys = [
        ForeignKey(
            entity = MenuEntity::class,
            parentColumns = ["id"],
            childColumns = ["menuId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("menuId")],
)
data class MenuCourseEntity(
    @PrimaryKey val id: String,
    val menuId: String,
    val title: String,
    val sortOrder: Int,
)

@Entity(
    tableName = "menu_dishes",
    foreignKeys = [
        ForeignKey(
            entity = MenuCourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("courseId"), Index("recipeId")],
)
data class MenuDishEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val recipeId: String,
    val sortOrder: Int,
    val servingsOverride: Int?,
    val note: String?,
    val isCooked: Boolean = false,
    val ingredientsJson: String = "",
)

@Entity(
    tableName = "shopping_items",
    indices = [Index(value = ["scope", "scopeId"])],
)
data class ShoppingItemEntity(
    @PrimaryKey val id: String,
    val scope: String,
    val scopeId: String,
    val name: String,
    val normalizedName: String,
    val amount: Double?,
    val amountMax: Double?,
    val unit: String?,
    val customUnit: String?,
    val formattedAmount: String,
    val note: String?,
    val sourceRecipeIdsCsv: String,
    val isChecked: Boolean,
    val sortOrder: Int,
)

@Entity(tableName = "recipe_drafts")
data class RecipeDraftEntity(
    @PrimaryKey val id: String,
    val payloadJson: String,
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "daily_recipe_selection")
data class DailyRecipeSelectionEntity(
    @PrimaryKey val singletonId: Int = SINGLETON_ID,
    val dateIso: String,
    val recipeId: String,
    val reason: String?,
    val isAiPicked: Boolean,
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

@Entity(
    tableName = "custom_lists",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class CustomListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "recipe_list_memberships",
    primaryKeys = ["listId", "recipeId"],
    foreignKeys = [
        ForeignKey(
            entity = CustomListEntity::class,
            parentColumns = ["id"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("listId"), Index("recipeId")],
)
data class RecipeListCrossRef(
    val listId: String,
    val recipeId: String,
)

data class CustomListWithMembers(
    @Embedded val list: CustomListEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "listId",
    )
    val memberships: List<RecipeListCrossRef>,
)

data class IngredientGroupWithItems(
    @Embedded val group: IngredientGroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "groupId",
    )
    val ingredients: List<IngredientEntity>,
)

data class RecipeWithDetails(
    @Embedded val recipe: RecipeEntity,
    @Relation(
        entity = IngredientGroupEntity::class,
        parentColumn = "id",
        entityColumn = "recipeId",
    )
    val ingredientGroups: List<IngredientGroupWithItems>,
    @Relation(
        parentColumn = "id",
        entityColumn = "recipeId",
    )
    val steps: List<StepEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = RecipeTagCrossRef::class,
            parentColumn = "recipeId",
            entityColumn = "tagId",
        ),
    )
    val tags: List<TagEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "parentRecipeId",
    )
    val links: List<RecipeLinkEntity>,
)

data class MenuCourseWithDishes(
    @Embedded val course: MenuCourseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "courseId",
    )
    val dishes: List<MenuDishEntity>,
)

data class MenuWithCourses(
    @Embedded val menu: MenuEntity,
    @Relation(
        entity = MenuCourseEntity::class,
        parentColumn = "id",
        entityColumn = "menuId",
    )
    val courses: List<MenuCourseWithDishes>,
)
