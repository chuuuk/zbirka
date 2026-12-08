package ua.zbirka.app.domain.model

/**
 * Pure Kotlin domain identifiers and core locale enum.
 * Zero Android, Compose, Room, or network SDK imports are allowed in this package.
 */
@JvmInline
value class RecipeId(val value: String) {
    init {
        require(value.isNotBlank()) { "RecipeId must not be blank." }
    }
}

@JvmInline
value class MenuId(val value: String) {
    init {
        require(value.isNotBlank()) { "MenuId must not be blank." }
    }
}

@JvmInline
value class DraftId(val value: String) {
    init {
        require(value.isNotBlank()) { "DraftId must not be blank." }
    }
}

enum class AppLocale(val languageTag: String?) {
    System(languageTag = null),
    Ukrainian(languageTag = "uk"),
    English(languageTag = "en"),
}
