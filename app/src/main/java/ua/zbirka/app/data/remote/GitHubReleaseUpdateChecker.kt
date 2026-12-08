package ua.zbirka.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ua.zbirka.app.data.local.AppEventLogger
import ua.zbirka.app.domain.model.AppReleaseInfo
import ua.zbirka.app.domain.model.UpdateCheckResult
import ua.zbirka.app.domain.policy.SemanticVersionComparator
import ua.zbirka.app.domain.repository.AppUpdateRepository
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pure JSON parser for the GitHub Releases `/releases/latest` payload (JVM unit-testable).
 */
object GitHubReleaseParser {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseLatestRelease(rawJson: String): AppReleaseInfo? = runCatching {
        val root = json.parseToJsonElement(rawJson).jsonObject
        parseReleaseObject(root)
    }.getOrNull()

    private fun parseReleaseObject(root: JsonObject): AppReleaseInfo? {
        val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (tagName.isBlank() || htmlUrl.isBlank()) return null

        val releaseNotes = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val apkDownloadUrl = root["assets"]?.jsonArray
            ?.asSequence()
            ?.mapNotNull { runCatching { it.jsonObject }.getOrNull() }
            ?.firstOrNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            }
            ?.get("browser_download_url")
            ?.jsonPrimitive
            ?.contentOrNull
            ?.trim()
            ?.takeIf { it.isNotBlank() }

        return AppReleaseInfo(
            versionName = SemanticVersionComparator.normalizeVersionName(tagName),
            tagName = tagName,
            releaseNotes = releaseNotes,
            htmlUrl = htmlUrl,
            downloadUrl = apkDownloadUrl,
        )
    }
}

/**
 * Checks GitHub Releases for `https://github.com/chuuuk/zbirka` and compares tags against
 * the currently installed app version.
 */
class GitHubReleaseUpdateChecker(
    private val networkChecker: NetworkConnectivityChecker,
    private val latestReleaseEndpoint: String = LATEST_RELEASE_URL,
) : AppUpdateRepository {

    override suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult {
        if (!networkChecker.isOnline()) {
            return UpdateCheckResult.Offline
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(latestReleaseEndpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "Zbirka-Android/$currentVersion")
                }
                try {
                    val code = connection.responseCode
                    if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                        // Repository has no published GitHub Release yet; treat current version as up to date.
                        return@withContext UpdateCheckResult.UpToDate(currentVersion)
                    }
                    if (code !in 200..299) {
                        return@withContext UpdateCheckResult.Error("HTTP $code")
                    }
                    val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val release = GitHubReleaseParser.parseLatestRelease(body)
                        ?: return@withContext UpdateCheckResult.UpToDate(currentVersion)

                    if (SemanticVersionComparator.isNewerVersion(release.tagName, currentVersion)) {
                        UpdateCheckResult.UpdateAvailable(release)
                    } else {
                        UpdateCheckResult.UpToDate(currentVersion)
                    }
                } finally {
                    connection.disconnect()
                }
            }.getOrElse { error ->
                AppEventLogger.logException("UPDATE", "GitHub release check failed", error)
                UpdateCheckResult.Error(error.message ?: "Network error")
            }
        }
    }

    companion object {
        const val GITHUB_OWNER = "chuuuk"
        const val GITHUB_REPO = "zbirka"
        const val REPOSITORY_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"
        const val LATEST_RELEASE_URL = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000
    }
}
