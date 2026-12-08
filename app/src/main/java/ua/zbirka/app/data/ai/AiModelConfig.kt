package ua.zbirka.app.data.ai

import java.net.SocketTimeoutException

data class GeminiAttempt(
    val modelName: String,
    val delayBeforeMs: Long,
    val isFallbackModel: Boolean,
)

/**
 * Central AI model configuration constants and transient 503/timeout retry + fallback plan.
 * Strictly defaults to the current Flash-class model and guards against legacy model strings.
 */
object AiModelConfig {
    const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val FALLBACK_GEMINI_MODEL = "gemini-3.5-flash"

    private val disallowedLegacyPrefixes = listOf(
        "gemini-2.5-",
        "gemini-1.5-",
    )

    private val retryableStatusCodes = setOf(502, 503, 504)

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
        return if (safePrimary.equals(FALLBACK_GEMINI_MODEL, ignoreCase = true)) {
            DEFAULT_GEMINI_MODEL
        } else {
            FALLBACK_GEMINI_MODEL
        }
    }

    /**
     * Builds a resilient 4-attempt plan: 3 tries on the primary model with progressive backoff
     * followed by a final fallback attempt on the secondary Flash model when 503/timeout persists.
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
}
