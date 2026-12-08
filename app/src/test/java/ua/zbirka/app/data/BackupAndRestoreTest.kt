package ua.zbirka.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.local.backup.BackupCodec
import ua.zbirka.app.data.local.backup.BackupMergePlanner
import ua.zbirka.app.data.local.backup.ZipBackupArchiver
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files

class BackupAndRestoreTest {

    @Test
    fun backupJsonRoundTripsAndExcludesAnySecretFields() {
        val recipe = Recipe(
            id = RecipeId("uuid-1"),
            title = "Сирники",
            servings = 3,
            updatedAtEpochMs = 5_000L,
        )
        val menu = Menu(
            id = MenuId("menu-1"),
            title = "Недільний сніданок",
            guestCount = 4,
            updatedAtEpochMs = 6_000L,
        )
        val settings = AppSettings()

        val rawJson = BackupCodec.encodePackage(
            recipes = listOf(recipe),
            menus = listOf(menu),
            settings = settings,
            exportedAtEpochMs = 9_000L,
        )

        // Ensure no secret/apiKey fields exist in backup JSON
        assertFalse(rawJson.contains("apiKey", ignoreCase = true))
        assertFalse(rawJson.contains("secret", ignoreCase = true))

        val decoded = BackupCodec.decodePackage(rawJson).getOrThrow()
        assertEquals(1, decoded.schemaVersion)
        assertEquals(9_000L, decoded.exportedAtEpochMs)
        assertEquals(1, decoded.recipes.size)
        assertEquals(1, decoded.menus.size)
        assertEquals("Сирники", decoded.recipes[0].title)
    }

    @Test
    fun backupDecodeRejectsUnsupportedFutureSchemaVersion() {
        val futureJson = """{"schemaVersion":99,"exportedAtEpochMs":1000,"recipes":[],"menus":[]}"""
        val result = BackupCodec.decodePackage(futureJson)
        assertTrue(result.isFailure)
    }

    @Test
    fun uuidMergePlannerNeverOverwritesNewerLocalItems() {
        val existingRecipes = listOf(
            Recipe(id = RecipeId("same-newer-local"), title = "Local Newer", updatedAtEpochMs = 2_000L),
            Recipe(id = RecipeId("same-older-local"), title = "Local Older", updatedAtEpochMs = 1_000L),
        )
        val incomingRecipes = listOf(
            Recipe(id = RecipeId("same-newer-local"), title = "Backup Stale", updatedAtEpochMs = 1_500L),
            Recipe(id = RecipeId("same-older-local"), title = "Backup Newer", updatedAtEpochMs = 3_000L),
            Recipe(id = RecipeId("brand-new"), title = "Brand New", updatedAtEpochMs = 1_000L),
        )

        val plan = BackupMergePlanner.planMerge(
            existingRecipes = existingRecipes,
            incomingRecipes = incomingRecipes,
            existingMenus = emptyList(),
            incomingMenus = listOf(Menu(id = MenuId("m1"), title = "Menu 1", updatedAtEpochMs = 500L)),
        )

        assertEquals(1, plan.summary.recipesAdded)
        assertEquals(1, plan.summary.recipesUpdated)
        assertEquals(1, plan.summary.recipesSkippedNewer)
        assertEquals(1, plan.summary.menusAdded)
        assertEquals(0, plan.summary.menusUpdated)

        val upsertedIds = plan.recipesToUpsert.map { it.id.value }.toSet()
        assertEquals(setOf("same-older-local", "brand-new"), upsertedIds)
    }

    @Test
    fun zipBackupArchiverPackagesAndRestoresJsonAndImagesSafely() {
        val tempDir = Files.createTempDirectory("zbirka_zip_test").toFile()
        try {
            val sourceImg = File(tempDir, "cover.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
            val json = """{"schemaVersion":1,"exportedAtEpochMs":1000,"recipes":[],"menus":[]}"""

            val zipBytes = ByteArrayOutputStream()
            ZipBackupArchiver.writeZip(
                backupJson = json,
                imageFiles = mapOf("images/cover.jpg" to sourceImg),
                outputStream = zipBytes,
            )

            val extractDir = File(tempDir, "restored_images")
            val restored = ZipBackupArchiver.readZip(
                inputStream = ByteArrayInputStream(zipBytes.toByteArray()),
                targetImagesDir = extractDir,
            ).getOrThrow()

            assertEquals(json, restored.backupJson)
            assertEquals(listOf("images/cover.jpg"), restored.extractedImagePaths)
            assertTrue(File(extractDir, "cover.jpg").exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
