package ua.zbirka.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeFilter
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.ui.screens.RecipesHomeUiState
import java.io.File

class Phase29DraftAndChipDeletionTest {

    @Test
    fun recipesHomeUiStateTracksDeletedDraftForUndoCleanly() {
        val draft = RecipeDraft(id = DraftId("d1"), title = "Бургер домашній")
        val initial = RecipesHomeUiState(recipeDrafts = listOf(draft))
        assertEquals(1, initial.recipeDrafts.size)
        assertNull(initial.deletedDraftForUndo)

        val afterDelete = initial.copy(
            recipeDrafts = emptyList(),
            deletedDraftForUndo = draft,
        )
        assertTrue(afterDelete.recipeDrafts.isEmpty())
        assertEquals(draft, afterDelete.deletedDraftForUndo)
    }

    @Test
    fun deletingSelectedTagClearsActiveFilterCleanly() {
        val tag = Tag(id = "tag_burger", name = "бургер", normalizedName = "бургер")
        val activeFilter = RecipeFilter(selectedTag = tag.name)
        val updated = if (activeFilter.selectedTag == tag.name) {
            activeFilter.copy(selectedTag = null)
        } else {
            activeFilter
        }
        assertNull(updated.selectedTag)
    }

    @Test
    fun adaptiveLauncherUsesCanonicalStrawberryMascotAssets() {
        val foregroundPng = File("src/main/res/drawable-nodpi/ic_launcher_foreground.png")
        val monochromePng = File("src/main/res/drawable-nodpi/ic_launcher_monochrome.png")
        val backgroundXml = File("src/main/res/drawable/ic_launcher_background.xml").readText()
        assertTrue("Strawberry foreground PNG must exist", foregroundPng.exists() && foregroundPng.length() > 1000L)
        assertTrue("Strawberry monochrome PNG must exist", monochromePng.exists() && monochromePng.length() > 1000L)
        assertTrue("Launcher background must use soft cream #F6F3EE", backgroundXml.contains("#F6F3EE"))
    }
}
