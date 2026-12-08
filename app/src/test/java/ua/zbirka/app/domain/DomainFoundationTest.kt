package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.RecipeId

class DomainFoundationTest {

    @Test
    fun recipeIdStoresNonBlankValue() {
        val id = RecipeId("recipe-001")
        assertEquals("recipe-001", id.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun recipeIdRejectsBlankValue() {
        RecipeId("   ")
    }

    @Test
    fun menuIdStoresNonBlankValue() {
        val id = MenuId("menu-001")
        assertEquals("menu-001", id.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun menuIdRejectsBlankValue() {
        MenuId("")
    }

    @Test
    fun appLocaleTagsMatchSupportedLanguages() {
        assertNull(AppLocale.System.languageTag)
        assertEquals("uk", AppLocale.Ukrainian.languageTag)
        assertEquals("en", AppLocale.English.languageTag)
    }
}
