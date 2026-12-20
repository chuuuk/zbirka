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
 * Packages and unpacks Zbirka ZIP backups (`backup.json` + `covers/` recipe cover images).
 * Also extracts legacy `images/` entries for full backward compatibility and enforces strict
 * path traversal protection when extracting entries.
 */
object ZipBackupArchiver {

    const val BACKUP_JSON_ENTRY = "backup.json"
    const val COVERS_PREFIX = "covers/"
    private const val LEGACY_IMAGES_PREFIX = "images/"

    fun isZipArchive(bytes: ByteArray): Boolean =
        bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            ((bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()) ||
                (bytes[2] == 0x05.toByte() && bytes[3] == 0x06.toByte()) ||
                (bytes[2] == 0x07.toByte() && bytes[3] == 0x08.toByte()))

    fun writeZip(
        backupJson: String,
        imageFiles: Map<String, File>,
        outputStream: OutputStream,
    ) {
        ZipOutputStream(outputStream).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
            zip.write(backupJson.toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            for ((rawPath, file) in imageFiles) {
                if (!file.exists() || !file.isFile) continue
                val cleanPath = rawPath.trim().removePrefix("/")
                if (cleanPath.contains("..")) continue
                val fileName = cleanPath.substringAfterLast('/')
                if (fileName.isBlank() || '\\' in fileName) continue
                val cleanEntry = "$COVERS_PREFIX$fileName"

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
                    } else if (
                        (entryName.startsWith(COVERS_PREFIX) || entryName.startsWith(LEGACY_IMAGES_PREFIX)) &&
                        !entryName.contains("..")
                    ) {
                        val fileName = when {
                            entryName.startsWith(COVERS_PREFIX) -> entryName.removePrefix(COVERS_PREFIX)
                            else -> entryName.removePrefix(LEGACY_IMAGES_PREFIX)
                        }
                        if (fileName.isNotBlank() && '/' !in fileName && '\\' !in fileName) {
                            val outFile = File(canonicalImagesRoot, fileName).canonicalFile
                            if (outFile.parentFile == canonicalImagesRoot) {
                                FileOutputStream(outFile).use { out -> zip.copyTo(out) }
                                extractedPaths += "$LEGACY_IMAGES_PREFIX$fileName"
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
