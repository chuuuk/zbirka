package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.zbirka.app.data.remote.DishImageSearchParser
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaThemeColors

class Phase19PhotoMatchAndSystemThemeTest {

    @Test
    fun `dish image matcher rejects scrambled eggs for poached egg toast and accepts matching poached egg`() {
        val mismatchedJson = """
            {
              "query": {
                "pages": {
                  "1": {
                    "title": "Яєчня",
                    "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/scrambled_eggs.jpg" }
                  },
                  "2": {
                    "title": "Омлет",
                    "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/omelette.jpg" }
                  }
                }
              }
            }
        """.trimIndent()

        assertNull(
            DishImageSearchParser.extractMatchingDishImageUrl(
                rawJson = mismatchedJson,
                recipeTitle = "Яйце-пашот на тості з маслом та сиром",
            ),
        )

        val matchedJson = """
            {
              "query": {
                "pages": {
                  "1": {
                    "title": "Яєчня",
                    "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/scrambled_eggs.jpg" }
                  },
                  "2": {
                    "title": "Яйце-пашот",
                    "thumbnail": { "source": "https://upload.wikimedia.org/wikipedia/commons/poached_egg.jpg" }
                  }
                }
              }
            }
        """.trimIndent()

        assertEquals(
            "https://upload.wikimedia.org/wikipedia/commons/poached_egg.jpg",
            DishImageSearchParser.extractMatchingDishImageUrl(
                rawJson = matchedJson,
                recipeTitle = "Яйце-пашот на тості з маслом та сиром",
            ),
        )
    }

    @Test
    fun `system theme mode resolves strictly to harmonized Zbirka Light and Dark palettes`() {
        val sysLight = zbirkaThemeColors(ZbirkaThemeMode.System, isSystemDark = false)
        val explicitLight = zbirkaThemeColors(ZbirkaThemeMode.Light, isSystemDark = false)
        assertEquals(explicitLight, sysLight)

        val sysDark = zbirkaThemeColors(ZbirkaThemeMode.System, isSystemDark = true)
        val explicitDark = zbirkaThemeColors(ZbirkaThemeMode.Dark, isSystemDark = true)
        assertEquals(explicitDark, sysDark)
    }
}
