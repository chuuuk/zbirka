package ua.zbirka.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Smooth marquee modifier with a pause delay after each cycle for overflowing single-line labels.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.zbirkaMarquee(): Modifier = this.basicMarquee(
    iterations = Int.MAX_VALUE,
    repeatDelayMillis = 2200,
    initialDelayMillis = 1200,
)

/**
 * Right-to-left swipe-to-delete container revealing an inline rounded Delete action button.
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val spacing = ZbirkaTheme.spacing
    val density = LocalDensity.current

    val revealWidthPx = with(density) { sizes.swipeDeleteWidth.toPx() }
    var targetOffsetPx by remember { mutableFloatStateOf(0f) }
    val animatedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = tween(ZbirkaMotion.MICRO_TRANSITION_MS),
        label = "swipe_delete_offset",
    )
    val currentOffset = if (abs(animatedOffsetPx) < 1f) 0f else animatedOffsetPx

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shapes.card)
            .clipToBounds(),
    ) {
        // Compact Delete action button matching the bottom AI button size, vertically centered to the right
        // Drawn FIRST (behind card) and composed strictly when swiped left past -24f threshold
        if (currentOffset < -24f) {
            val deleteProgress = ((abs(currentOffset) - 24f) / (revealWidthPx - 24f).coerceAtLeast(1f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = spacing.xxs)
                    .size(sizes.primaryActionHeight)
                    .graphicsLayer {
                        alpha = deleteProgress
                        scaleX = 0.7f + 0.3f * deleteProgress
                        scaleY = 0.7f + 0.3f * deleteProgress
                    }
                    .clip(shapes.buttonLarge)
                    .background(colors.accent)
                    .clickable {
                        targetOffsetPx = 0f
                        onDelete()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = colors.onAccent,
                    modifier = Modifier.size(sizes.iconMd),
                )
            }
        }

        // Foreground swipeable card content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(currentOffset.roundToInt(), 0) }
                .pointerInput(revealWidthPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            targetOffsetPx = if (targetOffsetPx < -revealWidthPx * 0.45f) {
                                -revealWidthPx
                            } else {
                                0f
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            targetOffsetPx = (targetOffsetPx + dragAmount).coerceIn(-revealWidthPx, 0f)
                        },
                    )
                },
        ) {
            content()
        }
    }
}
