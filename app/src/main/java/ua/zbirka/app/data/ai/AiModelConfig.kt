package ua.zbirka.app.data.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.SocketTimeoutException

data class GeminiAttempt(
    val modelName: String,
    val delayBeforeMs: Long,
    val isFallbackModel: Boolean,
)

@Serializable
data class AiConfigBundle(
    val primaryModel: String = AiModelConfig.DEFAULT_GEMINI_MODEL,
    val fallbackModels: List<String> = listOf(
        AiModelConfig.FALLBACK_GEMINI_MODEL_1,
        AiModelConfig.FALLBACK_GEMINI_MODEL_2,
    ),
    val apiKeys: List<String> = emptyList(),
)

/**
 * Central AI model configuration, error-aware fallback chain (`primary -> fallback1 -> fallback2`),
 * session-cached working model, and JSON config import/export codec.
 * Strictly defaults to Flash-class models and guards against legacy model strings.
 */
object AiModelConfig {
    const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val FALLBACK_GEMINI_MODEL_1 = "gemini-3.5-flash"
    const val FALLBACK_GEMINI_MODEL_2 = "gemini-3.0-flash"
    const val FALLBACK_GEMINI_MODEL = FALLBACK_GEMINI_MODEL_1

    private val disallowedLegacyPrefixes = listOf(
        "gemini-2.5-",
        "gemini-1.5-",
    )

    private val retryableStatusCodes = setOf(429, 502, 503, 504)
    private val modelUnavailableStatusCodes = setOf(400, 404)

    private val configJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Volatile
    private var sessionWorkingModel: String? = null

    @Volatile
    private var customFallbackModels: List<String> = listOf(
        FALLBACK_GEMINI_MODEL_1,
        FALLBACK_GEMINI_MODEL_2,
    )

    fun getSessionWorkingModel(): String? = sessionWorkingModel

    fun cacheWorkingModel(modelName: String) {
        val clean = sanitizeModelName(modelName)
        sessionWorkingModel = clean
    }

    fun clearSessionWorkingModel() {
        sessionWorkingModel = null
    }

    fun getFallbackModels(): List<String> = customFallbackModels

    fun setFallbackModels(models: List<String>) {
        val cleaned = models
            .map { sanitizeModelName(it) }
            .filter { it.isNotBlank() }
            .distinct()
        customFallbackModels = if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            listOf(FALLBACK_GEMINI_MODEL_1, FALLBACK_GEMINI_MODEL_2)
        }
        clearSessionWorkingModel()
    }

    fun sanitizeModelName(candidate: String?): String {
        val trimmed = candidate?.trim().orEmpty()
        if (trimmed.isEmpty()) return DEFAULT_GEMINI_MODEL
        val lower = trimmed.lowercase()
        if (disallowedLegacyPrefixes.any { lower.startsWith(it) }) {
            return DEFAULT_GEMINI_MODEL
        }
        return trimmed
    }

    fun resolveFallbackModel(primaryModel: String): String {
        val safePrimary = sanitizeModelName(primaryModel)
        return customFallbackModels.firstOrNull { !it.equals(safePrimary, ignoreCase = true) }
            ?: if (safePrimary.equals(FALLBACK_GEMINI_MODEL_1, ignoreCase = true)) {
                DEFAULT_GEMINI_MODEL
            } else {
                FALLBACK_GEMINI_MODEL_1
            }
    }

    /**
     * Builds the ordered model fallback chain (`sessionCached -> primary -> fallback1 -> fallback2`).
     */
    fun buildModelChain(
        primaryModel: String,
        fallbacks: List<String> = customFallbackModels,
    ): List<String> {
        val safePrimary = sanitizeModelName(primaryModel)
        val cached = sessionWorkingModel
        return buildList {
            if (!cached.isNullOrBlank()) add(cached)
            add(safePrimary)
            fallbacks.map { sanitizeModelName(it) }.forEach { add(it) }
            add(FALLBACK_GEMINI_MODEL_1)
            add(FALLBACK_GEMINI_MODEL_2)
            add(DEFAULT_GEMINI_MODEL)
        }.distinct()
    }

    /**
     * Builds a resilient attempt plan for backwards compatibility and unit tests:
     * 3 tries on the primary model with exponential backoff followed by fallback models.
     */
    fun buildAttemptPlan(primaryModel: String): List<GeminiAttempt> {
        val safePrimary = sanitizeModelName(primaryModel)
        val fallback = resolveFallbackModel(safePrimary)
        return listOf(
            GeminiAttempt(modelName = safePrimary, delayBeforeMs = 0L, isFallbackModel = false),
            GeminiAttempt(modelName = safePrimary, delayBeforeMs = 1_000L, isFallbackModel = false),
            GeminiAttempt(modelName = safePrimary, delayBeforeMs = 2_200L, isFallbackModel = false),
            GeminiAttempt(modelName = fallback, delayBeforeMs = 1_200L, isFallbackModel = true),
        )
    }

    fun isRetryableError(throwable: Throwable): Boolean = when (throwable) {
        is SocketTimeoutException -> true
        is GeminiHttpException -> throwable.statusCode in retryableStatusCodes
        else -> false
    }

    fun isModelUnavailableError(throwable: Throwable): Boolean = when (throwable) {
        is GeminiHttpException -> throwable.statusCode in modelUnavailableStatusCodes
        else -> false
    }

    fun exportConfigJson(bundle: AiConfigBundle): String =
        configJson.encodeToString(
            bundle.copy(
                primaryModel = sanitizeModelName(bundle.primaryModel),
                fallbackModels = bundle.fallbackModels.map { sanitizeModelName(it) }.distinct(),
                apiKeys = bundle.apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            ),
        )

    fun parseConfigJson(rawJson: String): Result<AiConfigBundle> = runCatching {
        val cleaned = rawJson.trim()
        require(cleaned.isNotEmpty()) { "Config JSON is empty." }
        val decoded = configJson.decodeFromString<AiConfigBundle>(cleaned)
        require(decoded.primaryModel.isNotBlank()) { "primaryModel must not be blank." }
        decoded.copy(
            primaryModel = sanitizeModelName(decoded.primaryModel),
            fallbackModels = decoded.fallbackModels
                .map { sanitizeModelName(it) }
                .filter { it.isNotBlank() }
                .distinct()
                .ifEmpty { listOf(FALLBACK_GEMINI_MODEL_1, FALLBACK_GEMINI_MODEL_2) },
            apiKeys = decoded.apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        )
    }
}
