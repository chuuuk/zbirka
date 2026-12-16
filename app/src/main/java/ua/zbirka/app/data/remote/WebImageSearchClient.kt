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

            val cascadeQueries = buildCascadeQueries(cleanQuery)
            val collected = linkedMapOf<String, WebImageCandidate>()

            for (q in cascadeQueries) {
                if (collected.size >= 12) break
                val ov = runCatching { searchOpenverse(q) }.getOrDefault(emptyList())
                ov.forEach { collected.putIfAbsent(it.thumbnailUrl, it) }
                if (collected.size < 6) {
                    val wm = runCatching { searchWikimediaCommons(q) }.getOrDefault(emptyList())
                    wm.forEach { collected.putIfAbsent(it.thumbnailUrl, it) }
                }
                if (collected.size >= 6 && q == cascadeQueries.first()) {
                    break
                }
            }

            val combined = collected.values.take(18)
            AppEventLogger.log("COVER_SEARCH", "Found ${combined.size} photos for '$cleanQuery' (cascade=${cascadeQueries.joinToString(" -> ")})")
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
            connectTimeout = 3_500
            readTimeout = 4_500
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
        const val USER_AGENT = "ZbirkaRecipeApp/1.3.2 (Android; offline-first recipe library)"

        private val noiseWords = setOf(
            "домашня", "домашній", "домашнє", "домашні", "смачний", "смачна", "смачне",
            "простий", "проста", "просте", "швидкий", "швидка", "швидке", "класичний",
            "класична", "класичне", "рецепт", "на", "з", "із", "в", "у", "по", "від",
            "для", "та", "і", "окропі", "воді", "молоці", "духовці", "сковорідці",
            "homemade", "easy", "quick", "classic", "best", "recipe", "with", "in", "on",
        )

        private val culinaryTranslations = mapOf(
            "піта" to "pita bread",
            "борщ" to "borscht soup",
            "сирники" to "syrnyky pancakes",
            "вареники" to "varenyky dumplings",
            "пельмені" to "dumplings",
            "млинці" to "crepes pancakes",
            "оладки" to "pancakes",
            "олів'є" to "olivier salad",
            "олівє" to "olivier salad",
            "паста" to "pasta dish",
            "піца" to "pizza",
            "салат" to "fresh salad",
            "суп" to "soup bowl",
            "торт" to "cake slice",
            "тірамісу" to "tiramisu dessert",
            "різотто" to "risotto",
            "котлети" to "meat cutlets",
            "курка" to "roast chicken",
            "курячі" to "crispy chicken",
            "тендери" to "chicken tenders",
            "шашлик" to "shashlik grill",
            "деруни" to "potato pancakes",
            "голубці" to "stuffed cabbage rolls",
            "плов" to "pilaf rice",
            "шакшука" to "shakshuka",
            "чизкейк" to "cheesecake",
            "чізкейк" to "cheesecake",
            "брауні" to "chocolate brownie",
            "круасан" to "croissant",
            "омлет" to "omelette",
            "лазанья" to "lasagna",
            "рамен" to "ramen noodles",
            "суші" to "sushi",
            "бургер" to "burger",
            "стейк" to "steak",
            "хліб" to "artisan bread",
            "пиріг" to "pie",
            "печиво" to "cookies",
            "вафлі" to "waffles",
            "вафл" to "waffles",
            "піци" to "pizza dough",
            "тісто" to "pastry dough",
            "булочк" to "brioche buns",
            "картопл" to "roasted potatoes",
            "пюре" to "mashed potatoes",
            "свинин" to "roast pork",
            "яловичин" to "beef steak",
            "лосос" to "baked salmon",
            "риб" to "baked fish",
            "кревет" to "garlic shrimp",
            "мафін" to "muffins",
            "кекс" to "pound cake",
            "панкейк" to "pancakes",
            "медовик" to "honey cake",
            "наполеон" to "napoleon cake",
            "шоколад" to "chocolate dessert",
            "каш" to "oatmeal porridge",
            "яєчн" to "fried eggs",
            "бутерброд" to "bruschetta sandwich",
            "брускет" to "bruschetta",
        )

        private val phraseTranslations = listOf(
            Pair(listOf("тіст", "піц"), "pizza dough"),
            Pair(listOf("тіст", "вафл"), "waffles"),
            Pair(listOf("тіст", "млинц"), "crepes pancakes"),
            Pair(listOf("тіст", "вареник"), "dumplings dough"),
            Pair(listOf("тіст", "пиріг"), "pie dough"),
            Pair(listOf("куряч", "філе"), "chicken breast"),
            Pair(listOf("м'яс", "француз"), "baked pork cheese"),
            Pair(listOf("грецьк", "салат"), "greek salad"),
            Pair(listOf("цезар"), "caesar salad"),
        )

        fun buildCascadeQueries(rawQuery: String): List<String> {
            val clean = rawQuery.trim()
            if (clean.isEmpty()) return emptyList()
            val lower = clean.lowercase()
            val tokens = lower
                .split(Regex("[^\\p{L}\\p{Nd}'’]+"))
                .filter { it.length >= 2 }
            val meaningful = tokens.filterNot { it in noiseWords }
            val coreWord = meaningful.firstOrNull() ?: tokens.firstOrNull()
            val phraseMatch = phraseTranslations.firstOrNull { (keys, _) ->
                keys.all { k -> lower.contains(k) }
            }?.second
            val translated = phraseMatch ?: meaningful.firstNotNullOfOrNull { tok ->
                culinaryTranslations[tok] ?: culinaryTranslations.entries.firstOrNull { (k, _) ->
                    tok.startsWith(k) || k.startsWith(tok)
                }?.value
            }
            return buildList {
                add(clean)
                if (translated != null) add(translated)
                if (meaningful.size >= 2) add(meaningful.take(2).joinToString(" "))
                if (coreWord != null && !coreWord.equals(clean, ignoreCase = true)) add(coreWord)
            }.distinctBy { it.lowercase() }
        }

        fun buildSuggestionChips(rawTitle: String): List<String> {
            return buildCascadeQueries(rawTitle).take(4)
        }
    }
}
