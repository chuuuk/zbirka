package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.policy.IngredientGroupingPolicy
import ua.zbirka.app.ui.components.AiEdgeGlowSpec
import ua.zbirka.app.ui.components.HomeSegmentSwipePolicy
import ua.zbirka.app.ui.components.SplashAnimationSpec
import ua.zbirka.app.ui.screens.HomeSegment
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaThemeColors
import java.io.File

class Release101FeaturesTest {

    @Test
    fun ingredientGroupingPolicyGroupsColonPrefixedItemsUnderComponentHeaders() {
        val flatGroup = IngredientGroup(
            title = null,
            ingredients = listOf(
                Ingredient(name = "Маринад: куряче філе", amount = 500.0, unit = MeasurementUnit.G),
                Ingredient(name = "Маринад: соєвий соус", amount = 2.0, unit = MeasurementUnit.TBSP),
                Ingredient(name = "Панірування: сухарі панко", amount = 100.0, unit = MeasurementUnit.G),
                Ingredient(name = "Соус: майонез", amount = 3.0, unit = MeasurementUnit.TBSP),
            ),
        )

        val organized = IngredientGroupingPolicy.organizeGroups(listOf(flatGroup))
        assertEquals(3, organized.size)
        assertEquals("Маринад", organized[0].title)
        assertEquals(listOf("Куряче філе", "Соєвий соус"), organized[0].ingredients.map { it.name })
        assertEquals("Панірування", organized[1].title)
        assertEquals(listOf("Сухарі панко"), organized[1].ingredients.map { it.name })
        assertEquals("Соус", organized[2].title)
        assertEquals(listOf("Майонез"), organized[2].ingredients.map { it.name })
    }

    @Test
    fun ingredientGroupingPolicyKeepsSingleListRecipesCleanWithoutHeaders() {
        val singleList = IngredientGroup(
            title = null,
            ingredients = listOf(
                Ingredient(name = "Яйця", amount = 3.0, unit = MeasurementUnit.PCS),
                Ingredient(name = "Молоко", amount = 100.0, unit = MeasurementUnit.ML),
                Ingredient(name = "Сіль", unit = MeasurementUnit.TO_TASTE),
            ),
        )

        val organized = IngredientGroupingPolicy.organizeGroups(listOf(singleList))
        assertEquals(1, organized.size)
        assertNull(organized.first().title)
        assertEquals(3, organized.first().ingredients.size)
    }

    @Test
    fun geminiResponseParserBuildsStructuredIngredientGroupsFromGroupField() {
        val rawJson = """
            {
              "contentKind": "RECIPE",
              "title": "Хрустка курка",
              "description": "Соковита курка з соусом.",
              "servings": 2,
              "ingredients": [
                {"name": "Куряче філе", "group": "Маринад", "amount": 400, "unit": "g"},
                {"name": "Кефір", "group": "Маринад", "amount": 150, "unit": "ml"},
                {"name": "Майонез", "group": "Соус", "amount": 2, "unit": "tbsp"}
              ],
              "steps": [
                {"order": 1, "instruction": "Замаринуйте курку на 20 хвилин."}
              ]
            }
        """.trimIndent()

        val parsed = GeminiResponseParser.parse(rawJson, SourceType.LINK).getOrThrow()
        val groups = parsed.reviewDraft.draft.ingredientGroups
        assertEquals(2, groups.size)
        assertEquals("Маринад", groups[0].title)
        assertEquals(2, groups[0].ingredients.size)
        assertEquals("Соус", groups[1].title)
        assertEquals(1, groups[1].ingredients.size)
    }

    @Test
    fun homeSegmentSwipePolicySwitchesTabsCleanlyInBothDirections() {
        assertEquals(
            HomeSegment.MENUS,
            HomeSegmentSwipePolicy.resolveTargetSegment(HomeSegment.RECIPES, totalDragPx = 80f, halfWidthPx = 200f),
        )
        assertEquals(
            HomeSegment.RECIPES,
            HomeSegmentSwipePolicy.resolveTargetSegment(HomeSegment.RECIPES, totalDragPx = 10f, halfWidthPx = 200f),
        )
        assertEquals(
            HomeSegment.RECIPES,
            HomeSegmentSwipePolicy.resolveTargetSegment(HomeSegment.MENUS, totalDragPx = -80f, halfWidthPx = 200f),
        )
        assertEquals(
            HomeSegment.MENUS,
            HomeSegmentSwipePolicy.resolveTargetSegment(HomeSegment.MENUS, totalDragPx = -10f, halfWidthPx = 200f),
        )

        assertEquals(
            0.5f,
            HomeSegmentSwipePolicy.computeIndicatorFraction(HomeSegment.RECIPES, dragOffsetPx = 100f, halfWidthPx = 200f),
            0.001f,
        )
        assertEquals(
            1.0f,
            HomeSegmentSwipePolicy.computeIndicatorFraction(HomeSegment.RECIPES, dragOffsetPx = 400f, halfWidthPx = 200f),
            0.001f,
        )
    }

    @Test
    fun aiEdgeGlowIsSoftMultiToneAndHarmonizedAcrossAllSixThemes() {
        assertTrue(AiEdgeGlowSpec.USES_STROKE_ONLY)
        assertTrue(AiEdgeGlowSpec.INTERIOR_IS_TRANSPARENT)
        assertTrue(AiEdgeGlowSpec.USES_SOFT_FEATHER_BLUR)
        assertTrue(AiEdgeGlowSpec.USES_THEME_ACCENT_PALETTE)
        assertTrue(AiEdgeGlowSpec.MAX_LIGHT_THEME_ALPHA in 0.55f..0.85f)
        assertTrue(AiEdgeGlowSpec.MAX_DARK_THEME_ALPHA in 0.65f..0.90f)

        val coreThemes = listOf(
            ZbirkaThemeMode.Light,
            ZbirkaThemeMode.Lavender,
            ZbirkaThemeMode.Mint,
            ZbirkaThemeMode.Burgundy,
            ZbirkaThemeMode.Dark,
            ZbirkaThemeMode.Oled,
        )
        coreThemes.forEach { mode ->
            val colors = zbirkaThemeColors(mode)
            val stops = AiEdgeGlowSpec.buildHarmonizedStops(colors)
            assertEquals(AiEdgeGlowSpec.MULTI_TONE_STOP_COUNT, stops.size)
            assertTrue("Glow stops must stay vivid and translucent for $mode", stops.all { it.alpha <= 0.90f && it.alpha > 0.35f })
            assertTrue("Glow must have tonal depth for $mode", stops.distinct().size >= 3)
        }
    }

    @Test
    fun release101LocalizedStringsSplashSpecAndTokenDisciplineAreIntact() {
        assertTrue(SplashAnimationSpec.USES_MASCOT_LIFT)
        assertTrue(SplashAnimationSpec.USES_TITLE_REVEAL)
        assertTrue(SplashAnimationSpec.USES_TITLE_SHIMMER)

        val enXml = File("src/main/res/values/strings.xml").readText()
        val ukXml = File("src/main/res/values-uk/strings.xml").readText()
        assertTrue(enXml.contains("<string name=\"action_edit_recipe\">Edit</string>"))
        assertTrue(ukXml.contains("<string name=\"action_edit_recipe\">Редагувати</string>"))
        assertTrue(ukXml.contains("<string name=\"action_return\">Повернутись</string>"))
        assertTrue(ukXml.contains("<string name=\"action_ok\">Добре</string>"))
        assertTrue(enXml.contains("name=\"recipe_source_confirm_title\""))
        assertTrue(ukXml.contains("name=\"recipe_source_confirm_title\""))

        // Verify pure Kotlin domain policy has zero Android/Compose imports
        val groupingPolicyKt = File("src/main/java/ua/zbirka/app/domain/policy/IngredientGroupingPolicy.kt").readText()
        assertFalse(groupingPolicyKt.contains("import android."))
        assertFalse(groupingPolicyKt.contains("import androidx."))

        // Verify no raw hardcoded .dp or hex Color(0x...) in updated UI components
        listOf(
            "src/main/java/ua/zbirka/app/ui/components/ZbirkaSplashOverlay.kt",
            "src/main/java/ua/zbirka/app/ui/components/HomeSegmentSwitcher.kt",
            "src/main/java/ua/zbirka/app/ui/components/AiEdgeGlowOverlay.kt",
            "src/main/java/ua/zbirka/app/ui/screens/RecipeDetailScreen.kt",
        ).forEach { path ->
            val source = File(path).readText()
            assertFalse("No raw Color(0x...) allowed in $path", source.contains("Color(0x"))
            assertFalse("No raw .dp literals allowed in $path", Regex("\\b\\d+\\.dp\\b").containsMatchIn(source))
        }
    }
}
