package ua.zbirka.app.data.ai

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import ua.zbirka.app.domain.model.AiProvider
import java.net.SocketTimeoutException
import java.net.URL

data class GeminiAttempt(
    val modelName: String,
    val delayBeforeMs: Long,
    val isFallbackModel: Boolean,
)

enum class KeyFormatValidation {
    VALID,
    EMPTY,
    INVALID_FORMAT,
}

/**
 * Pure Kotlin API key and custom base URL sanity validator for all supported AI providers.
 * Deliberately avoids hardcoded provider key prefixes or model allowlists so newly released
 * keys and model IDs work immediately and are verified live against the provider API.
 */
object AiKeyValidator {

    fun validateKeyFormat(provider: AiProvider, rawKey: String): KeyFormatValidation {
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return KeyFormatValidation.EMPTY
        if (trimmed.any { it.isWhitespace() }) return KeyFormatValidation.INVALID_FORMAT
        return KeyFormatValidation.VALID
    }

    fun isValidBaseUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isEmpty()) return false
        if (!trimmed.startsWith("https://", ignoreCase = true) && !trimmed.startsWith("http://", ignoreCase = true)) {
            return false
        }
        return runCatching {
            val parsed = URL(trimmed)
            !parsed.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    fun normalizeBaseUrl(provider: AiProvider, customBaseUrl: String?): String {
        val trimmed = customBaseUrl?.trim()?.trimEnd('/').orEmpty()
        return if (provider == AiProvider.CUSTOM) {
            trimmed
        } else {
            trimmed.takeIf { isValidBaseUrl(it) } ?: provider.defaultBaseUrl.trimEnd('/')
        }
    }
}

@Serializable
data class AiProviderConfigEntry(
    val provider: String,
    val apiKey: String? = null,
    val primaryModel: String,
    val fallbackModels: List<String> = emptyList(),
    val customBaseUrl: String? = null,
    val enabled: Boolean = true,
) {
    fun resolvedProvider(): AiProvider? = AiProvider.fromIdOrName(provider)

    fun resolvedValidApiKey(): String? {
        val prov = resolvedProvider() ?: return null
        val clean = apiKey?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return clean.takeIf { AiKeyValidator.validateKeyFormat(prov, it) == KeyFormatValidation.VALID }
    }
}

@Serializable
data class FullAiConfigBundle(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val activeProvider: String = AiProvider.GEMINI.id,
    val providerFallbackOrder: List<String> = emptyList(),
    val providers: List<AiProviderConfigEntry> = emptyList(),
    val alwaysShowReview: Boolean? = null,
) {
    fun resolvedActiveProvider(): AiProvider = AiProvider.fromIdOrName(activeProvider) ?: AiProvider.GEMINI

    companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}

@Serializable
data class AiConfigBundle(
    val provider: String = AiProvider.GEMINI.id,
    val baseUrl: String? = null,
    val primaryModel: String = AiModelConfig.DEFAULT_GEMINI_MODEL,
    val fallbackModels: List<String> = listOf(
        AiModelConfig.FALLBACK_GEMINI_MODEL_1,
    ),
    val apiKey: String? = null,
    val apiKeys: List<String> = emptyList(),
) {
    fun resolvedProvider(): AiProvider = AiProvider.fromIdOrName(provider) ?: AiProvider.GEMINI

    fun resolvedApiKey(): String? {
        val direct = apiKey?.trim()?.takeIf { it.isNotEmpty() }
        if (direct != null) return direct
        return apiKeys.firstNotNullOfOrNull { it.trim().takeIf { k -> k.isNotEmpty() } }
    }

    fun resolvedValidApiKey(): String? {
        val candidate = resolvedApiKey() ?: return null
        val prov = resolvedProvider()
        return candidate.takeIf { AiKeyValidator.validateKeyFormat(prov, it) == KeyFormatValidation.VALID }
    }
}

/**
 * Central AI model configuration, provider-aware error fallback chain,
 * session-cached working model, and JSON config import/export codec.
 * Strictly defaults to Flash-class models for Gemini and guards against legacy Gemini model strings.
 */
object AiModelConfig {
    const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val FALLBACK_GEMINI_MODEL_1 = "gemini-3.5-flash"
    const val FALLBACK_GEMINI_MODEL = FALLBACK_GEMINI_MODEL_1

    private val disallowedLegacyPrefixes = listOf(
        "gemini-2.5-",
        "gemini-1.5-",
        "gemini-3.0-flash",
    )

    private val retryableStatusCodes = setOf(429, 502, 503, 504)
    private val modelUnavailableStatusCodes = setOf(400, 404)
    private val authFailureStatusCodes = setOf(401, 402, 403)

    private val keyOrRequestErrorHints = listOf(
        "api key not valid",
        "api_key_invalid",
        "invalid api key",
        "incorrect api key",
        "invalid_api_key",
        "authentication",
        "unauthorized",
        "permission denied",
        "billing",
        "quota exceeded",
        "insufficient_quota",
        "credit balance",
    )

    private val modelErrorHints = listOf(
        "model",
        "not found",
        "is not supported",
        "does not exist",
        "unknown model",
        "decommissioned",
    )

    private val configJson = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    @Volatile
    private var sessionWorkingModel: String? = null

    @Volatile
    private var sessionWorkingProvider: AiProvider? = null

    @Volatile
    private var customFallbackModels: List<String> = listOf(
        FALLBACK_GEMINI_MODEL_1,
    )

    fun getSessionWorkingModel(provider: AiProvider = AiProvider.GEMINI): String? =
        if (sessionWorkingProvider == null || sessionWorkingProvider == provider) sessionWorkingModel else null

    fun cacheWorkingModel(modelName: String, provider: AiProvider = AiProvider.GEMINI) {
        val clean = sanitizeModelName(modelName, provider)
        sessionWorkingProvider = provider
        sessionWorkingModel = clean
    }

    fun clearSessionWorkingModel() {
        sessionWorkingModel = null
        sessionWorkingProvider = null
    }

    fun getFallbackModels(): List<String> = customFallbackModels

    fun setFallbackModels(models: List<String>, provider: AiProvider = AiProvider.GEMINI) {
        val cleaned = models
            .map { sanitizeModelName(it, provider) }
            .filter { it.isNotBlank() }
            .distinct()
        customFallbackModels = if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            provider.defaultFallbackModels.ifEmpty { listOf(FALLBACK_GEMINI_MODEL_1) }
        }
        clearSessionWorkingModel()
    }

    fun sanitizeModelName(candidate: String?, provider: AiProvider = AiProvider.GEMINI): String {
        val trimmed = candidate?.trim().orEmpty()
        if (trimmed.isEmpty()) return provider.defaultPrimaryModel
        if (provider == AiProvider.GEMINI) {
            val lower = trimmed.lowercase()
            if (disallowedLegacyPrefixes.any { lower.startsWith(it) }) {
                return DEFAULT_GEMINI_MODEL
            }
        }
        return trimmed
    }

    fun resolveFallbackModel(primaryModel: String, provider: AiProvider = AiProvider.GEMINI): String {
        val safePrimary = sanitizeModelName(primaryModel, provider)
        return customFallbackModels.firstOrNull { !it.equals(safePrimary, ignoreCase = true) }
            ?: provider.defaultFallbackModels.firstOrNull { !it.equals(safePrimary, ignoreCase = true) }
            ?: if (provider == AiProvider.GEMINI) {
                if (safePrimary.equals(FALLBACK_GEMINI_MODEL_1, ignoreCase = true)) {
                    DEFAULT_GEMINI_MODEL
                } else {
                    FALLBACK_GEMINI_MODEL_1
                }
            } else {
                safePrimary
            }
    }

    /**
     * Builds the ordered model fallback chain (`sessionCached -> primary -> fallback1`).
     * Never injects non-existent legacy models such as `gemini-3.0-flash`.
     */
    fun buildModelChain(
        primaryModel: String,
        fallbacks: List<String> = customFallbackModels,
        provider: AiProvider = AiProvider.GEMINI,
    ): List<String> {
        val safePrimary = sanitizeModelName(primaryModel, provider)
        val cached = getSessionWorkingModel(provider)
        return buildList {
            if (!cached.isNullOrBlank()) add(cached)
            add(safePrimary)
            fallbacks.map { it.trim() }.filter { it.isNotBlank() }.forEach { add(sanitizeModelName(it, provider)) }
            if (provider == AiProvider.GEMINI) {
                add(FALLBACK_GEMINI_MODEL_1)
                add(DEFAULT_GEMINI_MODEL)
            } else {
                provider.defaultFallbackModels.forEach { add(it) }
            }
        }.distinct()
    }

    /**
     * Builds the ordered cross-provider fallback chain starting with the user's active provider,
     * followed by all other configured providers. For pure-text requests ([preferFastText] = true),
     * low-latency [AiProvider.GROQ] is prioritized ahead of heavier vision-language [AiProvider.OPENROUTER] models.
     */
    fun buildProviderFallbackChain(
        activeProvider: AiProvider,
        configuredProviders: Set<AiProvider>,
        preferFastText: Boolean = false,
    ): List<AiProvider> {
        val priorityOrder = if (preferFastText) {
            listOf(
                AiProvider.GROQ,
                AiProvider.GEMINI,
                AiProvider.OPENROUTER,
                AiProvider.MISTRAL,
                AiProvider.OPENAI,
                AiProvider.ANTHROPIC,
                AiProvider.CUSTOM,
            )
        } else {
            listOf(
                AiProvider.GEMINI,
                AiProvider.OPENROUTER,
                AiProvider.GROQ,
                AiProvider.MISTRAL,
                AiProvider.OPENAI,
                AiProvider.ANTHROPIC,
                AiProvider.CUSTOM,
            )
        }
        return buildList {
            if (preferFastText && AiProvider.GROQ in configuredProviders && activeProvider != AiProvider.GROQ) {
                add(AiProvider.GROQ)
            }
            if (activeProvider in configuredProviders && activeProvider !in this) {
                add(activeProvider)
            }
            priorityOrder.forEach { candidate ->
                if (candidate in configuredProviders && candidate !in this) {
                    add(candidate)
                }
            }
        }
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
        is GeminiHttpException -> {
            if (isKeyOrRequestLevelError(throwable)) false
            else throwable.statusCode in retryableStatusCodes
        }
        else -> false
    }

    fun isKeyOrRequestLevelError(throwable: Throwable): Boolean {
        if (throwable !is GeminiHttpException) return false
        if (throwable.statusCode in authFailureStatusCodes) return true
        val lower = throwable.detail.lowercase()
        if (keyOrRequestErrorHints.any { lower.contains(it) }) return true
        if (throwable.statusCode == 400 && lower.isNotBlank() && modelErrorHints.none { lower.contains(it) }) {
            return true
        }
        return false
    }

    fun isModelUnavailableError(throwable: Throwable): Boolean = when (throwable) {
        is GeminiHttpException -> {
            if (isKeyOrRequestLevelError(throwable)) {
                false
            } else {
                throwable.statusCode in modelUnavailableStatusCodes
            }
        }
        else -> false
    }

    fun exportConfigJson(bundle: AiConfigBundle): String {
        val prov = bundle.resolvedProvider()
        val cleanBaseUrl = bundle.baseUrl?.trim()?.takeIf { it.isNotEmpty() }
        val cleanPrimary = sanitizeModelName(bundle.primaryModel, prov)
        val cleanFallbacks = bundle.fallbackModels
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { sanitizeModelName(it, prov) }
            .distinct()
        val cleanApiKey = bundle.resolvedApiKey()
        val cleanKeys = buildList {
            if (!cleanApiKey.isNullOrBlank()) add(cleanApiKey)
            bundle.apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
        }.distinct()

        return configJson.encodeToString(
            bundle.copy(
                provider = prov.id,
                baseUrl = cleanBaseUrl,
                primaryModel = cleanPrimary,
                fallbackModels = cleanFallbacks,
                apiKey = cleanApiKey,
                apiKeys = cleanKeys,
            ),
        )
    }

    fun parseConfigJson(rawJson: String): Result<AiConfigBundle> = runCatching {
        val cleaned = rawJson.trim()
        require(cleaned.isNotEmpty()) { "Config JSON is empty." }
        val decoded = configJson.decodeFromString<AiConfigBundle>(cleaned)
        val prov = decoded.resolvedProvider()
        val trimmedPrimary = decoded.primaryModel.trim()
        require(trimmedPrimary.isNotBlank()) { "primaryModel must not be blank." }
        val trimmedBaseUrl = decoded.baseUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (prov == AiProvider.CUSTOM && trimmedBaseUrl != null) {
            require(AiKeyValidator.isValidBaseUrl(trimmedBaseUrl)) { "Invalid baseUrl format." }
        }
        val cleanFallbacks = decoded.fallbackModels
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { sanitizeModelName(it, prov) }
            .distinct()
            .ifEmpty {
                if (prov == AiProvider.GEMINI) listOf(FALLBACK_GEMINI_MODEL_1)
                else prov.defaultFallbackModels
            }
        val cleanApiKey = decoded.apiKey?.trim()?.takeIf { it.isNotEmpty() }
        val cleanApiKeys = buildList {
            if (cleanApiKey != null) add(cleanApiKey)
            decoded.apiKeys.map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(it) }
        }.distinct()

        decoded.copy(
            provider = prov.id,
            baseUrl = trimmedBaseUrl,
            primaryModel = sanitizeModelName(trimmedPrimary, prov),
            fallbackModels = cleanFallbacks,
            apiKey = cleanApiKeys.firstOrNull(),
            apiKeys = cleanApiKeys,
        )
    }

    /**
     * Exports a full multi-provider AI configuration JSON (schemaVersion = 2)
     * preserving active provider, fallback order, all configured providers, full API keys,
     * primary & fallback models, custom base URLs, and AI review preferences.
     */
    fun exportFullConfigJson(bundle: FullAiConfigBundle): String {
        val activeProv = bundle.resolvedActiveProvider()
        val cleanedProviders = bundle.providers.mapNotNull { entry ->
            val prov = entry.resolvedProvider() ?: return@mapNotNull null
            val cleanPrimary = sanitizeModelName(entry.primaryModel, prov)
            val cleanFallbacks = entry.fallbackModels
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { sanitizeModelName(it, prov) }
                .distinct()
            val cleanBaseUrl = entry.customBaseUrl?.trim()?.takeIf { it.isNotEmpty() }
            val cleanKey = entry.apiKey?.trim()?.takeIf { it.isNotEmpty() }
            AiProviderConfigEntry(
                provider = prov.id,
                apiKey = cleanKey,
                primaryModel = cleanPrimary,
                fallbackModels = cleanFallbacks,
                customBaseUrl = cleanBaseUrl,
                enabled = entry.enabled,
            )
        }.distinctBy { it.provider }

        val cleanedOrder = bundle.providerFallbackOrder
            .mapNotNull { AiProvider.fromIdOrName(it)?.id }
            .distinct()
            .ifEmpty { cleanedProviders.filter { it.enabled }.map { it.provider } }

        return configJson.encodeToString(
            FullAiConfigBundle(
                schemaVersion = FullAiConfigBundle.CURRENT_SCHEMA_VERSION,
                activeProvider = activeProv.id,
                providerFallbackOrder = cleanedOrder,
                providers = cleanedProviders,
                alwaysShowReview = bundle.alwaysShowReview,
            ),
        )
    }

    /**
     * Parses both schemaVersion >= 2 multi-provider AI config JSON files and
     * legacy schemaVersion 1 single-provider [AiConfigBundle] JSON files seamlessly.
     */
    fun parseFullOrLegacyConfigJson(rawJson: String): Result<FullAiConfigBundle> = runCatching {
        val cleaned = rawJson.trim()
        require(cleaned.isNotEmpty()) { "Config JSON is empty." }

        val hasV2Markers = cleaned.contains("\"providers\"") || cleaned.contains("\"activeProvider\"")
        if (hasV2Markers) {
            val decoded = configJson.decodeFromString<FullAiConfigBundle>(cleaned)
            val validEntries = decoded.providers.mapNotNull { entry ->
                val prov = entry.resolvedProvider() ?: return@mapNotNull null
                val cleanBaseUrl = entry.customBaseUrl?.trim()?.takeIf { it.isNotEmpty() }
                if (prov == AiProvider.CUSTOM && cleanBaseUrl != null) {
                    require(AiKeyValidator.isValidBaseUrl(cleanBaseUrl)) { "Invalid baseUrl format for custom provider." }
                }
                val cleanPrimary = sanitizeModelName(entry.primaryModel, prov)
                val cleanFallbacks = entry.fallbackModels
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .map { sanitizeModelName(it, prov) }
                    .distinct()
                    .ifEmpty {
                        if (prov == AiProvider.GEMINI) listOf(FALLBACK_GEMINI_MODEL_1)
                        else prov.defaultFallbackModels
                    }
                val cleanKey = entry.apiKey?.trim()?.takeIf { it.isNotEmpty() }
                AiProviderConfigEntry(
                    provider = prov.id,
                    apiKey = cleanKey,
                    primaryModel = cleanPrimary,
                    fallbackModels = cleanFallbacks,
                    customBaseUrl = cleanBaseUrl,
                    enabled = entry.enabled,
                )
            }.distinctBy { it.provider }
            require(validEntries.isNotEmpty()) { "No valid AI providers found in configuration." }

            val activeProv = AiProvider.fromIdOrName(decoded.activeProvider)
                ?: validEntries.first().resolvedProvider()
                ?: AiProvider.GEMINI
            val order = decoded.providerFallbackOrder
                .mapNotNull { AiProvider.fromIdOrName(it)?.id }
                .distinct()
                .ifEmpty { validEntries.filter { it.enabled }.map { it.provider } }

            return@runCatching FullAiConfigBundle(
                schemaVersion = decoded.schemaVersion.coerceAtLeast(FullAiConfigBundle.CURRENT_SCHEMA_VERSION),
                activeProvider = activeProv.id,
                providerFallbackOrder = order,
                providers = validEntries,
                alwaysShowReview = decoded.alwaysShowReview,
            )
        }

        // Legacy v1 single-provider fallback
        val legacy = parseConfigJson(cleaned).getOrThrow()
        val prov = legacy.resolvedProvider()
        FullAiConfigBundle(
            schemaVersion = 1,
            activeProvider = prov.id,
            providerFallbackOrder = listOf(prov.id),
            providers = listOf(
                AiProviderConfigEntry(
                    provider = prov.id,
                    apiKey = legacy.resolvedApiKey(),
                    primaryModel = legacy.primaryModel,
                    fallbackModels = legacy.fallbackModels,
                    customBaseUrl = legacy.baseUrl,
                    enabled = true,
                ),
            ),
            alwaysShowReview = null,
        )
    }
}
