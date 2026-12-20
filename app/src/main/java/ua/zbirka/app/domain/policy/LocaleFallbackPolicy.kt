package ua.zbirka.app.domain.policy

import ua.zbirka.app.domain.model.AppLocale

/**
 * Pure Kotlin policy resolving the effective UI language tag.
 *
 * When [AppLocale.System] is active and the device system locale is Russian (`ru` or `ru-*`),
 * Zbirka forces Ukrainian (`uk`) instead of falling back to English or Russian.
 */
object LocaleFallbackPolicy : DomainPolicy {

    const val UKRAINIAN_TAG = "uk"
    const val ENGLISH_TAG = "en"

    fun resolveEffectiveLanguageTag(
        appLocale: AppLocale,
        systemLanguageTag: String?,
    ): String = when (appLocale) {
        AppLocale.Ukrainian -> UKRAINIAN_TAG
        AppLocale.English -> ENGLISH_TAG
        AppLocale.System -> resolveSystemLanguageTag(systemLanguageTag)
    }

    fun resolveSystemLanguageTag(systemLanguageTag: String?): String {
        val primary = systemLanguageTag
            ?.trim()
            ?.lowercase()
            ?.substringBefore('-')
            ?.substringBefore('_')
            .orEmpty()
        return when (primary) {
            "ru" -> UKRAINIAN_TAG
            "uk" -> UKRAINIAN_TAG
            "en" -> ENGLISH_TAG
            else -> UKRAINIAN_TAG
        }
    }
}
