package ua.zbirka.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ua.zbirka.app.R
import ua.zbirka.app.data.ai.GeminiAiImportClient
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Compact intermediate staging bottom sheet shown before AI photo/video recognition:
 * supports up to 8 images with horizontal thumbnail strip, per-frame removal (×),
 * cover frame pinning ("Обкладинка"), "+ Ще фото" appending, and optional caption context.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaImportCaptionSheet(
    isVideo: Boolean,
    mediaUris: List<Uri>,
    onAddMorePhotos: (() -> Unit)? = null,
    onRemovePhotoAt: ((Int) -> Unit)? = null,
    onRecognize: (captionText: String?, pinnedCoverIndex: Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val scope = rememberCoroutineScope()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var captionText by remember { mutableStateOf("") }
    var pinnedCoverIndex by remember { mutableStateOf<Int?>(null) }
    val previewBitmaps = remember { mutableStateMapOf<Uri, Bitmap>() }

    LaunchedEffect(mediaUris, isVideo) {
        if (pinnedCoverIndex != null && pinnedCoverIndex!! >= mediaUris.size) {
            pinnedCoverIndex = null
        }
        mediaUris.forEach { uri ->
            if (uri !in previewBitmaps) {
                val decoded = withContext(Dispatchers.IO) {
                    runCatching {
                        if (isVideo) {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, uri)
                                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    ?: retriever.frameAtTime
                            } finally {
                                runCatching { retriever.release() }
                            }
                        } else {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                BitmapFactory.decodeStream(stream, null, opts)
                            }
                        }
                    }.getOrNull()
                }
                if (decoded != null) {
                    previewBitmaps[uri] = decoded
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetMediumTop,
        containerColor = colors.surface,
        scrimColor = colors.scrim,
        contentWindowInsets = { WindowInsets.ime },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.screenHorizontal)
                .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.media_import_caption_title),
                    style = typography.sectionHeading,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .size(sizes.stepBadge)
                        .clip(shapes.chip)
                        .background(colors.surfaceMuted)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(sizes.iconSm),
                    )
                }
            }

            if (isVideo) {
                val firstUri = mediaUris.firstOrNull()
                val bmp = firstUri?.let { previewBitmaps[it] }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shapes.card)
                        .background(colors.background)
                        .border(sizes.borderThin, colors.cardBorder, shapes.card)
                        .padding(spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.framePickerThumbSize)
                            .clip(shapes.button)
                            .background(colors.surfaceMuted)
                            .border(sizes.borderThin, colors.blockBorder, shapes.button),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(sizes.iconLg),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(spacing.xxs)
                                .clip(shapes.badge)
                                .background(colors.surface.copy(alpha = 0.9f))
                                .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.media_import_video_badge),
                                style = typography.overline,
                                color = colors.ink,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                    ) {
                        Text(
                            text = stringResource(R.string.media_import_video_badge),
                            style = typography.cardTitle,
                            color = colors.ink,
                        )
                        Text(
                            text = stringResource(R.string.media_import_caption_helper),
                            style = typography.caption,
                            color = colors.inkMuted,
                        )
                    }
                }
            } else {
                // Multi-photo horizontal thumbnail strip with remove (×), Cover pin, and "+ Ще фото"
                Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        mediaUris.forEachIndexed { idx, uri ->
                            val isPinnedCover = pinnedCoverIndex == idx
                            val bmp = previewBitmaps[uri]
                            Box(
                                modifier = Modifier
                                    .size(sizes.framePickerThumbSize)
                                    .clip(shapes.button)
                                    .background(colors.surfaceMuted)
                                    .border(
                                        width = if (isPinnedCover) sizes.borderAccent else sizes.borderThin,
                                        color = if (isPinnedCover) colors.accent else colors.blockBorder,
                                        shape = shapes.button,
                                    )
                                    .clickable {
                                        pinnedCoverIndex = if (isPinnedCover) null else idx
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                // Top-right remove (×) when > 1 image
                                if (mediaUris.size > 1 && onRemovePhotoAt != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(spacing.xxs)
                                            .size(sizes.iconMd)
                                            .clip(CircleShape)
                                            .background(colors.surface.copy(alpha = 0.9f))
                                            .clickable {
                                                if (pinnedCoverIndex == idx) pinnedCoverIndex = null
                                                else if (pinnedCoverIndex != null && pinnedCoverIndex!! > idx) {
                                                    pinnedCoverIndex = pinnedCoverIndex!! - 1
                                                }
                                                onRemovePhotoAt(idx)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_remove_item),
                                            tint = colors.ink,
                                            modifier = Modifier.size(sizes.iconSm),
                                        )
                                    }
                                }
                                // Bottom-left Cover star pill
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(spacing.xxs)
                                        .clip(shapes.chip)
                                        .background(
                                            if (isPinnedCover) colors.accent else colors.surface.copy(alpha = 0.88f),
                                        )
                                        .padding(horizontal = spacing.xs, vertical = spacing.xxs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = if (isPinnedCover) colors.onAccent else colors.accent,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                    if (isPinnedCover) {
                                        Text(
                                            text = stringResource(R.string.media_import_cover_badge),
                                            style = typography.overline,
                                            color = colors.onAccent,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        if (onAddMorePhotos != null && mediaUris.size < GeminiAiImportClient.MAX_PHOTOS) {
                            Column(
                                modifier = Modifier
                                    .size(sizes.framePickerThumbSize)
                                    .clip(shapes.button)
                                    .background(colors.mascotButtonBackground)
                                    .border(sizes.borderThin, colors.mascotBadgeBorder, shapes.button)
                                    .clickable(onClick = onAddMorePhotos)
                                    .padding(spacing.xs),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.media_import_add_more_photos),
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconMd),
                                )
                                Text(
                                    text = stringResource(R.string.media_import_add_more_photos),
                                    style = typography.overline,
                                    color = colors.accent,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.import_photos_summary, mediaUris.size),
                        style = typography.caption,
                        color = colors.inkMuted,
                    )
                }
            }

            // Optional recipe description / caption field
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.freeTextIngredientsMinHeight)
                    .clip(shapes.button)
                    .background(colors.background)
                    .border(sizes.borderThin, colors.blockBorder, shapes.button)
                    .padding(spacing.md),
                contentAlignment = Alignment.TopStart,
            ) {
                if (captionText.isEmpty()) {
                    Text(
                        text = stringResource(R.string.media_import_caption_hint),
                        style = typography.body,
                        color = colors.inkMuted,
                    )
                }
                BasicTextField(
                    value = captionText,
                    onValueChange = { captionText = it },
                    textStyle = typography.body.copy(color = colors.ink),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                scope.launch { runCatching { sheetState.expand() } }
                            }
                        },
                )
            }

            // Primary "Recognize" pill button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.primaryActionHeight)
                    .clip(shapes.chip)
                    .background(colors.accent)
                    .clickable(enabled = mediaUris.isNotEmpty()) {
                        onRecognize(captionText.trim().takeIf { it.isNotEmpty() }, pinnedCoverIndex)
                    }
                    .padding(horizontal = spacing.lg, vertical = spacing.sm),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SparkleStrawberryIcon(
                    tint = colors.onAccent,
                    size = sizes.iconMd,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(
                    text = stringResource(R.string.media_import_recognize_action),
                    style = typography.button,
                    color = colors.onAccent,
                )
            }
        }
    }
}
