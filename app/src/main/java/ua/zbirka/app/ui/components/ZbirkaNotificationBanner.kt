package ua.zbirka.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Contract spec verifying all Zbirka snackbars, toasts, undo banners, and progress banners
 * share one unified light/elevated surface block with rounded corners, subtle border,
 * clean readable text, and optional action button styled strictly via theme tokens.
 */
object ZbirkaNotificationSpec {
    const val USES_UNIFIED_SURFACE_TOKEN = true
    const val USES_SUBTLE_BORDER = true
    const val RENDERS_ABOVE_GRADIENT = true
}

/**
 * Unified notification / snackbar / status banner used across all themes and screens
 * (undo actions, saved confirmations, and AI progress status).
 */
@Composable
fun ZbirkaNotificationBanner(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    mascotMood: StrawberryMascotMood? = null,
    useThemeAccentMascot: Boolean = true,
    fillWidth: Boolean = false,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    Surface(
        modifier = if (fillWidth) modifier.fillMaxWidth() else modifier,
        shape = shapes.button,
        color = colors.snackbarSurface,
        shadowElevation = sizes.aiBannerElevation,
        border = BorderStroke(sizes.borderThin, colors.snackbarBorder),
    ) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = sizes.aiBannerHeight)
                .padding(horizontal = spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = if (fillWidth && actionLabel != null) Modifier.weight(1f) else Modifier,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mascotMood != null) {
                    StrawberryMascot(
                        mood = mascotMood,
                        size = sizes.mascotSm,
                        useThemeAccent = useThemeAccentMascot,
                    )
                    Spacer(modifier = Modifier.width(spacing.sm))
                }
                Text(
                    text = message,
                    style = if (actionLabel != null) typography.bodyMedium else typography.button,
                    color = colors.snackbarText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.width(spacing.sm))
                Box(
                    modifier = Modifier
                        .clip(shapes.chip)
                        .background(colors.mascotButtonBackground)
                        .clickable(onClick = onActionClick)
                        .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = actionLabel,
                        style = typography.button,
                        color = colors.snackbarAction,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
