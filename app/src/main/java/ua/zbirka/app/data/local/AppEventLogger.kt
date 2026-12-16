package ua.zbirka.app.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class AppLogEntry(
    val timestamp: String,
    val category: String,
    val message: String,
)

/**
 * Lightweight on-device ring buffer for engineering logs (service, import, backup, timer, crash events).
 * Strictly never logs API keys or user secrets.
 */
object AppEventLogger {

    private const val MAX_ENTRIES = 300
    private const val CRASH_FILE_NAME = "zbirka_last_crash.log"
    private const val LOG_FILE_NAME = "zbirka_diag_logs.txt"
    private val formatter = DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault())
    @Volatile
    private var crashHandlerInstalled = false
    @Volatile
    private var logFile: File? = null
    private val fileLock = Any()

    private val _entries = MutableStateFlow<List<AppLogEntry>>(emptyList())
    val entries: StateFlow<List<AppLogEntry>> = _entries.asStateFlow()

    fun log(category: String, message: String) {
        val sanitized = sanitizeSecrets(message)
        val entry = AppLogEntry(
            timestamp = formatter.format(Instant.now()),
            category = category.uppercase(),
            message = sanitized,
        )
        val next = (_entries.value + entry).takeLast(MAX_ENTRIES)
        _entries.value = next
        persistToDiskAsync(next)
    }

    private fun persistToDiskAsync(snapshot: List<AppLogEntry>) {
        val target = logFile ?: return
        runCatching {
            synchronized(fileLock) {
                val content = snapshot.joinToString("\n") { e ->
                    "${e.timestamp}|${e.category}|${e.message.replace('\n', ' ')}"
                }
                target.writeText(content, Charsets.UTF_8)
            }
        }
    }

    fun logException(category: String, contextMessage: String, throwable: Throwable) {
        val summary = formatThrowableSummary(contextMessage, throwable, includeStackTrace = false)
        log(category, summary)
    }

    fun formatThrowableSummary(
        contextMessage: String,
        throwable: Throwable,
        includeStackTrace: Boolean = false,
    ): String {
        val typeName = throwable::class.java.simpleName.ifBlank { "Throwable" }
        val msg = throwable.message?.replace(Regex("\\s+"), " ")?.trim()?.take(200).orEmpty()
        val base = if (msg.isNotBlank()) "$contextMessage — $typeName: $msg" else "$contextMessage — $typeName"
        if (!includeStackTrace) {
            return sanitizeSecrets(base)
        }
        val topFrames = throwable.stackTrace
            .take(3)
            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        return sanitizeSecrets(if (topFrames.isNotBlank()) "$base [$topFrames]" else base)
    }

    fun installCrashHandler(context: Context) {
        if (crashHandlerInstalled) return
        crashHandlerInstalled = true
        val appContext = context.applicationContext
        val rollingLogFile = File(appContext.filesDir, LOG_FILE_NAME)
        logFile = rollingLogFile
        // Restore persisted ring-buffer logs across app restarts (latest 300 lines)
        runCatching {
            if (rollingLogFile.exists()) {
                val restored = rollingLogFile.readLines(Charsets.UTF_8)
                    .takeLast(MAX_ENTRIES)
                    .mapNotNull { line ->
                        val parts = line.split("|", limit = 3)
                        if (parts.size == 3) {
                            AppLogEntry(timestamp = parts[0], category = parts[1], message = parts[2])
                        } else null
                    }
                if (restored.isNotEmpty()) {
                    _entries.value = (restored + _entries.value).takeLast(MAX_ENTRIES)
                }
            }
        }
        val crashFile = File(appContext.filesDir, CRASH_FILE_NAME)

        // Load any crash captured during the previous session into the Engineering Menu logs
        runCatching {
            if (crashFile.exists()) {
                val previous = crashFile.readText(Charsets.UTF_8).trim()
                if (previous.isNotEmpty()) {
                    log("CRASH", "Previous session crash: $previous")
                }
                crashFile.delete()
            }
        }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val summary = formatThrowableSummary(
                    contextMessage = "Uncaught on ${thread.name}",
                    throwable = throwable,
                    includeStackTrace = true,
                )
                log("CRASH", summary)
                crashFile.writeText(summary, Charsets.UTF_8)
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    internal fun sanitizeSecrets(raw: String): String =
        raw.replace(Regex("key=[A-Za-z0-9_\\-]+"), "key=[REDACTED]")
            .replace(Regex("AIza[0-9A-Za-z_\\-]{20,}"), "[REDACTED_KEY]")

    fun pluralize(count: Int, singular: String, plural: String): String =
        if (count == 1) "$count $singular" else "$count $plural"

    fun formatAll(): String = _entries.value.joinToString("\n") { entry ->
        "[${entry.timestamp}] [${entry.category}] ${entry.message}"
    }

    fun clear() {
        _entries.value = emptyList()
        runCatching {
            synchronized(fileLock) {
                logFile?.delete()
            }
        }
    }
}
