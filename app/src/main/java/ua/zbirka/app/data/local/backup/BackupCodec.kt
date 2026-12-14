package ua.zbirka.app.data.local.backup

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.Difficulty
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.Ingredient
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.ListDensity
import ua.zbirka.app.domain.model.MeasurementUnit
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuCourse
import ua.zbirka.app.domain.model.MenuDish
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.RecipeLink
import ua.zbirka.app.domain.model.RecipeType
import ua.zbirka.app.domain.model.RecipeViewMode
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.model.ThemeModePreference
import ua.zbirka.app.domain.repository.BackupRestoreSummary

object BackupCodec {

    val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodePackage(
        recipes: List<Recipe>,
        menus: List<Menu>,
        settings: AppSettings?,
        exportedAtEpochMs: Long,
    ): String {
        val pkg = ZbirkaBackupPackage(
            schemaVersion = ZbirkaBackupPackage.CURRENT_SCHEMA_VERSION,
            exportedAtEpochMs = exportedAtEpochMs,
            recipes = recipes.map { it.toBackup() },
            menus = menus.map { it.toBackup() },
            settings = settings?.toBackup(),
        )
        return json.encodeToString(pkg)
    }

    fun decodePackage(rawJson: String): Result<ZbirkaBackupPackage> = runCatching {
        val parsed = json.decodeFromString<ZbirkaBackupPackage>(rawJson)
        require(parsed.schemaVersion in 1..ZbirkaBackupPackage.CURRENT_SCHEMA_VERSION) {
            "Unsupported backup schemaVersion: ${parsed.schemaVersion}"
        }
        parsed
    }

    fun encodeDraft(draft: RecipeDraft): String {
        val dto = DraftPayloadDto(
            id = draft.id.value,
            title = draft.title,
            description = draft.description,
            type = draft.type.name,
            difficulty = draft.difficulty.name,
            prepTimeMinutes = draft.prepTimeMinutes,
            cookTimeMinutes = draft.cookTimeMinutes,
            servings = draft.servings,
            coverImagePath = draft.coverImagePath,
            sourceType = draft.sourceType.name,
            sourceUrl = draft.sourceUrl,
            rawInputText = draft.rawInputText,
            ingredientGroups = draft.ingredientGroups.map { it.toBackup() },
            steps = draft.steps.map { it.toBackup() },
            tags = draft.tags.map { it.toBackup() },
            linkedRecipeIds = draft.linkedRecipeIds.map { it.value },
            updatedAtEpochMs = draft.updatedAtEpochMs,
        )
        return json.encodeToString(dto)
    }

    fun decodeDraft(rawJson: String): RecipeDraft {
        val dto = json.decodeFromString<DraftPayloadDto>(rawJson)
        return RecipeDraft(
            id = DraftId(dto.id),
            title = dto.title,
            description = dto.description,
            type = runCatching { RecipeType.valueOf(dto.type) }.getOrDefault(RecipeType.DISH),
            difficulty = runCatching { Difficulty.valueOf(dto.difficulty) }.getOrDefault(Difficulty.MEDIUM),
            prepTimeMinutes = dto.prepTimeMinutes,
            cookTimeMinutes = dto.cookTimeMinutes,
            servings = dto.servings,
            coverImagePath = dto.coverImagePath,
            sourceType = runCatching { SourceType.valueOf(dto.sourceType) }.getOrDefault(SourceType.MANUAL),
            sourceUrl = dto.sourceUrl,
            rawInputText = dto.rawInputText,
            ingredientGroups = dto.ingredientGroups.map { it.toDomain() },
            steps = dto.steps.map { it.toDomain() },
            tags = dto.tags.map { it.toDomain() },
            linkedRecipeIds = dto.linkedRecipeIds.filter { it.isNotBlank() }.map { RecipeId(it) },
            updatedAtEpochMs = dto.updatedAtEpochMs,
        )
    }

    fun toDomainRecipe(dto: BackupRecipe): Recipe = Recipe(
        id = RecipeId(dto.id),
        title = dto.title,
        description = dto.description,
        type = runCatching { RecipeType.valueOf(dto.type) }.getOrDefault(RecipeType.DISH),
        difficulty = runCatching { Difficulty.valueOf(dto.difficulty) }.getOrDefault(Difficulty.MEDIUM),
        prepTimeMinutes = dto.prepTimeMinutes,
        cookTimeMinutes = dto.cookTimeMinutes,
        servings = dto.servings,
        coverImagePath = dto.coverImagePath,
        sourceType = runCatching { SourceType.valueOf(dto.sourceType) }.getOrDefault(SourceType.MANUAL),
        sourceUrl = dto.sourceUrl,
        sourceLabel = dto.sourceLabel,
        isFavorite = dto.isFavorite,
        ingredientGroups = dto.ingredientGroups.map { it.toDomain() },
        steps = dto.steps.map { it.toDomain() },
        tags = dto.tags.map { it.toDomain() },
        linkedRecipes = dto.linkedRecipes.map {
            RecipeLink(
                parentRecipeId = RecipeId(dto.id),
                linkedRecipeId = RecipeId(it.linkedRecipeId),
                label = it.label,
            )
        },
        createdAtEpochMs = dto.createdAtEpochMs,
        updatedAtEpochMs = dto.updatedAtEpochMs,
    )

    fun toDomainMenu(dto: BackupMenu): Menu = Menu(
        id = MenuId(dto.id),
        title = dto.title,
        eventDateIso = dto.eventDateIso,
        guestCount = dto.guestCount,
        notes = dto.notes,
        courses = dto.courses.map { c ->
            MenuCourse(
                id = c.id,
                title = c.title,
                order = c.order,
                dishes = c.dishes.map { d ->
                    MenuDish(
                        recipeId = RecipeId(d.recipeId),
                        order = d.order,
                        servingsOverride = d.servingsOverride,
                        note = d.note,
                        ingredients = d.ingredients.map { ing ->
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
                            )
                        },
                    )
                },
            )
        },
        createdAtEpochMs = dto.createdAtEpochMs,
        updatedAtEpochMs = dto.updatedAtEpochMs,
    )

    fun toDomainSettings(dto: BackupNonSecretSettings): AppSettings = AppSettings(
        themeMode = runCatching { ThemeModePreference.valueOf(dto.themeMode) }.getOrDefault(ThemeModePreference.SYSTEM),
        accent = runCatching { AccentPreference.valueOf(dto.accent) }.getOrDefault(AccentPreference.PERSIMMON),
        viewMode = runCatching { RecipeViewMode.valueOf(dto.viewMode) }.getOrDefault(RecipeViewMode.GRID),
        gridColumns = dto.gridColumns.coerceIn(2, 3),
        listDensity = runCatching { ListDensity.valueOf(dto.listDensity) }.getOrDefault(ListDensity.COMFORTABLE),
        language = runCatching { AppLocale.valueOf(dto.language) }.getOrDefault(AppLocale.System),
        dailyRecipeEnabled = dto.dailyRecipeEnabled,
        alwaysShowReview = dto.alwaysShowReview,
        aiModelName = AiModelConfig.sanitizeModelName(dto.aiModelName),
        recognitionLanguage = runCatching { AppLocale.valueOf(dto.recognitionLanguage) }.getOrDefault(AppLocale.System),
    )

    private fun Recipe.toBackup() = BackupRecipe(
        id = id.value,
        title = title,
        description = description,
        type = type.name,
        difficulty = difficulty.name,
        prepTimeMinutes = prepTimeMinutes,
        cookTimeMinutes = cookTimeMinutes,
        servings = servings,
        coverImagePath = coverImagePath,
        sourceType = sourceType.name,
        sourceUrl = sourceUrl,
        sourceLabel = sourceLabel,
        isFavorite = isFavorite,
        ingredientGroups = ingredientGroups.map { it.toBackup() },
        steps = steps.map { it.toBackup() },
        tags = tags.map { it.toBackup() },
        linkedRecipes = linkedRecipes.map { BackupRecipeLink(it.linkedRecipeId.value, it.label) },
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    private fun IngredientGroup.toBackup() = BackupIngredientGroup(
        title = title,
        ingredients = ingredients.map {
            BackupIngredient(
                id = it.id,
                name = it.name,
                normalizedName = it.normalizedName,
                amount = it.amount,
                amountMax = it.amountMax,
                unit = it.unit?.name,
                customUnit = it.customUnit,
                note = it.note,
                originalRaw = it.originalRaw,
            )
        },
    )

    private fun BackupIngredientGroup.toDomain() = IngredientGroup(
        title = title,
        ingredients = ingredients.map {
            Ingredient(
                id = it.id,
                name = it.name,
                normalizedName = it.normalizedName,
                amount = it.amount,
                amountMax = it.amountMax,
                unit = it.unit?.let { u -> runCatching { MeasurementUnit.valueOf(u) }.getOrNull() },
                customUnit = it.customUnit,
                note = it.note,
                originalRaw = it.originalRaw,
            )
        },
    )

    private fun Step.toBackup() = BackupStep(order, title, instruction, timerSeconds)
    private fun BackupStep.toDomain() = Step(order, title, instruction, timerSeconds)
    private fun Tag.toBackup() = BackupTag(id, name, normalizedName)
    private fun BackupTag.toDomain() = Tag(id, name, normalizedName)

    private fun Menu.toBackup() = BackupMenu(
        id = id.value,
        title = title,
        eventDateIso = eventDateIso,
        guestCount = guestCount,
        notes = notes,
        courses = courses.map { c ->
            BackupMenuCourse(
                id = c.id,
                title = c.title,
                order = c.order,
                dishes = c.dishes.map { d ->
                    BackupMenuDish(
                        recipeId = d.recipeId.value,
                        order = d.order,
                        servingsOverride = d.servingsOverride,
                        note = d.note,
                        ingredients = d.ingredients.map { ing ->
                            BackupIngredient(
                                id = ing.id,
                                name = ing.name,
                                normalizedName = ing.normalizedName,
                                amount = ing.amount,
                                amountMax = ing.amountMax,
                                unit = ing.unit?.name,
                                customUnit = ing.customUnit,
                                note = ing.note,
                                originalRaw = ing.originalRaw,
                            )
                        },
                    )
                },
            )
        },
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    private fun AppSettings.toBackup() = BackupNonSecretSettings(
        themeMode = themeMode.name,
        accent = accent.name,
        viewMode = viewMode.name,
        gridColumns = gridColumns,
        listDensity = listDensity.name,
        language = language.name,
        dailyRecipeEnabled = dailyRecipeEnabled,
        alwaysShowReview = alwaysShowReview,
        aiModelName = AiModelConfig.sanitizeModelName(aiModelName),
        recognitionLanguage = recognitionLanguage.name,
    )
}

data class BackupMergePlan(
    val recipesToUpsert: List<Recipe>,
    val menusToUpsert: List<Menu>,
    val summary: BackupRestoreSummary,
)

/**
 * Pure UUID-aware backup merge planner.
 * Never silently overwrites local recipes/menus that have a newer or equal [updatedAtEpochMs].
 */
object BackupMergePlanner {

    fun planMerge(
        existingRecipes: List<Recipe>,
        incomingRecipes: List<Recipe>,
        existingMenus: List<Menu>,
        incomingMenus: List<Menu>,
    ): BackupMergePlan {
        val existingRecipeMap = existingRecipes.associateBy { it.id }
        val recipesToUpsert = mutableListOf<Recipe>()
        var recipesAdded = 0
        var recipesUpdated = 0
        var recipesSkippedNewer = 0

        for (incoming in incomingRecipes) {
            val current = existingRecipeMap[incoming.id]
            when {
                current == null -> {
                    recipesToUpsert += incoming
                    recipesAdded++
                }
                incoming.updatedAtEpochMs > current.updatedAtEpochMs -> {
                    recipesToUpsert += incoming
                    recipesUpdated++
                }
                else -> {
                    recipesSkippedNewer++
                }
            }
        }

        val existingMenuMap = existingMenus.associateBy { it.id }
        val menusToUpsert = mutableListOf<Menu>()
        var menusAdded = 0
        var menusUpdated = 0

        for (incoming in incomingMenus) {
            val current = existingMenuMap[incoming.id]
            when {
                current == null -> {
                    menusToUpsert += incoming
                    menusAdded++
                }
                incoming.updatedAtEpochMs > current.updatedAtEpochMs -> {
                    menusToUpsert += incoming
                    menusUpdated++
                }
            }
        }

        return BackupMergePlan(
            recipesToUpsert = recipesToUpsert,
            menusToUpsert = menusToUpsert,
            summary = BackupRestoreSummary(
                recipesAdded = recipesAdded,
                recipesUpdated = recipesUpdated,
                recipesSkippedNewer = recipesSkippedNewer,
                menusAdded = menusAdded,
                menusUpdated = menusUpdated,
            ),
        )
    }
}
