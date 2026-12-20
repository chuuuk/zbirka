package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import kotlin.math.abs

/**
 * Merges ingredients across one or more recipes into a consolidated shopping list.
 * Converts compatible units (g <-> kg, ml <-> l, tsp <-> tbsp <-> cup) and keeps
 * incompatible units (e.g. pieces vs. grams) as separate lines.
 */
object ShoppingListMerger : DomainPolicy {

    private const val GRAMS_PER_KG = 1000.0
    private const val ML_PER_LITER = 1000.0
    private const val TSP_PER_TBSP = 3.0
    private const val TSP_PER_CUP = 48.0
    private const val GRAMS_PER_TSP = 5.0
    private const val ML_PER_TSP = 5.0

    private val latinToCyrillicHomoglyphs: Map<Char, Char> = mapOf(
        'a' to 'а', 'A' to 'А',
        'e' to 'е', 'E' to 'Е',
        'i' to 'і', 'I' to 'І',
        'o' to 'о', 'O' to 'О',
        'p' to 'р', 'P' to 'Р',
        'c' to 'с', 'C' to 'С',
        'x' to 'х', 'X' to 'Х',
        'y' to 'у', 'Y' to 'У',
        'k' to 'к', 'K' to 'К',
        'm' to 'м', 'M' to 'М',
        't' to 'т', 'T' to 'Т',
        'h' to 'н', 'H' to 'Н',
        'b' to 'в', 'B' to 'В',
    )

    private fun normalizeHomoglyphsAndWhitespace(raw: String): String {
        val stripped = raw
            .replace("\u200B", "")
            .replace("\uFEFF", "")
            .replace('\u00A0', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        val hasCyrillic = stripped.any { it in '\u0400'..'\u04FF' }
        if (!hasCyrillic) return stripped
        return buildString(stripped.length) {
            for (ch in stripped) {
                append(latinToCyrillicHomoglyphs[ch] ?: ch)
            }
        }
    }

    private val canonicalSynonymDisplayMap: List<Pair<Set<String>, String>> = listOf(
        setOf("яйця", "яйце", "курячі яйця", "яйця курячі", "куряче яйце", "яйце куряче") to "Яйця",
        setOf("цибуля", "цибуля ріпчаста", "цибуля рілчаста", "ріпчаста цибуля", "цибулина") to "Цибуля ріпчаста",
        setOf("помідор", "помідори", "томат", "томати") to "Помідори",
        setOf("огірок", "огірки") to "Огірки",
        setOf("пармезан", "сир пармезан", "пармезан тертий", "тертий пармезан") to "Сир пармезан",
        setOf("сир", "сир твердий", "твердий сир") to "Сир твердий",
        setOf("майонез", "майанез", "маянєз", "майонез домашній", "майонез класичний") to "Майонез",
        setOf("вершкове масло", "масло вершкове", "масло") to "Вершкове масло",
        setOf("перець", "чорний перець", "перець чорний", "перець чорний мелений", "чорний мелений перець", "мелений чорний перець") to "Перець чорний мелений",
        setOf("кукурудза", "кукурудза консервована", "консервована кукурудза", "солодка кукурудза") to "Кукурудза консервована",
        setOf("горошок", "зелений горошок", "горошок зелений", "горошок консервований", "консервований горошок") to "Горошок консервований",
        setOf("олія", "соняшникова олія", "олія соняшникова", "рослинна олія", "олія рослинна") to "Олія соняшникова",
        setOf("сіль", "сіль кухонна", "кухонна сіль", "морська сіль", "дрібна сіль", "солі") to "Сіль",
        setOf("борошно", "борошна", "пшеничне борошно", "борошно пшеничне") to "Борошно",
        setOf("вода", "води") to "Вода",
        setOf("оцет", "оцту") to "Оцет",
        setOf("цукор", "цукру") to "Цукор",
        setOf("ванільний цукор", "ванільного цукру") to "Ванільний цукор",
        setOf("молоко", "молока") to "Молоко",
        setOf("масло", "масла", "вершкового масла", "вершкове масло", "масло вершкове") to "Вершкове масло",
        setOf("сметана", "сметани") to "Сметана",
        setOf("кефір", "кефіру") to "Кефір",
        setOf("часник", "часнику") to "Часник",
        setOf("вершки", "вершків") to "Вершки",
        setOf("олії", "соняшникової олії", "рослинної олії") to "Олія соняшникова",
        setOf("яєць") to "Яйця",
    ).map { (aliases, display) ->
        aliases.map { UkrainianSearchNormalizer.normalize(it) }.toSet() to display
    }

    private val averageItemWeightGramsTable: List<Pair<String, Double>> = listOf(
        "картопл" to 125.0,
        "potato" to 125.0,
        "цибул" to 100.0,
        "onion" to 100.0,
        "моркв" to 100.0,
        "carrot" to 100.0,
        "помідор" to 120.0,
        "томат" to 120.0,
        "tomato" to 120.0,
        "огірок" to 100.0,
        "огірк" to 100.0,
        "cucumber" to 100.0,
        "яблук" to 150.0,
        "apple" to 150.0,
        "лимон" to 110.0,
        "lemon" to 110.0,
        "перець болгар" to 150.0,
        "буряк" to 160.0,
        "кабач" to 220.0,
        "куряче філе" to 220.0,
        "часник" to 5.0,
    )

    fun canonicalizeIngredientName(rawName: String): Pair<String, String> {
        val cleaned = normalizeHomoglyphsAndWhitespace(rawName)
            .replace("рілчаста", "ріпчаста", ignoreCase = true)
            .replace("майанез", "майонез", ignoreCase = true)
            .replace("маянєз", "майонез", ignoreCase = true)
        val norm = UkrainianSearchNormalizer.normalize(cleaned)
        if (norm.isBlank()) return "" to ""
        for ((aliases, canonicalDisplay) in canonicalSynonymDisplayMap) {
            if (norm in aliases) {
                return UkrainianSearchNormalizer.normalize(canonicalDisplay) to canonicalDisplay
            }
        }
        return norm to SmartUnitSuggestionPolicy.capitalizeFirst(cleaned)
    }

    fun averageItemWeightGrams(normalizedName: String): Double? {
        val norm = UkrainianSearchNormalizer.normalize(normalizedName)
        return averageItemWeightGramsTable.firstOrNull { (prefix, _) ->
            norm.contains(UkrainianSearchNormalizer.normalize(prefix))
        }?.second
    }

    fun pluralizeUkrainianJar(amount: Double?, customUnit: String?): String? {
        val unit = customUnit?.trim() ?: return null
        val norm = UkrainianSearchNormalizer.normalize(unit)
        if (norm !in setOf("банка", "банки", "банок")) return unit
        if (amount == null) return "банка"
        val intVal = kotlin.math.round(amount).toInt().coerceAtLeast(1)
        val mod100 = intVal % 100
        val mod10 = intVal % 10
        return when {
            mod100 in 11..14 -> "банок"
            mod10 == 1 -> "банка"
            mod10 in 2..4 -> "банки"
            else -> "банок"
        }
    }

    private val skippedHouseholdStaples: Set<String> = setOf(
        "вода",
        "питна вода",
        "холодна вода",
        "тепла вода",
        "гаряча вода",
        "чиста вода",
        "фільтрована вода",
        "кип ячена вода",
        "кипячена вода",
        "окроп",
        "окріп",
        "кипяток",
        "water",
        "drinking water",
        "cold water",
        "warm water",
        "hot water",
        "boiling water",
        "tap water",
        "filtered water",
    ).map { UkrainianSearchNormalizer.normalize(it) }.toSet()

    fun isHouseholdStapleToSkip(normalizedName: String): Boolean {
        val clean = UkrainianSearchNormalizer.normalize(normalizedName)
        return clean in skippedHouseholdStaples
    }

    data class RecipeContribution(
        val recipe: Recipe,
        val targetServings: Int = recipe.servings,
    )

    private sealed interface UnitFamily {
        data object WeightGrams : UnitFamily
        data object VolumeMilliliters : UnitFamily
        data object VolumeTeaspoons : UnitFamily
        data object Pieces : UnitFamily
        data object Pinch : UnitFamily
        data object ToTaste : UnitFamily
        data class Custom(val normalizedUnit: String) : UnitFamily
        data object Unspecified : UnitFamily
    }

    private data class MergeKey(
        val normalizedName: String,
        val family: UnitFamily,
    )

    private data class Accumulator(
        val displayName: String,
        val normalizedName: String,
        val family: UnitFamily,
        var baseAmount: Double? = null,
        var baseAmountMax: Double? = null,
        val customUnitLabel: String? = null,
        val notes: LinkedHashSet<String> = linkedSetOf(),
        val sourceRecipeIds: LinkedHashSet<RecipeId> = linkedSetOf(),
    )

    fun merge(
        contributions: List<RecipeContribution>,
        scope: ShoppingScope,
        scopeId: String,
    ): List<ShoppingItem> {
        val buckets = linkedMapOf<MergeKey, Accumulator>()

        for (contribution in contributions) {
            val scaledRecipe = PortionScaler.scaleRecipe(contribution.recipe, contribution.targetServings)
            for (rawIngredient in scaledRecipe.allIngredients) {
                val ingredient = UnitTokenNormalizer.sanitizeIngredient(rawIngredient)
                if (ingredient.name.isBlank()) continue
                if (isHouseholdStapleToSkip(ingredient.normalizedName.ifBlank { ingredient.name })) continue
                accumulateIngredient(buckets, ingredient, scaledRecipe.id)
            }
        }

        val consolidated = consolidateCrossUnitBuckets(buckets)

        return consolidated.mapIndexed { index, acc ->
            val storeReady = normalizeStapleMicroMeasures(acc)
            val (displayAmount, displayMax, displayUnit) = resolveDisplayMeasurement(
                family = storeReady.family,
                baseAmount = storeReady.baseAmount,
                baseAmountMax = storeReady.baseAmountMax,
            )
            val finalCustomUnit = pluralizeUkrainianJar(displayAmount, storeReady.customUnitLabel)
            ShoppingItem(
                id = "${scope.name.lowercase()}_${scopeId}_${index}_${storeReady.normalizedName}",
                scope = scope,
                scopeId = scopeId,
                name = storeReady.displayName,
                normalizedName = storeReady.normalizedName,
                amount = displayAmount,
                amountMax = displayMax,
                unit = displayUnit,
                customUnit = finalCustomUnit,
                formattedAmount = PortionScaler.formatAmount(displayAmount, displayMax, displayUnit),
                note = storeReady.notes.takeIf { it.isNotEmpty() }?.joinToString("; "),
                sourceRecipeIds = storeReady.sourceRecipeIds.toSet(),
                isChecked = false,
            )
        }
    }

    private fun consolidateCrossUnitBuckets(
        buckets: Map<MergeKey, Accumulator>,
    ): List<Accumulator> {
        val byName = linkedMapOf<String, MutableList<Accumulator>>()
        for (acc in buckets.values) {
            byName.getOrPut(acc.normalizedName) { mutableListOf() } += acc
        }

        val result = mutableListOf<Accumulator>()
        for ((normName, list) in byName) {
            val weightAcc = list.firstOrNull { it.family == UnitFamily.WeightGrams }
            val volumeAcc = list.firstOrNull { it.family == UnitFamily.VolumeMilliliters }
            val spoonAcc = list.firstOrNull { it.family == UnitFamily.VolumeTeaspoons }
            val piecesAcc = list.firstOrNull { it.family == UnitFamily.Pieces }

            // 1. Merge spoons (tsp/tbsp) into WeightGrams or VolumeMilliliters when both exist
            if (spoonAcc != null && spoonAcc.baseAmount != null) {
                if (weightAcc != null) {
                    weightAcc.baseAmount = (weightAcc.baseAmount ?: 0.0) + (spoonAcc.baseAmount!! * GRAMS_PER_TSP)
                    weightAcc.sourceRecipeIds += spoonAcc.sourceRecipeIds
                    weightAcc.notes += spoonAcc.notes
                    list.remove(spoonAcc)
                } else if (volumeAcc != null) {
                    volumeAcc.baseAmount = (volumeAcc.baseAmount ?: 0.0) + (spoonAcc.baseAmount!! * ML_PER_TSP)
                    volumeAcc.sourceRecipeIds += spoonAcc.sourceRecipeIds
                    volumeAcc.notes += spoonAcc.notes
                    list.remove(spoonAcc)
                }
            }

            // 2. Merge pieces (шт) into WeightGrams using average item weight table
            if (piecesAcc != null && piecesAcc.baseAmount != null && weightAcc != null) {
                val avgGrams = averageItemWeightGrams(normName)
                if (avgGrams != null) {
                    weightAcc.baseAmount = (weightAcc.baseAmount ?: 0.0) + (piecesAcc.baseAmount!! * avgGrams)
                    weightAcc.sourceRecipeIds += piecesAcc.sourceRecipeIds
                    weightAcc.notes += piecesAcc.notes
                    list.remove(piecesAcc)
                }
            }

            // 3. Explicit numeric amounts override vague/blank entries for the same ingredient
            val explicitEntries = list.filterNot(::isVagueOrBlankAccumulator)
            val vagueEntries = list.filter(::isVagueOrBlankAccumulator)
            if (explicitEntries.isNotEmpty() && vagueEntries.isNotEmpty()) {
                val target = explicitEntries.first()
                vagueEntries.forEach { vague ->
                    target.sourceRecipeIds += vague.sourceRecipeIds
                    target.notes += vague.notes
                    list.remove(vague)
                }
            } else if (vagueEntries.size > 1) {
                // 4. Merge duplicate blank + descriptive/vague entries into a single row
                val primary = vagueEntries.firstOrNull { !it.customUnitLabel.isNullOrBlank() } ?: vagueEntries.first()
                vagueEntries.filter { it !== primary }.forEach { extra ->
                    primary.sourceRecipeIds += extra.sourceRecipeIds
                    primary.notes += extra.notes
                    list.remove(extra)
                }
            }

            result += list
        }
        return result
    }

    /**
     * Full-list canonical reducer: merges ALL existing shopping list items and incoming items
     * together through the unified canonical synonym, cross-unit, and staple-capping pipeline
     * so duplicate rows never accumulate in the database.
     */
    fun mergeAll(
        existingItems: List<ShoppingItem>,
        incomingItems: List<ShoppingItem>,
        scope: ShoppingScope,
        scopeId: String,
    ): List<ShoppingItem> {
        val checkedExistingKeys = existingItems
            .filter { it.isChecked }
            .map { canonicalizeIngredientName(it.name).first }
            .filter { it.isNotBlank() }
            .toSet()
        val incomingKeys = incomingItems
            .map { canonicalizeIngredientName(it.name).first }
            .filter { it.isNotBlank() }
            .toSet()

        val buckets = linkedMapOf<MergeKey, Accumulator>()
        val allItems = existingItems + incomingItems
        for (item in allItems) {
            if (item.name.isBlank()) continue
            val (canonNorm, canonDisplay) = canonicalizeIngredientName(item.name)
            if (isHouseholdStapleToSkip(canonNorm)) continue
            val asIngredient = UnitTokenNormalizer.sanitizeIngredient(
                Ingredient(
                    id = item.id,
                    name = canonDisplay,
                    normalizedName = canonNorm,
                    amount = item.amount,
                    amountMax = item.amountMax,
                    unit = item.unit,
                    customUnit = item.customUnit,
                    note = item.note,
                ),
            )
            val sourceId = item.sourceRecipeIds.firstOrNull() ?: RecipeId("shopping_manual")
            accumulateIngredient(buckets, asIngredient, sourceId)
        }

        val singleRowStapleNorms = setOf(
            UkrainianSearchNormalizer.normalize("сіль"),
            UkrainianSearchNormalizer.normalize("salt"),
            UkrainianSearchNormalizer.normalize("перець чорний мелений"),
            UkrainianSearchNormalizer.normalize("black pepper"),
        )
        val defaultRetailCustomUnits = setOf("головка", "пляшка", "пучок", "пачка", "уп")
        val consolidated = consolidateCrossUnitBuckets(buckets)
            .map { normalizeStapleMicroMeasures(it) }
            .fold(mutableListOf<Accumulator>()) { accList, item ->
                val isSingleRowStaple = item.normalizedName in singleRowStapleNorms
                val isDefaultRetailPack = item.customUnitLabel in defaultRetailCustomUnits && (item.baseAmount == 1.0)
                val isOil = SmartUnitSuggestionPolicy.isFryingOilOrFat(item.displayName) ||
                    item.normalizedName.contains("олі") || item.normalizedName.contains("oil")
                val existingIdx = if (isSingleRowStaple) {
                    accList.indexOfFirst { it.normalizedName == item.normalizedName }
                } else {
                    accList.indexOfFirst {
                        it.normalizedName == item.normalizedName &&
                            it.family == item.family &&
                            it.customUnitLabel == item.customUnitLabel
                    }
                }
                if (existingIdx >= 0) {
                    val prev = accList[existingIdx]
                    prev.sourceRecipeIds += item.sourceRecipeIds
                    prev.notes += item.notes
                    val isDefaultOilConflict = isOil &&
                        item.family == UnitFamily.VolumeMilliliters &&
                        (prev.baseAmount == ML_PER_LITER || item.baseAmount == ML_PER_LITER)
                    if (isDefaultOilConflict) {
                        prev.baseAmount = ML_PER_LITER
                    } else if (!isSingleRowStaple && !isDefaultRetailPack && prev.baseAmount != null && item.baseAmount != null) {
                        prev.baseAmount = prev.baseAmount!! + item.baseAmount!!
                    }
                } else {
                    accList += item
                }
                accList
            }
        return consolidated.mapIndexed { index, storeReady ->
            val (displayAmount, displayMax, displayUnit) = resolveDisplayMeasurement(
                family = storeReady.family,
                baseAmount = storeReady.baseAmount,
                baseAmountMax = storeReady.baseAmountMax,
            )
            val finalCustomUnit = pluralizeUkrainianJar(displayAmount, storeReady.customUnitLabel)
            val keepChecked = storeReady.normalizedName in checkedExistingKeys &&
                storeReady.normalizedName !in incomingKeys
            ShoppingItem(
                id = "${scope.name.lowercase()}_${scopeId}_${index}_${storeReady.normalizedName.hashCode().toUInt()}",
                scope = scope,
                scopeId = scopeId,
                name = storeReady.displayName,
                normalizedName = storeReady.normalizedName,
                amount = displayAmount,
                amountMax = displayMax,
                unit = displayUnit,
                customUnit = finalCustomUnit,
                formattedAmount = PortionScaler.formatAmount(displayAmount, displayMax, displayUnit),
                note = storeReady.notes.takeIf { it.isNotEmpty() }?.joinToString("; "),
                sourceRecipeIds = storeReady.sourceRecipeIds.toSet(),
                isChecked = keepChecked,
            )
        }
    }

    private val vagueUnitKeywords = setOf(
        "за смаком", "для смаження", "для фритюру", "за потреби", "за потребою",
        "дрібка", "дрібки", "дрібок", "щіпка", "щіпки", "жменя", "жмені",
        "на кінчику ножа", "трохи",
        "to taste", "for frying", "for deep frying", "as needed",
        "pinch", "dash", "handful", "a little",
    )

    private fun isVagueOrBlankAccumulator(acc: Accumulator): Boolean {
        if (acc.family == UnitFamily.Pinch || acc.family == UnitFamily.ToTaste || acc.family == UnitFamily.Unspecified) {
            return true
        }
        val label = acc.customUnitLabel?.trim()?.lowercase().orEmpty()
        if (acc.family is UnitFamily.Custom) {
            if (label.isEmpty() || label in vagueUnitKeywords || vagueUnitKeywords.any { label.contains(it) }) {
                return true
            }
        }
        return false
    }

    private fun resolveMinimalRetailPackage(acc: Accumulator): Accumulator {
        val norm = acc.normalizedName
        return when {
            norm.contains("молок") || norm.contains("milk") -> acc.copy(
                family = UnitFamily.VolumeMilliliters,
                baseAmount = ML_PER_LITER,
                baseAmountMax = null,
                customUnitLabel = null,
            )
            norm.contains("картопл") || norm.contains("potato") -> acc.copy(
                family = UnitFamily.WeightGrams,
                baseAmount = GRAMS_PER_KG,
                baseAmountMax = null,
                customUnitLabel = null,
            )
            SmartUnitSuggestionPolicy.isFryingOilOrFat(acc.displayName) ||
                norm.contains("олі") || norm.contains("oil") -> acc.copy(
                family = UnitFamily.VolumeMilliliters,
                baseAmount = ML_PER_LITER,
                baseAmountMax = null,
                customUnitLabel = null,
            )
            norm.contains("часник") || norm.contains("garlic") -> acc.copy(
                family = UnitFamily.Custom("головка"),
                baseAmount = 1.0,
                baseAmountMax = null,
                customUnitLabel = "головка",
            )
            norm.contains("оцет") || norm.contains("vinegar") -> acc.copy(
                family = UnitFamily.Custom("пляшка"),
                baseAmount = 1.0,
                baseAmountMax = null,
                customUnitLabel = "пляшка",
            )
            norm.contains("зелен") || norm.contains("кріп") || norm.contains("петруш") ||
                norm.contains("кінз") || norm.contains("базилік") || norm.contains("herb") ||
                norm.contains("dill") || norm.contains("parsley") || norm.contains("cilantro") -> acc.copy(
                family = UnitFamily.Custom("пучок"),
                baseAmount = 1.0,
                baseAmountMax = null,
                customUnitLabel = "пучок",
            )
            else -> acc.copy(
                family = UnitFamily.Custom("пачка"),
                baseAmount = 1.0,
                baseAmountMax = null,
                customUnitLabel = "пачка",
            )
        }
    }

    private fun normalizeStapleMicroMeasures(acc: Accumulator): Accumulator {
        if (!isVagueOrBlankAccumulator(acc)) return acc
        return resolveMinimalRetailPackage(acc)
    }

    private fun accumulateIngredient(
        buckets: MutableMap<MergeKey, Accumulator>,
        ingredient: Ingredient,
        recipeId: RecipeId,
    ) {
        if (RecipeComponentAndSectionPolicy.isSectionDivider(ingredient)) return
        val (canonicalNorm, canonicalDisplay) = canonicalizeIngredientName(ingredient.name)
        val normalizedName = canonicalNorm.ifBlank {
            ingredient.normalizedName.ifBlank { IngredientParser.normalizeIngredientName(ingredient.name) }
        }
        val displayName = canonicalDisplay.ifBlank { SmartUnitSuggestionPolicy.capitalizeFirst(ingredient.name) }
        val family = resolveUnitFamily(ingredient.unit, ingredient.customUnit)
        val key = MergeKey(normalizedName = normalizedName, family = family)

        val acc = buckets.getOrPut(key) {
            Accumulator(
                displayName = displayName,
                normalizedName = normalizedName,
                family = family,
                customUnitLabel = ingredient.customUnit?.trim()?.takeIf { it.isNotEmpty() },
            )
        }

        acc.sourceRecipeIds += recipeId
        ingredient.note?.trim()?.takeIf { it.isNotEmpty() }?.let { acc.notes += it }

        val addedBase = ingredient.amount?.let { toBaseValue(it, ingredient.unit) }
        val addedBaseMax = ingredient.amountMax?.let { toBaseValue(it, ingredient.unit) }

        if (addedBase != null) {
            acc.baseAmount = (acc.baseAmount ?: 0.0) + addedBase
            val maxContribution = addedBaseMax ?: addedBase
            if (acc.baseAmountMax != null || addedBaseMax != null) {
                acc.baseAmountMax = (acc.baseAmountMax ?: (acc.baseAmount!! - addedBase)) + maxContribution
            }
        }
    }

    private fun resolveUnitFamily(unit: MeasurementUnit?, customUnit: String?): UnitFamily = when (unit) {
        MeasurementUnit.G, MeasurementUnit.KG -> UnitFamily.WeightGrams
        MeasurementUnit.ML, MeasurementUnit.L -> UnitFamily.VolumeMilliliters
        MeasurementUnit.TSP, MeasurementUnit.TBSP, MeasurementUnit.CUP -> UnitFamily.VolumeTeaspoons
        MeasurementUnit.PCS -> UnitFamily.Pieces
        MeasurementUnit.PINCH -> UnitFamily.Pinch
        MeasurementUnit.TO_TASTE -> UnitFamily.ToTaste
        MeasurementUnit.CUSTOM -> UnitFamily.Custom(
            UkrainianSearchNormalizer.normalize(customUnit.orEmpty()),
        )
        null -> UnitFamily.Unspecified
    }

    private fun toBaseValue(amount: Double, unit: MeasurementUnit?): Double = when (unit) {
        MeasurementUnit.KG -> amount * GRAMS_PER_KG
        MeasurementUnit.L -> amount * ML_PER_LITER
        MeasurementUnit.TBSP -> amount * TSP_PER_TBSP
        MeasurementUnit.CUP -> amount * TSP_PER_CUP
        else -> amount
    }

    private fun resolveDisplayMeasurement(
        family: UnitFamily,
        baseAmount: Double?,
        baseAmountMax: Double?,
    ): Triple<Double?, Double?, MeasurementUnit?> {
        return when (family) {
            UnitFamily.WeightGrams -> {
                if (baseAmount != null && baseAmount >= GRAMS_PER_KG) {
                    val kg = PortionScaler.roundForUnit(baseAmount / GRAMS_PER_KG, MeasurementUnit.KG)
                    val kgMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / GRAMS_PER_KG, MeasurementUnit.KG) }
                    Triple(kg, kgMax, MeasurementUnit.KG)
                } else {
                    val g = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.G) }
                    val gMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.G) }
                    Triple(g, gMax, MeasurementUnit.G)
                }
            }
            UnitFamily.VolumeMilliliters -> {
                if (baseAmount != null && baseAmount >= ML_PER_LITER) {
                    val liters = PortionScaler.roundForUnit(baseAmount / ML_PER_LITER, MeasurementUnit.L)
                    val litersMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / ML_PER_LITER, MeasurementUnit.L) }
                    Triple(liters, litersMax, MeasurementUnit.L)
                } else {
                    val ml = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.ML) }
                    val mlMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.ML) }
                    Triple(ml, mlMax, MeasurementUnit.ML)
                }
            }
            UnitFamily.VolumeTeaspoons -> {
                if (baseAmount == null) {
                    Triple(null, null, MeasurementUnit.TSP)
                } else if (baseAmount >= TSP_PER_CUP) {
                    val cups = PortionScaler.roundForUnit(baseAmount / TSP_PER_CUP, MeasurementUnit.CUP)
                    val cupsMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / TSP_PER_CUP, MeasurementUnit.CUP) }
                    Triple(cups, cupsMax, MeasurementUnit.CUP)
                } else if (baseAmount >= TSP_PER_TBSP && isCleanTbspMultiple(baseAmount)) {
                    val tbsp = PortionScaler.roundForUnit(baseAmount / TSP_PER_TBSP, MeasurementUnit.TBSP)
                    val tbspMax = baseAmountMax?.let { PortionScaler.roundForUnit(it / TSP_PER_TBSP, MeasurementUnit.TBSP) }
                    Triple(tbsp, tbspMax, MeasurementUnit.TBSP)
                } else {
                    val tsp = PortionScaler.roundForUnit(baseAmount, MeasurementUnit.TSP)
                    val tspMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.TSP) }
                    Triple(tsp, tspMax, MeasurementUnit.TSP)
                }
            }
            UnitFamily.Pieces -> {
                val pcs = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PCS) }
                val pcsMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PCS) }
                Triple(pcs, pcsMax, MeasurementUnit.PCS)
            }
            UnitFamily.Pinch -> {
                val pinch = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PINCH) }
                val pinchMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.PINCH) }
                Triple(pinch, pinchMax, MeasurementUnit.PINCH)
            }
            UnitFamily.ToTaste -> Triple(null, null, MeasurementUnit.TO_TASTE)
            is UnitFamily.Custom -> {
                val custom = baseAmount?.let { PortionScaler.roundForUnit(it, MeasurementUnit.CUSTOM) }
                val customMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, MeasurementUnit.CUSTOM) }
                Triple(custom, customMax, MeasurementUnit.CUSTOM)
            }
            UnitFamily.Unspecified -> {
                val raw = baseAmount?.let { PortionScaler.roundForUnit(it, null) }
                val rawMax = baseAmountMax?.let { PortionScaler.roundForUnit(it, null) }
                Triple(raw, rawMax, null)
            }
        }
    }

    /**
     * Merges incoming shopping items into an existing shopping list through the full
     * canonical reducer [mergeAll] so synonyms, typos, cross-unit quantities, and staple caps
     * are always unified with zero duplicates.
     */
    fun mergeIntoExisting(
        existing: List<ShoppingItem>,
        incoming: List<ShoppingItem>,
        scope: ShoppingScope,
        scopeId: String,
    ): List<ShoppingItem> = mergeAll(
        existingItems = existing,
        incomingItems = incoming,
        scope = scope,
        scopeId = scopeId,
    )

    private fun isCleanTbspMultiple(tsp: Double): Boolean {
        val tbsp = tsp / TSP_PER_TBSP
        val quarterStep = tbsp * 4.0
        return abs(quarterStep - kotlin.math.round(quarterStep)) < 0.08
    }
}
