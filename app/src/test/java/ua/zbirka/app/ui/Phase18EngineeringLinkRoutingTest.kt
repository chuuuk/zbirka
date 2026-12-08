package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.data.remote.SocialCaptionExtractor
import ua.zbirka.app.ui.navigation.ZbirkaBackStack
import ua.zbirka.app.ui.navigation.ZbirkaRoute

class Phase18EngineeringLinkRoutingTest {

    @Test
    fun `back stack supports full-screen engineering menu and direct ai menu auto-open`() {
        val engStack = ZbirkaBackStack().push(ZbirkaRoute.Settings).push(ZbirkaRoute.EngineeringMenu)
        assertEquals(ZbirkaRoute.EngineeringMenu, engStack.current)
        assertEquals(ZbirkaRoute.Settings, engStack.pop().current)

        val aiMenuRoute = ZbirkaRoute.MenuEditor(menuId = null, autoOpenAiFill = true)
        assertTrue(aiMenuRoute.autoOpenAiFill)
    }

    @Test
    fun `youtube and link caption extractor keeps real dish title and strips share boilerplate`() {
        val youtubeHtml = """
            <html><head>
            <meta property="og:title" content="Український борщ з пампушками - YouTube" />
            <meta property="og:description" content="Enjoy the videos and music you love" />
            <script>var ytInitialPlayerResponse = {"videoDetails":{"shortDescription":"Поділіться цим чудовим рецептом!\nІнгредієнти:\nБуряк 300 г\nКапуста 250 г\nПідписуйтесь на канал!"}};</script>
            </head></html>
        """.trimIndent()

        val preview = JsonLdRecipeParser.extractPageCaptionPreview(
            html = youtubeHtml,
            sourceUrl = "https://www.youtube.com/watch?v=test123",
        )
        assertEquals("Український борщ з пампушками", preview.pageTitle)
        assertTrue(preview.extractedText.contains("Український борщ з пампушками"))
        assertTrue(preview.extractedText.contains("Буряк 300 г"))
        assertFalse(preview.extractedText.contains("Поділіться цим чудовим рецептом", ignoreCase = true))
        assertFalse(preview.extractedText.contains("Підписуйтесь на канал", ignoreCase = true))
    }

    @Test
    fun `social caption noise cleaner strips promotional boilerplate lines`() {
        val cleaned = SocialCaptionExtractor.cleanCaptionNoise(
            """
            Сирники на сніданок
            Поділіться цим чудовим рецептом з друзями
            Сир 400 г, яйце 1 шт
            Share this video
            """.trimIndent(),
        )
        assertTrue(cleaned.contains("Сирники на сніданок"))
        assertTrue(cleaned.contains("Сир 400 г"))
        assertFalse(cleaned.contains("Поділіться цим чудовим рецептом"))
        assertFalse(cleaned.contains("Share this video"))
    }
}
