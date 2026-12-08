package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.resolveThemeModeSafely
import ua.zbirka.app.ui.theme.zbirkaThemeColors

class Phase14CrashSafetyTest {

    @Test
    fun `theme mode resolver handles legacy, unknown, blank, and mixed-case preference values safely`() {
        assertEquals(ZbirkaThemeMode.System, resolveThemeModeSafely(null))
        assertEquals(ZbirkaThemeMode.System, resolveThemeModeSafely(""))
        assertEquals(ZbirkaThemeMode.System, resolveThemeModeSafely("LEGACY_UNKNOWN_THEME"))
        assertEquals(ZbirkaThemeMode.Oled, resolveThemeModeSafely("oled"))
        assertEquals(ZbirkaThemeMode.Lavender, resolveThemeModeSafely("LAVENDER"))
        assertEquals(ZbirkaThemeMode.Burgundy, resolveThemeModeSafely("Amber"))
        assertEquals(ZbirkaThemeMode.Burgundy, resolveThemeModeSafely("BURGUNDY"))

        // Every enum value resolves to valid non-null color tokens in both light and dark system states
        for (mode in ZbirkaThemeMode.entries) {
            val lightSys = zbirkaThemeColors(mode, isSystemDark = false)
            val darkSys = zbirkaThemeColors(mode, isSystemDark = true)
            assertTrue(lightSys.background != lightSys.ink)
            assertTrue(darkSys.background != darkSys.ink)
        }
    }

    @Test
    fun `event logger records sanitized exception summaries without leaking API keys`() {
        AppEventLogger.clear()
        val fakeError = IllegalStateException("Failed calling https://api.test?key=AIzaSySecretKey123456789012345")
        AppEventLogger.logException("CRASH", "Settings crash test", fakeError)

        val formatted = AppEventLogger.formatAll()
        assertTrue(formatted.contains("[CRASH]"))
        assertTrue(formatted.contains("Settings crash test"))
        assertTrue(formatted.contains("IllegalStateException"))
        assertFalse(formatted.contains("AIzaSySecretKey"))
        assertTrue(formatted.contains("[REDACTED]"))
    }
}
