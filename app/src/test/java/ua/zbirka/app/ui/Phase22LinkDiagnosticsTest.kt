package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.LinkImportDiagnostics

class Phase22LinkDiagnosticsTest {

    @Test
    fun `link diagnostics detects source kinds and strips tracking query params for safe logs`() {
        assertEquals(
            "Instagram Reel",
            LinkImportDiagnostics.detectSourceKind("https://www.instagram.com/reel/ABC123/?igsh=secret_tracking"),
        )
        assertEquals(
            "YouTube",
            LinkImportDiagnostics.detectSourceKind("https://youtu.be/xyz987?si=tracker"),
        )
        assertEquals(
            "Web Page",
            LinkImportDiagnostics.detectSourceKind("https://klopotenko.com/borsch/"),
        )
        assertEquals(
            "https://www.instagram.com/reel/ABC123/",
            LinkImportDiagnostics.sanitizeUrlForLog("https://www.instagram.com/reel/ABC123/?igsh=secret_tracking&token=123"),
        )
    }

    @Test
    fun `link diagnostics identifies restricted or auth-walled pages without false positives`() {
        val reelUrl = "https://www.instagram.com/reel/ABC123/"
        assertTrue(LinkImportDiagnostics.isRestrictedOrEmptyExtraction("", reelUrl))
        assertTrue(LinkImportDiagnostics.isRestrictedOrEmptyExtraction(reelUrl, reelUrl))
        assertTrue(LinkImportDiagnostics.isRestrictedOrEmptyExtraction("Instagram", reelUrl))
        assertTrue(LinkImportDiagnostics.isRestrictedOrEmptyExtraction("Log in • Instagram", reelUrl))

        val validCaption = "Сирники на сніданок\nІнгредієнти: сир кисломолочний 400 г, яйце 1 шт, борошно 3 ст. л."
        assertFalse(LinkImportDiagnostics.isRestrictedOrEmptyExtraction(validCaption, reelUrl))
    }
}
