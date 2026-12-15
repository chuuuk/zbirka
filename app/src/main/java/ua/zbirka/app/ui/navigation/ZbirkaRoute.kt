package ua.zbirka.app.ui.navigation

import ua.zbirka.app.data.ai.GeminiMenuPlanDto
import ua.zbirka.app.domain.model.Menu
import ua.zbirka.app.domain.model.MenuId
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.RecipeId
import ua.zbirka.app.domain.model.ReviewDraft
import ua.zbirka.app.domain.model.ShoppingScope

/**
 * Top-level navigation destinations for Zbirka.
 */
sealed interface ZbirkaRoute {
    data object Home : ZbirkaRoute
    data class RecipeDetail(
        val recipeId: RecipeId,
        val orderedRecipeIds: List<RecipeId> = emptyList(),
    ) : ZbirkaRoute
    data class CookMode(
        val recipe: Recipe,
        val selectedServings: Int = recipe.servings.coerceAtLeast(1),
    ) : ZbirkaRoute
    data class MenuDetail(val menuId: MenuId) : ZbirkaRoute
    data class MenuEditor(
        val menuId: MenuId? = null,
        val initialDraft: Menu? = null,
        val initialAiPlan: GeminiMenuPlanDto? = null,
        val autoOpenAiFill: Boolean = false,
    ) : ZbirkaRoute
    data class ShoppingList(
        val menuId: MenuId? = null,
        val scope: ShoppingScope = if (menuId != null) ShoppingScope.MENU else ShoppingScope.RECIPE,
        val scopeId: String = menuId?.value ?: "global",
    ) : ZbirkaRoute
    data class ManualEditor(
        val draft: RecipeDraft? = null,
        val existingRecipeId: RecipeId? = null,
    ) : ZbirkaRoute
    data class ReviewGate(
        val reviewDraft: ReviewDraft,
        val existingRecipeId: RecipeId? = null,
        val candidateCoverPaths: List<String> = emptyList(),
    ) : ZbirkaRoute
    data object AiCookingChat : ZbirkaRoute
    data object Settings : ZbirkaRoute
    data object EngineeringMenu : ZbirkaRoute
}

/**
 * Normalized Android Share Sheet payload (unit-testable on JVM).
 */
sealed interface SharedIntakePayload {
    data class Url(val url: String) : SharedIntakePayload
    data class Text(val text: String) : SharedIntakePayload
    data class Images(val uriStrings: List<String>) : SharedIntakePayload
    data class Video(val uriString: String) : SharedIntakePayload
}

object ShareIntakeParser {
    private val urlRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

    fun parseTextOrUrl(rawText: String?): SharedIntakePayload? {
        val clean = rawText?.trim().orEmpty()
        if (clean.isEmpty()) return null
        val urlMatch = urlRegex.find(clean)
        if (urlMatch != null) {
            val cleanUrl = urlMatch.value.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '>', '"', '\'')
            val extraChars = (clean.length - urlMatch.value.length).coerceAtLeast(0)
            val lineCount = clean.lines().count { it.isNotBlank() }
            // Treat shared title/caption + URL as a URL import unless it is clearly a full pasted multi-line recipe
            if (extraChars <= 320 && lineCount <= 5) {
                return SharedIntakePayload.Url(cleanUrl)
            }
        }
        return SharedIntakePayload.Text(clean)
    }
}

/**
 * Pure, unit-testable back-stack reducer for Zbirka navigation.
 */
data class ZbirkaBackStack(
    val entries: List<ZbirkaRoute> = listOf(ZbirkaRoute.Home),
) {
    val current: ZbirkaRoute
        get() = entries.last()

    val canNavigateBack: Boolean
        get() = entries.size > 1

    fun push(route: ZbirkaRoute): ZbirkaBackStack =
        copy(entries = entries + route)

    fun pop(): ZbirkaBackStack =
        if (entries.size > 1) copy(entries = entries.dropLast(1)) else this

    fun popToHome(): ZbirkaBackStack =
        ZbirkaBackStack(listOf(ZbirkaRoute.Home))
}
