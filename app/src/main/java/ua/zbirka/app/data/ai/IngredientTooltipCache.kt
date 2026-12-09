package ua.zbirka.app.data.ai

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.domain.model.IngredientExplanation
import ua.zbirka.app.domain.policy.UncommonIngredientPolicy

/**
 * Lightweight local SharedPreferences JSON cache for uncommon ingredient explanations
 * so repeated tooltip views are instant and work completely offline.
 */
class IngredientTooltipCache(context: Context) {

    @Serializable
    private data class CachedEntry(
        val ingredientName: String,
        val whatItIs: String,
        val substitutes: String,
    )

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    fun get(ingredientName: String, languageTag: String): IngredientExplanation? {
        val key = UncommonIngredientPolicy.normalizeKey(ingredientName, languageTag)
        val raw = prefs.getString(key, null) ?: return null
        return runCatching {
            val decoded = json.decodeFromString<CachedEntry>(raw)
            IngredientExplanation(
                ingredientName = decoded.ingredientName,
                whatItIs = decoded.whatItIs,
                substitutes = decoded.substitutes,
            )
        }.getOrNull()
    }

    fun put(languageTag: String, explanation: IngredientExplanation) {
        val key = UncommonIngredientPolicy.normalizeKey(explanation.ingredientName, languageTag)
        val encoded = json.encodeToString(
            CachedEntry(
                ingredientName = explanation.ingredientName,
                whatItIs = explanation.whatItIs,
                substitutes = explanation.substitutes,
            ),
        )
        prefs.edit().putString(key, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "zbirka_ingredient_tooltips"
    }
}
