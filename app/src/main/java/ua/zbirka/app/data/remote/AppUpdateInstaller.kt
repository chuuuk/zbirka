package ua.zbirka.app.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import ua.zbirka.app.data.local.AppEventLogger
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data object NeedsInstallPermission : ApkDownloadState
    data class Downloading(
        val progressPercent: Int?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}

/**
 * Handles in-app streaming download of GitHub Release APKs into `cacheDir/updates/`,
 * cleanup of stale APKs on startup, unknown-sources permission check, and direct
 * Android system package installer launch via FileProvider.
 */
object AppUpdateInstaller {

    private const val UPDATES_DIR = "updates"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 20_000
    private const val BUFFER_SIZE = 16 * 1024
    private const val MAX_REDIRECTS = 6

    fun updatesDir(context: Context): File =
        File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }

    /**
     * Deletes any cached `.apk` or `.part` files left over from previous updates.
     */
    fun cleanupCachedApks(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, UPDATES_DIR)
            if (!dir.exists()) return
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                    file.delete()
                }
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )

    /**
     * Streams the APK directly into `cacheDir/updates/zbirka-<version>.apk`, following
     * HTTP redirects (e.g., GitHub -> objects.githubusercontent.com) and reporting live progress.
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionName: String,
        onProgress: (progressPercent: Int?, downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val safeVersion = versionName.replace(Regex("[^0-9A-Za-z._-]"), "_")
        val dir = updatesDir(context)
        val targetFile = File(dir, "zbirka-$safeVersion.apk")
        val partFile = File(dir, "zbirka-$safeVersion.apk.part")
        if (partFile.exists()) partFile.delete()

        runCatching {
            var currentUrl = downloadUrl
            var connection: HttpURLConnection? = null
            var redirects = 0

            while (redirects < MAX_REDIRECTS) {
                currentCoroutineContext().ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "Zbirka-Android/$versionName")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) error("Redirect missing Location header")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                } else {
                    connection = conn
                    break
                }
            }

            val activeConn = connection ?: error("Too many redirects while downloading update")
            try {
                val code = activeConn.responseCode
                if (code !in 200..299) {
                    error("HTTP $code")
                }
                val totalBytes = activeConn.contentLengthLong
                var downloadedBytes = 0L
                var lastReportedPercent = -1

                onProgress(if (totalBytes > 0L) 0 else null, 0L, totalBytes)

                activeConn.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            val percent = if (totalBytes > 0L) {
                                ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                null
                            }
                            if (percent == null || percent != lastReportedPercent) {
                                if (percent != null) lastReportedPercent = percent
                                onProgress(percent, downloadedBytes, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
            } finally {
                activeConn.disconnect()
            }

            if (targetFile.exists()) targetFile.delete()
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }
            AppEventLogger.log("UPDATE", "Downloaded APK (${targetFile.length()} bytes) to ${targetFile.name}")
            targetFile
        }.onFailure { err ->
            if (partFile.exists()) partFile.delete()
            AppEventLogger.logException("UPDATE", "APK download failed", err)
        }
    }

    /**
     * Launches the Android system package installer directly over the current app using FileProvider.
     */
    fun launchSystemInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val authority = "${context.packageName}.fileprovider"
        val apkUri = FileProvider.getUriForFile(context, authority, apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        AppEventLogger.log("UPDATE", "Launched system installer for ${apkFile.name}")
    }.onFailure { err ->
        AppEventLogger.logException("UPDATE", "Failed to launch system installer", err)
    }
}
