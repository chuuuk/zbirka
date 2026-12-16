package ua.zbirka.app.data.local.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.domain.model.DailyRecipeSelection
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeLink
import ua.zbirka.app.domain.model.RecipeType
import ua.zbirka.app.domain.model.ShoppingItem
import ua.zbirka.app.domain.model.ShoppingScope
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.policy.UnitTokenNormalizer

/**
 * Pure mapping layer between Room entities and domain models.
 */
object ZbirkaMappers {

    data class RecipeStorageBundle(
        val recipe: RecipeEntity,
        val groups: List<IngredientGroupEntity>,
        val ingredients: List<IngredientEntity>,
        val steps: List<StepEntity>,
        val tags: List<TagEntity>,
        val links: List<RecipeLinkEntity>,
        val fts: RecipeFtsEntity,
    )

    data class MenuStorageBundle(
        val menu: MenuEntity,
        val courses: List<MenuCourseEntity>,
        val dishes: List<MenuDishEntity>,
    )

    fun toStorageBundle(recipe: Recipe): RecipeStorageBundle {
        val recipeId = recipe.id.value
        val recipeEntity = RecipeEntity(
            id = recipeId,
            title = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(recipe.title),
            description = recipe.description,
            type = recipe.type.name,
            difficulty = recipe.difficulty.name,
            prepTimeMinutes = recipe.prepTimeMinutes,
            cookTimeMinutes = recipe.cookTimeMinutes,
            servings = recipe.servings,
            coverImagePath = recipe.coverImagePath,
            sourceType = recipe.sourceType.name,
            sourceUrl = recipe.sourceUrl,
            sourceLabel = recipe.sourceLabel,
            isFavorite = recipe.isFavorite,
            createdAtEpochMs = recipe.createdAtEpochMs,
            updatedAtEpochMs = recipe.updatedAtEpochMs,
        )

        val groupEntities = mutableListOf<IngredientGroupEntity>()
        val ingredientEntities = mutableListOf<IngredientEntity>()

        recipe.ingredientGroups.forEachIndexed { groupIdx, group ->
            val groupId = "${recipeId}_grp_$groupIdx"
            groupEntities += IngredientGroupEntity(
                id = groupId,
                recipeId = recipeId,
                title = group.title,
                sortOrder = groupIdx,
            )
            group.ingredients.forEachIndexed { ingIdx, ing ->
                // Globally unique per recipe+group+index so two recipes NEVER collide on IngredientEntity.id PK!
                val ingId = "${recipeId}_g${groupIdx}_i${ingIdx}"
                ingredientEntities += IngredientEntity(
                    id = ingId,
                    recipeId = recipeId,
                    groupId = groupId,
                    name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(ing.name),
                    normalizedName = ing.normalizedName.ifBlank {
                        IngredientParser.normalizeIngredientName(ing.name)
                    },
                    amount = ing.amount,
                    amountMax = ing.amountMax,
                    unit = ing.unit?.name,
                    customUnit = ing.customUnit,
                    note = ing.note,
                    originalRaw = ing.originalRaw,
                    sortOrder = ingIdx,
                )
            }
        }

        val stepEntities = recipe.steps.mapIndexed { idx, step ->
            StepEntity(
                id = "${recipeId}_step_$idx",
                recipeId = recipeId,
                stepOrder = if (step.order > 0) step.order else idx + 1,
                title = step.title,
                instruction = step.instruction,
                timerSeconds = step.timerSeconds,
            )
        }

        val tagEntities = recipe.tags.map { tag ->
            val normalized = tag.normalizedName.ifBlank {
                UkrainianSearchNormalizer.normalize(tag.name)
            }
            TagEntity(
                id = tag.id.ifBlank { "tag_$normalized" },
                name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(tag.name),
                normalizedName = normalized,
            )
        }

        val linkEntities = recipe.linkedRecipes.map { link ->
            RecipeLinkEntity(
                parentRecipeId = recipeId,
                linkedRecipeId = link.linkedRecipeId.value,
                label = link.label,
            )
        }

        val ftsEntity = buildFtsEntity(recipe)

        return RecipeStorageBundle(
            recipe = recipeEntity,
            groups = groupEntities,
            ingredients = ingredientEntities,
            steps = stepEntities,
            tags = tagEntities,
            links = linkEntities,
            fts = ftsEntity,
        )
    }

    fun buildFtsEntity(recipe: Recipe): RecipeFtsEntity {
        val ingredientNames = recipe.allIngredients.joinToString(" ") { it.name }
        val tagNames = recipe.tags.joinToString(" ") { it.name }
        val notesAndSteps = buildString {
            recipe.allIngredients.mapNotNull { it.note }.forEach {
                append(it)
                append(' ')
            }
            recipe.steps.forEach { step ->
                step.title?.let { append(it).append(' ') }
                append(step.instruction).append(' ')
            }
        }

        return RecipeFtsEntity(
            recipeId = recipe.id.value,
            normalizedTitle = UkrainianSearchNormalizer.normalize(recipe.title),
            normalizedIngredients = UkrainianSearchNormalizer.normalize(ingredientNames),
            normalizedTags = UkrainianSearchNormalizer.normalize(tagNames),
            normalizedDescription = UkrainianSearchNormalizer.normalize(recipe.description),
            normalizedNotes = UkrainianSearchNormalizer.normalize(notesAndSteps),
        )
    }

    fun toDomain(details: RecipeWithDetails): Recipe {
        val r = details.recipe
        val groups = details.ingredientGroups
            .sortedBy { it.group.sortOrder }
            .map { groupWithItems ->
                IngredientGroup(
                    title = groupWithItems.group.title,
                    ingredients = groupWithItems.ingredients
                        .sortedBy { it.sortOrder }
                        .map { ing ->
                            UnitTokenNormalizer.sanitizeIngredient(
                                Ingredient(
                                    id = ing.id,
                                    name = ing.name,
                                    normalizedName = ing.normalizedName,
                                    amount = ing.amount,
                                    amountMax = ing.amountMax,
                                    unit = ing.unit?.let { runCatching { MeasurementUnit.valueOf(it) }.getOrNull() },
                                    customUnit = ing.customUnit,
                                    note = ing.note,
                                    originalRaw = ing.originalRaw,
                                ),
                            )
                        },
                )
            }

        val steps = details.steps
            .sortedBy { it.stepOrder }
            .map { s ->
                Step(
                    order = s.stepOrder,
                    title = s.title,
                    instruction = s.instruction,
                    timerSeconds = s.timerSeconds,
                )
            }

        val tags = details.tags
            .map { toDomain(it) }
            .distinctBy { UkrainianSearchNormalizer.normalize(it.name) }
        val links = details.links.map { link ->
            RecipeLink(
                parentRecipeId = RecipeId(link.parentRecipeId),
                linkedRecipeId = RecipeId(link.linkedRecipeId),
                label = link.label,
            )
        }

        return Recipe(
            id = RecipeId(r.id),
            title = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(r.title),
            description = r.description,
            type = runCatching { RecipeType.valueOf(r.type) }.getOrDefault(RecipeType.DISH),
            difficulty = runCatching { Difficulty.valueOf(r.difficulty) }.getOrDefault(Difficulty.MEDIUM),
            prepTimeMinutes = r.prepTimeMinutes,
            cookTimeMinutes = r.cookTimeMinutes,
            servings = r.servings,
            coverImagePath = r.coverImagePath,
            sourceType = runCatching { SourceType.valueOf(r.sourceType) }.getOrDefault(SourceType.MANUAL),
            sourceUrl = r.sourceUrl,
            sourceLabel = r.sourceLabel,
            isFavorite = r.isFavorite,
            ingredientGroups = groups,
            steps = steps,
            tags = tags,
            linkedRecipes = links,
            createdAtEpochMs = r.createdAtEpochMs,
            updatedAtEpochMs = r.updatedAtEpochMs,
        )
    }

    fun toDomain(tag: TagEntity): Tag {
        val capitalized = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(tag.name)
        return Tag(
            id = tag.id,
            name = capitalized,
            normalizedName = tag.normalizedName.ifBlank { UkrainianSearchNormalizer.normalize(capitalized) },
        )
    }

    private const val MENU_DRAFT_MARKER = "\u200B[ZBIRKA_DRAFT]\n"

    @Serializable
    private data class MenuDishIngredientDto(
        val id: String = "",
        val name: String = "",
        val amount: Double? = null,
        val amountMax: Double? = null,
        val unit: String? = null,
        val customUnit: String? = null,
        val note: String? = null,
    )

    private val dishIngredientsJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private fun encodeDishIngredients(ingredients: List<Ingredient>): String {
        if (ingredients.isEmpty()) return ""
        val dtos = ingredients.map { ing ->
            val sanitized = UnitTokenNormalizer.sanitizeIngredient(ing)
            MenuDishIngredientDto(
                id = sanitized.id,
                name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(sanitized.name),
                amount = sanitized.amount,
                amountMax = sanitized.amountMax,
                unit = sanitized.unit?.name,
                customUnit = sanitized.customUnit,
                note = sanitized.note,
            )
        }
        return runCatching { dishIngredientsJson.encodeToString(dtos) }.getOrDefault("")
    }

    private fun decodeDishIngredients(rawJson: String): List<Ingredient> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val dtos = runCatching {
            dishIngredientsJson.decodeFromString<List<MenuDishIngredientDto>>(trimmed)
        }.getOrDefault(emptyList())
        return dtos.mapIndexedNotNull { idx, dto ->
            val cleanName = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(dto.name)
            if (cleanName.isBlank()) return@mapIndexedNotNull null
            UnitTokenNormalizer.sanitizeIngredient(
                Ingredient(
                    id = dto.id.ifBlank { "menu_ing_$idx" },
                    name = cleanName,
                    normalizedName = IngredientParser.normalizeIngredientName(cleanName),
                    amount = dto.amount,
                    amountMax = dto.amountMax,
                    unit = dto.unit?.let { runCatching { MeasurementUnit.valueOf(it) }.getOrNull() },
                    customUnit = dto.customUnit,
                    note = dto.note,
                ),
            )
        }
    }

    fun toStorageBundle(menu: Menu): MenuStorageBundle {
        val menuId = menu.id.value
        val persistedNotes = if (menu.isDraft) {
            MENU_DRAFT_MARKER + menu.notes.removePrefix(MENU_DRAFT_MARKER)
        } else {
            menu.notes.removePrefix(MENU_DRAFT_MARKER)
        }
        val menuEntity = MenuEntity(
            id = menuId,
            title = menu.title,
            eventDateIso = menu.eventDateIso,
            guestCount = menu.guestCount,
            notes = persistedNotes,
            createdAtEpochMs = menu.createdAtEpochMs,
            updatedAtEpochMs = menu.updatedAtEpochMs,
        )

        val courses = mutableListOf<MenuCourseEntity>()
        val dishes = mutableListOf<MenuDishEntity>()

        menu.courses.forEachIndexed { courseIdx, course ->
            val courseId = course.id.ifBlank { "${menuId}_course_$courseIdx" }
            courses += MenuCourseEntity(
                id = courseId,
                menuId = menuId,
                title = course.title,
                sortOrder = if (course.order > 0) course.order else courseIdx + 1,
            )
            course.dishes.forEachIndexed { dishIdx, dish ->
                val rawNote = dish.note
                    ?.removePrefix("[[P1]]")
                    ?.removePrefix("[[P0]]")
                val encodedNote = when (dish.isPortionedOverride) {
                    true -> "[[P1]]${rawNote.orEmpty()}"
                    false -> "[[P0]]${rawNote.orEmpty()}"
                    null -> rawNote
                }
                dishes += MenuDishEntity(
                    id = "${courseId}_dish_${dishIdx}_${dish.recipeId.value}",
                    courseId = courseId,
                    recipeId = dish.recipeId.value,
                    sortOrder = if (dish.order > 0) dish.order else dishIdx + 1,
                    servingsOverride = dish.servingsOverride,
                    note = encodedNote,
                    isCooked = dish.isCooked,
                    ingredientsJson = encodeDishIngredients(dish.ingredients),
                )
            }
        }

        return MenuStorageBundle(menu = menuEntity, courses = courses, dishes = dishes)
    }

    fun toDomain(menuWithCourses: MenuWithCourses): Menu {
        val m = menuWithCourses.menu
        val isDraft = m.notes.startsWith(MENU_DRAFT_MARKER)
        val cleanNotes = m.notes.removePrefix(MENU_DRAFT_MARKER)
        return Menu(
            id = MenuId(m.id),
            title = m.title,
            eventDateIso = m.eventDateIso,
            guestCount = m.guestCount,
            notes = cleanNotes,
            isDraft = isDraft,
            courses = menuWithCourses.courses
                .sortedBy { it.course.sortOrder }
                .map { c ->
                    MenuCourse(
                        id = c.course.id,
                        title = c.course.title,
                        order = c.course.sortOrder,
                        dishes = c.dishes
                            .sortedBy { it.sortOrder }
                            .map { d ->
                                val rawNote = d.note
                                val parsedOverride = when {
                                    rawNote?.startsWith("[[P1]]") == true -> true
                                    rawNote?.startsWith("[[P0]]") == true -> false
                                    else -> null
                                }
                                val cleanNote = rawNote
                                    ?.removePrefix("[[P1]]")
                                    ?.removePrefix("[[P0]]")
                                    ?.ifEmpty { null }
                                MenuDish(
                                    recipeId = RecipeId(d.recipeId),
                                    order = d.sortOrder,
                                    servingsOverride = d.servingsOverride,
                                    note = cleanNote,
                                    isCooked = d.isCooked,
                                    ingredients = decodeDishIngredients(d.ingredientsJson),
                                    isPortionedOverride = parsedOverride,
                                )
                            },
                    )
                },
            createdAtEpochMs = m.createdAtEpochMs,
            updatedAtEpochMs = m.updatedAtEpochMs,
        )
    }

    fun toEntity(item: ShoppingItem, sortOrder: Int): ShoppingItemEntity = ShoppingItemEntity(
        id = item.id,
        scope = item.scope.name,
        scopeId = item.scopeId,
        name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(item.name),
        normalizedName = item.normalizedName,
        amount = item.amount,
        amountMax = item.amountMax,
        unit = item.unit?.name,
        customUnit = item.customUnit,
        formattedAmount = item.formattedAmount,
        note = item.note,
        sourceRecipeIdsCsv = item.sourceRecipeIds.joinToString(",") { it.value },
        isChecked = item.isChecked,
        sortOrder = sortOrder,
    )

    fun toDomain(entity: ShoppingItemEntity): ShoppingItem {
        val rawUnit = entity.unit?.let { runCatching { MeasurementUnit.valueOf(it) }.getOrNull() }
        val (resolvedUnit, resolvedCustom) = UnitTokenNormalizer.resolveEffectiveUnit(rawUnit, entity.customUnit)
        val isToTaste = resolvedUnit == MeasurementUnit.TO_TASTE
        return ShoppingItem(
            id = entity.id,
            scope = runCatching { ShoppingScope.valueOf(entity.scope) }.getOrDefault(ShoppingScope.MENU),
            scopeId = entity.scopeId,
            name = ua.zbirka.app.domain.policy.SmartUnitSuggestionPolicy.capitalizeFirst(entity.name),
            normalizedName = entity.normalizedName,
            amount = if (isToTaste) null else entity.amount,
            amountMax = if (isToTaste) null else entity.amountMax,
            unit = resolvedUnit,
            customUnit = resolvedCustom,
            formattedAmount = if (isToTaste) "" else entity.formattedAmount,
            note = entity.note?.takeUnless { UnitTokenNormalizer.isToTasteToken(it) },
            sourceRecipeIds = entity.sourceRecipeIdsCsv
                .split(',')
                .filter { it.isNotBlank() }
                .map { RecipeId(it) }
                .toSet(),
            isChecked = entity.isChecked,
        )
    }

    fun toEntity(selection: DailyRecipeSelection): DailyRecipeSelectionEntity = DailyRecipeSelectionEntity(
        singletonId = DailyRecipeSelectionEntity.SINGLETON_ID,
        dateIso = selection.dateIso,
        recipeId = selection.recipeId.value,
        reason = selection.reason,
        isAiPicked = selection.isAiPicked,
    )

    fun toDomain(entity: DailyRecipeSelectionEntity): DailyRecipeSelection = DailyRecipeSelection(
        dateIso = entity.dateIso,
        recipeId = RecipeId(entity.recipeId),
        reason = entity.reason,
        isAiPicked = entity.isAiPicked,
    )
}
