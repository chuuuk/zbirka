package ua.zbirka.app.domain.model

/**
 * Signals that the submitted content (photo, video, link, voice, or text)
 * does not contain a recognizable food recipe or culinary menu.
 */
class NotARecipeException(
    message: String = "Content does not contain a recipe.",
) : IllegalArgumentException(message)
