package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.ui.screens.MenuDrinksHelper
import java.io.File

class Phase30ShareDrinksAndIconTest {

    @Test
    fun menuDrinksHelperDetectsDrinksCourseInUkrainianAndEnglish() {
        assertTrue(MenuDrinksHelper.isDrinksCourse("Напої"))
        assertTrue(MenuDrinksHelper.isDrinksCourse("  напої  "))
        assertTrue(MenuDrinksHelper.isDrinksCourse("Drinks"))
        assertTrue(MenuDrinksHelper.isDrinksCourse("Beverages"))
        assertFalse(MenuDrinksHelper.isDrinksCourse("Основні"))
        assertFalse(MenuDrinksHelper.isDrinksCourse("Desserts"))
    }

    @Test
    fun menuDrinksHelperRoundTripsNotesAndAdditionalDrinksCleanly() {
        val combinedUk = MenuDrinksHelper.combineNotesAndExtraDrinks(
            notes = "Поставити свічки о 18:00",
            extraDrinks = "Узвар, шампанське, мінеральна вода",
            label = "Додаткові напої",
        )
        val (notesUk, drinksUk) = MenuDrinksHelper.splitNotesAndExtraDrinks(combinedUk)
        assertEquals("Поставити свічки о 18:00", notesUk)
        assertEquals("Узвар, шампанське, мінеральна вода", drinksUk)

        val combinedEn = MenuDrinksHelper.combineNotesAndExtraDrinks(
            notes = "",
            extraDrinks = "Wine, sparkling water",
            label = "Additional drinks",
        )
        val (notesEn, drinksEn) = MenuDrinksHelper.splitNotesAndExtraDrinks(combinedEn)
        assertEquals("", notesEn)
        assertEquals("Wine, sparkling water", drinksEn)
    }

    @Test
    fun release100HasEmptyChangelogNoIntrinsicLazyCrashAndShortAddCopy() {
        val enXml = File("src/main/res/values/strings.xml").readText()
        val ukXml = File("src/main/res/values-uk/strings.xml").readText()

        assertFalse("Old 0.0.x changelog entries must be cleared in en", enXml.contains("changelog_v0_0_"))
        assertFalse("Old 0.0.x changelog entries must be cleared in uk", ukXml.contains("changelog_v0_0_"))
        assertTrue(enXml.contains("name=\"engineering_changelog_empty\""))
        assertTrue(ukXml.contains("name=\"engineering_changelog_empty\""))

        assertTrue(enXml.contains("<string name=\"menu_add_dish_from_library\">Add</string>"))
        assertTrue(ukXml.contains("<string name=\"menu_add_dish_from_library\">Додати</string>"))
        assertTrue(enXml.contains("<string name=\"menu_add_dish_action\">Add</string>"))
        assertTrue(ukXml.contains("<string name=\"menu_add_dish_action\">Додати</string>"))

        val homeScreenKt = File("src/main/java/ua/zbirka/app/ui/screens/RecipesHomeScreen.kt").readText()
        assertFalse(
            "RecipesHomeScreen must never wrap LazyRow/SubcomposeLayout in IntrinsicSize",
            homeScreenKt.contains("IntrinsicSize."),
        )
    }
}
