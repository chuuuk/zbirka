package ua.zbirka.app.domain.policy

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.zbirka.app.domain.model.Tag

class Patch129FeaturesTest {

    @Test
    fun `DishMetadataPolicy tags steamed dishes with Na paru instead of skillet`() {
        val steamedTagsUk = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Парові булочки бао",
            stepsText = "Готуй у пароварці протягом 15 хвилин.",
            isUkrainian = true,
        )
        val tagNamesUk = steamedTagsUk.map { it.name }
        assertTrue("Expected 'На пару' in $tagNamesUk", "На пару" in tagNamesUk)
        assertFalse("Should not tag skillet for steamed dishes", "На сковорідці" in tagNamesUk)

        val steamedTagsEn = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Bao Buns",
            stepsText = "Cook in steamer for 15 minutes.",
            isUkrainian = false,
        )
        val tagNamesEn = steamedTagsEn.map { it.name }
        assertTrue("Expected 'Steamed' in $tagNamesEn", "Steamed" in tagNamesEn)
        assertFalse("Should not tag Skillet for steamed dishes", "Skillet" in tagNamesEn)
    }

    @Test
    fun `DishMetadataPolicy narrows holiday tag to explicit festive context`() {
        val genericFestiveTags = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Салат зі святковим виглядом",
            description = "Проста страва на щодень із красивим поданням.",
            isUkrainian = true,
        )
        val genericTagNames = genericFestiveTags.map { it.name }
        assertFalse("Broad 'святковий' should not trigger holiday tag", "До святкового столу" in genericTagNames)

        val explicitHolidayTags = DishMetadataPolicy.buildLogicalAutoTags(
            title = "Новорічний салат",
            description = "Чудова страва на святковий стіл.",
            isUkrainian = true,
        )
        val explicitTagNames = explicitHolidayTags.map { it.name }
        assertTrue("Explicit holiday context must trigger tag", "До святкового столу" in explicitTagNames)
    }
}
