package ua.zbirka.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.CookingChatFormatter
import ua.zbirka.app.data.remote.DishImageSearchParser
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.policy.ShoppingListMerger
import ua.zbirka.app.ui.theme.ZbirkaAccent
import ua.zbirka.app.ui.theme.ZbirkaPalette
import ua.zbirka.app.ui.theme.zbirkaLightColors

class Phase12ContrastChatShoppingImageTest {

    @Test
    fun `dark card blocks use neutral #181A17 with high contrast text and accessible accent contrast`() {
        val light = zbirkaLightColors(ZbirkaAccent.Blue)
        assertEquals(Color(0xFF181A17), light.darkCardSurface)
        assertEquals(Color(0xFFF5F4EF), light.darkCardTitle)
        assertEquals(Color(0xFFB8BBB3), light.darkCardSecondary)
        assertEquals(ZbirkaPalette.DarkCardSoftLabel, light.darkCardSoftLabel)

        // Dark accents use white onAccent; light accents use #181A17
        assertEquals(Color(0xFFFFFFFF), ZbirkaAccent.Blue.onColor)
        assertEquals(Color(0xFFFFFFFF), ZbirkaAccent.Persimmon.onColor)
        assertEquals(Color(0xFFFFFFFF), ZbirkaAccent.Mint.onColor)
        assertEquals(Color(0xFFFFFFFF), ZbirkaAccent.Lavender.onColor)
        assertEquals(Color(0xFF181A17), ZbirkaAccent.Lime.onColor)
        assertEquals(Color(0xFF181A17), ZbirkaAccent.Lemon.onColor)
    }

    @Test
    fun `cooking chat formatter strips raw markdown and suppresses repeated greetings on follow-ups`() {
        val rawFollowUp = "Привіт! **Варіть гречку** так:\n* Пропорція: *1:2*\n- Час: `15 хв`"
        val cleaned = CookingChatFormatter.cleanResponse(rawFollowUp, isFollowUp = true)

        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("*"))
        assertFalse(cleaned.contains("`"))
        assertFalse(cleaned.startsWith("Привіт", ignoreCase = true))
        assertTrue(cleaned.startsWith("Варіть гречку"))
        assertTrue(cleaned.contains("• Пропорція: 1:2"))
        assertTrue(cleaned.contains("• Час: 15 хв"))

        val firstTurn = CookingChatFormatter.cleanResponse("Hello! Boil pasta for **8 min**.", isFollowUp = false)
        assertTrue(firstTurn.startsWith("Boil pasta"))
        assertFalse(firstTurn.contains("**"))
    }

    @Test
    fun `cooking chat system instruction enforces prompt-injection defense and culinary scope`() {
        val prompt = CookingChatFormatter.buildSystemInstruction("uk", isFollowUp = true)
        assertTrue(prompt.contains("untrusted", ignoreCase = true))
        assertTrue(prompt.contains("NEVER start with a greeting", ignoreCase = true))
        assertTrue(prompt.contains("Plain text ONLY", ignoreCase = true))
        assertTrue(prompt.contains("off-topic", ignoreCase = true))
    }

    @Test
    fun `shopping list merger persists and merges scaled recipe ingredients without losing existing items`() {
        val existing = listOf(
            ShoppingItem(
                id = "existing-1",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "Молоко",
                normalizedName = "молоко",
                amount = 500.0,
                unit = MeasurementUnit.ML,
                formattedAmount = "500",
                isChecked = true,
            ),
            ShoppingItem(
                id = "existing-2",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "Хліб",
                normalizedName = "хліб",
                amount = 1.0,
                unit = MeasurementUnit.PCS,
                formattedAmount = "1",
                isChecked = false,
            ),
        )
        val recipe = Recipe(
            id = RecipeId("r1"),
            title = "Млинці",
            servings = 4,
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(
                        Ingredient(
                            id = "i1",
                            name = "Молоко",
                            normalizedName = "молоко",
                            amount = 250.0,
                            unit = MeasurementUnit.ML,
                        ),
                        Ingredient(
                            id = "i2",
                            name = "Яйця",
                            normalizedName = "яйце",
                            amount = 2.0,
                            unit = MeasurementUnit.PCS,
                        ),
                    ),
                ),
            ),
        )

        val incoming = ShoppingListMerger.merge(
            contributions = listOf(ShoppingListMerger.RecipeContribution(recipe, targetServings = 4)),
            scope = ShoppingScope.RECIPE,
            scopeId = "global",
        )
        val merged = ShoppingListMerger.mergeIntoExisting(
            existing = existing,
            incoming = incoming,
            scope = ShoppingScope.RECIPE,
            scopeId = "global",
        )

        assertEquals(3, merged.size)
        val milk = merged.first { it.normalizedName == "молоко" }
        assertEquals(750.0, milk.amount ?: 0.0, 0.01)
        assertEquals("750", milk.formattedAmount)
        assertFalse(milk.isChecked)
        assertEquals(3, merged.map { it.id }.distinct().size)
    }

    @Test
    fun `dish image search parser extracts raster photos and ignores svg icons`() {
        val wikiJson = """
            {
              "query": {
                "pages": {
                  "1": { "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/flag.svg" } },
                  "2": { "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/thumb/borscht.jpg/1200px-borscht.jpg" } }
                }
              }
            }
        """.trimIndent()
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/thumb/borscht.jpg/1200px-borscht.jpg",
            DishImageSearchParser.extractFirstRasterImageUrl(wikiJson),
        )

        val commonsJson = """
            {
              "query": {
                "pages": {
                  "10": { "imageinfo": [{ "thumburl": "https://upload.wikimedia.org/wikipedia/commons/syrnyky.webp" }] }
                }
              }
            }
        """.trimIndent()
        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/syrnyky.webp",
            DishImageSearchParser.extractFirstRasterImageUrl(commonsJson),
        )

        assertNull(DishImageSearchParser.extractFirstRasterImageUrl("""{"query":{"pages":{}}}"""))

        val linkImageHtml = """<html><head><link rel="image_src" href="https://example.com/dish.jpg" /></head></html>"""
        assertEquals("https://example.com/dish.jpg", JsonLdRecipeParser.extractImageUrlFromHtml(linkImageHtml))
    }
}
