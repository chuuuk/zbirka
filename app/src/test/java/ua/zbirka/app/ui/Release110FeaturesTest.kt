package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.remote.JsonLdRecipeParser
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.ActiveCookingTimerPolicy
import ua.zbirka.app.domain.policy.DuplicateDetectionPolicy
import ua.zbirka.app.domain.policy.DuplicateMatchReason
import ua.zbirka.app.domain.policy.ReleaseNotesFormatter
import ua.zbirka.app.ui.components.StrawberryMascotSpec
import java.io.File

class Release110FeaturesTest {

    private fun sampleRecipe(
        id: String = "r-1",
        title: String = "Сирники класичні",
        sourceUrl: String? = "https://www.instagram.com/reel/ABC123/?igsh=xyz",
        ingredients: List<String> = listOf("Сир кисломолочний", "Яйце", "Борошно", "Цукор"),
    ): Recipe = Recipe(
        id = RecipeId(id),
        title = title,
        sourceUrl = sourceUrl,
        ingredientGroups = listOf(
            IngredientGroup(
                title = null,
                ingredients = ingredients.map { Ingredient(name = it, amount = 100.0, unit = MeasurementUnit.G) },
            ),
        ),
        createdAtEpochMs = 1L,
        updatedAtEpochMs = 1L,
    )

    @Test
    fun duplicateDetectionCatchesSourceUrlTitleAndIngredientMatches() {
        val existing = listOf(sampleRecipe())

        val urlDupDraft = RecipeDraft(
            id = DraftId("d-1"),
            title = "Інша назва",
            sourceUrl = "https://instagram.com/reel/ABC123",
            updatedAtEpochMs = 2L,
        )
        val urlMatch = DuplicateDetectionPolicy.findDuplicateRecipe(urlDupDraft, existing)
        assertNotNull(urlMatch)
        assertEquals(DuplicateMatchReason.SOURCE_URL, urlMatch!!.reason)

        val titleDupDraft = RecipeDraft(
            id = DraftId("d-2"),
            title = "  сирники класичні ",
            updatedAtEpochMs = 2L,
        )
        val titleMatch = DuplicateDetectionPolicy.findDuplicateRecipe(titleDupDraft, existing)
        assertNotNull(titleMatch)
        assertEquals(DuplicateMatchReason.TITLE, titleMatch!!.reason)

        val ingredientDupDraft = RecipeDraft(
            id = DraftId("d-3"),
            title = "Домашні творожні оладки",
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf("Сир кисломолочний", "Яйце", "Борошно", "Цукор").map {
                        Ingredient(name = it, amount = 50.0, unit = MeasurementUnit.G)
                    },
                ),
            ),
            updatedAtEpochMs = 2L,
        )
        val ingMatch = DuplicateDetectionPolicy.findDuplicateRecipe(ingredientDupDraft, existing)
        assertNotNull(ingMatch)
        assertEquals(DuplicateMatchReason.INGREDIENTS, ingMatch!!.reason)

        val uniqueDraft = RecipeDraft(
            id = DraftId("d-4"),
            title = "Борщ український",
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf("Буряк", "Капуста", "Картопля").map {
                        Ingredient(name = it, amount = 200.0, unit = MeasurementUnit.G)
                    },
                ),
            ),
            updatedAtEpochMs = 2L,
        )
        assertNull(DuplicateDetectionPolicy.findDuplicateRecipe(uniqueDraft, existing))
    }

    @Test
    fun duplicateDetectionCatchesTagsAndShoppingItems() {
        val tags = listOf(Tag(id = "t-1", name = "Сніданок", normalizedName = "сніданок"))
        assertNotNull(DuplicateDetectionPolicy.findDuplicateTag(" сніданок ", tags))
        assertNull(DuplicateDetectionPolicy.findDuplicateTag("Вечеря", tags))

        val shopping = listOf(
            ShoppingItem(
                id = "s-1",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "Молоко",
                normalizedName = "молоко",
            ),
        )
        assertTrue(DuplicateDetectionPolicy.isDuplicateShoppingItem("молоко", shopping))
        assertFalse(DuplicateDetectionPolicy.isDuplicateShoppingItem("Кефір", shopping))
    }

    @Test
    fun instagramCoverExtractionSkipsPlayOverlayCardsAndPrefersCleanDisplayUrl() {
        assertTrue(
            JsonLdRecipeParser.isPlayOverlayThumbnailUrl(
                "https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=12345",
            ),
        )
        val html = """
            <html>
              <head>
                <meta property="og:image" content="https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=999" />
              </head>
              <body>
                <script>{"display_url":"https:\/\/scontent.cdninstagram.com\/v\/dish_clean.jpg?a=1\u0026b=2"}</script>
              </body>
            </html>
        """.trimIndent()
        val extracted = JsonLdRecipeParser.extractImageUrlFromHtml(html)
        assertEquals("https://scontent.cdninstagram.com/v/dish_clean.jpg?a=1&b=2", extracted)
    }

    @Test
    fun release110DomainPurityTokenDisciplineAndChangelogHold() {
        val dupPolicyKt = File("src/main/java/ua/zbirka/app/domain/policy/DuplicateDetectionPolicy.kt").readText()
        assertFalse(dupPolicyKt.contains("import android."))
        assertFalse(dupPolicyKt.contains("import androidx."))

        listOf(
            "src/main/java/ua/zbirka/app/ui/components/StrawberryMascot.kt",
            "src/main/java/ua/zbirka/app/ui/components/AiEdgeGlowOverlay.kt",
            "src/main/java/ua/zbirka/app/ui/components/QuickPreviewSheet.kt",
            "src/main/java/ua/zbirka/app/ui/screens/ReviewGateScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/CookModeScreen.kt",
        ).forEach { path ->
            val source = File(path).readText()
            assertFalse("No raw Color(0x...) allowed in $path", source.contains("Color(0x"))
            assertFalse("No raw .dp literals allowed in $path", Regex("\\b\\d+\\.dp\\b").containsMatchIn(source))
        }

        val enXml = File("src/main/res/values/strings.xml").readText()
        val ukXml = File("src/main/res/values-uk/strings.xml").readText()
        assertTrue(enXml.contains("name=\"changelog_1_1_0_title\""))
        assertTrue(ukXml.contains("name=\"changelog_1_1_0_title\""))
        assertTrue(enXml.contains("name=\"ai_import_loading_video\""))
        assertTrue(ukXml.contains("name=\"ai_import_loading_video\""))

        assertTrue(File("../README.md").readText().contains("Release-1.1.8"))
        assertTrue(File("../README.uk.md").readText().contains("1.1.8"))
        assertTrue(enXml.contains("name=\"changelog_1_1_8_title\""))
        assertTrue(ukXml.contains("name=\"changelog_1_1_8_title\""))
        for (i in 1..6) {
            assertTrue("Missing ai_import_status_$i in uk", ukXml.contains("name=\"ai_import_status_$i\""))
            assertTrue("Missing ai_import_status_$i in en", enXml.contains("name=\"ai_import_status_$i\""))
        }
        assertTrue(ukXml.contains("<string name=\"settings_section_ai\">ІМПОРТ</string>"))
        assertTrue(enXml.contains("<string name=\"settings_section_ai\">IMPORT</string>"))
        assertTrue(ukXml.contains("<string name=\"cook_ask_ai_button\">Спитати</string>"))
        assertTrue(enXml.contains("<string name=\"cook_ask_ai_button\">Ask</string>"))
        assertTrue(ukXml.contains("<string name=\"cook_ai_panel_title\">Кулінарний помічник</string>"))
        assertTrue(ukXml.contains("<string name=\"paste_text_ai_modal_action\">Оформити</string>"))
        assertTrue(ukXml.contains("<string name=\"unit_pinch\">дрібка</string>"))
        assertTrue(enXml.contains("<string name=\"unit_pinch\">pinch</string>"))
        assertTrue(ukXml.contains("<string name=\"ai_popover_take_photo\">Сфотографувати</string>"))
        assertTrue(enXml.contains("<string name=\"ai_popover_take_photo\">Take photo</string>"))
        assertTrue(ukXml.contains("<string name=\"editor_field_title_heading\">Назва</string>"))
        assertTrue(ukXml.contains("<string name=\"editor_field_title_placeholder\">Введіть назву рецепту</string>"))
        for (i in 1..12) {
            assertTrue("Missing non_recipe_error_$i in uk", ukXml.contains("name=\"non_recipe_error_$i\""))
            assertTrue("Missing non_recipe_error_$i in en", enXml.contains("name=\"non_recipe_error_$i\""))
        }
        assertTrue(File("src/main/java/ua/zbirka/app/ui/components/HomeSegmentSwitcher.kt").readText().contains("MenuBook"))
        val nonRecipeOverlayKt = File("src/main/java/ua/zbirka/app/ui/components/NonRecipeErrorOverlay.kt").readText()
        assertFalse(Regex("\\b\\d+\\.dp\\b").containsMatchIn(nonRecipeOverlayKt))
        assertFalse(Regex("Color\\(0x").containsMatchIn(nonRecipeOverlayKt))
        assertTrue(StrawberryMascotSpec.RESPECTS_REDUCED_MOTION)
        assertTrue(ukXml.contains("<string name=\"link_modal_import\">Створити</string>"))
        assertTrue(enXml.contains("<string name=\"link_modal_import\">Create</string>"))
        assertTrue(enXml.contains("name=\"cook_ask_ai_button\""))
        assertTrue(ukXml.contains("name=\"cook_ask_ai_button\""))
        assertTrue(ukXml.contains("<string name=\"link_modal_hint\">Вставте посилання на рецепт</string>"))
        assertTrue(enXml.contains("<string name=\"link_modal_hint\">Paste recipe link</string>"))
        assertTrue(File("src/main/java/ua/zbirka/app/ui/components/AiActionSheet.kt").readText().contains("fun AddRecipeActionSheet"))
        // Verify Culinary Chat has no perimeter glow overlay
        assertFalse(File("src/main/java/ua/zbirka/app/ui/screens/AiCookingChatScreen.kt").readText().contains("AiEdgeGlowOverlay"))

        // Verify uncommon ingredient policy is pure Kotlin and tooltip UI follows token discipline
        val uncommonPolicyKt = File("src/main/java/ua/zbirka/app/domain/policy/UncommonIngredientPolicy.kt").readText()
        assertFalse(uncommonPolicyKt.contains("import android."))
        assertFalse(uncommonPolicyKt.contains("import androidx."))
        val tooltipUiKt = File("src/main/java/ua/zbirka/app/ui/components/IngredientTooltipComponents.kt").readText()
        assertFalse(Regex("\\b\\d+\\.dp\\b").containsMatchIn(tooltipUiKt))
        assertFalse(Regex("Color\\(0x").containsMatchIn(tooltipUiKt))

        // Verify StrawberryMascot uses exact existing icon asset and provides SparkleStrawberryIcon
        assertTrue(StrawberryMascotSpec.USES_EXISTING_ICON_ASSET)
        assertFalse(StrawberryMascotSpec.USES_CUSTOM_CANVAS_REDRAW)
        assertTrue(StrawberryMascotSpec.HAS_SPARKLE_VARIANT)
        val mascotKt = File("src/main/java/ua/zbirka/app/ui/components/StrawberryMascot.kt").readText()
        assertTrue(mascotKt.contains("painterResource"))
        assertTrue(mascotKt.contains("ic_launcher_foreground"))
        assertTrue(mascotKt.contains("ic_launcher_monochrome"))
        assertTrue(mascotKt.contains("fun SparkleStrawberryIcon"))

        val activeTimerPolicyKt = File("src/main/java/ua/zbirka/app/domain/policy/ActiveCookingTimerPolicy.kt").readText()
        assertFalse(activeTimerPolicyKt.contains("import android."))
        assertFalse(activeTimerPolicyKt.contains("import androidx."))
    }

    @Test
    fun activeCookingTimerPolicyAllowsThermalCookingStepsAndSkipsPrepSteps() {
        assertTrue(
            ActiveCookingTimerPolicy.shouldShowTimer(
                Step(order = 1, instruction = "Тушкуйте овочі на слабкому вогні 20 хвилин.", timerSeconds = 1200),
            ),
        )
        assertTrue(
            ActiveCookingTimerPolicy.shouldShowTimer(
                Step(order = 2, instruction = "Bake in a preheated oven for 35 minutes.", timerSeconds = 2100),
            ),
        )
        assertFalse(
            ActiveCookingTimerPolicy.shouldShowTimer(
                Step(order = 3, instruction = "Наріжте цибулю та моркву кубиками.", timerSeconds = 300),
            ),
        )
        assertFalse(
            ActiveCookingTimerPolicy.shouldShowTimer(
                Step(order = 4, instruction = "Замаринуйте курку на 30 хвилин у холодильнику.", timerSeconds = 1800),
            ),
        )
        assertFalse(
            ActiveCookingTimerPolicy.shouldShowTimer(
                Step(order = 5, instruction = "Chop herbs and mix with olive oil.", timerSeconds = 180),
            ),
        )

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.permission.REQUEST_INSTALL_PACKAGES"))
        assertTrue(manifest.contains("androidx.core.content.FileProvider"))
        assertTrue(File("src/main/res/xml/file_paths.xml").readText().contains("updates/"))

        val formatterKt = File("src/main/java/ua/zbirka/app/domain/policy/ReleaseNotesFormatter.kt").readText()
        assertFalse(formatterKt.contains("import android."))
        assertFalse(formatterKt.contains("import androidx."))
    }

    @Test
    fun releaseNotesFormatterExtractsActiveLanguageAndStripsMarkdown() {
        val bilingual = """
            ## 🇺🇦 Українська — Що нового у Збірці v1.1.1

            - **Пряме оновлення:** завантаження APK в застосунку.
            - Чисті нотатки без `Markdown`.

            ---

            ## 🇬🇧 English — What's New in Zbirka v1.1.1

            - **In-app OTA update:** direct APK download and installer launch.
            - Clean release notes without `Markdown`.

            ---

            ### 📦 Installation
            Download **`zbirka-1.1.1-release.apk`** below.
        """.trimIndent()

        val uk = ReleaseNotesFormatter.formatForLanguage(bilingual, "uk")
        assertTrue(uk.contains("• Пряме оновлення: завантаження APK в застосунку."))
        assertTrue(uk.contains("• Чисті нотатки без Markdown."))
        assertFalse(uk.contains("##"))
        assertFalse(uk.contains("**"))
        assertFalse(uk.contains("In-app OTA update"))

        val en = ReleaseNotesFormatter.formatForLanguage(bilingual, "en")
        assertTrue(en.contains("• In-app OTA update: direct APK download and installer launch."))
        assertTrue(en.contains("• Clean release notes without Markdown."))
        assertFalse(en.contains("##"))
        assertFalse(en.contains("**"))
        assertFalse(en.contains("Пряме оновлення"))
        assertFalse(en.contains("Installation"))
    }
}
