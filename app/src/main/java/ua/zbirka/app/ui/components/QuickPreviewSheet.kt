package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.Recipe
import ua.zbirka.app.ui.theme.ZbirkaTheme

private const val HALF_HEIGHT_FRACTION = 0.58f
private const val SWIPE_TRIGGER_PX = 80f

/**
 * Pure gesture policy for Quick Preview sheet (JVM unit-testable):
 * Only upward drags on the dedicated top handle/header zone expand into RecipeDetailScreen;
 * scrolling or dragging the sheet body never triggers navigation.
 */
object QuickPreviewGesturePolicy {
    fun shouldExpandFromHeaderDrag(dragDeltaY: Float): Boolean = dragDeltaY < -SWIPE_TRIGGER_PX * 0.7f
    fun shouldDismissFromHeaderDrag(dragDeltaY: Float): Boolean = dragDeltaY > SWIPE_TRIGGER_PX * 0.7f
}

/**
 * Half-height Quick Preview sheet showing cover photo and description only.
 * Blocks all background scroll propagation while open, and transitions to full
 * RecipeDetailScreen strictly when dragging upward on the top handle/header area.
 */
@Composable
fun QuickPreviewSheet(
    recipe: Recipe,
    onDismiss: () -> Unit,
    onOpenRecipe: (Recipe) -> Unit,
    onStartCookMode: (Recipe) -> Unit,
    onAddToCollection: ((Recipe) -> Unit)? = null,
    onToggleFavorite: ((Recipe) -> Unit)? = null,
    sheetModifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val scrollState = rememberScrollState()
    var handleDragY by remember { mutableFloatStateOf(0f) }

    // Consume all residual scroll/fling deltas so the underlying Home page never scrolls while Quick Preview is open.
    val blockBackgroundScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = available

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, _ -> }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            modifier = sheetModifier
                .fillMaxWidth()
                .fillMaxHeight(HALF_HEIGHT_FRACTION)
                .clip(shapes.sheetTop)
                .background(colors.background)
                .border(sizes.borderThin, colors.cardBorder, shapes.sheetTop)
                .nestedScroll(blockBackgroundScrollConnection)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, _ -> }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Dedicated top drag handle & header zone: ONLY dragging upward here opens full RecipeDetailScreen
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(recipe.id) {
                            detectVerticalDragGestures(
                                onDragStart = { handleDragY = 0f },
                                onDragEnd = {
                                    when {
                                        QuickPreviewGesturePolicy.shouldExpandFromHeaderDrag(handleDragY) ->
                                            onOpenRecipe(recipe)
                                        QuickPreviewGesturePolicy.shouldDismissFromHeaderDrag(handleDragY) ->
                                            onDismiss()
                                    }
                                    handleDragY = 0f
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    handleDragY += dragAmount
                                },
                            )
                        }
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(top = spacing.sm, bottom = spacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = sizes.sheetHandleWidth, height = sizes.sheetHandleHeight)
                            .clip(shapes.chip)
                            .background(colors.outlineStrong),
                    )
                    Spacer(modifier = Modifier.height(spacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Text(
                            text = recipe.title,
                            style = typography.sectionHeading,
                            color = colors.ink,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (onAddToCollection != null) {
                            Row(
                                modifier = Modifier
                                    .clip(shapes.chip)
                                    .background(colors.surfaceMuted)
                                    .border(sizes.borderThin, colors.cardBorder, shapes.chip)
                                    .clickable { onAddToCollection(recipe) }
                                    .padding(horizontal = spacing.sm, vertical = spacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CreateNewFolder,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(sizes.iconSm),
                                )
                                Text(
                                    text = stringResource(R.string.quick_preview_add_to_collection),
                                    style = typography.caption,
                                    color = colors.ink,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Body content: Photo & Description (crisp and fully readable above pinned actions)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .nestedScroll(blockBackgroundScrollConnection)
                        .verticalScroll(scrollState)
                        .padding(horizontal = spacing.screenHorizontal)
                        .padding(top = spacing.xs, bottom = spacing.md),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(sizes.quickPreviewCoverHeight)
                            .clip(shapes.card),
                    ) {
                        RecipeCoverArtwork(
                            recipe = recipe,
                            modifier = Modifier.fillMaxSize(),
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (recipe.totalTimeMinutes > 0) {
                                PreviewMetaPill(
                                    text = stringResource(R.string.meta_minutes, recipe.totalTimeMinutes),
                                )
                            }
                            PreviewMetaPill(
                                text = pluralStringResource(
                                    R.plurals.servings_count_plural,
                                    recipe.servings,
                                    recipe.servings,
                                ),
                            )
                        }

                        // Bottom-right quick-action buttons: Add to Section (BookmarkAdd) + Toggle Favorite
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(spacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            if (onAddToCollection != null) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.quickPreviewActionSize)
                                        .clip(shapes.iconControl)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                                        .clickable { onAddToCollection(recipe) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkAdd,
                                        contentDescription = stringResource(R.string.quick_preview_add_to_collection),
                                        tint = colors.ink,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }
                            if (onToggleFavorite != null) {
                                Box(
                                    modifier = Modifier
                                        .size(sizes.quickPreviewActionSize)
                                        .clip(shapes.iconControl)
                                        .background(colors.surface)
                                        .border(sizes.borderThin, colors.cardBorder, shapes.iconControl)
                                        .clickable { onToggleFavorite(recipe) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (recipe.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = stringResource(R.string.filter_favorites),
                                        tint = if (recipe.isFavorite) colors.accent else colors.ink,
                                        modifier = Modifier.size(sizes.iconSm),
                                    )
                                }
                            }
                        }
                    }

                    if (recipe.description.isNotBlank()) {
                        Spacer(modifier = Modifier.height(spacing.md))
                        Text(
                            text = recipe.description,
                            style = typography.body,
                            color = colors.ink,
                            maxLines = 3,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = spacing.md),
                        )
                    }
                }

                // Crisp divider + pinned bottom action bar (no obscuring bottom fade over description text)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(sizes.borderThin)
                        .background(colors.cardBorder),
                )

                val isLargeFont = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                if (isLargeFont) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.surfaceMuted)
                                .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                                .clickable { onOpenRecipe(recipe) }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.action_open_recipe),
                                style = typography.button,
                                color = colors.ink,
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable { onStartCookMode(recipe) }
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                            Spacer(modifier = Modifier.width(spacing.xxs))
                            Text(
                                text = stringResource(R.string.action_cook),
                                style = typography.button,
                                color = colors.onAccent,
                                maxLines = 2,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.background)
                            .navigationBarsPadding()
                            .padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.surfaceMuted)
                                .border(sizes.borderThin, colors.outline, shapes.buttonLarge)
                                .clickable { onOpenRecipe(recipe) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.action_open_recipe),
                                style = typography.button,
                                color = colors.ink,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = sizes.primaryActionHeight)
                                .clip(shapes.buttonLarge)
                                .background(colors.accent)
                                .clickable { onStartCookMode(recipe) }
                                .padding(horizontal = spacing.sm, vertical = spacing.xs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(sizes.iconMd),
                            )
                            Spacer(modifier = Modifier.width(spacing.xxs))
                            Text(
                                text = stringResource(R.string.action_cook),
                                style = typography.button,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewMetaPill(text: String) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .clip(shapes.chip)
            .background(colors.surface)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
    ) {
        Text(
            text = text,
            style = typography.chip,
            color = colors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}
