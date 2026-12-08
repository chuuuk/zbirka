package ua.zbirka.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.data.remote.SocialCaptionExtractor
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.ui.components.AiEdgeGlowSpec
import ua.zbirka.app.ui.navigation.ShareIntakeParser
import ua.zbirka.app.ui.navigation.SharedIntakePayload
import ua.zbirka.app.ui.screens.ReviewGateState

class Phase6ImportAndReviewTest {

    @Test
    fun jsonLdParserExtractsStructuredRecipeAndParsesUkrainianIngredients() {
        val html = """
            <html><head>
            <script type="application/ld+json">
            {
              "@context": "https://schema.org",
              "@graph": [
                {
                  "@type": "Recipe",
                  "name": "Сирники з ягодами",
                  "description": "Ніжні домашні сирники",
                  "prepTime": "PT10M",
                  "cookTime": "PT15M",
                  "recipeYield": "3 порції",
                  "recipeIngredient": [
                    "цукровий пісок – 2,5 ст. ложки",
                    "400 г сир кисломолочний"
                  ],
                  "recipeInstructions": [
                    { "@type": "HowToStep", "name": "Тісто", "text": "Змішайте інгредієнти." },
                    { "@type": "HowToStep", "text": "Обсмажте до золотистої скоринки." }
                  ]
                }
              ]
            }
            </script>
            </head><body></body></html>
        """.trimIndent()

        val draft = JsonLdRecipeParser.extractFromHtml(html, "https://example.ua/syrnyky")
        assertNotNull(draft)
        assertEquals("Сирники з ягодами", draft!!.title)
        assertEquals(10, draft.prepTimeMinutes)
        assertEquals(15, draft.cookTimeMinutes)
        assertEquals(3, draft.servings)

        val ingredients = draft.ingredientGroups.flatMap { it.ingredients }
        assertEquals(2, ingredients.size)
        assertEquals("цукровий пісок", ingredients[0].name)
        assertEquals(2.5, ingredients[0].amount!!, 0.001)
        assertEquals(MeasurementUnit.TBSP, ingredients[0].unit)
        assertEquals(400.0, ingredients[1].amount!!, 0.001)
        assertEquals(MeasurementUnit.G, ingredients[1].unit)

        assertEquals(2, draft.steps.size)
        assertEquals("Тісто", draft.steps[0].title)
    }

    @Test
    fun socialCaptionExtractorStripsLoginChromeAndIncludesExpandScript() {
        val raw = """
            Log in
            Увійти
            Сирники за 15 хвилин: 400 г сиру, 1 яйце, 3 ст. л. борошна.
            Forgot password
            Privacy Policy
            Обсмажувати на середньому вогні по 3 хв з кожного боку.
        """.trimIndent()

        val cleaned = SocialCaptionExtractor.cleanCaptionNoise(raw)
        assertFalse(cleaned.contains("Log in"))
        assertFalse(cleaned.contains("Увійти"))
        assertFalse(cleaned.contains("Privacy Policy"))
        assertTrue(cleaned.contains("Сирники за 15 хвилин"))
        assertTrue(cleaned.contains("Обсмажувати на середньому вогні"))

        assertTrue(SocialCaptionExtractor.SOCIAL_EXPAND_AND_EXTRACT_JS.contains("'ще'"))
        assertTrue(SocialCaptionExtractor.SOCIAL_EXPAND_AND_EXTRACT_JS.contains("'more'"))
        assertTrue(SocialCaptionExtractor.SOCIAL_EXPAND_AND_EXTRACT_JS.contains("'більше'"))
    }

    @Test
    fun geminiResponseParserHandlesFencesConflictsCropBoxAndRepairPrompt() {
        val fencedJson = """
            ```json
            {
              "title": "Сирники",
              "description": "З ягідним соусом",
              "servings": 3,
              "prepTimeMinutes": 10,
              "cookTimeMinutes": 15,
              "difficulty": "EASY",
              "tags": ["Сніданки"],
              "cropBox": [100, 150, 850, 900],
              "ingredients": [
                { "name": "Борошно", "amount": 3, "unit": "tbsp", "confidence": "LOW", "conflictNote": "Audio says 3 tbsp, screen says 4 tbsp" },
                { "name": "Яйце", "amount": 1, "unit": "pcs", "confidence": "HIGH" }
              ],
              "steps": [
                { "title": "Заміс", "instruction": "Розімніть сир виделкою.", "timerSeconds": 180 }
              ]
            }
            ```
        """.trimIndent()

        val parsed = GeminiResponseParser.parse(
            rawModelText = fencedJson,
            sourceType = SourceType.VIDEO,
            sourceSummary = "clip.mp4",
        ).getOrThrow()

        assertEquals("Сирники", parsed.reviewDraft.draft.title)
        assertNotNull(parsed.cropBox)
        assertEquals(100, parsed.cropBox!!.yMin)
        assertEquals(900, parsed.cropBox!!.xMax)
        assertTrue(parsed.reviewDraft.hasLowConfidenceItems)
        assertEquals(1, parsed.reviewDraft.conflicts.size)
        assertTrue(parsed.reviewDraft.conflicts[0].message.contains("4 tbsp"))

        // ReviewGateState marks conflict resolved cleanly
        val initialGate = ReviewGateState(parsed.reviewDraft)
        assertEquals(1, initialGate.activeConflicts.size)
        val resolvedGate = initialGate.markConflictResolved(parsed.reviewDraft.conflicts[0].id)
        assertTrue(resolvedGate.activeConflicts.isEmpty())

        // Malformed JSON triggers failure and repair prompt
        val broken = GeminiResponseParser.parse("{title: broken", SourceType.TEXT)
        assertTrue(broken.isFailure)
        val repairPrompt = GeminiResponseParser.buildRepairPrompt("{title: broken", "unexpected token")
        assertTrue(repairPrompt.contains("Return ONLY valid JSON"))
    }

    @Test
    fun edgeGlowSpecAndShareIntakeParserContractsHold() {
        assertTrue(AiEdgeGlowSpec.USES_STROKE_ONLY)
        assertTrue(AiEdgeGlowSpec.INTERIOR_IS_TRANSPARENT)

        val urlShare = ShareIntakeParser.parseTextOrUrl("https://instagram.com/reel/abc123")
        assertTrue(urlShare is SharedIntakePayload.Url)
        assertEquals("https://instagram.com/reel/abc123", (urlShare as SharedIntakePayload.Url).url)

        val textShare = ShareIntakeParser.parseTextOrUrl("400 г сиру, 1 яйце, 3 ст. л. борошна, перемішати і смажити на вершковому маслі до готовності")
        assertTrue(textShare is SharedIntakePayload.Text)
    }
}
