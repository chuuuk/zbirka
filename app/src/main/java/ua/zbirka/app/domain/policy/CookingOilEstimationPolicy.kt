package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.Step
import java.util.Locale

enum class FryingOilContext {
    NONE_OR_LIGHT,
    GENEROUS_FRY,
    DEEP_FRY,
}

/**
 * Pure domain policy that prevents cooking oil from being left as "to taste" ("за смаком")
 * or unquantified when a recipe involves deep-frying, oil submersion, or generous frying.
 * Explicit oil quantities stated in the recipe are always preserved.
 */
object CookingOilEstimationPolicy : DomainPolicy {

    private val englishOilWordRegex = Regex("\\boil\\b", RegexOption.IGNORE_CASE)
    private val ukrainianOilRegex = Regex("(?:^|\\s)олі[яїює][а-яіїєґ]*", RegexOption.IGNORE_CASE)

    private val finishingOilKeywords = listOf(
        "sesame", "truffle", "chili", "chilli", "essential", "flax", "linseed", "pumpkin seed",
        "кунжут", "трюфел", "чилі", "ефірн", "лляна", "гарбузов",
    )

    private val deepFryKeywords = listOf(
        // Ukrainian
        "фритюр",
        "у фритюрі",
        "для фритюру",
        "фритюрниц",
        "повним зануренням",
        "зануренн",
        "занурити в олі",
        "занурювати в олі",
        "занурюючи в олі",
        "у глибокій олії",
        "глибокому шарі олії",
        "великій кількості олії",
        "великої кількості олії",
        "багато олії",
        "повністю покри",
        // English
        "deep-fry",
        "deep fry",
        "deep frying",
        "deep-frying",
        "deep fryer",
        "deep-fryer",
        "submerge",
        "submersion",
        "oil immersion",
        "immerse in oil",
        "immersed in oil",
        "plenty of oil",
        "lots of oil",
        "pot of oil",
    )

    private val generousFryKeywords = listOf(
        // Ukrainian
        "щедрому шарі олії",
        "щедрій кількості олії",
        "рясній олії",
        "рясному шарі олії",
        "шар олії",
        "шаром олії",
        "достатня кількість олії",
        "достатній кількості олії",
        "до половини висоти",
        // English
        "shallow fry",
        "shallow-fry",
        "shallow frying",
        "shallow-frying",
        "generous oil",
        "generous amount of oil",
        "generous layer of oil",
        "layer of oil",
        "halfway up",
    )

    // Matches oil heated to high frying temperature (165-205 °C or 330-400 °F)
    private val highTempOilHeatingRegex = Regex(
        "(?:розігрі\\S*|нагрі\\S*|довести|heat\\S*|bring)\\s+(?:[^.\\n]{0,40}?)(?:олі\\S*|oil)(?:[^.\\n]{0,35}?)(?:1[6-9]\\d|20[0-5])\\s*(?:[–—-]\\s*(?:1[7-9]\\d|20[0-5]))?\\s*°?\\s*(?:c|с|градус)",
        RegexOption.IGNORE_CASE,
    )
    private val highTempOilReverseRegex = Regex(
        "(?:1[6-9]\\d|20[0-5])\\s*(?:[–—-]\\s*(?:1[7-9]\\d|20[0-5]))?\\s*°?\\s*(?:c|с|градус)(?:[^.\\n]{0,40}?)(?:олі\\S*|oil|смаж\\S*|fry\\S*)",
        RegexOption.IGNORE_CASE,
    )
    private val oilBatchFryingRegex = Regex(
        "(?:смаж\\S*|обсмаж\\S*|fry\\S*)\\s+(?:[^.\\n]{0,35}?)(?:партіями|порціями|in batches)(?:[^.\\n]{0,45}?)(?:золотист|golden|хрустк|crisp|олі|oil)",
        RegexOption.IGNORE_CASE,
    )
    private val oilDepthRegex = Regex(
        "(?:[2-9]\\s*(?:[–—-]\\s*\\d+)?\\s*(?:см|cm)|[1-4]\\s*(?:[–—-]\\s*\\d+)?\\s*(?:inch|inches|\"))\\s+(?:of\\s+)?(?:олі\\S*|oil)",
        RegexOption.IGNORE_CASE,
    )

    fun isCookingOil(ingredient: Ingredient): Boolean {
        val combined = "${ingredient.name} ${ingredient.normalizedName}".lowercase(Locale.ROOT)
        if (finishingOilKeywords.any { combined.contains(it) }) return false
        return ukrainianOilRegex.containsMatchIn(combined) || englishOilWordRegex.containsMatchIn(combined)
    }

    fun hasExplicitQuantity(ingredient: Ingredient): Boolean {
        val amount = ingredient.amount ?: return false
        if (amount <= 0.0) return false
        return ingredient.unit != MeasurementUnit.TO_TASTE
    }

    fun detectFryingContext(
        title: String = "",
        description: String = "",
        steps: List<Step> = emptyList(),
        ingredientNote: String? = null,
        ingredientRaw: String? = null,
    ): FryingOilContext {
        val contextText = buildString {
            append(title)
            append('\n')
            append(description)
            append('\n')
            if (!ingredientNote.isNullOrBlank()) {
                append(ingredientNote)
                append('\n')
            }
            if (!ingredientRaw.isNullOrBlank()) {
                append(ingredientRaw)
                append('\n')
            }
            steps.forEach { step ->
                if (!step.title.isNullOrBlank()) {
                    append(step.title)
                    append(' ')
                }
                append(step.instruction)
                append('\n')
            }
        }.lowercase(Locale.ROOT)

        if (
            deepFryKeywords.any { contextText.contains(it) } ||
            highTempOilHeatingRegex.containsMatchIn(contextText) ||
            (highTempOilReverseRegex.containsMatchIn(contextText) && mentionsOilOrFrying(contextText)) ||
            oilDepthRegex.containsMatchIn(contextText)
        ) {
            return FryingOilContext.DEEP_FRY
        }

        if (
            generousFryKeywords.any { contextText.contains(it) } ||
            (oilBatchFryingRegex.containsMatchIn(contextText) && mentionsOil(contextText))
        ) {
            return FryingOilContext.GENEROUS_FRY
        }

        return FryingOilContext.NONE_OR_LIGHT
    }

    fun estimateVolumeMl(context: FryingOilContext, servings: Int?): Double? {
        val effectiveServings = (servings ?: 4).coerceAtLeast(1)
        return when (context) {
            FryingOilContext.NONE_OR_LIGHT -> null
            FryingOilContext.DEEP_FRY -> when {
                effectiveServings <= 2 -> 400.0
                effectiveServings <= 4 -> 500.0
                effectiveServings <= 6 -> 700.0
                else -> 800.0
            }
            FryingOilContext.GENEROUS_FRY -> when {
                effectiveServings <= 2 -> 100.0
                effectiveServings <= 4 -> 150.0
                effectiveServings <= 6 -> 200.0
                else -> 250.0
            }
        }
    }

    fun applyToIngredient(
        ingredient: Ingredient,
        title: String = "",
        description: String = "",
        steps: List<Step> = emptyList(),
        servings: Int? = null,
    ): Ingredient {
        if (!isCookingOil(ingredient)) return ingredient
        if (hasExplicitQuantity(ingredient)) return ingredient

        val context = detectFryingContext(
            title = title,
            description = description,
            steps = steps,
            ingredientNote = ingredient.note,
            ingredientRaw = ingredient.originalRaw,
        )
        val estimatedMl = estimateVolumeMl(context, servings) ?: return ingredient

        return ingredient.copy(
            amount = estimatedMl,
            amountMax = null,
            unit = MeasurementUnit.ML,
            customUnit = null,
        )
    }

    fun applyToIngredients(
        ingredients: List<Ingredient>,
        title: String = "",
        description: String = "",
        steps: List<Step> = emptyList(),
        servings: Int? = null,
    ): List<Ingredient> = ingredients.map { ingredient ->
        applyToIngredient(
            ingredient = ingredient,
            title = title,
            description = description,
            steps = steps,
            servings = servings,
        )
    }

    fun applyToDraft(draft: RecipeDraft): RecipeDraft {
        if (draft.ingredientGroups.isEmpty()) return draft
        val updatedGroups = draft.ingredientGroups.map { group: IngredientGroup ->
            group.copy(
                ingredients = applyToIngredients(
                    ingredients = group.ingredients,
                    title = draft.title,
                    description = draft.description,
                    steps = draft.steps,
                    servings = draft.servings,
                ),
            )
        }
        return draft.copy(ingredientGroups = updatedGroups)
    }

    private fun mentionsOil(text: String): Boolean =
        ukrainianOilRegex.containsMatchIn(text) || englishOilWordRegex.containsMatchIn(text)

    private fun mentionsOilOrFrying(text: String): Boolean =
        mentionsOil(text) && (text.contains("смаж") || text.contains("fry") || text.contains("фритюр"))
}
