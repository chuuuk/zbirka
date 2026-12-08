package ua.zbirka.app.domain.model

/**
 * Pure domain representation of a published GitHub release.
 */
data class AppReleaseInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val downloadUrl: String? = null,
)

/**
 * Pure domain outcome of checking for a newer app release.
 */
sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data class UpToDate(val currentVersion: String) : UpdateCheckResult
    data object Offline : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}
