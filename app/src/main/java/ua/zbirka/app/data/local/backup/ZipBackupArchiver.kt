package ua.zbirka.app.data.local.backup

import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ZipBackupContents(
    val backupJson: String,
    val extractedImagePaths: List<String>,
)

/**
 * Packages and unpacks Zbirka ZIP backups (backup.json + referenced recipe images).
 * Enforces strict path traversal protection when extracting image entries.
 */
object ZipBackupArchiver {

    const val BACKUP_JSON_ENTRY = "backup.json"
    private const val IMAGES_PREFIX = "images/"

    fun writeZip(
        backupJson: String,
        imageFiles: Map<String, File>,
        outputStream: OutputStream,
    ) {
        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
            zip.write(backupJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for ((relativePath, file) in imageFiles) {
                if (!file.exists() || !file.isFile) continue
                val cleanEntry = relativePath.trim().removePrefix("/")
                if (!cleanEntry.startsWith(IMAGES_PREFIX) || cleanEntry.contains("..")) continue

                zip.putNextEntry(ZipEntry(cleanEntry))
                FileInputStream(file).use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun readZip(
        inputStream: InputStream,
        targetImagesDir: File,
    ): Result<ZipBackupContents> = runCatching {
        targetImagesDir.mkdirs()
        val canonicalImagesRoot = targetImagesDir.canonicalFile
        var jsonPayload: String? = null
        val extractedPaths = mutableListOf<String>()

        ZipInputStream(inputStream).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name.trim().removePrefix("/")
                if (!entry.isDirectory) {
                    if (entryName == BACKUP_JSON_ENTRY) {
                        jsonPayload = zip.readBytes().toString(Charsets.UTF_8)
                    } else if (entryName.startsWith(IMAGES_PREFIX) && !entryName.contains("..")) {
                        val fileName = entryName.removePrefix(IMAGES_PREFIX)
                        if (fileName.isNotBlank() && '/' !in fileName && '\\' !in fileName) {
                            val outFile = File(canonicalImagesRoot, fileName).canonicalFile
                            if (outFile.parentFile == canonicalImagesRoot) {
                                FileOutputStream(outFile).use { out -> zip.copyTo(out) }
                                extractedPaths += "$IMAGES_PREFIX$fileName"
                            }
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val resolvedJson = requireNotNull(jsonPayload) {
            "ZIP archive does not contain $BACKUP_JSON_ENTRY."
        }
        ZipBackupContents(
            backupJson = resolvedJson,
            extractedImagePaths = extractedPaths,
        )
    }
}
