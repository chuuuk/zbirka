package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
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
 * Compact anchored dropdown list of simple AI action buttons strictly styled in Zbirka theme tokens
 * (zero Material You). Anchors near the bottom-right AI button on Home or top-right AI button
 * in Manual Recipe creation.
 */
@Composable
fun AiActionSheet(
    anchor: AiMenuAnchor = AiMenuAnchor.BOTTOM_END,
    onDismiss: () -> Unit,
    onOpenCookingChat: () -> Unit,
    onOpenAiMenu: () -> Unit,
    onVoiceImport: () -> Unit,
    onPhotoImport: () -> Unit,
    onVideoImport: () -> Unit,
    onLinkOrTextImport: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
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
        Column(
            modifier = anchorModifier
                .width(sizes.aiDropdownWidth)
                .clip(shapes.card)
                .background(colors.surface)
                .border(sizes.borderThin, colors.outline, shapes.card)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(spacing.xs),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            AiDropdownActionButton(
                icon = Icons.Rounded.AutoAwesome,
                label = stringResource(R.string.ai_chat_title),
                highlighted = true,
                onClick = onOpenCookingChat,
            )
            AiDropdownActionButton(
                icon = Icons.Rounded.Mic,
                label = stringResource(R.string.create_tile_voice),
                onClick = onVoiceImport,
            )
            AiDropdownActionButton(
                icon = Icons.Rounded.PhotoCamera,
                label = stringResource(R.string.create_tile_photo),
                onClick = onPhotoImport,
            )
            AiDropdownActionButton(
                icon = Icons.Rounded.Videocam,
                label = stringResource(R.string.create_tile_video),
                onClick = onVideoImport,
            )
            AiDropdownActionButton(
                icon = Icons.Rounded.Link,
                label = stringResource(R.string.quick_chip_link),
                onClick = onLinkOrTextImport,
            )
            AiDropdownActionButton(
                icon = Icons.Rounded.CalendarMonth,
                label = stringResource(R.string.quick_chip_ai_menu),
                onClick = onOpenAiMenu,
            )
        }
    }
}

@Composable
private fun AiDropdownActionButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) colors.onAccent else colors.ink,
            modifier = Modifier.size(sizes.iconSm),
        )
        Spacer(modifier = Modifier.width(spacing.sm))
        Text(
            text = label,
            style = typography.bodyMedium,
            color = if (highlighted) colors.onAccent else colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
