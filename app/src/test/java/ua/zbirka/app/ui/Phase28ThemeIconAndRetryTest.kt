package ua.zbirka.app.ui

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.GeminiHttpException
import ua.zbirka.app.ui.theme.ZbirkaPalette
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaThemeColors
import java.net.SocketTimeoutException

class Phase28ThemeIconAndRetryTest {

    @Test
    fun lavenderThemeUsesSoftLightBannerAndHighContrastText() {
        val lavender = zbirkaThemeColors(ZbirkaThemeMode.Lavender)
        assertTrue(
            "Lavender bannerBackground should be a soft light lilac tint, not near-black",
            lavender.bannerBackground.luminance() > 0.65f,
        )
        assertEquals(ZbirkaPalette.LavenderInk, lavender.bannerText)
        assertEquals(ZbirkaPalette.LavenderInkMuted, lavender.bannerSubtext)
        assertTrue(
            "Lavender banner text should maintain crisp contrast on bannerBackground",
            lavender.bannerText.luminance() < 0.08f,
        )
    }

    @Test
    fun geminiRetryPlanIncludesProgressiveBackoffAndSecondaryModelFallback() {
        val plan = AiModelConfig.buildAttemptPlan(AiModelConfig.DEFAULT_GEMINI_MODEL)
        assertEquals(4, plan.size)
        assertEquals("gemini-3.5-flash-lite", plan[0].modelName)
        assertEquals(0L, plan[0].delayBeforeMs)
        assertFalse(plan[0].isFallbackModel)

        assertEquals("gemini-3.5-flash-lite", plan[1].modelName)
        assertTrue(plan[1].delayBeforeMs > 0L)
        assertFalse(plan[1].isFallbackModel)

        assertEquals("gemini-3.5-flash-lite", plan[2].modelName)
        assertTrue(plan[2].delayBeforeMs > plan[1].delayBeforeMs)
        assertFalse(plan[2].isFallbackModel)

        assertEquals(AiModelConfig.FALLBACK_GEMINI_MODEL, plan[3].modelName)
        assertTrue(plan[3].isFallbackModel)
    }

    @Test
    fun geminiRetryableErrorClassifierMatchesTransient503AndTimeoutOnly() {
        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(503)))
        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(429)))
        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(502)))
        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(504)))
        assertTrue(AiModelConfig.isRetryableError(SocketTimeoutException("timeout")))

        assertFalse(AiModelConfig.isRetryableError(GeminiHttpException(401)))
        assertFalse(AiModelConfig.isRetryableError(GeminiHttpException(403)))
        assertFalse(AiModelConfig.isRetryableError(GeminiHttpException(404)))
        assertFalse(AiModelConfig.isRetryableError(IllegalArgumentException("bad input")))
    }
}
