package ua.zbirka.app.data.remote

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.data.media.LocalMediaStorage
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class WebImageCandidate(
    val id: String,
    val title: String,
    val thumbnailUrl: String,
    val fullImageUrl: String,
)

/**
 * Lightweight keyless web image search client (Wikimedia Commons + Openverse fallback)
 * for in-app recipe cover photo search with local offline caching via [LocalMediaStorage].
 */
class WebImageSearchClient {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun searchDishPhotos(query: String): Result<List<WebImageCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim()
            if (cleanQuery.isEmpty()) return@runCatching emptyList()

            val openverseResults = runCatching { searchOpenverse(cleanQuery) }.getOrDefault(emptyList())
            val wikimediaResults = if (openverseResults.size < 6) {
                runCatching { searchWikimediaCommons(cleanQuery) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            val combined = (openverseResults + wikimediaResults)
                .distinctBy { it.thumbnailUrl }
                .take(18)

            AppEventLogger.log("COVER_SEARCH", "Found ${combined.size} photos for '$cleanQuery'")
            combined
        }
    }

    suspend fun downloadAndCacheCover(
        context: Context,
        imageUrl: String,
        mediaStorage: LocalMediaStorage,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "image/*,*/*;q=0.8")
            }
            try {
                val code = conn.responseCode
                require(code in 200..299) { "HTTP $code downloading image" }
                val tempFile = File.createTempFile("zbirka_web_cover_", ".jpg", context.cacheDir)
                try {
                    conn.inputStream.use { input ->
                        tempFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    val savedPath = mediaStorage.importAndProcessImage(Uri.fromFile(tempFile)).getOrThrow()
                    AppEventLogger.log("COVER_SEARCH", "Cached web cover -> $savedPath")
                    savedPath
                } finally {
                    tempFile.delete()
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun searchOpenverse(query: String): List<WebImageCandidate> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.openverse.org/v1/images/?q=$encoded&page_size=16"
        val body = httpGetText(url)
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val results = root["results"] as? JsonArray ?: return emptyList()
        return results.mapIndexedNotNull { idx, elem ->
            val obj = elem as? JsonObject ?: return@mapIndexedNotNull null
            val fullUrl = (obj["url"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val thumbUrl = (obj["thumbnail"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifBlank { fullUrl }
            if (thumbUrl.isBlank() || fullUrl.isBlank()) return@mapIndexedNotNull null
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            WebImageCandidate(
                id = "ov_${idx}_${thumbUrl.hashCode()}",
                title = title,
                thumbnailUrl = thumbUrl,
                fullImageUrl = fullUrl,
            )
        }
    }

    private fun searchWikimediaCommons(query: String): List<WebImageCandidate> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=14&prop=imageinfo&iiprop=url|mime&iiurlwidth=640&format=json"
        val body = httpGetText(url)
        val root = json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val queryObj = root["query"] as? JsonObject ?: return emptyList()
        val pages = queryObj["pages"] as? JsonObject ?: return emptyList()
        return pages.values.mapIndexedNotNull { idx, elem ->
            val page = elem as? JsonObject ?: return@mapIndexedNotNull null
            val imageInfo = (page["imageinfo"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return@mapIndexedNotNull null
            val mime = (imageInfo["mime"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (!mime.startsWith("image/jpeg") && !mime.startsWith("image/png") && !mime.startsWith("image/webp")) {
                return@mapIndexedNotNull null
            }
            val thumb = (imageInfo["thumburl"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val full = (imageInfo["url"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (thumb.isBlank() && full.isBlank()) return@mapIndexedNotNull null
            val title = (page["title"] as? JsonPrimitive)?.contentOrNull?.removePrefix("File:")?.trim().orEmpty()
            WebImageCandidate(
                id = "wm_${idx}_${(thumb.ifBlank { full }).hashCode()}",
                title = title,
                thumbnailUrl = thumb.ifBlank { full },
                fullImageUrl = thumb.ifBlank { full },
            )
        }
    }

    private fun httpGetText(endpoint: String): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = conn.responseCode
            require(code in 200..299) { "HTTP $code from image search" }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val USER_AGENT = "ZbirkaRecipeApp/1.3.1 (Android; offline-first recipe library)"
    }
}
