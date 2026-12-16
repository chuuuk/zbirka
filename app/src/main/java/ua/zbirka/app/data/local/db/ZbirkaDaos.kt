package ua.zbirka.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY updatedAtEpochMs DESC")
    fun observeAllRecipes(): Flow<List<RecipeWithDetails>>

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllRecipesOnce(): List<RecipeWithDetails>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId LIMIT 1")
    fun observeRecipe(recipeId: String): Flow<RecipeWithDetails?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :recipeId LIMIT 1")
    suspend fun getRecipe(recipeId: String): RecipeWithDetails?

    @Transaction
    @Query(
        """
        SELECT r.* FROM recipes r
        INNER JOIN recipes_fts fts ON r.id = fts.recipeId
        WHERE recipes_fts MATCH :ftsQuery
        ORDER BY r.updatedAtEpochMs DESC
        """,
    )
    fun searchRecipesByFts(ftsQuery: String): Flow<List<RecipeWithDetails>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun findTagByNormalizedName(normalizedName: String): TagEntity?

    @Query("SELECT id FROM recipes WHERE id IN (:ids)")
    suspend fun findExistingRecipeIds(ids: List<String>): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRecipeIgnore(recipe: RecipeEntity): Long

    @Update
    suspend fun updateRecipeRow(recipe: RecipeEntity)

    @Query("UPDATE recipes SET coverImagePath = :coverImagePath, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :recipeId")
    suspend fun updateCoverImagePath(recipeId: String, coverImagePath: String?, updatedAtEpochMs: Long)

    @Query("UPDATE recipes SET description = :description, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :recipeId")
    suspend fun updateDescription(recipeId: String, description: String, updatedAtEpochMs: Long)

    @Query("DELETE FROM recipe_list_memberships WHERE recipeId = :recipeId")
    suspend fun deleteListMembershipsForRecipe(recipeId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredientGroups(groups: List<IngredientGroupEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIngredients(ingredients: List<IngredientEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSteps(steps: List<StepEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTags(tags: List<TagEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeTagCrossRefs(refs: List<RecipeTagCrossRef>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeLinks(links: List<RecipeLinkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecipeFts(fts: RecipeFtsEntity)

    @Query("DELETE FROM ingredient_groups WHERE recipeId = :recipeId")
    suspend fun deleteIngredientGroupsForRecipe(recipeId: String)

    @Query("DELETE FROM steps WHERE recipeId = :recipeId")
    suspend fun deleteStepsForRecipe(recipeId: String)

    @Query("DELETE FROM recipe_tags WHERE recipeId = :recipeId")
    suspend fun deleteTagRefsForRecipe(recipeId: String)

    @Query("DELETE FROM recipe_tags WHERE tagId = :tagId")
    suspend fun deleteTagRefsByTagId(tagId: String)

    @Query("DELETE FROM tags WHERE id = :tagId")
    suspend fun deleteTagRow(tagId: String)

    @Transaction
    suspend fun deleteTagCompletely(tagId: String) {
        deleteTagRefsByTagId(tagId)
        deleteTagRow(tagId)
    }

    @Query("DELETE FROM recipe_links WHERE parentRecipeId = :recipeId")
    suspend fun deleteLinksForRecipe(recipeId: String)

    @Query("DELETE FROM recipes_fts WHERE recipeId = :recipeId")
    suspend fun deleteFtsForRecipe(recipeId: String)

    @Query("DELETE FROM recipes WHERE id = :recipeId")
    suspend fun deleteRecipeRow(recipeId: String)

    @Query("UPDATE recipes SET isFavorite = NOT isFavorite, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :recipeId")
    suspend fun toggleFavorite(recipeId: String, updatedAtEpochMs: Long)

    @Transaction
    suspend fun upsertFullRecipe(
        recipe: RecipeEntity,
        groups: List<IngredientGroupEntity>,
        ingredients: List<IngredientEntity>,
        steps: List<StepEntity>,
        tags: List<TagEntity>,
        links: List<RecipeLinkEntity>,
        fts: RecipeFtsEntity,
    ) {
        // Non-destructive upsert: INSERT IGNORE + UPDATE avoids triggering ON DELETE CASCADE on recipe_list_memberships!
        val insertedRowId = insertRecipeIgnore(recipe)
        if (insertedRowId == -1L) {
            updateRecipeRow(recipe)
        }
        deleteIngredientGroupsForRecipe(recipe.id)
        deleteStepsForRecipe(recipe.id)
        deleteTagRefsForRecipe(recipe.id)
        deleteLinksForRecipe(recipe.id)
        deleteFtsForRecipe(recipe.id)

        if (groups.isNotEmpty()) insertIngredientGroups(groups)
        if (ingredients.isNotEmpty()) insertIngredients(ingredients)
        if (steps.isNotEmpty()) insertSteps(steps)

        if (tags.isNotEmpty()) {
            val resolvedRefs = tags.map { tag ->
                val existing = findTagByNormalizedName(tag.normalizedName)
                val tagId = if (existing != null) {
                    existing.id
                } else {
                    insertTags(listOf(tag))
                    tag.id
                }
                RecipeTagCrossRef(recipeId = recipe.id, tagId = tagId)
            }
            insertRecipeTagCrossRefs(resolvedRefs)
        }

        if (links.isNotEmpty()) {
            val existingTargets = findExistingRecipeIds(links.map { it.linkedRecipeId }).toSet()
            val validLinks = links.filter { it.linkedRecipeId in existingTargets }
            if (validLinks.isNotEmpty()) insertRecipeLinks(validLinks)
        }

        insertRecipeFts(fts)
    }

    @Transaction
    suspend fun deleteRecipeWithFts(recipeId: String) {
        deleteListMembershipsForRecipe(recipeId)
        deleteFtsForRecipe(recipeId)
        deleteRecipeRow(recipeId)
    }
}

@Dao
interface MenuDao {

    @Transaction
    @Query("SELECT * FROM menus ORDER BY updatedAtEpochMs DESC")
    fun observeAllMenus(): Flow<List<MenuWithCourses>>

    @Transaction
    @Query("SELECT * FROM menus ORDER BY updatedAtEpochMs DESC")
    suspend fun getAllMenusOnce(): List<MenuWithCourses>

    @Transaction
    @Query("SELECT * FROM menus WHERE id = :menuId LIMIT 1")
    fun observeMenu(menuId: String): Flow<MenuWithCourses?>

    @Transaction
    @Query("SELECT * FROM menus WHERE id = :menuId LIMIT 1")
    suspend fun getMenu(menuId: String): MenuWithCourses?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMenu(menu: MenuEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<MenuCourseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDishes(dishes: List<MenuDishEntity>)

    @Query("DELETE FROM menu_courses WHERE menuId = :menuId")
    suspend fun deleteCoursesForMenu(menuId: String)

    @Query("DELETE FROM menus WHERE id = :menuId")
    suspend fun deleteMenu(menuId: String)

    @Transaction
    suspend fun upsertFullMenu(
        menu: MenuEntity,
        courses: List<MenuCourseEntity>,
        dishes: List<MenuDishEntity>,
    ) {
        insertMenu(menu)
        deleteCoursesForMenu(menu.id)
        if (courses.isNotEmpty()) insertCourses(courses)
        if (dishes.isNotEmpty()) insertDishes(dishes)
    }
}

@Dao
interface ShoppingDao {

    @Query("SELECT * FROM shopping_items WHERE scope = :scope AND scopeId = :scopeId ORDER BY sortOrder ASC")
    fun observeByScope(scope: String, scopeId: String): Flow<List<ShoppingItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShoppingItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteById(itemId: String)

    @Query("UPDATE shopping_items SET isChecked = :isChecked WHERE id = :itemId")
    suspend fun updateChecked(itemId: String, isChecked: Boolean)

    @Query("DELETE FROM shopping_items WHERE scope = :scope AND scopeId = :scopeId AND isChecked = 1")
    suspend fun clearChecked(scope: String, scopeId: String)

    @Query("DELETE FROM shopping_items WHERE scope = :scope AND scopeId = :scopeId")
    suspend fun clearScope(scope: String, scopeId: String)

    @Transaction
    suspend fun replaceScopeItems(scope: String, scopeId: String, items: List<ShoppingItemEntity>) {
        clearScope(scope, scopeId)
        if (items.isNotEmpty()) insertAll(items)
    }
}

@Dao
interface DraftDao {

    @Query("SELECT * FROM recipe_drafts ORDER BY updatedAtEpochMs DESC LIMIT 1")
    fun observeLatest(): Flow<RecipeDraftEntity?>

    @Query("SELECT * FROM recipe_drafts ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<RecipeDraftEntity>>

    @Query("SELECT * FROM recipe_drafts WHERE id = :draftId LIMIT 1")
    suspend fun getById(draftId: String): RecipeDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(draft: RecipeDraftEntity)

    @Query("DELETE FROM recipe_drafts WHERE id = :draftId")
    suspend fun deleteById(draftId: String)
}

@Dao
interface DailyRecipeDao {

    @Query("SELECT * FROM daily_recipe_selection WHERE singletonId = ${DailyRecipeSelectionEntity.SINGLETON_ID} LIMIT 1")
    fun observeSelection(): Flow<DailyRecipeSelectionEntity?>

    @Query("SELECT * FROM daily_recipe_selection WHERE singletonId = ${DailyRecipeSelectionEntity.SINGLETON_ID} LIMIT 1")
    suspend fun getSelection(): DailyRecipeSelectionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSelection(selection: DailyRecipeSelectionEntity)

    @Query("DELETE FROM daily_recipe_selection")
    suspend fun clearSelection()
}

@Dao
interface CustomListDao {

    @Transaction
    @Query("SELECT * FROM custom_lists ORDER BY name ASC")
    fun observeAllLists(): Flow<List<CustomListWithMembers>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertList(list: CustomListEntity)

    @Query("UPDATE custom_lists SET name = :name, normalizedName = :normalizedName, updatedAtEpochMs = :updatedAtEpochMs WHERE id = :listId")
    suspend fun renameList(listId: String, name: String, normalizedName: String, updatedAtEpochMs: Long)

    @Query("DELETE FROM custom_lists WHERE id = :listId")
    suspend fun deleteList(listId: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembership(ref: RecipeListCrossRef)

    @Query("DELETE FROM recipe_list_memberships WHERE listId = :listId AND recipeId = :recipeId")
    suspend fun removeMembership(listId: String, recipeId: String)
}
