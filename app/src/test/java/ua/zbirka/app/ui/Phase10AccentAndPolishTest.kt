package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.ui.screens.HomeQuickActionMode
import ua.zbirka.app.ui.theme.ZbirkaAccent
import ua.zbirka.app.ui.theme.zbirkaDarkColors
import ua.zbirka.app.ui.theme.zbirkaLightColors

class Phase10AccentAndPolishTest {

    @Test
    fun allAccentOptionsPropagateUniformlyToLightAndDarkThemes() {
        for (accent in ZbirkaAccent.entries) {
            val light = zbirkaLightColors(accent)
            val dark = zbirkaDarkColors(accent)

            assertEquals(accent.color, light.accent)
            assertEquals(accent.onColor, light.onAccent)
            assertEquals(accent.color, dark.accent)
            assertEquals(accent.onColor, dark.onAccent)
        }
    }

    @Test
    fun culinaryPromptEnforcesNaturalTitleAdaptation() {
        val client = GeminiAiImportClient()
        val ukPrompt = client.buildLocalizedSystemInstruction("uk")
        assertTrue(ukPrompt.contains("Суші-пончики"))
        assertTrue(ukPrompt.contains("native cookbook"))
    }

    @Test
    fun homeQuickActionModesExposeCreateAndAiFlows() {
        assertEquals(
            setOf(HomeQuickActionMode.NONE, HomeQuickActionMode.CREATE, HomeQuickActionMode.AI),
            HomeQuickActionMode.entries.toSet(),
        )
    }
}
