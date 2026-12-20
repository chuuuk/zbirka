package ua.zbirka.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Lightweight dashed label divider (`--- Section ---`) used for ingredient and step sections.
 * Uses strictly Zbirka theme tokens.
 */
@Composable
fun DashedLabelDivider(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(sizes.borderThin),
        ) {
            val dash = spacing.xs.toPx()
            val gap = spacing.xxs.toPx()
            drawLine(
                color = colors.blockBorder,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = size.height,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f),
            )
        }
        Text(
            text = label,
            style = typography.caption,
            color = colors.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Canvas(
            modifier = Modifier
                .weight(1f)
                .height(sizes.borderThin),
        ) {
            val dash = spacing.xs.toPx()
            val gap = spacing.xxs.toPx()
            drawLine(
                color = colors.blockBorder,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = size.height,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap), 0f),
            )
        }
    }
}
