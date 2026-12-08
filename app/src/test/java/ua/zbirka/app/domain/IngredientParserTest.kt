package ua.zbirka.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.policy.IngredientParser

class IngredientParserTest {

    @Test
    fun parsesUkrainianJsonLdDashFormatWithDecimalComma() {
        val parsed = IngredientParser.parse("цукровий пісок – 2,5 ст. ложки")

        assertEquals("цукровий пісок", parsed.name)
        assertEquals(2.5, parsed.amount!!, 0.001)
        assertEquals(MeasurementUnit.TBSP, parsed.unit)
        assertNull(parsed.note)
    }

    @Test
    fun parsesFractionWithTrailingCommaNote() {
        val parsed = IngredientParser.parse("1/2 cup flour, sifted")

        assertEquals("flour", parsed.name)
        assertEquals(0.5, parsed.amount!!, 0.001)
        assertEquals(MeasurementUnit.CUP, parsed.unit)
        assertEquals("sifted", parsed.note)
    }

    @Test
    fun parsesMixedFractionAndUnicodeFraction() {
        val mixed = IngredientParser.parse("1 1/2 tbsp olive oil")
        assertEquals("olive oil", mixed.name)
        assertEquals(1.5, mixed.amount!!, 0.001)
        assertEquals(MeasurementUnit.TBSP, mixed.unit)

        val unicode = IngredientParser.parse("½ ч. л. солі")
        assertEquals("солі", unicode.name)
        assertEquals(0.5, unicode.amount!!, 0.001)
        assertEquals(MeasurementUnit.TSP, unicode.unit)
    }

    @Test
    fun parsesQuantityRangeWithCustomUnit() {
        val parsed = IngredientParser.parse("2-3 зубчики часнику")

        assertEquals("часнику", parsed.name)
        assertEquals(2.0, parsed.amount!!, 0.001)
        assertEquals(3.0, parsed.amountMax!!, 0.001)
        assertEquals(MeasurementUnit.CUSTOM, parsed.unit)
        assertEquals("зубчики", parsed.customUnit)
    }

    @Test
    fun parsesParentheticalPrepNoteInDashFormat() {
        val parsed = IngredientParser.parse("масло вершкове (розтоплене) – 50 г")

        assertEquals("масло вершкове", parsed.name)
        assertEquals(50.0, parsed.amount!!, 0.001)
        assertEquals(MeasurementUnit.G, parsed.unit)
        assertEquals("розтоплене", parsed.note)
    }

    @Test
    fun parsesToTasteIngredientsInUkrainianAndEnglish() {
        val uk = IngredientParser.parse("Сіль — за смаком")
        assertEquals("Сіль", uk.name)
        assertNull(uk.amount)
        assertEquals(MeasurementUnit.TO_TASTE, uk.unit)

        val en = IngredientParser.parse("Black pepper, to taste")
        assertEquals("Black pepper", en.name)
        assertNull(en.amount)
        assertEquals(MeasurementUnit.TO_TASTE, en.unit)
    }

    @Test
    fun normalizesIngredientNamesForDeduplication() {
        assertEquals(
            IngredientParser.normalizeIngredientName("Яйця"),
            IngredientParser.normalizeIngredientName("яйце"),
        )
        assertEquals(
            IngredientParser.normalizeIngredientName("Помідорів"),
            IngredientParser.normalizeIngredientName("помідор"),
        )
        assertEquals(
            IngredientParser.normalizeIngredientName("Tomatoes"),
            IngredientParser.normalizeIngredientName("tomato"),
        )
    }
}
