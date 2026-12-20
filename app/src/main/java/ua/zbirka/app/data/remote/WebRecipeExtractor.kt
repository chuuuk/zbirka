package ua.zbirka.app.data.remote

import android.graphics.BitmapFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.data.media.LocalMediaStorage
import ua.zbirka.app.domain.model.DraftId
import ua.zbirka.app.domain.model.IngredientGroup
import ua.zbirka.app.domain.model.RecipeDraft
import ua.zbirka.app.domain.model.SourceType
import ua.zbirka.app.domain.model.Step
import ua.zbirka.app.domain.model.Tag
import ua.zbirka.app.domain.policy.CookingOilEstimationPolicy
import ua.zbirka.app.domain.policy.IngredientGroupingPolicy
import ua.zbirka.app.domain.policy.IngredientParser
import ua.zbirka.app.domain.policy.UkrainianSearchNormalizer
import ua.zbirka.app.domain.policy.UnitTokenNormalizer
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

sealed interface WebExtractionResult {
    data class StructuredDraft(
        val draft: RecipeDraft,
        val sourceTitle: String?,
        val imageUrl: String? = null,
    ) : WebExtractionResult

    data class CaptionPreview(
        val extractedText: String,
        val sourceUrl: String,
        val pageTitle: String?,
        val imageUrl: String? = null,
    ) : WebExtractionResult
}

/**
 * Pure JSON-LD Recipe parser and social caption noise cleaner (JVM unit-testable).
 */
object JsonLdRecipeParser {

    private val json by lazy { Json { ignoreUnknownKeys = true; isLenient = true } }
    private val jsonLdScriptRegex by lazy {
        Regex(
            "<script[^>]*type\\s*=\\s*[\"']application/ld\\+json[\"'][^>]*>(.*?)</script>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val isoDurationRegex by lazy { Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?", RegexOption.IGNORE_CASE) }
    private val firstIntRegex by lazy { Regex("\\d+") }
    private val ogDescRegex by lazy {
        Regex(
            "<meta[^>]+(?:property|name)=[\"'](?:og:description|description)[\"'][^>]+content=[\"'](.*?)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val ogTitleRegex by lazy {
        Regex(
            "<meta[^>]+(?:property|name)=[\"'](?:og:title|title)[\"'][^>]+content=[\"'](.*?)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val ytShortDescRegex by lazy {
        Regex("\"shortDescription\":\"((?:\\\\.|[^\"\\\\])*)\"")
    }
    private val ogImageRegex by lazy {
        Regex(
            "<meta[^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"'][^>]+content=[\"'](.*?)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val ogImageContentFirstRegex by lazy {
        Regex(
            "<meta[^>]+content=[\"'](.*?)[\"'][^>]+(?:property|name)=[\"'](?:og:image|twitter:image)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val linkImageSrcRegex by lazy {
        Regex(
            "<link[^>]+rel=[\"']image_src[\"'][^>]+href=[\"'](.*?)[\"']",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val titleTagRegex by lazy {
        Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    }
    private val htmlTagRegex by lazy { Regex("<[^>]+>") }
    private val stripBoilerplateBlockRegex by lazy {
        Regex(
            "<(script|style|noscript|svg|nav|header|footer|aside|form|iframe)[^>]*>.*?</\\1>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val articleBlockRegex by lazy {
        Regex(
            "<(article|main)[^>]*>(.*?)</\\1>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val bodyBlockRegex by lazy {
        Regex(
            "<body[^>]*>(.*?)</body>",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
        )
    }
    private val blockBreakTagRegex by lazy {
        Regex("</?(?:p|div|li|br|h[1-6]|tr|section|ul|ol)[^>]*>", RegexOption.IGNORE_CASE)
    }
    private val blogNoiseLineRegex by lazy {
        Regex(
            "(?:читайте також|read also|related posts|схожі статті|схожі рецепти|рекомендуємо|підписатис|підпишітьс|newsletter|subscribe|поділитис|share this|залишити коментар|leave a comment|коментар[іів]?|відгук[иів]?|cookie|політика конфіденційності|privacy policy|усі права захищено|all rights reserved|харчова цінність|енергетична цінність|калорійність|друк рецепту|роздрукувати|зберегти рецепт|оцінити рецепт|порада від шефа|лайфхак|автор рецепту|рейтинг рецепту)",
            RegexOption.IGNORE_CASE,
        )
    }
    private val instructionClutterRegex by lazy {
        Regex(
            "^(?:порада|лайфхак|примітка|нотатка|коментар[і]?|смачного|bon app[eé]tit|tip|note|comment[s]?|реклама|читайте також|дивіться також|інгредієнти|приготування|крок\\s*\\d+[:.]?|step\\s*\\d+[:.]?)$",
            RegexOption.IGNORE_CASE,
        )
    }
    // Android ICU-safe forward regex (ZERO lookbehind) matching a unit token followed by the next capitalized ingredient
    private val inlineIngredientBoundaryMatchRegex by lazy {
        Regex(
            "(\\s(?:г|гр|кг|мл|л|шт\\.?|ст\\.?\\s*л\\.?|ч\\.?\\s*л\\.?|скл\\.?|дрібка|дрібки|щіпка|зубч\\.?|пучок|за\\s+смаком|до\\s+смаку|g|kg|ml|l|pcs|tsp|tbsp|cup|cups|oz|lb|to\\s+taste)[.,;]?)\\s+([А-ЯІЇЄҐA-Z])",
            RegexOption.IGNORE_CASE,
        )
    }
    private val videoPosterRegex by lazy {
        Regex("<video[^>]+poster=[\"'](https?://[^\"']+)[\"']", setOf(RegexOption.IGNORE_CASE))
    }
    private val igCleanDisplayUrlRegex by lazy {
        Regex("\"(?:display_url|thumbnail_src)\"\\s*:\\s*\"(https?:\\\\?/\\\\?/[^\"]+)\"", setOf(RegexOption.IGNORE_CASE))
    }

    private fun unescapeJsonUrl(raw: String): String =
        decodeHtmlEntities(raw)
            .replace("\\u0026", "&")
            .replace("\\/", "/")
            .trim()

    fun isPlayOverlayThumbnailUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("lookaside.instagram.com") ||
            lower.contains("play_button") ||
            lower.contains("video_overlay")
    }

    fun extractImageUrlFromHtml(html: String): String? {
        // 1. Prefer clean video poster or Instagram display_url/thumbnail_src (never baked with a play button overlay)
        val cleanPoster = videoPosterRegex.find(html)?.groupValues?.get(1)?.let(::unescapeJsonUrl)
        if (!cleanPoster.isNullOrBlank() && !isPlayOverlayThumbnailUrl(cleanPoster)) {
            return cleanPoster
        }
        val cleanIgDisplay = igCleanDisplayUrlRegex.find(html)?.groupValues?.get(1)?.let(::unescapeJsonUrl)
        if (!cleanIgDisplay.isNullOrBlank() && !isPlayOverlayThumbnailUrl(cleanIgDisplay)) {
            return cleanIgDisplay
        }

        // 2. Fallback to JSON-LD recipe image
        val matches = jsonLdScriptRegex.findAll(html)
        for (match in matches) {
            val element = runCatching { json.parseToJsonElement(match.groupValues[1].trim()) }.getOrNull() ?: continue
            val recipeObj = findRecipeObject(element) ?: continue
            val imgUrl = extractImageUrlFromJsonObject(recipeObj)?.let(::unescapeJsonUrl)
            if (!imgUrl.isNullOrBlank() && !isPlayOverlayThumbnailUrl(imgUrl)) return imgUrl
        }

        // 3. Fallback to og:image / twitter:image only if it is not a play-overlay crawler card
        val metaUrl = ogImageRegex.find(html)?.groupValues?.get(1)
            ?: ogImageContentFirstRegex.find(html)?.groupValues?.get(1)
            ?: linkImageSrcRegex.find(html)?.groupValues?.get(1)
        if (!metaUrl.isNullOrBlank()) {
            val cleaned = unescapeJsonUrl(metaUrl)
            if ((cleaned.startsWith("http://", ignoreCase = true) || cleaned.startsWith("https://", ignoreCase = true)) &&
                !isPlayOverlayThumbnailUrl(cleaned)
            ) {
                return cleaned
            }
        }
        return null
    }

    private fun extractImageUrlFromJsonObject(obj: JsonObject): String? = when (val img = obj["image"]) {
        is JsonPrimitive -> img.contentOrNull
        is JsonArray -> img.firstNotNullOfOrNull { node ->
            when (node) {
                is JsonPrimitive -> node.contentOrNull
                is JsonObject -> node.stringField("url")
                else -> null
            }
        }
        is JsonObject -> img.stringField("url")
        else -> null
    }

    fun extractFromHtml(html: String, sourceUrl: String): RecipeDraft? {
        val matches = jsonLdScriptRegex.findAll(html)
        for (match in matches) {
            val rawJson = match.groupValues[1].trim()
            val element = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: continue
            val recipeObj = findRecipeObject(element) ?: continue
            return mapRecipeJsonObject(recipeObj, sourceUrl)
        }
        return null
    }

    /**
     * Extracts clean main article/recipe body text from a general web/blog HTML document,
     * stripping navigation, headers/footers, scripts, forms, newsletter prompts, and "read also" noise.
     */
    fun extractMainArticleText(html: String): String {
        val withoutBoilerplate = stripBoilerplateBlockRegex.replace(html, "\n")
        val primaryChunk = articleBlockRegex.findAll(withoutBoilerplate)
            .map { it.groupValues[2] }
            .maxByOrNull { it.length }
            ?.takeIf { it.length >= 200 }
            ?: bodyBlockRegex.find(withoutBoilerplate)?.groupValues?.get(1)
            ?: withoutBoilerplate

        val withBreaks = blockBreakTagRegex.replace(primaryChunk, "\n")
        val plain = decodeHtmlEntities(htmlTagRegex.replace(withBreaks, " "))
        val lines = plain.lineSequence()
            .map { it.replace(Regex("[ \\t]+"), " ").trim() }
            .filter { line ->
                line.length >= 3 &&
                    !blogNoiseLineRegex.containsMatchIn(line)
            }
            .distinct()
            .toList()
        return lines.joinToString("\n").take(12_000).trim()
    }

    fun extractPageCaptionPreview(html: String, sourceUrl: String): WebExtractionResult.CaptionPreview {
        val rawTitle = ogTitleRegex.find(html)?.groupValues?.get(1)
            ?: titleTagRegex.find(html)?.groupValues?.get(1)
        val pageTitle = rawTitle
            ?.let(::decodeHtmlEntities)
            ?.replace(Regex("\\s*[-|–—]\\s*(YouTube|Instagram|TikTok|Facebook)\\s*$", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

        val ytDescription = ytShortDescRegex.find(html)?.groupValues?.get(1)?.let { raw ->
            raw.replace("\\n", "\n")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
                .trim()
        }?.takeIf { it.length > 20 }

        val ogDesc = ogDescRegex.find(html)?.groupValues?.get(1)?.let(::decodeHtmlEntities)?.trim()
        val isSocialHost = sourceUrl.contains("instagram.com", ignoreCase = true) ||
            sourceUrl.contains("youtube.com", ignoreCase = true) ||
            sourceUrl.contains("youtu.be", ignoreCase = true) ||
            sourceUrl.contains("tiktok.com", ignoreCase = true)

        val articleText = if (!isSocialHost) extractMainArticleText(html) else ""

        val rawBody = when {
            !ytDescription.isNullOrBlank() -> ytDescription
            !isSocialHost && articleText.length > (ogDesc?.length ?: 0) -> articleText
            !ogDesc.isNullOrBlank() -> ogDesc
            articleText.isNotBlank() -> articleText
            else -> htmlTagRegex.replace(html, "\n").let(::decodeHtmlEntities)
        }
        val cleanedBody = SocialCaptionExtractor.cleanCaptionNoise(rawBody)
        val combinedText = if (!pageTitle.isNullOrBlank() && !cleanedBody.contains(pageTitle, ignoreCase = true)) {
            "$pageTitle\n\n$cleanedBody".trim()
        } else {
            cleanedBody.ifBlank { pageTitle.orEmpty() }
        }
        return WebExtractionResult.CaptionPreview(
            extractedText = combinedText,
            sourceUrl = sourceUrl,
            pageTitle = pageTitle,
            imageUrl = extractImageUrlFromHtml(html),
        )
    }

    internal fun parseIsoDurationMinutes(iso: String?): Int? {
        if (iso.isNullOrBlank()) return null
        val match = isoDurationRegex.find(iso.trim()) ?: return null
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val mins = match.groupValues[2].toIntOrNull() ?: 0
        val total = hours * 60 + mins
        return total.takeIf { it > 0 }
    }

    private fun findRecipeObject(element: JsonElement): JsonObject? = when (element) {
        is JsonObject -> {
            if (isRecipeType(element["@type"])) {
                element
            } else {
                element["@graph"]?.let { findRecipeObject(it) }
            }
        }
        is JsonArray -> element.firstNotNullOfOrNull { findRecipeObject(it) }
        else -> null
    }

    private fun isRecipeType(typeElement: JsonElement?): Boolean = when (typeElement) {
        is JsonPrimitive -> typeElement.contentOrNull.equals("Recipe", ignoreCase = true)
        is JsonArray -> typeElement.any { (it as? JsonPrimitive)?.contentOrNull.equals("Recipe", ignoreCase = true) }
        else -> false
    }

    private fun mapRecipeJsonObject(obj: JsonObject, sourceUrl: String): RecipeDraft {
        val title = obj.stringField("name").orEmpty().let(::decodeHtmlEntities).trim()
        val description = obj.stringField("description").orEmpty().let(::decodeHtmlEntities).trim()
        val prepMin = parseIsoDurationMinutes(obj.stringField("prepTime"))
        val cookMin = parseIsoDurationMinutes(obj.stringField("cookTime"))
            ?: parseIsoDurationMinutes(obj.stringField("totalTime"))
        val servings = obj.stringField("recipeYield")?.let { firstIntRegex.find(it)?.value?.toIntOrNull() }

        val rawIngredients = obj.stringListField("recipeIngredient")
        val expandedRawIngredients = rawIngredients
            .flatMap { splitContinuousIngredientBlock(decodeHtmlEntities(it)) }
            .distinctBy { UkrainianSearchNormalizer.normalize(it) }
        val parsedIngredients = expandedRawIngredients
            .mapIndexed { idx, raw ->
                UnitTokenNormalizer.sanitizeIngredient(
                    IngredientParser.parse(raw, id = "jsonld_ing_$idx"),
                )
            }

        val steps = extractInstructions(obj["recipeInstructions"])
        val keywords = obj.stringField("keywords")
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
            .take(5)
            .map { kw ->
                Tag(
                    id = "tag_${UkrainianSearchNormalizer.normalize(kw)}",
                    name = kw,
                    normalizedName = UkrainianSearchNormalizer.normalize(kw),
                )
            }

        return CookingOilEstimationPolicy.applyToDraft(
            RecipeDraft(
                id = DraftId(UUID.randomUUID().toString()),
                title = title,
                description = description,
                prepTimeMinutes = prepMin,
                cookTimeMinutes = cookMin,
                servings = servings ?: 2,
                sourceType = SourceType.LINK,
                sourceUrl = sourceUrl,
                ingredientGroups = if (parsedIngredients.isNotEmpty()) {
                    IngredientGroupingPolicy.organizeGroups(
                        listOf(IngredientGroup(title = null, ingredients = parsedIngredients)),
                    )
                } else {
                    emptyList()
                },
                steps = steps,
                tags = keywords,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * Splits a single continuous ingredient text block (newlines, bullets, semicolons,
     * or inline quantity-unit boundaries like "Борошно 200 г Яйця 2 шт. Молоко 300 мл")
     * into individual clean ingredient entries.
     */
    fun splitContinuousIngredientBlock(rawBlock: String): List<String> {
        val cleaned = rawBlock.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty()) return emptyList()

        // First split on explicit line breaks, bullets, or semicolons
        val initialChunks = cleaned
            .split(Regex("[\\n;•●▪]+"))
            .map { it.trim().trimStart('-', '–', '—', '*', '·', ' ') }
            .filter { it.isNotBlank() }

        return initialChunks.flatMap { chunk ->
            // If a chunk is long and contains multiple inline "Name <qty> <unit> NextName..." entries, split safely
            if (chunk.length > 42 && inlineIngredientBoundaryMatchRegex.containsMatchIn(chunk)) {
                val separated = inlineIngredientBoundaryMatchRegex.replace(chunk) { m ->
                    "${m.groupValues[1]}\n${m.groupValues[2]}"
                }
                separated.split('\n')
                    .map { it.trim().trimEnd(',', ';', '.') }
                    .filter { it.length >= 2 }
            } else {
                listOf(chunk)
            }
        }
    }

    private fun isClutterInstruction(text: String): Boolean {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        if (clean.length < 10) return true
        val words = clean.split(Regex("\\s+")).filter { it.any { ch -> ch.isLetter() } }
        if (words.size < 2 || (words.size == 2 && clean.length < 14)) return true
        if (instructionClutterRegex.matches(clean)) return true
        if (blogNoiseLineRegex.containsMatchIn(clean)) return true
        return false
    }

    private fun extractInstructions(element: JsonElement?): List<Step> {
        val result = mutableListOf<Step>()
        val seenNormalized = mutableSetOf<String>()

        fun addIfValid(rawText: String?, rawTitle: String? = null) {
            val text = rawText?.let(::decodeHtmlEntities)
                ?.let { htmlTagRegex.replace(it, " ") }
                ?.replace(Regex("\\s+"), " ")
                ?.trim()
                .orEmpty()
            if (text.isEmpty() || isClutterInstruction(text)) return
            val norm = UkrainianSearchNormalizer.normalize(text)
            if (norm.isEmpty() || !seenNormalized.add(norm)) return
            val cleanTitle = rawTitle?.let(::decodeHtmlEntities)?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals(text, ignoreCase = true) && !instructionClutterRegex.matches(it) }
            result += Step(
                order = result.size + 1,
                title = cleanTitle,
                instruction = text,
            )
        }

        fun collect(node: JsonElement?) {
            when (node) {
                is JsonPrimitive -> {
                    val raw = node.contentOrNull?.trim().orEmpty()
                    if (raw.contains('\n')) {
                        raw.lineSequence().forEach { addIfValid(it) }
                    } else {
                        addIfValid(raw)
                    }
                }
                is JsonArray -> node.forEach(::collect)
                is JsonObject -> {
                    val text = node.stringField("text")
                    val title = node.stringField("name")
                    if (!text.isNullOrBlank()) {
                        addIfValid(text, title)
                    } else {
                        collect(node["itemListElement"])
                    }
                }
                null -> Unit
            }
        }
        collect(element)
        return result
    }

    private fun JsonObject.stringField(key: String): String? = when (val v = this[key]) {
        is JsonPrimitive -> v.contentOrNull
        is JsonArray -> (v.firstOrNull() as? JsonPrimitive)?.contentOrNull
        else -> null
    }

    private fun JsonObject.stringListField(key: String): List<String> = when (val v = this[key]) {
        is JsonArray -> v.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
        is JsonPrimitive -> listOfNotNull(v.contentOrNull)
        else -> emptyList()
    }

    private val decimalEntityRegex = Regex("&#(\\d+);")
    private val hexEntityRegex = Regex("&#x([0-9a-fA-F]+);")

    private fun decodeHtmlEntities(input: String): String {
        val named = input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
            .replace("&ndash;", "–")
            .replace("&mdash;", "—")
            .replace("&hellip;", "…")
            .replace("&lsquo;", "‘")
            .replace("&rsquo;", "’")
            .replace("&ldquo;", "“")
            .replace("&rdquo;", "”")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
        val afterDecimal = decimalEntityRegex.replace(named) { m ->
            m.groupValues[1].toIntOrNull()?.takeIf { it in 1..0x10FFFF }?.toChar()?.toString() ?: m.value
        }
        return hexEntityRegex.replace(afterDecimal) { m ->
            m.groupValues[1].toIntOrNull(16)?.takeIf { it in 1..0x10FFFF }?.toChar()?.toString() ?: m.value
        }
    }
}

/**
 * Social & WebView caption extractor helpers:
 * - JS script that auto-clicks "ще" / "more" / "більше" before reading post/Reel caption text.
 * - Noise filter stripping login/navigation chrome lines.
 */
object SocialCaptionExtractor {

    /**
     * JavaScript injected into an in-app WebView for Instagram/social pages to expand collapsed
     * captions ("ще" / "more" / "більше") and extract the primary post text cleanly.
     */
    const val SOCIAL_EXPAND_AND_EXTRACT_JS = """
        (function() {
            var expandLabels = ['ще', 'більше', 'more', 'see more', 'show more', 'показать ещё'];
            var clickable = document.querySelectorAll('button, span, div[role="button"], a');
            for (var i = 0; i < clickable.length; i++) {
                var txt = (clickable[i].innerText || '').trim().toLowerCase();
                if (expandLabels.indexOf(txt) !== -1) {
                    try { clickable[i].click(); } catch (e) {}
                }
            }
            var selectors = [
                'article h1',
                'article ul li:first-child span',
                '[data-testid="post-comment-root"]',
                'meta[property="og:description"]'
            ];
            for (var s = 0; s < selectors.length; s++) {
                var el = document.querySelector(selectors[s]);
                if (el) {
                    var val = el.tagName === 'META' ? el.getAttribute('content') : el.innerText;
                    if (val && val.trim().length > 25) return val.trim();
                }
            }
            return (document.body && document.body.innerText) ? document.body.innerText.slice(0, 6000) : '';
        })();
    """

    private val noisePatterns = listOf(
        "log in",
        "sign up",
        "forgot password",
        "continue with facebook",
        "create new account",
        "увійти",
        "зареєструватися",
        "забули пароль",
        "privacy policy",
        "terms of service",
        "cookie",
        "meta ©",
        "поділіться цим чудовим рецептом",
        "поділіться цим рецептом",
        "share this video",
        "enjoy the videos and music you love",
        "watch on youtube",
        "підписуйтесь на канал",
        "підпишіться на канал",
        "ставте лайк",
    )

    private val trailingHashtagBlockRegex = Regex("""(?m)(?:^|\s)(?:#[\p{L}\p{Nd}_]+(?:\s+|$)){2,}""")
    private val inlineUrlRegex = Regex("""https?://\S+|(?:linktr\.ee|t\.me|bit\.ly)/\S+""", RegexOption.IGNORE_CASE)
    private val repeatedEmojiRegex = Regex("""([\uD83C-\uDBFF\uDC00-\uDFFF\u2600-\u27BF\uFE0F])\1{2,}""")

    fun cleanCaptionNoise(rawText: String): String {
        val stripped = rawText
            .replace(trailingHashtagBlockRegex, " ")
            .replace(inlineUrlRegex, " ")
            .replace(repeatedEmojiRegex, "$1")
        return stripped
            .lineSequence()
            .map { line ->
                // Also drop lines that are purely hashtags or decorative dividers
                line.trim()
            }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("#") &&
                    noisePatterns.none { noise -> line.lowercase().contains(noise) }
            }
            .distinct()
            .joinToString("\n")
            .take(5000)
    }
}

/**
 * Pure Kotlin URL sanitization, source detection, and restricted/auth-wall detection
 * for link/video import diagnostics (JVM unit-testable).
 */
object LinkImportDiagnostics {

    private val authWallOnlyMarkers = listOf(
        "instagram",
        "log in",
        "sign in",
        "create an account",
        "page isn't available",
        "sorry, this page isn't available",
        "увійти",
    )

    fun detectSourceKind(rawUrl: String): String {
        val lower = rawUrl.trim().lowercase()
        return when {
            lower.contains("instagram.com/reel") || lower.contains("instagram.com/reels") -> "Instagram Reel"
            lower.contains("instagram.com") -> "Instagram Post"
            lower.contains("youtube.com") || lower.contains("youtu.be") -> "YouTube"
            lower.contains("tiktok.com") -> "TikTok"
            else -> "Web Page"
        }
    }

    fun sanitizeUrlForLog(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        val parsed = runCatching { URL(trimmed) }.getOrNull() ?: return trimmed.take(120)
        val path = parsed.path?.take(80).orEmpty()
        return "${parsed.protocol}://${parsed.host}$path"
    }

    fun isRestrictedOrEmptyExtraction(extractedText: String, sourceUrl: String): Boolean {
        val clean = extractedText.trim()
        if (clean.isEmpty() || clean.equals(sourceUrl.trim(), ignoreCase = true)) return true
        if (clean.length < 30) {
            val lower = clean.lowercase()
            if (authWallOnlyMarkers.any { lower.contains(it) } || clean.length < 18) return true
        }
        val lines = clean.lineSequence().map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toList()
        if (lines.isNotEmpty() && lines.all { line -> authWallOnlyMarkers.any { marker -> line == marker || line.startsWith("$marker ") } }) {
            return true
        }
        return false
    }
}

/**
 * Fetches web pages on device and extracts structured JSON-LD recipes or cleaned caption previews.
 */
class WebRecipeExtractor : RemoteExtractor {

    suspend fun fetchAndExtract(url: String): Result<WebExtractionResult> = withContext(Dispatchers.IO) {
        val sourceKind = LinkImportDiagnostics.detectSourceKind(url)
        val safeUrl = LinkImportDiagnostics.sanitizeUrlForLog(url)
        AppEventLogger.log("LINK", "Start $sourceKind import: $safeUrl")

        runCatching {
            val connection = (URL(url.trim()).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 12_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) Zbirka/1.0")
                setRequestProperty("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8,en;q=0.7")
            }

            val html = try {
                val code = connection.responseCode
                AppEventLogger.log("LINK", "$sourceKind HTTP $code ($safeUrl)")
                require(code in 200..299) { "HTTP $code while loading page." }
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }

            val imageUrl = JsonLdRecipeParser.extractImageUrlFromHtml(html)
            val structured = JsonLdRecipeParser.extractFromHtml(html, url)
            if (structured != null && structured.title.isNotBlank() &&
                (structured.ingredientGroups.isNotEmpty() || structured.steps.isNotEmpty())
            ) {
                val ingCount = structured.ingredientGroups.sumOf { it.ingredients.size }
                AppEventLogger.log(
                    "LINK",
                    "Parsed JSON-LD '${structured.title}' ($ingCount ingredients, ${structured.steps.size} steps, image=${imageUrl != null})",
                )
                WebExtractionResult.StructuredDraft(structured, structured.title, imageUrl = imageUrl)
            } else {
                var preview = JsonLdRecipeParser.extractPageCaptionPreview(html, url)
                var restricted = LinkImportDiagnostics.isRestrictedOrEmptyExtraction(preview.extractedText, url)

                // Instagram Reel/Post fallback cascade: try /embed/captioned/ when primary page hits login wall
                if (restricted && url.contains("instagram.com", ignoreCase = true)) {
                    val igMatch = Regex("instagram\\.com/(reel|p|tv)/([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE).find(url)
                    if (igMatch != null) {
                        val kind = igMatch.groupValues[1].lowercase()
                        val code = igMatch.groupValues[2]
                        val embedUrl = "https://www.instagram.com/$kind/$code/embed/captioned/"
                        AppEventLogger.log("LINK", "Instagram login wall detected; trying embed fallback: $embedUrl")
                        val embedHtml = runCatching {
                            val embedConn = (URL(embedUrl).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 8_000
                                readTimeout = 10_000
                                instanceFollowRedirects = true
                                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36")
                                setRequestProperty("Accept-Language", "uk-UA,uk;q=0.9,en-US;q=0.8")
                            }
                            try {
                                if (embedConn.responseCode in 200..299) {
                                    embedConn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                                } else null
                            } finally {
                                embedConn.disconnect()
                            }
                        }.getOrNull()
                        if (!embedHtml.isNullOrBlank()) {
                            val embedPreview = JsonLdRecipeParser.extractPageCaptionPreview(embedHtml, url)
                            val embedRestricted = LinkImportDiagnostics.isRestrictedOrEmptyExtraction(embedPreview.extractedText, url)
                            if (!embedRestricted && embedPreview.extractedText.length > preview.extractedText.length) {
                                preview = embedPreview
                                restricted = false
                            }
                        }
                    }
                    if (!restricted && preview.extractedText.isNotBlank()) {
                        AppEventLogger.log("LINK", "Instagram caption extracted: ${preview.extractedText.length} chars")
                    } else {
                        AppEventLogger.log("LINK", "Empty caption / login wall detected for Instagram URL")
                        throw IllegalStateException(
                            "Instagram обмежив доступ до тексту цього відео. Імпортуй рецепт через скріншот або встав скопійований текст.",
                        )
                    }
                } else {
                    AppEventLogger.log(
                        "LINK",
                        "$sourceKind caption preview (${preview.extractedText.length} chars, image=${preview.imageUrl != null}, restricted=$restricted)",
                    )
                }
                preview
            }
        }.onFailure { err ->
            AppEventLogger.logException("LINK", "$sourceKind fetch failed ($safeUrl)", err)
        }
    }

    /**
     * Downloads a remote dish image URL (from JSON-LD, og:image, Instagram, or video page)
     * and stores it locally through LocalMediaStorage (<= 1600px long edge).
     */
    suspend fun downloadCoverImage(
        imageUrl: String?,
        mediaStorage: LocalMediaStorage,
    ): String? = withContext(Dispatchers.IO) {
        val cleanUrl = imageUrl?.trim().orEmpty()
        if (!cleanUrl.startsWith("http://", ignoreCase = true) && !cleanUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext null
        }
        runCatching {
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 15) Zbirka/1.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching null
                val bitmap = conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                    ?: return@runCatching null
                try {
                    mediaStorage.processAndSaveBitmap(sourceBitmap = bitmap, cropBox = null)
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /**
     * Searches the web (Wikipedia / Wikimedia Commons) for a dish photo matching [recipeTitle]
     * and caches it locally through [mediaStorage]. Returns null if offline or no suitable raster photo is found.
     */
    suspend fun fetchFallbackCoverImage(
        recipeTitle: String,
        languageTag: String,
        mediaStorage: LocalMediaStorage,
    ): String? = withContext(Dispatchers.IO) {
        val cleanTitle = recipeTitle.trim()
        if (cleanTitle.length < 2) return@withContext null

        val encoded = URLEncoder.encode(cleanTitle, "UTF-8")
        val prefersUk = languageTag.lowercase().startsWith("uk") || cleanTitle.any { it in '\u0400'..'\u04FF' }
        val hosts = if (prefersUk) listOf("uk.wikipedia.org", "en.wikipedia.org") else listOf("en.wikipedia.org", "uk.wikipedia.org")

        for (host in hosts) {
            val apiUrl = "https://$host/w/api.php?action=query&format=json&generator=search" +
                "&gsrsearch=$encoded&gsrlimit=5&prop=pageimages&piprop=thumbnail&pithumbsize=1200"
            val body = fetchJsonText(apiUrl) ?: continue
            val imageUrl = DishImageSearchParser.extractMatchingDishImageUrl(body, cleanTitle)
            if (imageUrl != null) {
                val saved = downloadCoverImage(imageUrl, mediaStorage)
                if (saved != null) return@withContext saved
            }
        }

        // Fallback to Wikimedia Commons file search with strict dish-title relevance matching
        val commonsQuery = URLEncoder.encode("$cleanTitle food", "UTF-8")
        val commonsUrl = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search" +
            "&gsrnamespace=6&gsrsearch=$commonsQuery&gsrlimit=6&prop=imageinfo&iiprop=url&iiurlwidth=1200"
        val commonsBody = fetchJsonText(commonsUrl) ?: return@withContext null
        val commonsImg = DishImageSearchParser.extractMatchingDishImageUrl(commonsBody, cleanTitle) ?: return@withContext null
        downloadCoverImage(commonsImg, mediaStorage)
    }

    private fun fetchJsonText(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "ZbirkaRecipeApp/1.0 (https://zbirka.app)")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

/**
 * Pure JSON parser for Wikipedia / Wikimedia Commons dish cover image search responses (JVM unit-testable).
 */
object DishImageSearchParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val rasterExtensions = listOf(".jpg", ".jpeg", ".png", ".webp")
    private val stopWords = setOf(
        "на", "з", "із", "зі", "та", "і", "й", "у", "в", "до", "для", "під", "по", "від", "за",
        "with", "and", "on", "in", "of", "the", "a", "an", "for", "style", "recipe", "рецепт",
    )
    private val conflictingDishPairs = listOf(
        setOf("пашот", "poached") to setOf("яєчн", "омлет", "scrambled", "omelette", "omelet", "fried", "глазун"),
        setOf("омлет", "omelette", "omelet") to setOf("пашот", "poached"),
        setOf("борщ", "borscht") to setOf("суші", "sushi", "паста", "pasta", "піца", "pizza"),
        setOf("сирник", "syrnyky") to setOf("млинц", "pancake", "crepe", "вареник", "dumpling"),
    )

    fun extractFirstRasterImageUrl(rawJson: String): String? {
        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        val query = root["query"] as? JsonObject ?: return null
        val pages = query["pages"] as? JsonObject ?: return null

        for ((_, pageElement) in pages) {
            val page = pageElement as? JsonObject ?: continue
            val url = extractUrlFromPage(page)
            if (isValidRasterPhotoUrl(url)) return url
        }
        return null
    }

    /**
     * Extracts a raster dish photo ONLY when the candidate Wikipedia page title or Commons filename
     * genuinely matches the recipe title and has no conflicting dish preparation terms.
     * Returns null when no strong match exists so the UI falls back to the neutral placeholder.
     */
    fun extractMatchingDishImageUrl(rawJson: String, recipeTitle: String): String? {
        val queryTokens = tokenizeSignificant(recipeTitle)
        if (queryTokens.isEmpty()) return null

        val root = runCatching { json.parseToJsonElement(rawJson) as? JsonObject }.getOrNull() ?: return null
        val query = root["query"] as? JsonObject ?: return null
        val pages = query["pages"] as? JsonObject ?: return null

        for ((_, pageElement) in pages) {
            val page = pageElement as? JsonObject ?: continue
            val url = extractUrlFromPage(page) ?: continue
            if (!isValidRasterPhotoUrl(url)) continue
            val pageTitle = (page["title"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            if (isCandidateRelevantToDish(recipeTitle, pageTitle, url)) {
                return url
            }
        }
        return null
    }

    internal fun isCandidateRelevantToDish(
        recipeTitle: String,
        candidateTitle: String,
        candidateUrl: String,
    ): Boolean {
        val normRecipe = UkrainianSearchNormalizer.normalize(recipeTitle)
        val normCandidate = UkrainianSearchNormalizer.normalize("$candidateTitle $candidateUrl")

        // Reject conflicting dish styles (e.g. scrambled eggs for poached egg)
        for ((wantedGroup, forbiddenGroup) in conflictingDishPairs) {
            val recipeWants = wantedGroup.any { normRecipe.contains(it) }
            if (recipeWants && forbiddenGroup.any { normCandidate.contains(it) }) {
                return false
            }
        }

        val queryTokens = tokenizeSignificant(recipeTitle)
        if (queryTokens.isEmpty()) return false

        // Primary dish tokens (first 2 significant words, e.g. ["яйце", "пашот"] or ["український", "борщ"])
        val primaryTokens = queryTokens.take(2)
        val primaryMatches = primaryTokens.count { token ->
            val stem = token.take(4.coerceAtMost(token.length))
            normCandidate.contains(stem)
        }
        return if (primaryTokens.size >= 2) {
            primaryMatches == primaryTokens.size
        } else {
            primaryMatches >= 1
        }
    }

    private fun tokenizeSignificant(text: String): List<String> =
        UkrainianSearchNormalizer.normalize(text)
            .split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 3 && it !in stopWords }

    private fun extractUrlFromPage(page: JsonObject): String? {
        val thumbSource = (page["thumbnail"] as? JsonObject)
            ?.get("source")
            ?.let { (it as? JsonPrimitive)?.contentOrNull }
        if (!thumbSource.isNullOrBlank()) return thumbSource

        val imageInfo = (page["imageinfo"] as? JsonArray)?.firstOrNull() as? JsonObject
        return (imageInfo?.get("thumburl") as? JsonPrimitive)?.contentOrNull
            ?: (imageInfo?.get("url") as? JsonPrimitive)?.contentOrNull
    }

    internal fun isValidRasterPhotoUrl(url: String?): Boolean {
        val clean = url?.trim()?.lowercase() ?: return false
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) return false
        if (clean.contains(".svg") || clean.contains("flag_of") || clean.contains("map_of")) return false
        return rasterExtensions.any { clean.contains(it) }
    }
}
