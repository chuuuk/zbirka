package ua.zbirka.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Compact intermediate bottom sheet shown before AI photo/video recognition so the user
 * can optionally paste a caption or recipe description (e.g., from TikTok / Reels / Shorts).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaImportCaptionSheet(
    isVideo: Boolean,
    mediaUris: List<Uri>,
    onRecognize: (captionText: String?) -> Unit,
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
    var previewBitmap by remember(mediaUris) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(mediaUris, isVideo) {
        val firstUri = mediaUris.firstOrNull() ?: return@LaunchedEffect
        previewBitmap = withContext(Dispatchers.IO) {
            runCatching {
                if (isVideo) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, firstUri)
                        retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                            ?: retriever.frameAtTime
                    } finally {
                        runCatching { retriever.release() }
                    }
                } else {
                    context.contentResolver.openInputStream(firstUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
            }.getOrNull()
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

            // Compact media preview row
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
                    val bmp = previewBitmap
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (isVideo) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(sizes.iconLg),
                        )
                    }
                    if (isVideo) {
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
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = if (isVideo) {
                            stringResource(R.string.media_import_video_badge)
                        } else {
                            stringResource(R.string.import_photos_summary, mediaUris.size)
                        },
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
                    .clickable {
                        onRecognize(captionText.trim().takeIf { it.isNotEmpty() })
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
