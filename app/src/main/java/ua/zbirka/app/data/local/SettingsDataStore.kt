package ua.zbirka.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ua.zbirka.app.data.ai.AiModelConfig
import ua.zbirka.app.domain.model.AccentPreference
import ua.zbirka.app.domain.model.AiProvider
import ua.zbirka.app.domain.model.AiProviderProfile
import ua.zbirka.app.domain.model.AppLocale
import ua.zbirka.app.domain.model.AppSettings
import ua.zbirka.app.domain.model.ListDensity
import ua.zbirka.app.domain.model.RecipeSortOption
import ua.zbirka.app.domain.model.RecipeViewMode
import ua.zbirka.app.domain.model.ThemeModePreference

private val Context.zbirkaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zbirka_settings",
)

object SettingsPreferencesCodec {
    val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
    val KEY_CUSTOM_ACCENT_ARGB = longPreferencesKey("custom_accent_argb")
    val KEY_CUSTOM_THEME_BASE = stringPreferencesKey("custom_theme_base")
    val KEY_ACCENT = stringPreferencesKey("accent")
    val KEY_VIEW_MODE = stringPreferencesKey("view_mode")
    val KEY_GRID_COLUMNS = intPreferencesKey("grid_columns")
    val KEY_LIST_DENSITY = stringPreferencesKey("list_density")
    val KEY_LANGUAGE_OVERRIDE = stringPreferencesKey("language_override")
    val KEY_DAILY_RECIPE_ENABLED = booleanPreferencesKey("daily_recipe_enabled")
    val KEY_ALWAYS_SHOW_REVIEW = booleanPreferencesKey("always_show_review")
    val KEY_AI_PROVIDER = stringPreferencesKey("ai_provider")
    val KEY_AI_MODEL = stringPreferencesKey("ai_model")
    val KEY_AI_FALLBACK_MODELS = stringPreferencesKey("ai_fallback_models")
    val KEY_AI_CUSTOM_BASE_URL = stringPreferencesKey("ai_custom_base_url")
    val KEY_RECOGNITION_LANGUAGE = stringPreferencesKey("recognition_language")
    val KEY_AI_ONBOARDING_DISMISSED = booleanPreferencesKey("ai_onboarding_dismissed")
    val KEY_SORT_OPTION = stringPreferencesKey("sort_option")
    val KEY_FAVORITES_ONLY_FILTER = booleanPreferencesKey("favorites_only_filter")
    val KEY_SELECTED_TAG_FILTER = stringPreferencesKey("selected_tag_filter")
    val KEY_SELECTED_CUSTOM_LIST_ID = stringPreferencesKey("selected_custom_list_id")

    fun profileModelKey(provider: AiProvider) = stringPreferencesKey("ai_profile_${provider.id}_model")
    fun profileFallbacksKey(provider: AiProvider) = stringPreferencesKey("ai_profile_${provider.id}_fallbacks")
    fun profileBaseUrlKey(provider: AiProvider) = stringPreferencesKey("ai_profile_${provider.id}_base_url")
    fun profileVerifiedKey(provider: AiProvider) = booleanPreferencesKey("ai_profile_${provider.id}_verified")

    fun decode(prefs: Preferences): AppSettings {
        val defaults = AppSettings()
        val provider = prefs[KEY_AI_PROVIDER]
            ?.let { AiProvider.fromIdOrName(it) }
            ?: defaults.aiProvider
        val rawFallbacks = prefs[KEY_AI_FALLBACK_MODELS]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: defaults.aiFallbackModels
        val profiles = buildMap {
            AiProvider.entries.forEach { p ->
                val storedModel = prefs[profileModelKey(p)]?.trim()
                val storedFallbacks = prefs[profileFallbacksKey(p)]
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                val storedBaseUrl = prefs[profileBaseUrlKey(p)]?.trim()
                val storedVerified = prefs[profileVerifiedKey(p)]
                if (storedModel != null || storedFallbacks != null || storedBaseUrl != null || storedVerified != null) {
                    put(
                        p,
                        AiProviderProfile(
                            primaryModel = AiModelConfig.sanitizeModelName(storedModel, p),
                            fallbackModels = storedFallbacks ?: p.defaultFallbackModels,
                            customBaseUrl = storedBaseUrl.orEmpty(),
                            isVerified = storedVerified ?: false,
                        ),
                    )
                }
            }
        }
        val activeProfile = profiles[provider]
        return AppSettings(
            themeMode = prefs[KEY_THEME_MODE]
                ?.let { raw ->
                    if (raw.equals("AMBER", ignoreCase = true)) {
                        ThemeModePreference.BURGUNDY
                    } else {
                        runCatching { ThemeModePreference.valueOf(raw) }.getOrNull()
                    }
                }
                ?: defaults.themeMode,
            accent = prefs[KEY_ACCENT]
                ?.let { runCatching { AccentPreference.valueOf(it) }.getOrNull() }
                ?: defaults.accent,
            viewMode = prefs[KEY_VIEW_MODE]
                ?.let { runCatching { RecipeViewMode.valueOf(it) }.getOrNull() }
                ?: defaults.viewMode,
            gridColumns = (prefs[KEY_GRID_COLUMNS] ?: defaults.gridColumns).coerceIn(2, 3),
            listDensity = prefs[KEY_LIST_DENSITY]
                ?.let { runCatching { ListDensity.valueOf(it) }.getOrNull() }
                ?: defaults.listDensity,
            language = prefs[KEY_LANGUAGE_OVERRIDE]
                ?.let { runCatching { AppLocale.valueOf(it) }.getOrNull() }
                ?: defaults.language,
            dailyRecipeEnabled = prefs[KEY_DAILY_RECIPE_ENABLED] ?: defaults.dailyRecipeEnabled,
            alwaysShowReview = prefs[KEY_ALWAYS_SHOW_REVIEW] ?: defaults.alwaysShowReview,
            aiProvider = provider,
            aiModelName = activeProfile?.primaryModel ?: AiModelConfig.sanitizeModelName(prefs[KEY_AI_MODEL], provider),
            aiFallbackModels = activeProfile?.fallbackModels ?: rawFallbacks,
            aiCustomBaseUrl = activeProfile?.customBaseUrl ?: prefs[KEY_AI_CUSTOM_BASE_URL]?.trim().orEmpty(),
            aiProviderProfiles = profiles,
            recognitionLanguage = prefs[KEY_RECOGNITION_LANGUAGE]
                ?.let { runCatching { AppLocale.valueOf(it) }.getOrNull() }
                ?: defaults.recognitionLanguage,
            aiOnboardingDismissed = prefs[KEY_AI_ONBOARDING_DISMISSED] ?: defaults.aiOnboardingDismissed,
            sortOption = prefs[KEY_SORT_OPTION]
                ?.let { runCatching { RecipeSortOption.valueOf(it) }.getOrNull() }
                ?: defaults.sortOption,
            favoritesOnlyFilter = prefs[KEY_FAVORITES_ONLY_FILTER] ?: defaults.favoritesOnlyFilter,
            selectedTagFilter = prefs[KEY_SELECTED_TAG_FILTER]?.takeIf { it.isNotBlank() },
            selectedCustomListId = prefs[KEY_SELECTED_CUSTOM_LIST_ID]?.takeIf { it.isNotBlank() },
            customAccentArgb = prefs[KEY_CUSTOM_ACCENT_ARGB] ?: defaults.customAccentArgb,
            customThemeBase = prefs[KEY_CUSTOM_THEME_BASE]
                ?.let { runCatching { ua.zbirka.app.domain.model.CustomThemeBase.valueOf(it) }.getOrNull() }
                ?: defaults.customThemeBase,
        )
    }

    fun encode(settings: AppSettings, target: MutablePreferences) {
        target[KEY_THEME_MODE] = settings.themeMode.name
        target[KEY_CUSTOM_ACCENT_ARGB] = settings.customAccentArgb
        target[KEY_CUSTOM_THEME_BASE] = settings.customThemeBase.name
        target[KEY_ACCENT] = settings.accent.name
        target[KEY_VIEW_MODE] = settings.viewMode.name
        target[KEY_GRID_COLUMNS] = settings.gridColumns.coerceIn(2, 3)
        target[KEY_LIST_DENSITY] = settings.listDensity.name
        target[KEY_LANGUAGE_OVERRIDE] = settings.language.name
        target[KEY_DAILY_RECIPE_ENABLED] = settings.dailyRecipeEnabled
        target[KEY_ALWAYS_SHOW_REVIEW] = settings.alwaysShowReview
        target[KEY_AI_PROVIDER] = settings.aiProvider.name
        target[KEY_AI_MODEL] = AiModelConfig.sanitizeModelName(settings.aiModelName, settings.aiProvider)
        val cleanFallbacks = settings.aiFallbackModels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (cleanFallbacks.isEmpty()) {
            target.remove(KEY_AI_FALLBACK_MODELS)
        } else {
            target[KEY_AI_FALLBACK_MODELS] = cleanFallbacks.joinToString(",")
        }
        val cleanBaseUrl = settings.aiCustomBaseUrl.trim()
        if (cleanBaseUrl.isEmpty()) {
            target.remove(KEY_AI_CUSTOM_BASE_URL)
        } else {
            target[KEY_AI_CUSTOM_BASE_URL] = cleanBaseUrl
        }
        settings.aiProviderProfiles.forEach { (p, profile) ->
            target[profileModelKey(p)] = AiModelConfig.sanitizeModelName(profile.primaryModel, p)
            val fb = profile.fallbackModels.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (fb.isEmpty()) {
                target.remove(profileFallbacksKey(p))
            } else {
                target[profileFallbacksKey(p)] = fb.joinToString(",")
            }
            val base = profile.customBaseUrl.trim()
            if (base.isEmpty()) {
                target.remove(profileBaseUrlKey(p))
            } else {
                target[profileBaseUrlKey(p)] = base
            }
            target[profileVerifiedKey(p)] = profile.isVerified
        }
        target[KEY_RECOGNITION_LANGUAGE] = settings.recognitionLanguage.name
        target[KEY_AI_ONBOARDING_DISMISSED] = settings.aiOnboardingDismissed
        target[KEY_SORT_OPTION] = settings.sortOption.name
        target[KEY_FAVORITES_ONLY_FILTER] = settings.favoritesOnlyFilter
        val tagFilter = settings.selectedTagFilter
        if (tagFilter.isNullOrBlank()) {
            target.remove(KEY_SELECTED_TAG_FILTER)
        } else {
            target[KEY_SELECTED_TAG_FILTER] = tagFilter
        }
        val listFilter = settings.selectedCustomListId
        if (listFilter.isNullOrBlank()) {
            target.remove(KEY_SELECTED_CUSTOM_LIST_ID)
        } else {
            target[KEY_SELECTED_CUSTOM_LIST_ID] = listFilter
        }
    }
}

class SettingsDataStore(
    private val dataStore: DataStore<Preferences>,
) : LocalDataSource {

    fun observeSettings(): Flow<AppSettings> = dataStore.data.map { prefs ->
        SettingsPreferencesCodec.decode(prefs)
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { mutablePrefs ->
            val current = SettingsPreferencesCodec.decode(mutablePrefs)
            val updated = transform(current)
            SettingsPreferencesCodec.encode(updated, mutablePrefs)
        }
    }

    companion object {
        fun create(context: Context): SettingsDataStore {
            return SettingsDataStore(context.applicationContext.zbirkaSettingsDataStore)
        }
    }
}
