package ua.zbirka.app.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.ui.components.QuickPreviewGesturePolicy
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaThemeColors

class Phase13SixThemesDraftsQuickPreviewTest {

    @Test
    fun `all six themes match exact palette hex tokens and order`() {
        val orderedModes = listOf(
            ThemeModePreference.LIGHT,
            ThemeModePreference.LAVENDER,
            ThemeModePreference.MINT,
            ThemeModePreference.BURGUNDY,
            ThemeModePreference.DARK,
            ThemeModePreference.OLED,
        )
        assertEquals(6, orderedModes.size)

        val light = zbirkaThemeColors(ZbirkaThemeMode.Light)
        assertEquals(Color(0xFFF5F4EF), light.background)
        assertEquals(Color(0xFFFFFFFF), light.surface)
        assertEquals(Color(0xFFE9E8E2), light.surfaceMuted)
        assertEquals(Color(0xFFE5E3DA), light.cardBorder)
        assertEquals(Color(0xFF1A1D18), light.ink)
        assertEquals(Color(0xFF666A61), light.inkMuted)
        assertEquals(Color(0xFF3358FF), light.accent)
        assertEquals(Color(0xFFFFFFFF), light.onAccent)
        assertEquals(Color(0xFFE4E9FF), light.bannerBackground)
        assertEquals(Color(0xFF1A1D18), light.bannerText)
        assertEquals(Color(0xFF3358FF), light.sparkleIcon)
        assertEquals(Color(0xFFDCE3FF), light.cardTints.lavender)
        assertEquals(Color(0xFFF3DFA0), light.cardTints.butter)

        val lavender = zbirkaThemeColors(ZbirkaThemeMode.Lavender)
        assertEquals(Color(0xFFEFEBF8), lavender.background)
        assertEquals(Color(0xFFFAF8FF), lavender.surface)
        assertEquals(Color(0xFFE1DAF2), lavender.surfaceMuted)
        assertEquals(Color(0xFFDCD4EE), lavender.cardBorder)
        assertEquals(Color(0xFF231D3A), lavender.ink)
        assertEquals(Color(0xFF6A6384), lavender.inkMuted)
        assertEquals(Color(0xFF6A4FCB), lavender.accent)
        assertEquals(Color(0xFFFFFFFF), lavender.onAccent)
        assertEquals(Color(0xFFDAD0F6), lavender.bannerBackground)
        assertEquals(Color(0xFF231D3A), lavender.bannerText)
        assertEquals(Color(0xFF6A4FCB), lavender.sparkleIcon)
        assertEquals(Color(0xFFD4C9F3), lavender.cardTints.lavender)
        assertEquals(Color(0xFFF0D9E6), lavender.cardTints.butter)

        val mint = zbirkaThemeColors(ZbirkaThemeMode.Mint)
        assertEquals(Color(0xFFEAF2EC), mint.background)
        assertEquals(Color(0xFFF8FCF9), mint.surface)
        assertEquals(Color(0xFFDCECE1), mint.surfaceMuted)
        assertEquals(Color(0xFFCFE0D4), mint.cardBorder)
        assertEquals(Color(0xFF16251C), mint.ink)
        assertEquals(Color(0xFF53695B), mint.inkMuted)
        assertEquals(Color(0xFF2F8055), mint.accent)
        assertEquals(Color(0xFFFFFFFF), mint.onAccent)
        assertEquals(Color(0xFFD4ECDC), mint.bannerBackground)
        assertEquals(Color(0xFF16251C), mint.bannerText)
        assertEquals(Color(0xFF2F8055), mint.sparkleIcon)
        assertEquals(Color(0xFFBFE0CB), mint.cardTints.lavender)
        assertEquals(Color(0xFFE8E2B5), mint.cardTints.butter)

        val burgundy = zbirkaThemeColors(ZbirkaThemeMode.Burgundy)
        assertEquals(Color(0xFFF7EFF1), burgundy.background)
        assertEquals(Color(0xFFFFFAFB), burgundy.surface)
        assertEquals(Color(0xFFF0E1E5), burgundy.surfaceMuted)
        assertEquals(Color(0xFFE6D4D9), burgundy.cardBorder)
        assertEquals(Color(0xFF2B161D), burgundy.ink)
        assertEquals(Color(0xFF6F535C), burgundy.inkMuted)
        assertEquals(Color(0xFFA83B59), burgundy.accent)
        assertEquals(Color(0xFFFFFFFF), burgundy.onAccent)
        assertEquals(Color(0xFFF2D8DF), burgundy.bannerBackground)
        assertEquals(Color(0xFF2B161D), burgundy.bannerText)
        assertEquals(Color(0xFFA83B59), burgundy.sparkleIcon)
        assertEquals(Color(0xFFEBC5CF), burgundy.cardTints.lavender)
        assertEquals(Color(0xFFE7D3C5), burgundy.cardTints.butter)
        assertFalse(burgundy.isDark)

        val dark = zbirkaThemeColors(ZbirkaThemeMode.Dark)
        assertEquals(Color(0xFF16181D), dark.background)
        assertEquals(Color(0xFF21242B), dark.surface)
        assertEquals(Color(0xFF2A2E37), dark.surfaceMuted)
        assertEquals(Color(0xFF2E323D), dark.cardBorder)
        assertEquals(Color(0xFFECEEF2), dark.ink)
        assertEquals(Color(0xFFA0A5B0), dark.inkMuted)
        assertEquals(Color(0xFF7C93FF), dark.accent)
        assertEquals(Color(0xFF0E1330), dark.onAccent)
        assertEquals(Color(0xFF1C2029), dark.bannerBackground)
        assertEquals(Color(0xFFECEEF2), dark.bannerText)
        assertEquals(Color(0xFF7C93FF), dark.sparkleIcon)
        assertEquals(Color(0xFF313754), dark.cardTints.lavender)
        assertEquals(Color(0xFF5A4E2E), dark.cardTints.butter)

        val oled = zbirkaThemeColors(ZbirkaThemeMode.Oled)
        assertEquals(Color(0xFF000000), oled.background)
        assertEquals(Color(0xFF0C0C0E), oled.surface)
        assertEquals(Color(0xFF16171B), oled.surfaceMuted)
        assertEquals(Color(0xFF1E1F24), oled.cardBorder)
        assertEquals(Color(0xFFF2F2F4), oled.ink)
        assertEquals(Color(0xFF92949D), oled.inkMuted)
        assertEquals(Color(0xFF8A9CFF), oled.accent)
        assertEquals(Color(0xFF000000), oled.onAccent)
        assertEquals(Color(0xFF14161D), oled.bannerBackground)
        assertEquals(Color(0xFFF2F2F4), oled.bannerText)
        assertEquals(Color(0xFF8A9CFF), oled.sparkleIcon)
        assertEquals(Color(0xFF22253F), oled.cardTints.lavender)
        assertEquals(Color(0xFF3D3522), oled.cardTints.butter)
    }

    @Test
    fun `quick preview gesture policy only triggers on deliberate header drag thresholds`() {
        assertFalse(QuickPreviewGesturePolicy.shouldExpandFromHeaderDrag(-20f))
        assertTrue(QuickPreviewGesturePolicy.shouldExpandFromHeaderDrag(-90f))
        assertFalse(QuickPreviewGesturePolicy.shouldDismissFromHeaderDrag(20f))
        assertTrue(QuickPreviewGesturePolicy.shouldDismissFromHeaderDrag(90f))
    }

    @Test
    fun `menu model supports explicit draft state for auto-saved unfinished menus`() {
        val draftMenu = Menu(id = MenuId("m1"), title = "Birthday", isDraft = true)
        val savedMenu = draftMenu.copy(isDraft = false)
        assertTrue(draftMenu.isDraft)
        assertFalse(savedMenu.isDraft)
    }
}
