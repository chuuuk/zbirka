package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import java.util.UUID

/**
 * Pure Kotlin helpers for lightweight section dividers and linked Zbirka recipes
 * stored directly inside ingredient lists without requiring destructive DB migrations.
 */
object RecipeComponentAndSectionPolicy : DomainPolicy {

    const val LINKED_RECIPE_PREFIX = "zbirka_link:"
    const val SECTION_DIVIDER_PREFIX = "zbirka_section:"

    fun isLinkedRecipeIngredient(ingredient: Ingredient): Boolean =
        ingredient.originalRaw?.startsWith(LINKED_RECIPE_PREFIX) == true

    fun extractLinkedRecipeId(ingredient: Ingredient): RecipeId? {
        val raw = ingredient.originalRaw ?: return null
        if (!raw.startsWith(LINKED_RECIPE_PREFIX)) return null
        val id = raw.removePrefix(LINKED_RECIPE_PREFIX).trim()
        return id.takeIf { it.isNotEmpty() }?.let(::RecipeId)
    }

    fun createLinkedRecipeIngredient(
        recipe: Recipe,
        id: String = "link_${UUID.randomUUID().toString().take(8)}",
    ): Ingredient = Ingredient(
        id = id,
        name = recipe.title,
        normalizedName = UkrainianSearchNormalizer.normalize(recipe.title),
        originalRaw = "$LINKED_RECIPE_PREFIX${recipe.id.value}",
    )

    fun isSectionDivider(ingredient: Ingredient): Boolean =
        ingredient.originalRaw?.startsWith(SECTION_DIVIDER_PREFIX) == true

    fun createSectionDivider(
        title: String,
        id: String = "sec_${UUID.randomUUID().toString().take(8)}",
    ): Ingredient {
        val clean = title.trim()
        return Ingredient(
            id = id,
            name = clean,
            normalizedName = UkrainianSearchNormalizer.normalize(clean),
            originalRaw = "$SECTION_DIVIDER_PREFIX$clean",
        )
    }

    /**
     * Groups a flat ingredient list safely into sections given a mapping from section title
     * to ingredient IDs. Preserves every single original ingredient without dropping or
     * inventing items; any unmapped ingredient is preserved in an trailing unnamed block.
     */
    fun applyIdMappedSections(
        flatIngredients: List<Ingredient>,
        sectionToIngredientIds: List<Pair<String, List<String>>>,
    ): List<Ingredient> {
        val realItems = flatIngredients.filterNot(::isSectionDivider)
        val byId = realItems.associateBy { it.id }
        val usedIds = mutableSetOf<String>()
        val result = mutableListOf<Ingredient>()

        for ((rawTitle, ids) in sectionToIngredientIds) {
            val cleanTitle = rawTitle.trim()
            val sectionItems = ids.mapNotNull { id ->
                if (id in usedIds) null else byId[id]?.also { usedIds += id }
            }
            if (sectionItems.isEmpty()) continue
            if (cleanTitle.isNotEmpty()) {
                result += createSectionDivider(cleanTitle)
            }
            result += sectionItems
        }

        val leftovers = realItems.filterNot { it.id in usedIds }
        result += leftovers
        return result
    }

    /**
     * Removes a section divider without deleting any ingredients beneath it, cleanly merging
     * those items into the preceding section (or flat list).
     */
    fun removeSectionDividerPreservingItems(
        flatIngredients: List<Ingredient>,
        dividerIndex: Int,
    ): List<Ingredient> {
        if (dividerIndex !in flatIngredients.indices) return flatIngredients
        if (!isSectionDivider(flatIngredients[dividerIndex])) return flatIngredients
        return flatIngredients.filterIndexed { i, _ -> i != dividerIndex }
    }
}
