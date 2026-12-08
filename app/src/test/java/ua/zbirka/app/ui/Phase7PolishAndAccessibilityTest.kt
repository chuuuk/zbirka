package ua.zbirka.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.OfflineImportDecision
import ua.zbirka.app.data.remote.OfflineImportFallbackPolicy
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.ui.components.SplashLaunchState
import ua.zbirka.app.ui.theme.ZbirkaAccent
import ua.zbirka.app.ui.theme.ZbirkaSizes
import ua.zbirka.app.ui.theme.zbirkaDarkColors
import ua.zbirka.app.ui.theme.zbirkaLightColors
import kotlin.math.max
import kotlin.math.min

class Phase7PolishAndAccessibilityTest {

    @Test
    fun splashLaunchStateDismissesOnlyAfterBothDataAndMinHoldComplete() {
        var state = SplashLaunchState()
        assertTrue(state.shouldShowSplash)

        state = state.markDataReady()
        assertTrue(state.shouldShowSplash)

        state = state.markMinHoldComplete()
        assertFalse(state.shouldShowSplash)

        // Reverse order also works deterministically
        val reverse = SplashLaunchState().markMinHoldComplete()
        assertTrue(reverse.shouldShowSplash)
        assertFalse(reverse.markDataReady().shouldShowSplash)
    }

    @Test
    fun offlineImportFallbackPolicyPreservesLinksAndTextAsLocalDrafts() {
        val online = OfflineImportFallbackPolicy.evaluate(
            isOnline = true,
            rawInput = "https://example.ua/borscht",
            nowEpochMs = 1_000L,
        )
        assertTrue(online is OfflineImportDecision.ProceedOnline)

        val offlineUrl = OfflineImportFallbackPolicy.evaluate(
            isOnline = false,
            rawInput = "https://instagram.com/reel/abc",
            nowEpochMs = 2_000L,
        ) as OfflineImportDecision.OfflineFallback
        assertEquals(SourceType.LINK, offlineUrl.suggestedDraft.sourceType)
        assertEquals("https://instagram.com/reel/abc", offlineUrl.suggestedDraft.sourceUrl)

        val offlineText = OfflineImportFallbackPolicy.evaluate(
            isOnline = false,
            rawInput = "Борщ з пампушками\nБуряк 300 г",
            nowEpochMs = 3_000L,
        ) as OfflineImportDecision.OfflineFallback
        assertEquals(SourceType.TEXT, offlineText.suggestedDraft.sourceType)
        assertEquals("Борщ з пампушками", offlineText.suggestedDraft.title)
    }

    @Test
    fun allThemeAccentsAndSurfacesMeetWcagAaContrastAndTouchTargetMinimums() {
        val sizes = ZbirkaSizes()
        assertTrue("minTouchTarget must be >= 44dp", sizes.minTouchTarget >= 44.dp)
        assertTrue("iconControl must be >= 44dp", sizes.iconControl >= 44.dp)

        for (accent in ZbirkaAccent.entries) {
            val ratio = contrastRatio(accent.color, accent.onColor)
            assertTrue(
                "Accent ${accent.name} contrast ratio $ratio must be >= 4.5:1",
                ratio >= 4.5,
            )
        }

        val light = zbirkaLightColors()
        val dark = zbirkaDarkColors()

        assertTrue(contrastRatio(light.ink, light.background) >= 4.5)
        assertTrue(contrastRatio(light.ink, light.surface) >= 4.5)
        assertTrue(contrastRatio(light.lime, light.brandSurface) >= 4.5)
        assertTrue(contrastRatio(light.onWarning, light.warning) >= 4.5)

        assertTrue(contrastRatio(dark.ink, dark.background) >= 4.5)
        assertTrue(contrastRatio(dark.ink, dark.surface) >= 4.5)
        assertTrue(contrastRatio(dark.lime, dark.brandSurface) >= 4.5)
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = c1.luminance().toDouble()
        val l2 = c2.luminance().toDouble()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
