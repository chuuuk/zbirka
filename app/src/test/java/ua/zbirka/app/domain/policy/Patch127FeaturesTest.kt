package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.Tag
import java.time.LocalDate

class Patch127FeaturesTest {

    @Test
    fun capitalizeFirstNormalizesLeadingCharacter() {
        assertEquals("Борщ", SmartUnitSuggestionPolicy.capitalizeFirst("борщ"))
        assertEquals("Кіко кола", SmartUnitSuggestionPolicy.capitalizeFirst("  кіко кола "))
        assertEquals("Десерт", SmartUnitSuggestionPolicy.capitalizeFirst("десерт"))
        assertEquals("", SmartUnitSuggestionPolicy.capitalizeFirst("   "))
    }

    @Test
    fun hybridUnitSuggestionsPreferAiUnitsAndClassifyLocally() {
        val aiUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient(
            ingredientName = "Молоко",
            aiSuggestedUnits = listOf("мл", "склянка"),
        )
        assertEquals(listOf("мл", "склянка"), aiUnits)

        val oilUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Оливкова олія")
        assertEquals(listOf("для смаження", "для змащування", "ст. л.", "ч. л.", "мл", "г"), oilUnits)

        val cannedUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Кукурудза консервована")
        assertEquals(listOf("банка", "уп", "г", "ст. л."), cannedUnits)

        val liquidUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Вода")
        assertEquals(listOf("мл", "л", "ст. л.", "ч. л."), liquidUnits)

        // Decoupled quantity parsing never mutates ingredient names when spaces are deleted
        val compactQty = IngredientParser.parseQuantityOnly("1шт")
        assertEquals(1.0, compactQty.amount!!, 0.001)
        assertEquals(MeasurementUnit.PCS, compactQty.unit)

        val fryingQty = IngredientParser.parseQuantityOnly("для смаження")
        assertEquals(null, fryingQty.amount)
        assertEquals("для смаження", fryingQty.customUnit)

        val spiceUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Чорний перець")
        assertEquals(listOf("за смаком", "дрібка", "ч. л.", "г"), spiceUnits)

        val countableUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Яйце куряче")
        assertEquals(listOf("шт", "зубчик", "г"), countableUnits)

        val dryUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Куряче філе")
        assertEquals(listOf("г", "кг", "ст. л.", "ч. л.", "шт"), dryUnits)

        // Zero-quantity protection: 0.4 pcs must never format as "0"
        val halfPcs = PortionScaler.formatAmount(0.5, null, MeasurementUnit.PCS)
        assertFalse("0.5 pcs must never round down to 0", halfPcs == "0")

        // Ukrainian jar pluralization
        assertEquals("банка", ShoppingListMerger.pluralizeUkrainianJar(1.0, "банка"))
        assertEquals("банки", ShoppingListMerger.pluralizeUkrainianJar(2.0, "банка"))
        assertEquals("банок", ShoppingListMerger.pluralizeUkrainianJar(5.0, "банка"))

        // Longest-match-first ingredient highlighting: never link generic "соусу" to "Соєвий соус"
        val noFalseSauceMatch = UncommonIngredientPolicy.findInlineMatches(
            stepText = "Приготування соусу: зніміть соус з вогню та остудіть.",
            highlightedNames = listOf("Соєвий соус"),
        )
        assertTrue("Generic 'соус' must not match 'Соєвий соус'", noFalseSauceMatch.isEmpty())

        val exactSoySauceMatch = UncommonIngredientPolicy.findInlineMatches(
            stepText = "Додайте 2 ст. л. соєвого соусу і перемішайте.",
            highlightedNames = listOf("Соєвий соус"),
        )
        assertEquals(1, exactSoySauceMatch.size)
        assertEquals("Соєвий соус", exactSoySauceMatch.first().ingredientName)

        // Full-list canonical ShoppingListMerger.mergeAll: typo/synonym merge + staple capping
        val existing = listOf(
            ShoppingItem(id = "1", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Цибуля рілчаста", normalizedName = "цибуля рілчаста", amount = 2.0, unit = MeasurementUnit.PCS),
            ShoppingItem(id = "2", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Перець чорний мелений", normalizedName = "перець чорний мелений", amount = 1.0, unit = MeasurementUnit.CUSTOM, customUnit = "уп"),
            ShoppingItem(id = "3", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Сіль", normalizedName = "сіль", amount = 2.0, unit = MeasurementUnit.TSP),
        )
        val incoming = listOf(
            ShoppingItem(id = "4", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Цибуля ріпчаста", normalizedName = "цибуля ріпчаста", amount = 1.0, unit = MeasurementUnit.PCS),
            ShoppingItem(id = "5", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Перець чорний мелений", normalizedName = "перець чорний мелений", amount = 1.0, unit = MeasurementUnit.PINCH),
            ShoppingItem(id = "6", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Сіль", normalizedName = "сіль", amount = null, unit = MeasurementUnit.TO_TASTE),
        )
        val reduced = ShoppingListMerger.mergeAll(existing, incoming, ShoppingScope.RECIPE, "global")
        assertEquals(3, reduced.size)
        val onion = reduced.first { it.name == "Цибуля ріпчаста" }
        assertEquals(3.0, onion.amount!!, 0.001)
        val pepper = reduced.first { it.name == "Перець чорний мелений" }
        assertEquals(1.0, pepper.amount!!, 0.001)
        assertEquals("уп", pepper.customUnit)
        val salt = reduced.first { it.name == "Сіль" }
        assertEquals(MeasurementUnit.TSP, salt.unit)
        assertEquals(2.0, salt.amount!!, 0.001)

        // v1.3.5 Offline CulinaryUnitConverter density conversions + drift-free toggle
        val honeyTbsp = CulinaryUnitConverter.convertOnUnitChipTap("50 г", "ст. л.", "Мед")
        assertEquals("2 ½ ст. л.", honeyTbsp.formattedText)
        val honeyBackToGrams = CulinaryUnitConverter.convertOnUnitChipTap(
            currentQtyText = honeyTbsp.formattedText,
            targetUnitChip = "г",
            ingredientName = "Мед",
            existingBaseGrams = honeyTbsp.baseGramsOrMl,
        )
        assertEquals("50 г", honeyBackToGrams.formattedText)

        // v1.3.5 Homoglyph, typo, singular/plural & Parmesan deduplication in ShoppingListMerger
        val homoglyphItems = listOf(
            ShoppingItem(id = "a", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Мaйaнез", normalizedName = "мaйaнез", amount = 100.0, unit = MeasurementUnit.G),
            ShoppingItem(id = "b", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Майонез", normalizedName = "майонез", amount = 50.0, unit = MeasurementUnit.G),
            ShoppingItem(id = "c", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Пармезан", normalizedName = "пармезан", amount = 40.0, unit = MeasurementUnit.G),
            ShoppingItem(id = "d", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Сир пармезан", normalizedName = "сир пармезан", amount = 60.0, unit = MeasurementUnit.G),
            ShoppingItem(id = "e", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Помідор", normalizedName = "помідор", amount = 2.0, unit = MeasurementUnit.PCS),
            ShoppingItem(id = "f", scope = ShoppingScope.RECIPE, scopeId = "global", name = "Помідори", normalizedName = "помідори", amount = 3.0, unit = MeasurementUnit.PCS),
        )
        val deduped = ShoppingListMerger.mergeAll(homoglyphItems, emptyList(), ShoppingScope.RECIPE, "global")
        assertEquals(3, deduped.size)
        assertEquals(150.0, deduped.first { it.name == "Майонез" }.amount!!, 0.001)
        assertEquals(100.0, deduped.first { it.name == "Сир пармезан" }.amount!!, 0.001)
        assertEquals(5.0, deduped.first { it.name == "Помідори" }.amount!!, 0.001)

        // v1.3.6 Unicode mixed fractions, non-numeric replacement, powdery pills & human-readable dates
        val mixedTbspToMl = CulinaryUnitConverter.convertOnUnitChipTap("1 ½ ст. л.", "мл", "Соєвий соус")
        assertEquals("22 мл", mixedTbspToMl.formattedText)
        val mixedTbspToTsp = CulinaryUnitConverter.convertOnUnitChipTap("1 ½ ст. л.", "ч. л.", "Вода")
        assertEquals("4 ½ ч. л.", mixedTbspToTsp.formattedText)
        val fryingReplace = CulinaryUnitConverter.convertOnUnitChipTap("400 мл", "для смаження", "Олія")
        assertEquals("для смаження", fryingReplace.formattedText)
        val starchUnits = SmartUnitSuggestionPolicy.suggestUnitsForIngredient("Крохмаль кукурудзяний", isUkrainian = true)
        assertTrue("Expected г, ст. л., ч. л. for starch, got $starchUnits", "г" in starchUnits && "ст. л." in starchUnits && "ч. л." in starchUnits)
        assertFalse("Should not suggest шт for starch", "шт" in starchUnits)
        assertEquals("24 грудня", MenuDishLinkPolicy.formatEventDateHuman("2026-12-24", isUkrainian = true))
        assertEquals("December 24", MenuDishLinkPolicy.formatEventDateHuman("2026-12-24", isUkrainian = false))

        // v1.3.7 Culinary Chat save-intent detection & non-model-gated recipe detection
        assertTrue(CookingChatRecipePolicy.isSaveRecipeIntent("Збережи рецепт"))
        assertTrue(CookingChatRecipePolicy.isSaveRecipeIntent("Додай у збірку"))
        assertTrue(CookingChatRecipePolicy.isSaveRecipeIntent("Save this recipe"))
        assertFalse(CookingChatRecipePolicy.isSaveRecipeIntent("Чим замінити сметану у борщі?"))

        // v1.4.0 Daily recipe full-dish filter & Ukrainian purity
        val doughRecipe = Recipe(
            id = RecipeId("dough_1"),
            title = "Тісто для піци",
            description = "Класичне дріжджове тісто.",
            tags = listOf(Tag(id = "t1", name = "Тісто", normalizedName = "тісто")),
            ingredientGroups = listOf(IngredientGroup(null, listOf(Ingredient(id = "i1", name = "Борошно", amount = 300.0, unit = MeasurementUnit.G)))),
        )
        val borschtRecipe = Recipe(
            id = RecipeId("borscht_1"),
            title = "Український борщ",
            description = "Наваристий домашній борщ.",
            ingredientGroups = listOf(IngredientGroup(null, listOf(Ingredient(id = "i2", name = "Буряк", amount = 200.0, unit = MeasurementUnit.G)))),
        )
        assertFalse(DailyRecipeRotationPolicy.isFullDishForDaily(doughRecipe))
        assertTrue(DailyRecipeRotationPolicy.isFullDishForDaily(borschtRecipe))
    }

    @Test
    fun deduplicateIngredientsMergesIdenticalItems() {
        val merged = SmartUnitSuggestionPolicy.deduplicateIngredients(
            listOf(
                Ingredient(id = "1", name = "Куряче філе", amount = 200.0, unit = MeasurementUnit.G),
                Ingredient(id = "2", name = "куряче філе", amount = 300.0, unit = MeasurementUnit.G),
                Ingredient(id = "3", name = "Сіль", unit = MeasurementUnit.TO_TASTE),
                Ingredient(id = "4", name = "сіль", unit = MeasurementUnit.TO_TASTE),
            ),
        )
        assertEquals(2, merged.size)
        assertEquals(500.0, merged[0].amount ?: 0.0, 0.001)
        assertEquals("Сіль", merged[1].name)
    }

    @Test
    fun logicalAutoTagsProduceCapitalizedPracticalTagsAndAlwaysTagDesserts() {
        val tags = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Шоколадний торт без випікання",
            stepsText = "Змішай печиво з кремом та охолоди в холодильнику.",
            existingTags = listOf("торт", "шоколадний", "випічка", "до святкового столу").map {
                Tag(id = "t_$it", name = it, normalizedName = it)
            },
            isUkrainian = true,
        )
        val tagNames = tags.map { it.name }
        assertTrue("Expected Dessert tag in $tagNames", "Десерт" in tagNames)
        assertTrue("Expected 2..4 tags, got $tagNames", tagNames.size in 2..4)
        assertFalse("Should not repeat title word 'Торт'", tagNames.any { it.equals("Торт", ignoreCase = true) })
        assertTrue("All tags must start with uppercase", tagNames.all { it.first().isUpperCase() })
    }

    @Test
    fun unlinkedMenuDishSupportsCapitalizationCookedFlagAndRename() {
        val dish = MenuDishLinkPolicy.createUnlinkedDish(
            title = "узвар",
            order = 1,
            servingsOverride = 4,
            isCooked = false,
        )
        assertEquals("Узвар", MenuDishLinkPolicy.resolveDishTitle(dish, emptyMap()))
        assertFalse(dish.isCooked)

        val renamed = MenuDishLinkPolicy.renameUnlinkedDish(dish, "компот з вишні").copy(isCooked = true)
        assertEquals("Компот з вишні", MenuDishLinkPolicy.resolveDishTitle(renamed, emptyMap()))
        assertTrue(renamed.isCooked)
    }

    @Test
    fun cleanShoppingListExportFormatsDateSkipsBoughtAndOmitsPantryUnits() {
        val ukUnits = mapOf(
            MeasurementUnit.G to "г",
            MeasurementUnit.KG to "кг",
            MeasurementUnit.ML to "мл",
            MeasurementUnit.L to "л",
            MeasurementUnit.TSP to "ч. л.",
            MeasurementUnit.TBSP to "ст. л.",
            MeasurementUnit.PCS to "шт",
            MeasurementUnit.PINCH to "дрібка",
            MeasurementUnit.TO_TASTE to "за смаком",
        )
        val items = listOf(
            ShoppingItem(
                id = "1",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "куряче філе",
                normalizedName = "куряче філе",
                amount = 500.0,
                unit = MeasurementUnit.G,
                isChecked = false,
            ),
            ShoppingItem(
                id = "2",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "сіль",
                normalizedName = "сіль",
                amount = 1.0,
                unit = MeasurementUnit.TSP,
                isChecked = false,
            ),
            ShoppingItem(
                id = "3",
                scope = ShoppingScope.RECIPE,
                scopeId = "global",
                name = "молоко",
                normalizedName = "молоко",
                amount = 1.0,
                unit = MeasurementUnit.L,
                isChecked = true,
            ),
        )

        val text = MenuSchedulePolicy.formatShoppingListPlainText(
            title = "Список покупок",
            items = items,
            unitLabels = ukUnits,
            date = LocalDate.of(2026, 12, 14),
            isUkrainian = true,
        )
        val expected = """
            Список покупок
            14 грудня 2026

            Куряче філе — 500 г
            Сіль
        """.trimIndent()
        assertEquals(expected, text)
        assertFalse(text.contains("[ ]"))
        assertFalse(text.contains("[x]"))
        assertFalse(text.contains("Молоко"))
    }

    @Test
    fun autoTagsRestrictQuickTagForLongRestingAndPreferDoughForNonBakedDough() {
        val quickTags = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Вареники з вишнею",
            stepsText = "Змішай тісто, зліпи вареники та звари в каструлі.",
            totalTimeMinutes = 20,
            isUkrainian = true,
        )
        val quickNames = quickTags.map { it.name }
        assertTrue("Expected Quick tag for <= 30 min without long resting", "На швидку руку" in quickNames)
        assertFalse("Non-baked dough without oven should not get Випічка", "Випічка" in quickNames)

        val longRestingTags = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Вареники з вишнею",
            stepsText = "Заміси тісто та дай відпочити 2 години.",
            totalTimeMinutes = 20,
            isUkrainian = true,
        )
        val longNames = longRestingTags.map { it.name }
        assertFalse("Long resting steps should omit На швидку руку", "На швидку руку" in longNames)
    }

    @Test
    fun filterAndSortRecipesUseCaseSortsRecentByCreatedAtEpochMs() {
        val useCase = ua.zbirka.app.domain.usecase.FilterAndSortRecipesUseCase()
        val older = Recipe(
            id = RecipeId("1"),
            title = "Старий рецепт",
            createdAtEpochMs = 1_000L,
            updatedAtEpochMs = 5_000L,
        )
        val newer = Recipe(
            id = RecipeId("2"),
            title = "Новий рецепт",
            createdAtEpochMs = 2_000L,
            updatedAtEpochMs = 3_000L,
        )
        val sorted = useCase(
            recipes = listOf(older, newer),
            filter = ua.zbirka.app.domain.model.RecipeFilter(
                sortOption = ua.zbirka.app.domain.model.RecipeSortOption.RECENT,
            ),
        )
        assertEquals("Новий рецепт", sorted.first().title)
    }
}
