package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Patch128FeaturesTest {

    @Test
    fun normalizeUnitToUkrainianTranslatesEnglishAndSystemTokens() {
        assertEquals("дрібка", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("pinch"))
        assertEquals("ч. л.", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("tsp"))
        assertEquals("ст. л.", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("tbsp"))
        assertEquals("за смаком", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("to_taste"))
        assertEquals("за смаком", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("to taste"))
        assertEquals("г", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("g"))
        assertEquals("кг", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("kg"))
        assertEquals("мл", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("ml"))
        assertEquals("л", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("l"))
        assertEquals("шт", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("pcs"))
        assertEquals("шт", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("piece"))
        assertEquals("зубчик", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("clove"))
        assertEquals("пучок", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("bunch"))
        assertEquals("г", SmartUnitSuggestionPolicy.normalizeUnitToUkrainian("г"))
    }

    @Test
    fun suggestUnitsForIngredientNormalizesAiEnglishUnitsInUkrainianMode() {
        val normalized = SmartUnitSuggestionPolicy.suggestUnitsForIngredient(
            ingredientName = "Сіль",
            aiSuggestedUnits = listOf("pinch", "tsp", "to_taste", "g"),
            isUkrainian = true,
        )
        assertEquals(listOf("дрібка", "ч. л.", "за смаком", "г"), normalized)
    }

    @Test
    fun recipeGridCardUsesFavoriteHeartInsteadOfEyeAndNoRawDpLiterals() {
        val homeSource = File("src/main/java/ua/zbirka/app/ui/screens/RecipesHomeScreen.kt").readText()
        assertFalse("Eye icon should be removed from RecipesHomeScreen", homeSource.contains("Icons.Rounded.Visibility"))
        assertTrue(homeSource.contains("Icons.Rounded.FavoriteBorder"))

        listOf(
            "src/main/java/ua/zbirka/app/ui/screens/ManualRecipeEditorScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/RecipeDetailScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/SettingsScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/MenusListScreen.kt",
            "src/main/java/ua/zbirka/app/ui/screens/ShoppingListScreen.kt",
            "src/main/java/ua/zbirka/app/ui/components/QuickPreviewSheet.kt",
            "src/main/java/ua/zbirka/app/ui/components/CustomListsSheet.kt",
        ).forEach { path ->
            val src = File(path).readText()
            assertFalse("No raw .dp literals allowed in $path", Regex("\\b\\d+\\.dp\\b").containsMatchIn(src))
            assertFalse("No raw Color(0x...) allowed in $path", src.contains("Color(0x"))
        }
    }
}
