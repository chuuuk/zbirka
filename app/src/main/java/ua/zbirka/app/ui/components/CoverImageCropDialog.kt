package ua.zbirka.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.zbirka.app.R
import ua.zbirka.app.data.media.LocalMediaStorage
import ua.zbirka.app.data.media.NormalizedCropBox
import ua.zbirka.app.ui.theme.ZbirkaTheme
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure pan-and-zoom crop math mapping interactive viewport transform into
 * a [NormalizedCropBox] (0..1000) on the original full-resolution bitmap.
 */
object CoverCropMath {

    fun clampOffset(
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        imageWidth: Int,
        imageHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
    ): Pair<Float, Float> {
        if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0f || viewportHeight <= 0f) {
            return 0f to 0f
        }
        val safeScale = scale.coerceIn(1f, 4f)
        val baseScale = max(viewportWidth / imageWidth.toFloat(), viewportHeight / imageHeight.toFloat())
        val dispW = imageWidth * baseScale * safeScale
        val dispH = imageHeight * baseScale * safeScale
        val maxX = max(0f, (dispW - viewportWidth) / 2f)
        val maxY = max(0f, (dispH - viewportHeight) / 2f)
        return offsetX.coerceIn(-maxX, maxX) to offsetY.coerceIn(-maxY, maxY)
    }

    fun computeNormalizedCropBox(
        offsetX: Float,
        offsetY: Float,
        scale: Float,
        imageWidth: Int,
        imageHeight: Int,
        viewportWidth: Float,
        viewportHeight: Float,
    ): NormalizedCropBox {
        if (imageWidth <= 0 || imageHeight <= 0 || viewportWidth <= 0f || viewportHeight <= 0f) {
            return NormalizedCropBox(0, 0, 1000, 1000)
        }
        val safeScale = scale.coerceIn(1f, 4f)
        val baseScale = max(viewportWidth / imageWidth.toFloat(), viewportHeight / imageHeight.toFloat())
        val dispW = imageWidth * baseScale * safeScale
        val dispH = imageHeight * baseScale * safeScale
        val (clampedX, clampedY) = clampOffset(
            offsetX = offsetX,
            offsetY = offsetY,
            scale = safeScale,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            viewportWidth = viewportWidth,
            viewportHeight = viewportHeight,
        )
        val leftPx = (dispW - viewportWidth) / 2f - clampedX
        val topPx = (dispH - viewportHeight) / 2f - clampedY
        val xmin = ((leftPx / dispW) * 1000f).roundToInt().coerceIn(0, 998)
        val ymin = ((topPx / dispH) * 1000f).roundToInt().coerceIn(0, 998)
        val xmax = (((leftPx + viewportWidth) / dispW) * 1000f).roundToInt().coerceIn(xmin + 1, 1000)
        val ymax = (((topPx + viewportHeight) / dispH) * 1000f).roundToInt().coerceIn(ymin + 1, 1000)
        return NormalizedCropBox(yMin = ymin, xMin = xmin, yMax = ymax, xMax = xmax)
    }
}

/**
 * Interactive pan-and-zoom cover crop modal for extracted video frames, gallery picks, and URL images.
 * Applies crop coordinates directly to the full-resolution source file before saving.
 */
@Composable
fun CoverImageCropDialog(
    sourceRelativePath: String,
    onDismiss: () -> Unit,
    onCroppedPathSaved: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val sourceFile = remember(sourceRelativePath) {
        File(context.filesDir, sourceRelativePath.trim().removePrefix("/"))
    }
    val previewBitmap = remember(sourceRelativePath) {
        if (sourceFile.exists()) {
            runCatching { BitmapFactory.decodeFile(sourceFile.absolutePath) }.getOrNull()
        } else {
            null
        }
    }
    val imageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }

    var scale by remember(sourceRelativePath) { mutableFloatStateOf(1f) }
    var offsetX by remember(sourceRelativePath) { mutableFloatStateOf(0f) }
    var offsetY by remember(sourceRelativePath) { mutableFloatStateOf(0f) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal)
                .clip(shapes.card)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, shapes.card)
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.cover_crop_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Box(
                    modifier = Modifier
                        .size(sizes.stepBadge)
                        .clip(shapes.iconControl)
                        .background(colors.surfaceMuted)
                        .clickable(enabled = !isSaving, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = colors.ink,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                }
            }

            Text(
                text = stringResource(R.string.cover_crop_hint),
                style = typography.caption,
                color = colors.inkMuted,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .clip(shapes.card)
                    .background(colors.background)
                    .border(sizes.borderAccent, colors.accent, shapes.card)
                    .onSizeChanged { viewportSize = it }
                    .pointerInput(previewBitmap, viewportSize) {
                        val imgW = previewBitmap?.width ?: return@pointerInput
                        val imgH = previewBitmap.height
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 4f)
                            val (clampedX, clampedY) = CoverCropMath.clampOffset(
                                offsetX = offsetX + pan.x,
                                offsetY = offsetY + pan.y,
                                scale = nextScale,
                                imageWidth = imgW,
                                imageHeight = imgH,
                                viewportWidth = viewportSize.width.toFloat(),
                                viewportHeight = viewportSize.height.toFloat(),
                            )
                            scale = nextScale
                            offsetX = clampedX
                            offsetY = clampedY
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val bmp = previewBitmap
                if (imageBitmap != null && bmp != null && viewportSize.width > 0 && viewportSize.height > 0) {
                    val density = LocalDensity.current
                    val baseScale = max(
                        viewportSize.width.toFloat() / bmp.width.toFloat(),
                        viewportSize.height.toFloat() / bmp.height.toFloat(),
                    )
                    val dispWidthDp = with(density) { (bmp.width * baseScale).toDp() }
                    val dispHeightDp = with(density) { (bmp.height * baseScale).toDp() }
                    val (safeOffsetX, safeOffsetY) = CoverCropMath.clampOffset(
                        offsetX = offsetX,
                        offsetY = offsetY,
                        scale = scale,
                        imageWidth = bmp.width,
                        imageHeight = bmp.height,
                        viewportWidth = viewportSize.width.toFloat(),
                        viewportHeight = viewportSize.height.toFloat(),
                    )
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .requiredSize(width = dispWidthDp, height = dispHeightDp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = safeOffsetX
                                translationY = safeOffsetY
                            },
                    )
                } else if (imageBitmap != null) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(0.42f)
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.button)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.blockBorder, shapes.button)
                        .clickable(enabled = !isSaving) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = colors.ink,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xxs))
                    Text(
                        text = stringResource(R.string.cover_crop_reset),
                        style = typography.chip,
                        color = colors.ink,
                        maxLines = 1,
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(0.58f)
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.button)
                        .background(colors.accent)
                        .clickable(enabled = !isSaving && previewBitmap != null && viewportSize.width > 0) {
                            val bmp = previewBitmap ?: return@clickable
                            isSaving = true
                            val cropBox = CoverCropMath.computeNormalizedCropBox(
                                offsetX = offsetX,
                                offsetY = offsetY,
                                scale = scale,
                                imageWidth = bmp.width,
                                imageHeight = bmp.height,
                                viewportWidth = viewportSize.width.toFloat(),
                                viewportHeight = viewportSize.height.toFloat(),
                            )
                            scope.launch {
                                val savedRelPath = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val freshFullBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath)
                                            ?: return@runCatching null
                                        try {
                                            LocalMediaStorage(context).processAndSaveBitmap(
                                                sourceBitmap = freshFullBitmap,
                                                cropBox = cropBox,
                                            )
                                        } finally {
                                            if (!freshFullBitmap.isRecycled) freshFullBitmap.recycle()
                                        }
                                    }.getOrNull()
                                }
                                isSaving = false
                                if (savedRelPath != null) {
                                    onCroppedPathSaved(savedRelPath)
                                }
                                onDismiss()
                            }
                        }
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                    Spacer(modifier = Modifier.width(spacing.xxs))
                    Text(
                        text = stringResource(R.string.cover_crop_apply),
                        style = typography.button,
                        color = colors.onAccent,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
