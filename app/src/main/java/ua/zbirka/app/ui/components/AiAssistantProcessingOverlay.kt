package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import kotlinx.coroutines.delay
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

private const val LOADING_DOT_STEP_MS = 850L

/**
 * Clean, frameless assistant processing overlay featuring the two-layer floating
 * strawberry mascot (with orbiting sparkles) and a calm progressive-dot loading copy
 * rhythm (~850 ms per dot step, ~3.4 s per stage, holding calmly on "Refining recipe details"
 * instead of looping "Almost ready"). Rendered BELOW the top notification banner.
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

    val mainStages = listOf(
        stringResource(R.string.ai_loading_stage_1),
        stringResource(R.string.ai_loading_stage_2),
        stringResource(R.string.ai_loading_stage_3),
        stringResource(R.string.ai_loading_stage_4),
    )
    val refiningStage = stringResource(R.string.ai_loading_stage_refining)

    var stageIndex by remember { mutableIntStateOf(0) }
    var dotCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(visible) {
        if (!visible) {
            stageIndex = 0
            dotCount = 0
            return@LaunchedEffect
        }
        stageIndex = 0
        dotCount = 0
        // Progress calmly through main stages: "", ".", "..", "..." (~850 ms per step = ~3.4 s each)
        for (stage in mainStages.indices) {
            stageIndex = stage
            for (dots in 0..3) {
                dotCount = dots
                delay(LOADING_DOT_STEP_MS)
            }
        }
        // Hold calmly on refining status cycling ".", "..", "..." until AI responds
        stageIndex = mainStages.size
        var refiningDots = 1
        while (visible) {
            dotCount = refiningDots
            delay(LOADING_DOT_STEP_MS)
            refiningDots = if (refiningDots >= 3) 1 else refiningDots + 1
        }
    }

    val currentBasePhrase = if (stageIndex < mainStages.size) mainStages[stageIndex] else refiningStage
    val currentDots = ".".repeat(dotCount.coerceIn(0, 3))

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
                    extraSparkleOrbitDp = sizes.fullscreenSparkleOrbitBonus,
                )
                Spacer(modifier = Modifier.height(spacing.xs))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = sizes.loadingPhraseMinHeight)
                        .padding(horizontal = spacing.lg),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = currentBasePhrase,
                        transitionSpec = {
                            (fadeIn(tween(450, easing = FastOutSlowInEasing)) +
                                slideInVertically(tween(450, easing = FastOutSlowInEasing)) { 8 }) togetherWith
                                (fadeOut(tween(300)) + slideOutVertically(tween(300)) { -8 })
                        },
                        label = "ai_loading_rotating_phrase",
                    ) { basePhrase ->
                        val visibleDotsCount = dotCount.coerceIn(0, 3)
                        val invisibleDotsCount = (3 - visibleDotsCount).coerceAtLeast(0)
                        val annotatedPhrase = buildAnnotatedString {
                            // Leading transparent padding matching 3 dots keeps base phrase centered without jitter
                            withStyle(SpanStyle(color = Color.Transparent)) {
                                append("...")
                            }
                            append(basePhrase)
                            append(".".repeat(visibleDotsCount))
                            if (invisibleDotsCount > 0) {
                                withStyle(SpanStyle(color = Color.Transparent)) {
                                    append(".".repeat(invisibleDotsCount))
                                }
                            }
                        }
                        Text(
                            text = annotatedPhrase,
                            style = typography.sectionHeading,
                            color = colors.ink,
                            textAlign = TextAlign.Center,
                            softWrap = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
