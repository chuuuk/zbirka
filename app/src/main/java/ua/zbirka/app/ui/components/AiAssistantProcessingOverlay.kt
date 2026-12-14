package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

private const val LOADING_PHRASE_INTERVAL_MS = 2_800L

/**
 * Clean, frameless assistant processing overlay featuring the animated strawberry mascot
 * (with no circular halo/border) and rotating short localized status phrases every ~2.2s
 * centered with safe 24dp horizontal padding and word wrapping directly over a smooth
 * theme-harmonized gradient backdrop. Rendered BELOW the top notification banner.
 */
@Composable
fun AiAssistantProcessingOverlay(
    visible: Boolean,
    statusMessage: String = "",
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes

    val rotatingPhrases = listOf(
        stringResource(R.string.ai_loading_phrase_1),
        stringResource(R.string.ai_loading_phrase_2),
        stringResource(R.string.ai_loading_phrase_3),
        stringResource(R.string.ai_loading_phrase_4),
        stringResource(R.string.ai_loading_phrase_5),
    )

    var phraseIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(visible) {
        if (!visible) {
            phraseIndex = 0
            return@LaunchedEffect
        }
        phraseIndex = 0
        while (visible) {
            delay(LOADING_PHRASE_INTERVAL_MS)
            phraseIndex = (phraseIndex + 1) % rotatingPhrases.size
        }
    }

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
                .padding(horizontal = spacing.lg),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
            ) {
                StrawberryMascot(
                    mood = StrawberryMascotMood.THINKING,
                    size = sizes.mascotLg,
                    useThemeAccent = true,
                    showHalo = false,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                AnimatedContent(
                    targetState = rotatingPhrases[phraseIndex],
                    transitionSpec = {
                        fadeIn(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(ZbirkaMotion.CONTENT_TRANSITION_MS, easing = FastOutSlowInEasing))
                    },
                    label = "ai_loading_rotating_phrase",
                ) { phrase ->
                    Text(
                        text = phrase,
                        style = typography.sectionHeading,
                        color = colors.ink,
                        textAlign = TextAlign.Center,
                        softWrap = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.lg),
                    )
                }
            }
        }
    }
}
