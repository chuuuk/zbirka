package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Standardized compact action/form screen header used across:
 * Settings, Engineering Menu, Culinary Chat, Shopping List, New/Edit Recipe, and New Menu.
 *
 * Layout: 48dp circular back button on the left, vertically centered single-line title
 * (20–22sp Bold, maxLines = 1, ellipsis), and at most one trailing action slot on the right.
 */
@Composable
fun ZbirkaTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    applyHorizontalPadding: Boolean = true,
    trailingAction: (@Composable RowScope.() -> Unit)? = null,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (applyHorizontalPadding) {
                    Modifier.padding(horizontal = spacing.screenHorizontal, vertical = spacing.sm)
                } else {
                    Modifier.padding(vertical = spacing.xs)
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.minTouchTarget)
                .clip(CircleShape)
                .background(colors.surface)
                .border(sizes.borderThin, colors.cardBorder, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = colors.ink,
                modifier = Modifier.size(sizes.iconMd),
            )
        }

        Text(
            text = title,
            style = typography.sectionHeading,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (trailingAction != null) {
            trailingAction()
        }
    }
}
