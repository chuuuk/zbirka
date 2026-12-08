package ua.zbirka.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.local.db.IngredientGroupWithItems
import ua.zbirka.app.data.local.db.MenuCourseWithDishes
import ua.zbirka.app.data.local.db.MenuWithCourses
import ua.zbirka.app.data.local.db.RecipeWithDetails
import ua.zbirka.app.data.local.db.ZbirkaMappers
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeLink
import ua.zbirka.app.domain.model.RecipeType
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer

class RoomMappingAndFtsTest {

    @Test
    fun recipeRoundTripsThroughRoomStorageBundleAndBuildsNormalizedFts() {
        val recipe = Recipe(
            id = RecipeId("rec-borscht"),
            title = "Борщ з пампушками й аґрусом",
            description = "Традиційний м'ясний борщ",
            type = RecipeType.DISH,
            difficulty = Difficulty.MEDIUM,
            prepTimeMinutes = 25,
            cookTimeMinutes = 65,
            servings = 6,
            coverImagePath = "images/borscht.jpg",
            sourceType = SourceType.MANUAL,
            isFavorite = true,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = "Основа",
                    ingredients = listOf(
                        Ingredient(
                            id = "i1",
                            name = "Буряк",
                            amount = 300.0,
                            unit = MeasurementUnit.G,
                            note = "натерти соломкою",
                        ),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, title = "Бульйон", instruction = "Варити 40 хв", timerSeconds = 2400),
            ),
            tags = listOf(Tag(id = "t1", name = "Супи")),
            linkedRecipes = listOf(
                RecipeLink(RecipeId("rec-borscht"), RecipeId("rec-pampushky"), label = "Пампушки"),
            ),
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 2_000L,
        )

        val bundle = ZbirkaMappers.toStorageBundle(recipe)

        // Verify FTS indexing folds 'ґ' -> 'г' and strips apostrophes for Ukrainian FTS MATCH
        assertTrue(bundle.fts.normalizedTitle.contains("агрусом"))
        assertTrue(bundle.fts.normalizedDescription.contains("мяснии"))
        assertTrue(bundle.fts.normalizedIngredients.contains("буряк"))
        assertTrue(bundle.fts.normalizedTags.contains("супи"))
        assertTrue(bundle.fts.normalizedNotes.contains("бульион"))

        // Verify FTS prefix query matches the normalized title tokens
        val ftsQuery = UkrainianSearchNormalizer.buildFtsPrefixQuery("Борщ агрус")
        assertEquals("борщ* AND агрус*", ftsQuery)

        // Round-trip back to domain model
        val details = RecipeWithDetails(
            recipe = bundle.recipe,
            ingredientGroups = bundle.groups.map { g ->
                IngredientGroupWithItems(
                    group = g,
                    ingredients = bundle.ingredients.filter { it.groupId == g.id },
                )
            },
            steps = bundle.steps,
            tags = bundle.tags,
            links = bundle.links,
        )
        val restored = ZbirkaMappers.toDomain(details)

        assertEquals(recipe.id, restored.id)
        assertEquals(recipe.title, restored.title)
        assertEquals(recipe.servings, restored.servings)
        assertEquals(1, restored.ingredientGroups.size)
        assertEquals("Буряк", restored.allIngredients[0].name)
        assertEquals(2400, restored.steps[0].timerSeconds)
        assertEquals(RecipeId("rec-pampushky"), restored.linkedRecipes[0].linkedRecipeId)
    }

    @Test
    fun menuRoundTripsThroughRoomStorageBundle() {
        val menu = Menu(
            id = MenuId("menu-christmas"),
            title = "Святвечір",
            eventDateIso = "2026-12-24",
            guestCount = 8,
            notes = "Купити свічки",
            courses = listOf(
                MenuCourse(
                    id = "c1",
                    title = "Основні",
                    order = 1,
                    dishes = listOf(
                        MenuDish(recipeId = RecipeId("rec-1"), order = 1, servingsOverride = 10, note = "без часнику"),
                    ),
                ),
            ),
            createdAtEpochMs = 10L,
            updatedAtEpochMs = 20L,
        )

        val bundle = ZbirkaMappers.toStorageBundle(menu)
        val restored = ZbirkaMappers.toDomain(
            MenuWithCourses(
                menu = bundle.menu,
                courses = bundle.courses.map { c ->
                    MenuCourseWithDishes(
                        course = c,
                        dishes = bundle.dishes.filter { it.courseId == c.id },
                    )
                },
            ),
        )

        assertEquals(menu.id, restored.id)
        assertEquals(menu.guestCount, restored.guestCount)
        assertEquals(10, restored.courses[0].dishes[0].servingsOverride)
        assertEquals("без часнику", restored.courses[0].dishes[0].note)
    }
}
