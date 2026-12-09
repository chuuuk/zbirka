package ua.zbirka.app.domain.policy

/**
 * Pure Kotlin structural detector verifying whether an AI culinary chat reply actually
 * contains a full recipe (both ingredients and cooking steps) rather than general cooking
 * advice, a clarification, or a Q&A answer.
 */
object CookingChatRecipePolicy : DomainPolicy {

    private val ingredientsHeaderRegex = Regex(
        "(?:^|\\n)\\s*(?:інгредієнти|складники|продукти|потрібно|знадобиться|що\\s+потрібно|ingredients|you['’]?ll\\s+need|you\\s+will\\s+need)\\s*:?\\s*(?:$|\\n)",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val stepsHeaderRegex = Regex(
        "(?:^|\\n)\\s*(?:приготування|кроки|спосіб\\s+приготування|як\\s+готувати|інструкція|покроково|steps|instructions|directions|method|preparation|how\\s+to\\s+make)\\s*:?\\s*(?:$|\\n)",
        setOf(RegexOption.IGNORE_CASE),
    )

    private val ingredientQuantityLineRegex = Regex(
        "^(?:[•\\-*]|\\d+[.)])?\\s*.{2,}?(?:\\d+(?:[.,/]\\d+)?\\s*(?:г|гр|кг|мл|л|ст\\.?\\s*л\\.?|ч\\.?\\s*л\\.?|шт\\.?|скл\\.?|зубч|пучк|g|gr|kg|ml|l|tbsp|tsp|cup|cups|pcs|pc|clove|cloves)\\b|за\\s+смаком|до\\s+смаку|дрібк\\p{L}*|щіпк\\p{L}*|to\\s+taste|pinch)",
        RegexOption.IGNORE_CASE,
    )

    private val numberedStepLineRegex = Regex(
        "^\\s*(?:крок\\s*)?(\\d{1,2})\\s*[.):-]\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )

    private val cookingActionVerbRegex = Regex(
        "\\b(?:зміша|переміша|дода|всип|влий|обсмаж|смаж|тушку|вар|відвар|запіка|випіка|розігрі|наріж|подрібн|натр|збий|викла|пода|охолод|процід|довед|посол|поперч|сформу|розкача|mix|stir|combine|whisk|add|pour|fry|saut[eé]|simmer|boil|bake|roast|preheat|chop|dice|slice|grate|beat|serve|cool|drain|season|fold|knead|cook|heat)\\p{L}*",
        RegexOption.IGNORE_CASE,
    )

    /**
     * Returns true only when [text] structurally contains both an ingredient list and
     * actionable cooking steps.
     */
    fun hasRecipeStructure(text: String): Boolean {
        val normalized = text.replace("\r\n", "\n").trim()
        if (normalized.length < 60) return false

        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 4) return false

        val hasIngredientsHeader = ingredientsHeaderRegex.containsMatchIn(normalized)
        val quantityLinesCount = lines.count { ingredientQuantityLineRegex.containsMatchIn(it) }
        val hasIngredients = quantityLinesCount >= 2 || (hasIngredientsHeader && quantityLinesCount >= 1)

        val hasStepsHeader = stepsHeaderRegex.containsMatchIn(normalized)
        val numberedLines = lines.mapNotNull { numberedStepLineRegex.matchEntire(it)?.groupValues?.get(2) }
        val cookingStepLinesCount = numberedLines.count { it.length >= 12 && cookingActionVerbRegex.containsMatchIn(it) }
        val bulletCookingLinesAfterHeader = if (hasStepsHeader) {
            val headerIndex = lines.indexOfFirst { stepsHeaderRegex.containsMatchIn(it) }
            if (headerIndex >= 0 && headerIndex < lines.lastIndex) {
                lines.drop(headerIndex + 1).count { line ->
                    line.length >= 15 && cookingActionVerbRegex.containsMatchIn(line)
                }
            } else {
                0
            }
        } else {
            0
        }

        val hasSteps = cookingStepLinesCount >= 2 ||
            (hasStepsHeader && (numberedLines.size >= 2 || bulletCookingLinesAfterHeader >= 2))

        return hasIngredients && hasSteps
    }

    /**
     * Combines the model's explicit [modelIsRecipe] classification with client-side
     * structural verification so general cooking advice never shows the Save to Recipes action.
     */
    fun shouldShowSaveAction(text: String, modelIsRecipe: Boolean): Boolean {
        return modelIsRecipe && hasRecipeStructure(text)
    }
}
