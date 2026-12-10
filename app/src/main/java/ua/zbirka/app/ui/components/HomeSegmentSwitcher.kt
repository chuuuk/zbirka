package ua.zbirka.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.ui.screens.HomeSegment
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Pure swipe resolution policy for the Recipes / Menus segmented tab switcher (JVM unit-testable).
 */
object HomeSegmentSwipePolicy {
    const val SWITCH_FRACTION_THRESHOLD = 0.25f

    fun computeIndicatorFraction(
        activeSegment: HomeSegment,
        dragOffsetPx: Float,
        halfWidthPx: Float,
    ): Float {
        val base = if (activeSegment == HomeSegment.RECIPES) 0f else 1f
        if (halfWidthPx <= 0f) return base
        return (base + dragOffsetPx / halfWidthPx).coerceIn(0f, 1f)
    }

    fun resolveTargetSegment(
        activeSegment: HomeSegment,
        totalDragPx: Float,
        halfWidthPx: Float,
    ): HomeSegment {
        val thresholdPx = (halfWidthPx * SWITCH_FRACTION_THRESHOLD).coerceAtLeast(16f)
        return when (activeSegment) {
            HomeSegment.RECIPES -> if (totalDragPx > thresholdPx) HomeSegment.MENUS else HomeSegment.RECIPES
            HomeSegment.MENUS -> if (totalDragPx < -thresholdPx) HomeSegment.RECIPES else HomeSegment.MENUS
        }
    }
}

/**
 * Shared Recipes / Menus segmented switcher with both tap selection and smooth horizontal
 * swipe gesture support. When [pageOffsetFraction] (0f..1f) is supplied by a HorizontalPager,
 * the sliding accent pill and tab label colors glide continuously in lockstep with page swipes
 * and programmatic tab animations.
 */
@Composable
fun HomeSegmentSwitcher(
    activeSegment: HomeSegment,
    onSelectSegment: (HomeSegment) -> Unit,
    modifier: Modifier = Modifier,
    pageOffsetFraction: Float? = null,
) {
    val colors = ZbirkaTheme.colors
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val halfWidthPx = (trackWidthPx / 2f).coerceAtLeast(1f)
    val fallbackTarget = if (activeSegment == HomeSegment.RECIPES) 0f else 1f

    val animatedFallbackFraction by animateFloatAsState(
        targetValue = if (isDragging) {
            HomeSegmentSwipePolicy.computeIndicatorFraction(
                activeSegment = activeSegment,
                dragOffsetPx = dragOffsetPx,
                halfWidthPx = halfWidthPx,
            )
        } else {
            fallbackTarget
        },
        animationSpec = tween(
            durationMillis = if (isDragging) 0 else ZbirkaMotion.TAB_TRANSITION_MS,
            easing = FastOutSlowInEasing,
        ),
        label = "home_segment_indicator",
    )

    val displayFraction = when {
        isDragging -> HomeSegmentSwipePolicy.computeIndicatorFraction(
            activeSegment = activeSegment,
            dragOffsetPx = dragOffsetPx,
            halfWidthPx = halfWidthPx,
        )
        pageOffsetFraction != null -> pageOffsetFraction.coerceIn(0f, 1f)
        else -> animatedFallbackFraction
    }

    val recipesContentColor = lerp(colors.onAccent, colors.ink, displayFraction)
    val menusContentColor = lerp(colors.ink, colors.onAccent, displayFraction)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(sizes.segmentedHeight)
            .clip(shapes.button)
            .background(colors.surfaceMuted)
            .border(sizes.borderThin, colors.blockBorder, shapes.button)
            .padding(spacing.xxs)
            .clipToBounds()
            .onSizeChanged { trackWidthPx = it.width.toFloat() }
            .pointerInput(activeSegment) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        isDragging = true
                        dragOffsetPx = 0f
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffsetPx += dragAmount
                    },
                    onDragEnd = {
                        val target = HomeSegmentSwipePolicy.resolveTargetSegment(
                            activeSegment = activeSegment,
                            totalDragPx = dragOffsetPx,
                            halfWidthPx = (trackWidthPx / 2f).coerceAtLeast(1f),
                        )
                        isDragging = false
                        dragOffsetPx = 0f
                        if (target != activeSegment) {
                            onSelectSegment(target)
                        }
                    },
                    onDragCancel = {
                        isDragging = false
                        dragOffsetPx = 0f
                    },
                )
            },
    ) {
        val pillWidth = maxWidth / 2
        // Sliding accent pill indicator strictly aligned to exact inner half-width
        Box(
            modifier = Modifier
                .width(pillWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    val travelPx = (size.width).coerceAtLeast(0f)
                    translationX = travelPx * displayFraction
                }
                .clip(shapes.iconControl)
                .background(colors.accent),
        )

        Row(modifier = Modifier.fillMaxSize()) {
            SegmentTabItem(
                label = stringResource(R.string.tab_recipes),
                icon = Icons.Rounded.Book,
                contentColor = recipesContentColor,
                onClick = { onSelectSegment(HomeSegment.RECIPES) },
                modifier = Modifier.weight(1f),
            )
            SegmentTabItem(
                label = stringResource(R.string.tab_menus),
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                contentColor = menusContentColor,
                onClick = { onSelectSegment(HomeSegment.MENUS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SegmentTabItem(
    label: String,
    icon: ImageVector,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(shapes.iconControl)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(sizes.iconSm),
        )
        Spacer(modifier = Modifier.width(spacing.xs))
        Text(
            text = label,
            style = typography.button,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.zbirkaMarquee(),
        )
    }
}
