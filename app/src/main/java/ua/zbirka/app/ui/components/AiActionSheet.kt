package ua.zbirka.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

enum class AiMenuAnchor {
    BOTTOM_END,
    TOP_END,
}

/**
 * Compact anchored popover menu above the left "+ Add recipe" button on Home:
 * 1) Create manually
 * 2) Paste text (AI)
 */
@Composable
fun AddRecipeActionSheet(
    onDismiss: () -> Unit,
    onCreateManually: () -> Unit,
    onPasteTextAi: () -> Unit,
    hasApiKey: Boolean = true,
    onOpenSettings: () -> Unit = {},
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomStart,
    ) {
        Surface(
            modifier = Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = spacing.screenHorizontal)
                .padding(bottom = sizes.aiDropdownBottomOffset)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = shapes.card,
            color = colors.surface,
            shadowElevation = sizes.dropdownElevation,
            border = BorderStroke(sizes.borderThin, colors.outline),
        ) {
            Column(
                modifier = Modifier.padding(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                if (!hasApiKey) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shapes.button)
                            .background(colors.warningContainer)
                            .padding(spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(spacing.xs),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = colors.onWarning,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                            Text(
                                text = stringResource(R.string.ai_not_connected_title),
                                style = typography.cardTitle,
                                color = colors.onWarning,
                            )
                        }
                        Text(
                            text = stringResource(R.string.ai_not_connected_quick_add_body),
                            style = typography.caption,
                            color = colors.onWarning,
                        )
                        Box(
                            modifier = Modifier
                                .clip(shapes.chip)
                                .background(colors.accent)
                                .clickable(onClick = onOpenSettings)
                                .padding(horizontal = spacing.md, vertical = spacing.xs),
                        ) {
                            Text(
                                text = stringResource(R.string.ai_not_connected_open_settings),
                                style = typography.caption,
                                color = colors.onAccent,
                            )
                        }
                    }
                }
                PopoverActionButton(
                    label = stringResource(R.string.add_popover_manual),
                    icon = Icons.Rounded.Edit,
                    highlighted = false,
                    onClick = onCreateManually,
                )
                PopoverActionButton(
                    label = stringResource(R.string.ai_option_text_or_link_short),
                    icon = if (hasApiKey) null else Icons.Outlined.Lock,
                    useSparkleMascot = hasApiKey,
                    highlighted = hasApiKey,
                    onClick = if (hasApiKey) onPasteTextAi else onOpenSettings,
                )
            }
        }
    }
}

/**
 * Compact anchored popover menu for the right AI mascot button on Home (or top-right in Editor)
 * with four focused actions: Culinary chat, By voice, Photo or video, and From link.
 */
@Composable
fun AiActionSheet(
    anchor: AiMenuAnchor = AiMenuAnchor.BOTTOM_END,
    onDismiss: () -> Unit,
    onOpenCookingChat: () -> Unit,
    onVoiceImport: () -> Unit,
    onTakePhotoImport: () -> Unit = {},
    onPhotoOrVideoImport: () -> Unit,
    onLinkImport: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    val alignment = when (anchor) {
        AiMenuAnchor.BOTTOM_END -> Alignment.BottomEnd
        AiMenuAnchor.TOP_END -> Alignment.TopEnd
    }

    val anchorModifier = when (anchor) {
        AiMenuAnchor.BOTTOM_END -> Modifier
            .navigationBarsPadding()
            .padding(end = spacing.screenHorizontal, bottom = sizes.aiDropdownBottomOffset)
        AiMenuAnchor.TOP_END -> Modifier
            .statusBarsPadding()
            .padding(end = spacing.screenHorizontal, top = sizes.aiDropdownTopOffset)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = alignment,
    ) {
        Surface(
            modifier = anchorModifier
                .width(sizes.aiDropdownWidth)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
            shape = shapes.card,
            color = colors.surface,
            shadowElevation = sizes.dropdownElevation,
            border = BorderStroke(sizes.borderThin, colors.outline),
        ) {
            Column(
                modifier = Modifier.padding(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xxs),
            ) {
                PopoverActionButton(
                    label = stringResource(R.string.ai_chat_title),
                    useSparkleMascot = true,
                    highlighted = true,
                    onClick = onOpenCookingChat,
                )
                PopoverActionButton(
                    label = stringResource(R.string.create_tile_voice),
                    icon = Icons.Rounded.Mic,
                    onClick = onVoiceImport,
                )
                PopoverActionButton(
                    label = stringResource(R.string.ai_popover_take_photo),
                    icon = Icons.Rounded.PhotoCamera,
                    onClick = onTakePhotoImport,
                )
                PopoverActionButton(
                    label = stringResource(R.string.ai_popover_photo_or_video),
                    icon = Icons.Rounded.PhotoLibrary,
                    onClick = onPhotoOrVideoImport,
                )
                PopoverActionButton(
                    label = stringResource(R.string.quick_chip_link),
                    icon = Icons.Rounded.Link,
                    onClick = onLinkImport,
                )
            }
        }
    }
}

@Composable
private fun PopoverActionButton(
    label: String,
    icon: ImageVector? = null,
    useSparkleMascot: Boolean = false,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val tint = if (highlighted) colors.onAccent else colors.ink

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = sizes.minTouchTarget)
            .clip(shapes.iconControl)
            .background(if (highlighted) colors.accent else colors.surfaceMuted)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.sm, vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (useSparkleMascot) {
            SparkleStrawberryIcon(
                tint = tint,
                size = sizes.iconMd,
            )
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(sizes.iconSm),
            )
        }
        Spacer(modifier = Modifier.width(spacing.sm))
        Text(
            text = label,
            style = typography.bodyMedium,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
