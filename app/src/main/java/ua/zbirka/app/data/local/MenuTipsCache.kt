package ua.zbirka.app.data.local

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class CachedMenuTipsEntry(
    val dishListHash: Int = 0,
    val languageTag: String = "uk",
    val tips: List<String> = emptyList(),
)

@Serializable
private data class MenuTipsCachePayload(
    val entries: Map<String, CachedMenuTipsEntry> = emptyMap(),
)

/**
 * Local JSON cache for AI-generated Menu Tips on MenuDetailScreen.
 * Keyed by menuId + dishListHash + languageTag so tips are instant across sessions
 * and regenerate automatically whenever dishes are added, removed, or renamed.
 */
class MenuTipsCache(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun getTips(menuId: String, dishListHash: Int, languageTag: String): List<String>? {
        val payload = loadPayload()
        val entry = payload.entries[menuId] ?: return null
        return if (entry.dishListHash == dishListHash && entry.languageTag == languageTag && entry.tips.isNotEmpty()) {
            entry.tips
        } else {
            null
        }
    }

    fun saveTips(menuId: String, dishListHash: Int, languageTag: String, tips: List<String>) {
        if (tips.isEmpty()) return
        val payload = loadPayload()
        val updated = payload.entries.toMutableMap()
        updated[menuId] = CachedMenuTipsEntry(
            dishListHash = dishListHash,
            languageTag = languageTag,
            tips = tips.take(4),
        )
        runCatching {
            file.writeText(json.encodeToString(MenuTipsCachePayload(updated)), Charsets.UTF_8)
        }
    }

    private fun loadPayload(): MenuTipsCachePayload = runCatching {
        if (!file.exists()) return@runCatching MenuTipsCachePayload()
        json.decodeFromString<MenuTipsCachePayload>(file.readText(Charsets.UTF_8))
    }.getOrDefault(MenuTipsCachePayload())

    companion object {
        private const val FILE_NAME = "menu_tips_cache.json"
    }
}
