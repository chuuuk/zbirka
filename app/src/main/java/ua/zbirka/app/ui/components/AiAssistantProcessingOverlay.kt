package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import ua.zbirka.app.R
import ua.zbirka.app.ui.screens.ThinkingDotsText
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Dedicated, clean assistant processing overlay featuring the animated strawberry mascot,
 * a randomized warm status phrase from the localized pool, and a smooth theme-harmonized
 * gradient background. Rendered BELOW the top notification banner so the banner stays
 * crisp and free of gradient tinting.
 */
@Composable
fun AiAssistantProcessingOverlay(
    visible: Boolean,
    statusMessage: String,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(ZbirkaMotion.MICRO_TRANSITION_MS, easing = FastOutSlowInEasing)),
        modifier = modifier.fillMaxSize(),
    ) {
        val gradientTop = lerp(colors.background, colors.bannerBackground, 0.55f)
        val gradientMid = colors.background
        val gradientBottom = lerp(colors.background, colors.mascotButtonBackground, 0.42f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(gradientTop, gradientMid, gradientBottom),
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = spacing.screenHorizontal),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shapes.card)
                    .background(colors.surface)
                    .border(sizes.borderThin, colors.blockBorder, shapes.card)
                    .padding(horizontal = spacing.xl, vertical = spacing.xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.md),
            ) {
                StrawberryMascot(
                    mood = StrawberryMascotMood.THINKING,
                    size = sizes.mascotLg,
                    useThemeAccent = true,
                )
                ThinkingDotsText(
                    word = statusMessage,
                    active = visible,
                    style = typography.sectionHeading,
                    color = colors.ink,
                )
                Spacer(modifier = Modifier.height(spacing.xxs))
                Text(
                    text = stringResource(R.string.ai_processing_subtitle),
                    style = typography.body,
                    color = colors.inkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
