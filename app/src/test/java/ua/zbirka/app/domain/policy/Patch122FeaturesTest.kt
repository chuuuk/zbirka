package ua.zbirka.app.domain.policy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import java.io.File

class Patch122FeaturesTest {

    @Test
    fun webBlogArticleExtractorRetrievesFullRecipeTextInsteadOfShortOgDescription() {
        val html = """
            <html>
              <head>
                <title>Борщ із квасолею — GastroTravel</title>
                <meta property="og:description" content="Смачний домашній рецепт українського борщу." />
              </head>
              <body>
                <header><nav>Головна Блог Контакти</nav></header>
                <article>
                  <h1>Борщ із квасолею</h1>
                  <p>Інгредієнти: 400 г яловичини, 2 буряки, 3 картоплини, 1 морква, 150 г квасолі.</p>
                  <p>Крок 1: Замочіть квасолю на ніч і відваріть бульйон протягом 1 години.</p>
                  <p>Крок 2: Обсмажте буряк із морквою та томатною пастою, додайте у каструлю та варіть ще 20 хвилин.</p>
                  <p>Читайте також: 10 найкращих салатів на зиму</p>
                </article>
                <footer>Підписатися на розсилку newsletter</footer>
              </body>
            </html>
        """.trimIndent()

        val preview = JsonLdRecipeParser.extractPageCaptionPreview(
            html = html,
            sourceUrl = "https://gastrotravel.club/ua/blog/borshch-iz-kvasoleiu",
        )
        assertTrue(preview.extractedText.length > 180)
        assertTrue(preview.extractedText.contains("400 г яловичини"))
        assertTrue(preview.extractedText.contains("Обсмажте буряк"))
        assertFalse(preview.extractedText.contains("Читайте також"))
        assertFalse(preview.extractedText.contains("Підписатися на розсилку"))
    }

    @Test
    fun shoppingListUsesInlineCrossOnlyWithoutSwipeToDelete() {
        val src = File("src/main/java/ua/zbirka/app/ui/screens/ShoppingListScreen.kt").readText()
        assertFalse(src.contains("SwipeToDeleteRow"))
        assertTrue(src.contains("Icons.Rounded.Close"))
    }

    @Test
    fun reviewGateTracksCoverRemovedAndUpdatedCopyStringsHold() {
        val reviewSrc = File("src/main/java/ua/zbirka/app/ui/screens/ReviewGateScreen.kt").readText()
        assertTrue(reviewSrc.contains("coverRemoved"))
        assertTrue(reviewSrc.contains("effectiveCoverPath"))

        val ukXml = File("src/main/res/values-uk/strings.xml").readText()
        val enXml = File("src/main/res/values/strings.xml").readText()
        assertTrue(ukXml.contains("<string name=\"cook_ai_panel_title\">Помічник</string>"))
        assertTrue(enXml.contains("<string name=\"cook_ai_panel_title\">Assistant</string>"))
        assertTrue(ukXml.contains("<string name=\"empty_search_mascot_title\">Здається такий рецепт ми ще не створили</string>"))
        assertTrue(enXml.contains("<string name=\"empty_search_mascot_title\">Looks like we haven\\'t created this recipe yet</string>"))
    }
}
