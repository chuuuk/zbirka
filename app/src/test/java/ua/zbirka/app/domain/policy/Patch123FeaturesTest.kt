package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import java.io.File

class Patch123FeaturesTest {

    private fun realRecipe(id: String, title: String, cookMin: Int = 35): Recipe = Recipe(
        id = RecipeId(id),
        title = title,
        cookTimeMinutes = cookMin,
        ingredientGroups = listOf(IngredientGroup(null, listOf(Ingredient(name = "Сіль")))),
        steps = listOf(Step(order = 1, instruction = "Приготувати.")),
    )

    @Test
    fun menuDishLinkPolicyLinksExistingRecipesAndNeverCreatesEmptyStubs() {
        val real = realRecipe("r1", "Салат Олів'є", cookMin = 50)
        val emptyStub = Recipe(id = RecipeId("stub1"), title = "Олів'є")
        val library = listOf(real, emptyStub)

        val matched = MenuDishLinkPolicy.findBestMatchingRecipe("Олів'є", library)
        assertNotNull(matched)
        assertEquals(RecipeId("r1"), matched!!.id)

        val unmatched = MenuDishLinkPolicy.findBestMatchingRecipe("Узвар", library)
        assertNull(unmatched)

        val unlinkedDish = MenuDishLinkPolicy.createUnlinkedDish(
            title = "Узвар",
            order = 1,
            servingsOverride = 4,
            quantityLabel = "2 л",
        )
        assertTrue(MenuDishLinkPolicy.isUnlinkedId(unlinkedDish.recipeId))
        assertFalse(MenuDishLinkPolicy.isLinkedToExistingRecipe(unlinkedDish, library.associateBy { it.id }))
        assertEquals("Узвар", MenuDishLinkPolicy.resolveDishTitle(unlinkedDish, emptyMap()))
        assertEquals("×2 л", MenuDishLinkPolicy.resolveQuantityLabel(unlinkedDish, 4))
    }

    @Test
    fun menuContextualTipAndDurationFormatWorkForUkrainianAndEnglish() {
        val olivier = realRecipe("r1", "Олів'є", cookMin = 50)
        val chicken = realRecipe("r2", "Курка запечена", cookMin = 80)
        val recipesById = mapOf(olivier.id to olivier, chicken.id to chicken)
        val menu = Menu(
            id = MenuId("m1"),
            title = "Новий рік",
            guestCount = 4,
            courses = listOf(
                MenuCourse(
                    id = "c1",
                    title = "Закуски",
                    order = 1,
                    dishes = listOf(
                        ua.zbirka.app.domain.model.MenuDish(recipeId = olivier.id, order = 1),
                    ),
                ),
                MenuCourse(
                    id = "c2",
                    title = "Основні",
                    order = 2,
                    dishes = listOf(
                        ua.zbirka.app.domain.model.MenuDish(recipeId = chicken.id, order = 1),
                    ),
                ),
            ),
        )

        val totalMin = MenuDishLinkPolicy.estimateTotalMinutes(menu, recipesById)
        assertEquals(130, totalMin)
        assertEquals("≈ 2 год", MenuDishLinkPolicy.formatApproxDuration(130, isUkrainian = true))
        assertEquals("≈ 2,5 год", MenuDishLinkPolicy.formatApproxDuration(150, isUkrainian = true))
        assertEquals("≈ 2.5 h", MenuDishLinkPolicy.formatApproxDuration(150, isUkrainian = false))

        val ukTip = MenuDishLinkPolicy.buildContextualMenuTip(menu, recipesById, isUkrainian = true)
        assertTrue(ukTip.contains("Олів'є"))
    }

    @Test
    fun menuEditorDoesNotCreateStubRecipesInMainActivity() {
        val mainSrc = File("src/main/java/ua/zbirka/app/MainActivity.kt").readText()
        assertFalse(mainSrc.contains("onEnsureDishRecipe"))
    }
}
