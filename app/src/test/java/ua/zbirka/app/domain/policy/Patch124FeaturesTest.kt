package ua.zbirka.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.AiConfigBundle
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.data.ai.GeminiHttpException
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.ui.navigation.ShareIntakeParser
import ua.zbirka.app.ui.navigation.SharedIntakePayload
import java.io.File

class Patch124FeaturesTest {

    @Test
    fun `AiModelConfig builds fallback chain, classifies errors, caches working model, and round-trips JSON`() {
        AiModelConfig.clearSessionWorkingModel()
        AiModelConfig.setFallbackModels(
            listOf(AiModelConfig.FALLBACK_GEMINI_MODEL_1),
        )

        val chain = AiModelConfig.buildModelChain(AiModelConfig.DEFAULT_GEMINI_MODEL)
        assertEquals(AiModelConfig.DEFAULT_GEMINI_MODEL, chain[0])
        assertEquals(AiModelConfig.FALLBACK_GEMINI_MODEL_1, chain[1])
        assertFalse("Non-existent gemini-3.0-flash must never be in model chain", "gemini-3.0-flash" in chain)

        val providerOrder = AiModelConfig.buildProviderFallbackChain(
            activeProvider = ua.zbirka.app.domain.model.AiProvider.GEMINI,
            configuredProviders = setOf(
                ua.zbirka.app.domain.model.AiProvider.GROQ,
                ua.zbirka.app.domain.model.AiProvider.OPENROUTER,
                ua.zbirka.app.domain.model.AiProvider.GEMINI,
            ),
        )
        assertEquals(
            listOf(
                ua.zbirka.app.domain.model.AiProvider.GEMINI,
                ua.zbirka.app.domain.model.AiProvider.OPENROUTER,
                ua.zbirka.app.domain.model.AiProvider.GROQ,
            ),
            providerOrder,
        )

        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(503, "Unavailable")))
        assertTrue(AiModelConfig.isRetryableError(GeminiHttpException(429, "Rate limit")))
        assertTrue(AiModelConfig.isModelUnavailableError(GeminiHttpException(404, "Not found")))
        assertTrue(AiModelConfig.isModelUnavailableError(GeminiHttpException(400, "Invalid model")))
        assertFalse(AiModelConfig.isModelUnavailableError(GeminiHttpException(503, "Unavailable")))

        AiModelConfig.cacheWorkingModel(AiModelConfig.FALLBACK_GEMINI_MODEL_1)
        assertEquals(AiModelConfig.FALLBACK_GEMINI_MODEL_1, AiModelConfig.getSessionWorkingModel())
        assertEquals(
            AiModelConfig.FALLBACK_GEMINI_MODEL_1,
            AiModelConfig.buildModelChain(AiModelConfig.DEFAULT_GEMINI_MODEL).first(),
        )
        AiModelConfig.clearSessionWorkingModel()
        assertNull(AiModelConfig.getSessionWorkingModel())

        val exported = AiModelConfig.exportConfigJson(
            AiConfigBundle(
                primaryModel = AiModelConfig.DEFAULT_GEMINI_MODEL,
                fallbackModels = listOf(AiModelConfig.FALLBACK_GEMINI_MODEL_1),
                apiKeys = listOf("key-1", "key-2"),
            ),
        )
        val parsed = AiModelConfig.parseConfigJson(exported).getOrThrow()
        assertEquals(AiModelConfig.DEFAULT_GEMINI_MODEL, parsed.primaryModel)
        assertEquals(listOf(AiModelConfig.FALLBACK_GEMINI_MODEL_1), parsed.fallbackModels)
        assertEquals(listOf("key-1", "key-2"), parsed.apiKeys)
        assertTrue(AiModelConfig.parseConfigJson("not valid json").isFailure)
    }

    @Test
    fun `ShareIntakeParser extracts URL from shared text with title and caption`() {
        val shared = "Класичний буябес по-марсельськи — рецепт\nhttps://gastrotravel.club/ua/blog/bouillabaisse?ref=share."
        val payload = ShareIntakeParser.parseTextOrUrl(shared)
        assertTrue(payload is SharedIntakePayload.Url)
        assertEquals(
            "https://gastrotravel.club/ua/blog/bouillabaisse?ref=share",
            (payload as SharedIntakePayload.Url).url,
        )
    }

    @Test
    fun `DishMetadataPolicy resolves core, type, deduplicates tags, and normalizes spelling variants`() {
        assertEquals("різотто", DishMetadataPolicy.resolveDishCore("Кремове різотто з грибами"))
        assertEquals("буябес", DishMetadataPolicy.resolveDishCore("Марсельський буябес"))
        assertEquals("суп", DishMetadataPolicy.resolveDishType("Марсельський буябес", isUkrainian = true))

        val tags = DishMetadataPolicy.appendMetadataTags(
            existingTags = listOf(Tag("t1", "Суп", "суп")),
            dishType = "суп",
            dishCore = "буябес",
        )
        assertEquals(2, tags.size)
        assertTrue(tags.any { it.normalizedName == "суп" })
        assertTrue(tags.any { it.normalizedName == "буябес" })

        assertTrue(DishMetadataPolicy.matchesSpellingQuery("ризотто", "Кремове різотто з білими грибами"))
        assertTrue(DishMetadataPolicy.matchesSpellingQuery("буйябес", "Марсельський буябес"))
    }

    @Test
    fun `StepIngredientMatcher avoids repeating prepped primary ingredients while keeping referenced oil`() {
        val ingredients = listOf(
            Ingredient(id = "i1", name = "Куряче філе", amount = 500.0, unit = MeasurementUnit.G),
            Ingredient(id = "i2", name = "Оливкова олія", amount = 50.0, unit = MeasurementUnit.ML),
            Ingredient(id = "i3", name = "Петрушка", amount = 20.0, unit = MeasurementUnit.G),
        )
        val steps = listOf(
            Step(order = 0, title = "Підготовка", instruction = "Наріж куряче філе кубиками."),
            Step(order = 1, title = "Зелена олія", instruction = "Збий петрушку з оливковою олією."),
            Step(order = 2, title = "Подача", instruction = "Обсмаж куряче філе та полий зеленою олією."),
        )

        val step1 = StepIngredientMatcher.matchForStepInSequence(steps, 0, ingredients)
        assertEquals(listOf("Куряче філе"), step1.map { it.name })

        val step2 = StepIngredientMatcher.matchForStepInSequence(steps, 1, ingredients)
        assertTrue(step2.any { it.name == "Оливкова олія" })
        assertTrue(step2.any { it.name == "Петрушка" })

        val step3 = StepIngredientMatcher.matchForStepInSequence(steps, 2, ingredients)
        assertFalse("Prepped primary ingredient should not repeat redundantly on later step", step3.any { it.name == "Куряче філе" })
        assertTrue("Reusable oil explicitly referenced should remain included", step3.any { it.name == "Оливкова олія" })
    }

    @Test
    fun `LibraryIntegrityPolicy detects broken menu references, duplicates, and missing fields`() {
        val validRecipe = Recipe(
            id = RecipeId("r1"),
            title = "Буябес",
            ingredientGroups = listOf(
                IngredientGroup(
                    title = null,
                    ingredients = listOf(Ingredient(id = "i1", name = "Риба", amount = 500.0, unit = MeasurementUnit.G)),
                ),
            ),
            steps = listOf(Step(order = 0, instruction = "Зварити бульйон.")),
        )
        val emptyRecipe = Recipe(
            id = RecipeId("r2"),
            title = "",
            ingredientGroups = emptyList(),
            steps = emptyList(),
        )
        val menu = Menu(
            id = MenuId("m1"),
            title = "Вечеря",
            courses = listOf(
                MenuCourse(
                    id = "c1",
                    title = "Основні",
                    order = 0,
                    dishes = listOf(
                        MenuDish(recipeId = RecipeId("r1"), order = 0),
                        MenuDish(recipeId = RecipeId("missing_recipe"), order = 1),
                        MenuDishLinkPolicy.createUnlinkedDish(title = "Узвар", order = 2),
                    ),
                ),
            ),
        )

        val report = LibraryIntegrityPolicy.inspect(listOf(validRecipe, emptyRecipe), listOf(menu))
        assertFalse(report.isHealthy)
        assertEquals(1, report.recipesMissingFields)
        assertEquals(1, report.brokenMenuRecipeRefs)
        assertEquals(0, report.duplicateRecipeIds)
    }

    @Test
    fun `IngredientTooltipComponents disables default solid underline and EngineeringMenu accordions default collapsed`() {
        val tooltipFile = File("src/main/java/ua/zbirka/app/ui/components/IngredientTooltipComponents.kt")
        val tooltipSource = tooltipFile.readText()
        assertTrue(tooltipSource.contains("textDecoration = TextDecoration.None"))

        val engFile = File("src/main/java/ua/zbirka/app/ui/screens/EngineeringMenuScreen.kt")
        val engSource = engFile.readText()
        assertTrue(engSource.contains("var versionExpanded by remember { mutableStateOf(false) }"))
        assertTrue(engSource.contains("var diagnosticsExpanded by remember { mutableStateOf(false) }"))
        assertTrue(engSource.contains("var logsExpanded by remember { mutableStateOf(false) }"))
    }
}
