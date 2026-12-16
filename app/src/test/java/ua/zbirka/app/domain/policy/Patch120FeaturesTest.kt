package ua.zbirka.app.domain.policy

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.ui.theme.ZbirkaPalette
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaLightColors
import ua.zbirka.app.ui.theme.zbirkaThemeColors
import java.io.File

class Patch120FeaturesTest {

    @Test
    fun contextualChatChipsAdaptToRecentRecipesTimeSeasonAndHolidays() {
        val winterBreakfastUk = ContextualChatChipPolicy.buildPromptPool(
            recentRecipeTitles = listOf("Борщ український"),
            hourOfDay = 8,
            month = 12,
            dayOfMonth = 24,
            isUkrainian = true,
        )
        assertTrue(winterBreakfastUk.none { it.contains("борщ", ignoreCase = true) })
        assertTrue(winterBreakfastUk.any { it.contains("снідан", ignoreCase = true) })
        assertTrue(winterBreakfastUk.any { it.contains("святков", ignoreCase = true) })
        assertTrue(winterBreakfastUk.any { it.contains("зимов", ignoreCase = true) || it.contains("зігріваюч", ignoreCase = true) })

        val summerDinnerEn = ContextualChatChipPolicy.buildPromptPool(
            recentRecipeTitles = emptyList(),
            hourOfDay = 19,
            month = 7,
            dayOfMonth = 15,
            isUkrainian = false,
        )
        assertTrue(summerDinnerEn.any { it.contains("dinner", ignoreCase = true) })
        assertTrue(summerDinnerEn.any { it.contains("summer", ignoreCase = true) || it.contains("berry", ignoreCase = true) })
        assertTrue(summerDinnerEn.size >= 8)

        val page0 = ContextualChatChipPolicy.sliceForPage(winterBreakfastUk, page = 0, batchSize = 5)
        val page1 = ContextualChatChipPolicy.sliceForPage(winterBreakfastUk, page = 1, batchSize = 5)
        assertEquals(5, page0.size)
        assertNotEquals(page0, page1)
    }

    @Test
    fun cookStepChipsAdaptDynamicallyAcrossStepsAndIngredients() {
        val ingredients = listOf(
            Ingredient(name = "Цибуля", amount = 2.0),
            Ingredient(name = "Вершки", amount = 200.0),
        )
        val step1 = Step(
            order = 1,
            title = "Обсмаження",
            instruction = "Дрібно наріжте цибулю та обсмажте на пательні до золотистості.",
            timerSeconds = 300,
        )
        val step2 = Step(
            order = 2,
            title = "Запікання",
            instruction = "Додайте вершки та запікайте в духовці при 180 градусах.",
            timerSeconds = 1200,
        )

        val step1Prompts = CookStepChipPolicy.buildStepPrompts(
            step = step1,
            stepIndex = 0,
            totalSteps = 2,
            ingredients = ingredients,
            isUkrainian = true,
        )
        val step2Prompts = CookStepChipPolicy.buildStepPrompts(
            step = step2,
            stepIndex = 1,
            totalSteps = 2,
            ingredients = ingredients,
            isUkrainian = true,
        )

        assertTrue(step1Prompts.any { it.contains("цибул", ignoreCase = true) })
        assertTrue(step1Prompts.any { it.contains("обсмаж", ignoreCase = true) || it.contains("пательн", ignoreCase = true) })
        assertTrue(step2Prompts.any { it.contains("вершк", ignoreCase = true) })
        assertTrue(step2Prompts.any { it.contains("духов", ignoreCase = true) || it.contains("готовність", ignoreCase = true) || it.contains("конвекц", ignoreCase = true) })
        assertNotEquals(
            CookStepChipPolicy.sliceForPage(step1Prompts, page = 0, batchSize = 3),
            CookStepChipPolicy.sliceForPage(step2Prompts, page = 0, batchSize = 3),
        )
    }

    @Test
    fun lightBluePaletteAndAllSixThemeTokensFollow120Guideline() {
        val light = zbirkaLightColors()
        assertEquals(Color(0xFFE4E9FF), light.bannerBackground)
        assertEquals(Color(0xFFDCE3FF), light.mascotButtonBackground)
        assertEquals(Color(0xFFDCE3FF), light.mascotBadgeBackground)
        assertEquals(Color(0xFF3358FF), light.accent)
        assertEquals(ZbirkaPalette.LightInk, light.bannerText)
        assertNotEquals(Color.Transparent, light.cardBorder)
        assertNotEquals(Color.Transparent, light.blockBorder)

        val mint = zbirkaThemeColors(ZbirkaThemeMode.Mint)
        val burgundy = zbirkaThemeColors(ZbirkaThemeMode.Burgundy)
        assertEquals(ZbirkaPalette.MintInk, mint.bannerText)
        assertEquals(ZbirkaPalette.BurgundyInk, burgundy.bannerText)

        for (mode in listOf(
            ZbirkaThemeMode.Light,
            ZbirkaThemeMode.Lavender,
            ZbirkaThemeMode.Mint,
            ZbirkaThemeMode.Burgundy,
            ZbirkaThemeMode.Dark,
            ZbirkaThemeMode.Oled,
        )) {
            val colors = zbirkaThemeColors(mode)
            assertNotEquals("cardBorder must be visible in $mode", Color.Transparent, colors.cardBorder)
            assertNotEquals("blockBorder must be visible in $mode", Color.Transparent, colors.blockBorder)
            assertNotEquals("snackbarSurface must be opaque in $mode", Color.Transparent, colors.snackbarSurface)
        }
    }

    @Test
    fun obsoleteScreensAreRemovedFromCodebase() {
        assertFalse(File("src/main/java/ua/zbirka/app/ui/screens/BootstrapPlaceholderScreen.kt").exists())
        assertFalse(File("src/main/java/ua/zbirka/app/ui/screens/CreateRecipeScreen.kt").exists())
    }
}
