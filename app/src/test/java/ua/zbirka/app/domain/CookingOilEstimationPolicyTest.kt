package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.data.ai.GeminiResponseParser
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.policy.CookingOilEstimationPolicy
import ua.zbirka.app.domain.policy.FryingOilContext
import ua.zbirka.app.domain.policy.IngredientParser

class CookingOilEstimationPolicyTest {

    @Test
    fun `explicit oil quantity is preserved even in deep-fry context`() {
        val explicitOil = IngredientParser.parse("Олія соняшникова — 650 мл", id = "oil_1")
        val steps = listOf(
            Step(1, instruction = "Розігріти олію у фритюрі до 180 °C і смажити пончики партіями до золотистості."),
        )

        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = explicitOil,
            title = "Пончики у фритюрі",
            steps = steps,
            servings = 4,
        )

        assertEquals(650.0, updated.amount)
        assertEquals(MeasurementUnit.ML, updated.unit)
    }

    @Test
    fun `deep-fry Ukrainian context replaces to-taste oil with realistic ml estimate`() {
        val toTasteOil = IngredientParser.parse("Олія для смаження — за смаком", id = "oil_2")
        val steps = listOf(
            Step(1, instruction = "Налити олію в каструлю для фритюру та розігріти до 175–180°C."),
            Step(2, instruction = "Смажити картоплю фрі партіями до хрусткої золотистої скоринки."),
        )

        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = toTasteOil,
            title = "Картопля фрі",
            steps = steps,
            servings = 4,
        )

        assertEquals(MeasurementUnit.ML, updated.unit)
        assertNotNull(updated.amount)
        assertEquals(500.0, updated.amount!!, 0.01)
    }

    @Test
    fun `high temperature oil immersion without explicit fry word still estimates deep-fry ml`() {
        val toTasteOil = IngredientParser.parse("Рослинна олія — за смаком", id = "oil_3")
        val steps = listOf(
            Step(1, instruction = "Розігріти олію до 175-180 °C і обсмажувати шматочки партіями до золотистого кольору."),
        )

        val context = CookingOilEstimationPolicy.detectFryingContext(
            title = "Хрусткі крильця",
            steps = steps,
        )
        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = toTasteOil,
            title = "Хрусткі крильця",
            steps = steps,
            servings = 6,
        )

        assertEquals(FryingOilContext.DEEP_FRY, context)
        assertEquals(MeasurementUnit.ML, updated.unit)
        assertEquals(700.0, updated.amount!!, 0.01)
    }

    @Test
    fun `generous shallow frying gives moderate ml estimate`() {
        val toTasteOil = IngredientParser.parse("Vegetable oil, to taste", id = "oil_4")
        val steps = listOf(
            Step(1, instruction = "Shallow-fry the cutlets in a generous layer of oil until golden on both sides."),
        )

        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = toTasteOil,
            title = "Crispy Cutlets",
            steps = steps,
            servings = 2,
        )

        assertEquals(MeasurementUnit.ML, updated.unit)
        assertEquals(100.0, updated.amount!!, 0.01)
    }

    @Test
    fun `ordinary light pan frying stays to taste`() {
        val toTasteOil = IngredientParser.parse("Олія — за смаком", id = "oil_5")
        val steps = listOf(
            Step(1, instruction = "Злегка змастити сковороду олією та обсмажити цибулю 3 хвилини."),
        )

        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = toTasteOil,
            title = "Омлет з овочами",
            steps = steps,
            servings = 2,
        )

        assertNull(updated.amount)
        assertEquals(MeasurementUnit.TO_TASTE, updated.unit)
    }

    @Test
    fun `oven baking at 180C does not falsely trigger deep-fry oil estimation`() {
        val toTasteOil = IngredientParser.parse("Оливкова олія — за смаком", id = "oil_6")
        val steps = listOf(
            Step(1, instruction = "Розігріти духовку до 180 °C. Збризнути овочі оливковою олією та запікати 25 хвилин."),
        )

        val updated = CookingOilEstimationPolicy.applyToIngredient(
            ingredient = toTasteOil,
            title = "Запечені овочі",
            steps = steps,
            servings = 4,
        )

        assertNull(updated.amount)
        assertEquals(MeasurementUnit.TO_TASTE, updated.unit)
    }

    @Test
    fun `non-oil ingredients and finishing oils stay untouched in deep-fry recipe`() {
        val salt = IngredientParser.parse("Сіль — за смаком", id = "salt_1")
        val sesameOil = IngredientParser.parse("Кунжутна олія — за смаком", id = "sesame_1")
        val draft = RecipeDraft(
            id = DraftId("draft_deep_fry"),
            title = "Темпура у фритюрі",
            servings = 4,
            ingredientGroups = listOf(IngredientGroup(null, listOf(salt, sesameOil))),
            steps = listOf(Step(1, instruction = "Смажити у фритюрі при 180 °C до золотистості.")),
        )

        val updated = CookingOilEstimationPolicy.applyToDraft(draft)
        val ingredients = updated.ingredientGroups.first().ingredients

        assertEquals(MeasurementUnit.TO_TASTE, ingredients[0].unit)
        assertNull(ingredients[0].amount)
        assertEquals(MeasurementUnit.TO_TASTE, ingredients[1].unit)
        assertNull(ingredients[1].amount)
    }

    @Test
    fun `gemini response parser applies oil estimation for deep-fry recipe`() {
        val rawJson = """
            {
              "contentKind": "RECIPE",
              "title": "Чебуреки у фритюрі",
              "description": "Хрусткі чебуреки",
              "servings": 4,
              "prepTimeMinutes": 20,
              "cookTimeMinutes": 15,
              "difficulty": "MEDIUM",
              "tags": ["Випічка"],
              "ingredients": [
                {"name": "Борошно", "amount": 300, "unit": "g"},
                {"name": "Олія соняшникова", "amount": null, "unit": "to_taste", "note": "для фритюру"},
                {"name": "Сіль", "amount": null, "unit": "to_taste"}
              ],
              "steps": [
                {"instruction": "Розігріти олію до 180 °C та смажити чебуреки із зануренням до золотистої скоринки."}
              ]
            }
        """.trimIndent()

        val parsed = GeminiResponseParser.parse(rawJson, SourceType.TEXT).getOrThrow()
        val ingredients = parsed.reviewDraft.draft.ingredientGroups.first().ingredients
        val oil = ingredients.first { it.name.contains("Олія") }
        val salt = ingredients.first { it.name.contains("Сіль") }

        assertEquals(MeasurementUnit.ML, oil.unit)
        assertTrue((oil.amount ?: 0.0) >= 400.0)
        assertEquals(MeasurementUnit.TO_TASTE, salt.unit)
        assertNull(salt.amount)
    }
}
