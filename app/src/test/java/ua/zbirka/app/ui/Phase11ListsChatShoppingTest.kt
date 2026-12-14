package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.local.db.ZbirkaDatabase
import ua.zbirka.app.data.local.db.ZbirkaDatabaseMigrations
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.domain.model.CustomList
import ua.zbirka.app.domain.model.CustomListId
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.ui.navigation.ZbirkaBackStack
import ua.zbirka.app.ui.navigation.ZbirkaRoute
import ua.zbirka.app.ui.screens.CookingPromptRotator

class Phase11ListsChatShoppingTest {

    @Test
    fun `cooking prompt rotator slices and wraps smoothly across pages`() {
        val pool = listOf("P1", "P2", "P3", "P4", "P5", "P6")
        assertEquals(listOf("P1", "P2", "P3"), CookingPromptRotator.slicePrompts(pool, page = 0, batchSize = 3))
        assertEquals(listOf("P4", "P5", "P6"), CookingPromptRotator.slicePrompts(pool, page = 1, batchSize = 3))
        assertEquals(listOf("P1", "P2", "P3"), CookingPromptRotator.slicePrompts(pool, page = 2, batchSize = 3))
        assertTrue(CookingPromptRotator.slicePrompts(emptyList(), page = 0, batchSize = 3).isEmpty())
    }

    @Test
    fun `html image extractor finds og image, twitter image, and json ld image`() {
        val ogHtml = """
            <html><head>
            <meta property="og:image" content="https://cdn.example.com/borscht-cover.jpg" />
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://cdn.example.com/borscht-cover.jpg",
            JsonLdRecipeParser.extractImageUrlFromHtml(ogHtml),
        )

        val twitterHtml = """
            <html><head>
            <meta name="twitter:image" content="https://cdn.example.com/syrnyky.webp" />
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://cdn.example.com/syrnyky.webp",
            JsonLdRecipeParser.extractImageUrlFromHtml(twitterHtml),
        )

        val jsonLdHtml = """
            <html><head>
            <script type="application/ld+json">
            {"@context":"https://schema.org","@type":"Recipe","name":"Varenyky","image":["https://cdn.example.com/varenyky.jpg"]}
            </script>
            </head></html>
        """.trimIndent()
        assertEquals(
            "https://cdn.example.com/varenyky.jpg",
            JsonLdRecipeParser.extractImageUrlFromHtml(jsonLdHtml),
        )

        assertNull(JsonLdRecipeParser.extractImageUrlFromHtml("<html><body>No image</body></html>"))
    }

    @Test
    fun `custom lists support many-to-many recipe membership`() {
        val syrnykyId = RecipeId("recipe-syrnyky")
        val breakfasts = CustomList(
            id = CustomListId("list-breakfasts"),
            name = "Breakfasts",
            recipeIds = setOf(syrnykyId, RecipeId("recipe-omelette")),
        )
        val quickMeals = CustomList(
            id = CustomListId("list-quick"),
            name = "Under 20 min",
            recipeIds = setOf(syrnykyId),
        )

        assertTrue(syrnykyId in breakfasts.recipeIds)
        assertTrue(syrnykyId in quickMeals.recipeIds)
    }

    @Test
    fun `database schema version is 4 and includes migrations 1 to 2, 2 to 3, and 3 to 4`() {
        assertEquals(4, ZbirkaDatabase.SCHEMA_VERSION)
        assertEquals(1, ZbirkaDatabaseMigrations.MIGRATION_1_2.startVersion)
        assertEquals(2, ZbirkaDatabaseMigrations.MIGRATION_1_2.endVersion)
        assertEquals(2, ZbirkaDatabaseMigrations.MIGRATION_2_3.startVersion)
        assertEquals(3, ZbirkaDatabaseMigrations.MIGRATION_2_3.endVersion)
        assertEquals(3, ZbirkaDatabaseMigrations.MIGRATION_3_4.startVersion)
        assertEquals(4, ZbirkaDatabaseMigrations.MIGRATION_3_4.endVersion)
    }

    @Test
    fun `shopping list route supports both global recipe scope and menu scope`() {
        val globalRoute = ZbirkaRoute.ShoppingList()
        assertEquals(ShoppingScope.RECIPE, globalRoute.scope)
        assertEquals("global", globalRoute.scopeId)
        assertNull(globalRoute.menuId)

        val menuId = MenuId("menu-1")
        val menuRoute = ZbirkaRoute.ShoppingList(menuId = menuId)
        assertEquals(ShoppingScope.MENU, menuRoute.scope)
        assertEquals("menu-1", menuRoute.scopeId)
    }

    @Test
    fun `back stack navigates cleanly to and from ai cooking chat`() {
        val stack = ZbirkaBackStack().push(ZbirkaRoute.AiCookingChat)
        assertEquals(ZbirkaRoute.AiCookingChat, stack.current)
        assertEquals(ZbirkaRoute.Home, stack.pop().current)
    }
}
