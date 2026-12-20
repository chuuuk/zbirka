package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.local.backup.ZipBackupArchiver
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class Release150FeaturesTest {

    @Test
    fun localeFallbackForcesUkrainianForRussianSystemLocale() {
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "ru"))
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "ru-RU"))
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "ru-UA"))
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "ru_RU"))
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "uk-UA"))
        assertEquals("en", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.System, "en-US"))
        assertEquals("en", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.English, "ru-RU"))
        assertEquals("uk", LocaleFallbackPolicy.resolveEffectiveLanguageTag(AppLocale.Ukrainian, "en-US"))
    }

    @Test
    fun dailyRecipeStrictFilterRequiresStepsIngredientsAndExcludesPreps() {
        fun fullDish(id: String, title: String) = Recipe(
            id = RecipeId(id),
            title = title,
            ingredientGroups = listOf(IngredientGroup(ingredients = listOf(Ingredient(id = "i1", name = "Item")))),
            steps = listOf(Step(order = 1, instruction = "Cook")),
        )

        val missingSteps = fullDish("no-steps", "Soup").copy(steps = emptyList())
        val sauce = fullDish("sauce", "Sauce Tartar")
        val dough = fullDish("dough", "Тісто для піци")
        val prepType = fullDish("prep", "Base stock").copy(type = RecipeType.PREP)
        val taggedPrep = fullDish("tagged", "Tomato mix").copy(tags = listOf(Tag(id = "t1", name = "Заготовка")))

        assertFalse(DailyRecipeRotationPolicy.isEligibleForDailyRecipe(missingSteps))
        assertFalse(DailyRecipeRotationPolicy.isEligibleForDailyRecipe(sauce))
        assertFalse(DailyRecipeRotationPolicy.isEligibleForDailyRecipe(dough))
        assertFalse(DailyRecipeRotationPolicy.isEligibleForDailyRecipe(prepType))
        assertFalse(DailyRecipeRotationPolicy.isEligibleForDailyRecipe(taggedPrep))

        // Strictly returns null even if 5+ recipes exist when they are all doughs/sauces/preps
        val onlyPreps = listOf(
            fullDish("p1", "Тісто 1"),
            fullDish("p2", "Соус 2"),
            fullDish("p3", "Dough 3"),
            fullDish("p4", "Sauce 4"),
            fullDish("p5", "Заготовка 5"),
        )
        assertNull(DailyRecipeRotationPolicy.selectDailyRecipe(onlyPreps, "2026-12-20"))

        val validDishes = (1..5).map { fullDish("d$it", "Борщ $it") }
        assertNotNull(DailyRecipeRotationPolicy.selectDailyRecipe(validDishes, "2026-12-20"))
    }

    @Test
    fun manualMenuSearchReturnsRankedMatchesAndSkipsShortQueriesAndStubs() {
        val library = listOf(
            Recipe(
                id = RecipeId("r1"),
                title = "Олів'є",
                ingredientGroups = listOf(IngredientGroup(ingredients = listOf(Ingredient(id = "1", name = "Картопля")))),
            ),
            Recipe(
                id = RecipeId("r2"),
                title = "Салат Олів'є святковий",
                ingredientGroups = listOf(IngredientGroup(ingredients = listOf(Ingredient(id = "2", name = "Горошок")))),
            ),
            Recipe(
                id = RecipeId("stub"),
                title = "Олів'є порожній",
            ),
        )

        assertTrue(MenuDishLinkPolicy.findMatchingRecipesForQuery("о", library).isEmpty())
        val matches = MenuDishLinkPolicy.findMatchingRecipesForQuery("олів", library, limit = 4)
        assertEquals(listOf(RecipeId("r1"), RecipeId("r2")), matches.map { it.id })
    }

    @Test
    fun linkedRecipeAndSectionHelpersPreserveAllIngredients() {
        val targetRecipe = Recipe(id = RecipeId("dough-1"), title = "Тісто на пиріг")
        val linkedIng = RecipeComponentAndSectionPolicy.createLinkedRecipeIngredient(targetRecipe, id = "ing-link")
        assertTrue(RecipeComponentAndSectionPolicy.isLinkedRecipeIngredient(linkedIng))
        assertEquals(RecipeId("dough-1"), RecipeComponentAndSectionPolicy.extractLinkedRecipeId(linkedIng))

        val flour = Ingredient(id = "i1", name = "Борошно")
        val milk = Ingredient(id = "i2", name = "Молоко")
        val sugar = Ingredient(id = "i3", name = "Цукор")
        val grouped = RecipeComponentAndSectionPolicy.applyIdMappedSections(
            flatIngredients = listOf(flour, milk, sugar),
            sectionToIngredientIds = listOf("Коржі" to listOf("i1", "i2")),
        )
        assertTrue(RecipeComponentAndSectionPolicy.isSectionDivider(grouped[0]))
        assertEquals("Коржі", grouped[0].name)
        assertEquals(listOf("i1", "i2", "i3"), grouped.filterNot(RecipeComponentAndSectionPolicy::isSectionDivider).map { it.id })

        val merged = RecipeComponentAndSectionPolicy.removeSectionDividerPreservingItems(grouped, 0)
        assertEquals(listOf("i1", "i2", "i3"), merged.map { it.id })
        assertTrue(merged.none(RecipeComponentAndSectionPolicy::isSectionDivider))
    }

    @Test
    fun zipBackupWritesCoversAndReadsLegacyImagesBackwardCompatibly() {
        val tempDir = Files.createTempDirectory("zbirka_zip_test").toFile()
        val coverFile = File(tempDir, "cover_1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val out = ByteArrayOutputStream()

        ZipBackupArchiver.writeZip(
            backupJson = """{"schemaVersion":1,"recipes":[],"menus":[]}""",
            imageFiles = mapOf("images/cover_1.jpg" to coverFile),
            outputStream = out,
        )
        val zipBytes = out.toByteArray()
        assertTrue(ZipBackupArchiver.isZipArchive(zipBytes))
        assertFalse(ZipBackupArchiver.isZipArchive("""{"schemaVersion":1}""".toByteArray()))

        val entryNames = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var e = zis.nextEntry
            while (e != null) {
                entryNames += e.name
                e = zis.nextEntry
            }
        }
        assertTrue("backup.json" in entryNames)
        assertTrue("covers/cover_1.jpg" in entryNames)

        val restoreDir = File(tempDir, "restored")
        val readResult = ZipBackupArchiver.readZip(ByteArrayInputStream(zipBytes), restoreDir)
        assertTrue(readResult.isSuccess)
        assertTrue(File(restoreDir, "cover_1.jpg").exists())

        // Legacy images/ prefix compatibility + traversal rejection
        val legacyOut = ByteArrayOutputStream()
        ZipOutputStream(legacyOut).use { zos ->
            zos.putNextEntry(ZipEntry("backup.json"))
            zos.write("""{"schemaVersion":1,"recipes":[],"menus":[]}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("images/legacy.jpg"))
            zos.write(byteArrayOf(9, 8, 7))
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("images/../evil.txt"))
            zos.write("nope".toByteArray())
            zos.closeEntry()
        }
        val legacyRestoreDir = File(tempDir, "legacy_restored")
        val legacyResult = ZipBackupArchiver.readZip(ByteArrayInputStream(legacyOut.toByteArray()), legacyRestoreDir)
        assertTrue(legacyResult.isSuccess)
        assertTrue(File(legacyRestoreDir, "legacy.jpg").exists())
        assertFalse(File(tempDir, "evil.txt").exists())

        tempDir.deleteRecursively()
    }

    @Test
    fun shoppingListSmartPackagingMergesVagueUnitsAndCapsDefaults() {
        val r1 = Recipe(
            id = RecipeId("r1"),
            title = "Dish 1",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Олія соняшникова", unit = MeasurementUnit.CUSTOM, customUnit = "для смаження"),
                        Ingredient(name = "Часник", unit = MeasurementUnit.TO_TASTE),
                        Ingredient(name = "Оцет", unit = MeasurementUnit.TO_TASTE),
                        Ingredient(name = "Кріп", unit = MeasurementUnit.CUSTOM, customUnit = "жменя"),
                        Ingredient(name = "Сіль", unit = MeasurementUnit.PINCH),
                        Ingredient(name = "Цукор", unit = MeasurementUnit.G, amount = 100.0),
                    ),
                ),
            ),
        )
        val r2 = Recipe(
            id = RecipeId("r2"),
            title = "Dish 2",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Олія соняшникова"),
                        Ingredient(name = "Часник", unit = MeasurementUnit.PINCH),
                        Ingredient(name = "Сіль", unit = MeasurementUnit.TO_TASTE),
                        Ingredient(name = "Цукор", unit = MeasurementUnit.TO_TASTE),
                    ),
                ),
            ),
        )
        val merged = ShoppingListMerger.merge(
            contributions = listOf(
                ShoppingListMerger.RecipeContribution(r1, 2),
                ShoppingListMerger.RecipeContribution(r2, 2),
            ),
            scope = ua.zbirka.app.domain.model.ShoppingScope.MENU,
            scopeId = "m1",
        )
        val oil = merged.single { it.normalizedName.contains("олі") }
        assertEquals(ua.zbirka.app.domain.model.MeasurementUnit.L, oil.unit)
        assertEquals(1.0, oil.amount!!, 0.001)

        val garlic = merged.single { it.normalizedName.contains("часник") }
        assertEquals("головка", garlic.customUnit)
        assertEquals(1.0, garlic.amount!!, 0.001)

        val vinegar = merged.single { it.normalizedName.contains("оцет") }
        assertEquals("пляшка", vinegar.customUnit)
        assertEquals(1.0, vinegar.amount!!, 0.001)

        val dill = merged.single { it.normalizedName.contains("кріп") }
        assertEquals("пучок", dill.customUnit)
        assertEquals(1.0, dill.amount!!, 0.001)

        val salt = merged.single { it.normalizedName.contains("сіль") }
        assertEquals("пачка", salt.customUnit)
        assertEquals(1.0, salt.amount!!, 0.001)

        // Explicit 100 g overrides vague sugar "to taste"
        val sugar = merged.single { it.normalizedName.contains("цукор") }
        assertEquals(ua.zbirka.app.domain.model.MeasurementUnit.G, sugar.unit)
        assertEquals(100.0, sugar.amount!!, 0.001)
    }

    @Test
    fun shoppingListNormalizesGenitiveMilkPotatoAndCapsOilDefault() {
        val r1 = Recipe(
            id = RecipeId("g1"),
            title = "Cake",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Борошна", amount = 200.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Молока", unit = MeasurementUnit.TO_TASTE),
                        Ingredient(name = "Картопля", unit = MeasurementUnit.TO_TASTE),
                        Ingredient(name = "Олія соняшникова", unit = MeasurementUnit.CUSTOM, customUnit = "для смаження"),
                    ),
                ),
            ),
        )
        val r2 = Recipe(
            id = RecipeId("g2"),
            title = "Pancakes",
            servings = 2,
            ingredientGroups = listOf(
                IngredientGroup(
                    ingredients = listOf(
                        Ingredient(name = "Борошно", amount = 100.0, unit = MeasurementUnit.G),
                        Ingredient(name = "Олія соняшникова", amount = 60.0, unit = MeasurementUnit.ML),
                    ),
                ),
            ),
        )
        val merged = ShoppingListMerger.merge(
            contributions = listOf(
                ShoppingListMerger.RecipeContribution(r1, 2),
                ShoppingListMerger.RecipeContribution(r2, 2),
            ),
            scope = ua.zbirka.app.domain.model.ShoppingScope.MENU,
            scopeId = "m-gen",
        )
        val flour = merged.single { it.name == "Борошно" }
        assertEquals(300.0, flour.amount!!, 0.001)

        val milk = merged.single { it.name == "Молоко" }
        assertEquals(MeasurementUnit.L, milk.unit)
        assertEquals(1.0, milk.amount!!, 0.001)

        val potato = merged.single { it.name == "Картопля" }
        assertEquals(MeasurementUnit.KG, potato.unit)
        assertEquals(1.0, potato.amount!!, 0.001)

        val oil = merged.single { it.normalizedName.contains("олі") }
        assertFalse(oil.formattedAmount == "1.06")
    }
}
