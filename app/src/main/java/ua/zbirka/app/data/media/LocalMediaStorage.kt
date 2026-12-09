package ua.zbirka.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Normalized crop box in 0..1000 coordinates: [yMin, xMin, yMax, xMax].
 */
data class NormalizedCropBox(
    val yMin: Int,
    val xMin: Int,
    val yMax: Int,
    val xMax: Int,
) {
    init {
        require(yMin in 0..1000 && xMin in 0..1000 && yMax in 0..1000 && xMax in 0..1000) {
            "Crop box coordinates must be within 0..1000."
        }
        require(yMax > yMin && xMax > xMin) {
            "Crop box must have positive width and height."
        }
    }
}

data class PixelRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

data class ImageDimensions(
    val width: Int,
    val height: Int,
)

object ImageGeometry {
    const val MAX_LONG_EDGE_PX = 1600

    /**
     * Converts a 0..1000 normalized crop box into pixel bounds on the original full-res source.
     */
    fun computePixelCropRect(
        sourceWidth: Int,
        sourceHeight: Int,
        cropBox: NormalizedCropBox,
    ): PixelRect {
        require(sourceWidth > 0 && sourceHeight > 0) { "Source dimensions must be positive." }
        val left = ((cropBox.xMin / 1000.0) * sourceWidth).roundToInt().coerceIn(0, sourceWidth - 1)
        val top = ((cropBox.yMin / 1000.0) * sourceHeight).roundToInt().coerceIn(0, sourceHeight - 1)
        val right = ((cropBox.xMax / 1000.0) * sourceWidth).roundToInt().coerceIn(left + 1, sourceWidth)
        val bottom = ((cropBox.yMax / 1000.0) * sourceHeight).roundToInt().coerceIn(top + 1, sourceHeight)
        return PixelRect(
            left = left,
            top = top,
            width = right - left,
            height = bottom - top,
        )
    }

    /**
     * Computes scaled dimensions ensuring max(width, height) <= [maxLongEdge] without upscaling.
     */
    fun computeScaledDimensions(
        width: Int,
        height: Int,
        maxLongEdge: Int = MAX_LONG_EDGE_PX,
    ): ImageDimensions {
        require(width > 0 && height > 0 && maxLongEdge > 0)
        val longest = max(width, height)
        if (longest <= maxLongEdge) {
            return ImageDimensions(width, height)
        }
        val scale = maxLongEdge.toDouble() / longest.toDouble()
        return ImageDimensions(
            width = (width * scale).roundToInt().coerceAtLeast(1),
            height = (height * scale).roundToInt().coerceAtLeast(1),
        )
    }
}

/**
 * Stores recipe images in app-private storage (filesDir/images/).
 * Always crops on the original full-resolution bitmap BEFORE downscaling to <= 1600px.
 */
class LocalMediaStorage(
    private val context: Context,
) : MediaProcessor {

    val imagesDir: File
        get() = File(context.filesDir, IMAGES_DIR_NAME).apply { mkdirs() }

    fun importAndProcessImage(
        sourceUri: Uri,
        cropBox: NormalizedCropBox? = null,
        maxLongEdge: Int = ImageGeometry.MAX_LONG_EDGE_PX,
        quality: Int = DEFAULT_JPEG_QUALITY,
    ): Result<String> = runCatching {
        val fullResBitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: error("Unable to decode image stream from URI.")

        try {
            processAndSaveBitmap(
                sourceBitmap = fullResBitmap,
                cropBox = cropBox,
                maxLongEdge = maxLongEdge,
                quality = quality,
            )
        } finally {
            if (!fullResBitmap.isRecycled) fullResBitmap.recycle()
        }
    }

    fun processAndSaveBitmap(
        sourceBitmap: Bitmap,
        cropBox: NormalizedCropBox? = null,
        maxLongEdge: Int = ImageGeometry.MAX_LONG_EDGE_PX,
        quality: Int = DEFAULT_JPEG_QUALITY,
    ): String {
        // Step 1: Crop on the original full-resolution source BEFORE downscaling.
        val cropped = if (cropBox != null) {
            val rect = ImageGeometry.computePixelCropRect(
                sourceWidth = sourceBitmap.width,
                sourceHeight = sourceBitmap.height,
                cropBox = cropBox,
            )
            Bitmap.createBitmap(sourceBitmap, rect.left, rect.top, rect.width, rect.height)
        } else {
            sourceBitmap
        }

        // Step 2: Downscale to <= maxLongEdge (default 1600px) preserving aspect ratio.
        val targetDims = ImageGeometry.computeScaledDimensions(
            width = cropped.width,
            height = cropped.height,
            maxLongEdge = maxLongEdge,
        )
        val finalBitmap = if (targetDims.width != cropped.width || targetDims.height != cropped.height) {
            Bitmap.createScaledBitmap(cropped, targetDims.width, targetDims.height, true)
        } else {
            cropped
        }

        val fileName = "${UUID.randomUUID()}.jpg"
        val outFile = File(imagesDir, fileName)
        FileOutputStream(outFile).use { out ->
            finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 95), out)
        }

        if (finalBitmap !== cropped && !finalBitmap.isRecycled) finalBitmap.recycle()
        if (cropped !== sourceBitmap && !cropped.isRecycled) cropped.recycle()

        return "$IMAGES_DIR_NAME/$fileName"
    }

    /**
     * Extracts a representative dish cover frame from a local video file (preferring the
     * finished-dish showcase portion around 75% of duration, falling back to 35%, 15%, or 0ms)
     * and persists it locally as a standard recipe cover image (<= 1600px long edge).
     */
    fun extractVideoCoverFrame(videoFile: File): Result<String> = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val candidateTimesUs = if (durationMs > 2_000L) {
                listOf(
                    (durationMs * 75L / 100L) * 1_000L,
                    (durationMs * 35L / 100L) * 1_000L,
                    (durationMs * 15L / 100L) * 1_000L,
                    0L,
                )
            } else {
                listOf(0L)
            }

            var chosenFrame: Bitmap? = null
            for (timeUs in candidateTimesUs) {
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs)
                if (frame != null && frame.width > 0 && frame.height > 0) {
                    chosenFrame = frame
                    break
                }
            }
            val bitmap = chosenFrame ?: error("Unable to extract representative frame from video.")
            try {
                processAndSaveBitmap(sourceBitmap = bitmap, cropBox = null)
            } finally {
                if (!bitmap.isRecycled) bitmap.recycle()
            }
        } finally {
            runCatching { retriever.release() }
        }
    }

    /**
     * Extracts a horizontal strip of candidate stop-frames (evenly spaced across the video
     * plus the final dish showcase shot) so the user can manually pick their favorite cover
     * frame on the import review screen.
     */
    fun extractVideoCandidateFrames(videoFile: File, maxFrames: Int = 7): List<String> = runCatching {
        val retriever = MediaMetadataRetriever()
        val savedPaths = mutableListOf<String>()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val fractions = if (durationMs > 2_000L) {
                listOf(0.12, 0.26, 0.40, 0.55, 0.70, 0.84, 0.94).take(maxFrames.coerceIn(1, 8))
            } else {
                listOf(0.0)
            }
            for (fraction in fractions) {
                val timeUs = (durationMs * fraction).toLong() * 1_000L
                val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs)
                if (frame != null && frame.width > 0 && frame.height > 0) {
                    try {
                        val path = processAndSaveBitmap(sourceBitmap = frame, cropBox = null)
                        savedPaths += path
                    } finally {
                        if (!frame.isRecycled) frame.recycle()
                    }
                }
            }
            savedPaths.distinct()
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrDefault(emptyList())

    fun resolveImageFile(relativePath: String): File? {
        val clean = relativePath.trim().removePrefix("/")
        if (clean.isEmpty() || clean.contains("..")) return null
        val file = File(context.filesDir, clean)
        return if (file.canonicalPath.startsWith(imagesDir.canonicalPath)) file else null
    }

    fun deleteImage(relativePath: String): Boolean {
        return resolveImageFile(relativePath)?.delete() ?: false
    }

    companion object {
        const val IMAGES_DIR_NAME = "images"
        const val DEFAULT_JPEG_QUALITY = 85
    }
}
