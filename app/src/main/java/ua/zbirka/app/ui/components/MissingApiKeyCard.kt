package ua.zbirka.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Compact, theme-token-styled localized card shown whenever Gemini API key is missing,
 * providing direct access to Settings and an optional Retry action.
 */
@Composable
fun MissingApiKeyCard(
    onOpenSettings: () -> Unit,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(colors.surface)
            .border(sizes.borderThin, colors.outline, shapes.card)
            .padding(spacing.md),
        verticalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.iconControl)
                    .clip(shapes.iconControl)
                    .background(colors.bannerBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.sparkleIcon,
                    modifier = Modifier.size(sizes.iconMd),
                )
            }
            Spacer(modifier = Modifier.width(spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ai_missing_key_title),
                    style = typography.cardTitle,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                Text(
                    text = stringResource(R.string.ai_missing_key_body),
                    style = typography.caption,
                    color = colors.inkMuted,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = sizes.minTouchTarget)
                    .clip(shapes.button)
                    .background(colors.accent)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = spacing.md),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.ai_missing_key_open_settings),
                    style = typography.chip,
                    color = colors.onAccent,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (onRetry != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = sizes.minTouchTarget)
                        .clip(shapes.button)
                        .background(colors.surfaceMuted)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.create_ai_error_retry),
                        style = typography.chip,
                        color = colors.ink,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
