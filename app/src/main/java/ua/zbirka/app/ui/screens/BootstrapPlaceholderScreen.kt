package ua.zbirka.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.BuildConfig
import ua.zbirka.app.R
import ua.zbirka.app.ui.components.ZbirkaScreenSurface
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Minimal Phase 1 bootstrap screen proving opaque themed rendering, bundled typography,
 * and localized string resources.
 */
@Composable
fun BootstrapPlaceholderScreen() {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    ZbirkaScreenSurface {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = spacing.screenHorizontal),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(sizes.logoMark)
                    .clip(shapes.iconControl)
                    .background(colors.surfaceInverse),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "з",
                    style = typography.logoGlyph,
                    color = colors.lime,
                )
            }

            Spacer(modifier = Modifier.height(spacing.md))

            Text(
                text = stringResource(R.string.app_name),
                style = typography.wordmark,
                color = colors.ink,
            )

            Spacer(modifier = Modifier.height(spacing.xs))

            Text(
                text = stringResource(R.string.app_tagline),
                style = typography.body,
                color = colors.inkMuted,
            )

            Spacer(modifier = Modifier.height(spacing.lg))

            Box(
                modifier = Modifier
                    .clip(shapes.chip)
                    .background(colors.surface)
                    .border(
                        width = sizes.borderThin,
                        color = colors.outline,
                        shape = shapes.chip,
                    )
                    .padding(horizontal = spacing.md, vertical = spacing.xs),
            ) {
                Text(
                    text = stringResource(R.string.bootstrap_status, BuildConfig.VERSION_NAME),
                    style = typography.chip,
                    color = colors.ink,
                )
            }
        }
    }
}
