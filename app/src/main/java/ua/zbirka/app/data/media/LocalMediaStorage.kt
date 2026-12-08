package ua.zbirka.app.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
