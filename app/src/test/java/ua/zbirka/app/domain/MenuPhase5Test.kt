package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.MenuSchedulePolicy
import ua.zbirka.app.domain.usecase.BuildMergedMenuShoppingListUseCase

class MenuPhase5Test {

    @Test
    fun partitionsUpcomingAndPastMenusAndCalculatesCountdown() {
        val today = "2026-12-06"
        val menus = listOf(
            Menu(id = MenuId("past-old"), title = "Autumn", eventDateIso = "2026-10-15"),
            Menu(id = MenuId("past-recent"), title = "November", eventDateIso = "2026-11-30"),
            Menu(id = MenuId("today"), title = "Sunday Dinner", eventDateIso = "2026-12-06"),
            Menu(id = MenuId("future-far"), title = "New Year", eventDateIso = "2026-12-31"),
            Menu(id = MenuId("future-soon"), title = "Christmas Eve", eventDateIso = "2026-12-24"),
            Menu(id = MenuId("undated"), title = "Everyday Plan", eventDateIso = null),
        )

        val partitioned = MenuSchedulePolicy.partitionMenus(menus, todayIso = today)

        assertEquals(
            listOf(MenuId("today"), MenuId("future-soon"), MenuId("future-far"), MenuId("undated")),
            partitioned.upcoming.map { it.id },
        )
        assertEquals(
            listOf(MenuId("past-recent"), MenuId("past-old")),
            partitioned.past.map { it.id },
        )

        assertEquals(0, MenuSchedulePolicy.daysUntilEvent("2026-12-06", today))
        assertEquals(18, MenuSchedulePolicy.daysUntilEvent("2026-12-24", today))
        assertEquals(-6, MenuSchedulePolicy.daysUntilEvent("2026-11-30", today))
        assertNull(MenuSchedulePolicy.daysUntilEvent(null, today))
    }

    @Test
    fun duplicatesMenuWithNewIdsWhilePreservingCoursesAndDishes() {
        val source = Menu(
            id = MenuId("christmas-2026"),
            title = "Святвечір",
            eventDateIso = "2026-12-24",
            guestCount = 8,
            notes = "Дідух і свічки",
            courses = listOf(
                MenuCourse(
                    id = "c1",
                    title = "Основні",
                    order = 1,
                    dishes = listOf(MenuDish(recipeId = RecipeId("borscht"), order = 1)),
                ),
            ),
            createdAtEpochMs = 100L,
            updatedAtEpochMs = 200L,
        )

        val copy = MenuSchedulePolicy.duplicateMenu(
            source = source,
            newId = MenuId("christmas-2027"),
            newTitle = "Святвечір 2027",
            newEventDateIso = "2027-12-24",
            nowEpochMs = 999L,
        )

        assertEquals(MenuId("christmas-2027"), copy.id)
        assertEquals("Святвечір 2027", copy.title)
        assertEquals("2027-12-24", copy.eventDateIso)
        assertEquals(8, copy.guestCount)
        assertEquals("Дідух і свічки", copy.notes)
        assertEquals(1, copy.courses.size)
        assertNotEquals(source.courses[0].id, copy.courses[0].id)
        assertEquals(RecipeId("borscht"), copy.courses[0].dishes[0].recipeId)
    }

    @Test
    fun buildsCombinedMultiDishCookRecipeAndFormatsShoppingListText() {
        val soup = Recipe(
            id = RecipeId("soup"),
            title = "Борщ",
            servings = 4,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Буряк", amount = 200.0, unit = MeasurementUnit.G),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, title = "Бульйон", instruction = "Варити 40 хв", timerSeconds = 2400),
            ),
        )
        val dessert = Recipe(
            id = RecipeId("dessert"),
            title = "Сирники",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Буряк", amount = 100.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Яйця", amount = 2.0, unit = MeasurementUnit.PCS),
                    ),
                ),
            ),
            steps = listOf(
                Step(order = 1, title = "Обсмажити", instruction = "Смажити по 3 хв", timerSeconds = 180),
            ),
        )

        val menu = Menu(
            id = MenuId("m1"),
            title = "Сімейний обід",
            guestCount = 4,
            courses = listOf(
                MenuCourse(id = "c1", title = "Основні", order = 1, dishes = listOf(MenuDish(soup.id, 1))),
                MenuCourse(id = "c2", title = "Десерти", order = 2, dishes = listOf(MenuDish(dessert.id, 1))),
            ),
        )
        val recipesById = mapOf(soup.id to soup, dessert.id to dessert)

        // Combined multi-dish cook recipe
        val combined = MenuSchedulePolicy.buildCombinedMenuCookRecipe(menu, recipesById)
        assertEquals(2, combined.steps.size)
        assertEquals(2400, combined.steps[0].timerSeconds)
        assertEquals(180, combined.steps[1].timerSeconds)
        assertTrue(combined.steps[0].title!!.contains("Борщ"))
        assertTrue(combined.steps[1].title!!.contains("Сирники"))

        // Merged shopping list + plain-text export with check-off state
        val useCase = BuildMergedMenuShoppingListUseCase()
        val merged = useCase(menu, recipesById).mapIndexed { idx, item ->
            if (idx == 0) item.copy(isChecked = true) else item
        }

        val exported = MenuSchedulePolicy.formatShoppingListPlainText(menu.title, merged)
        assertTrue(exported.startsWith("Сімейний обід\n"))
        assertTrue(!exported.contains("[x]"))
        assertTrue(!exported.contains("[ ]"))
        assertTrue(!exported.contains("Буряк"))
        assertTrue(exported.contains("Яйця — 4 pcs"))
    }
}
