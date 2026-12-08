package ua.zbirka.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaMotion
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Pure launch readiness state machine for the branded splash overlay (unit-testable on JVM).
 */
data class SplashLaunchState(
    val isInitialDataReady: Boolean = false,
    val isMinHoldComplete: Boolean = false,
) {
    val shouldShowSplash: Boolean
        get() = !(isInitialDataReady && isMinHoldComplete)

    fun markDataReady(): SplashLaunchState = copy(isInitialDataReady = true)
    fun markMinHoldComplete(): SplashLaunchState = copy(isMinHoldComplete = true)
}

/**
 * Pure specification for the Compose animated launch sequence inspired by refs/open-animation.mp4.
 */
object SplashAnimationSpec {
    const val USES_MASCOT_LIFT = true
    const val USES_TITLE_REVEAL = true
    const val USES_TITLE_SHIMMER = true
    const val TOTAL_MIN_HOLD_MS = ZbirkaMotion.SPLASH_MIN_HOLD_MS
}

private val SplashSmoothEasing = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

/**
 * Branded Compose launch screen that takes over seamlessly from Android's installSplashScreen():
 * 1) Starts with the exact same centered blue strawberry mascot (ic_launcher_foreground at splashIconSize)
 *    on splashSurface (#F6F3EE) for zero scale jump on cold start, then performs a gentle lift/float.
 * 2) Smoothly slides/reveals and settles the Unbounded "Збірка" wordmark below the mascot in matching blue.
 * 3) Sweeps a soft light highlight shimmer across the title before fading cleanly into the main screen.
 */
@Composable
fun ZbirkaSplashOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val sizes = ZbirkaTheme.sizes
    val density = LocalDensity.current

    val liftProgress = remember { Animatable(0f) }
    val floatScale = remember { Animatable(1f) }
    val titleProgress = remember { Animatable(0f) }
    val shimmerProgress = remember { Animatable(-0.6f) }
    var titleWidthPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        launch {
            liftProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ZbirkaMotion.SPLASH_LIFT_MS,
                    easing = SplashSmoothEasing,
                ),
            )
        }
        launch {
            floatScale.animateTo(
                targetValue = 1.04f,
                animationSpec = tween(
                    durationMillis = ZbirkaMotion.SPLASH_LIFT_MS / 2,
                    easing = FastOutSlowInEasing,
                ),
            )
            floatScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ZbirkaMotion.SPLASH_LIFT_MS / 2,
                    easing = SplashSmoothEasing,
                ),
            )
        }
        launch {
            delay(ZbirkaMotion.SPLASH_TITLE_DELAY_MS)
            titleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = ZbirkaMotion.SPLASH_TITLE_REVEAL_MS,
                    easing = SplashSmoothEasing,
                ),
            )
        }
        launch {
            delay(ZbirkaMotion.SPLASH_SHIMMER_DELAY_MS)
            shimmerProgress.animateTo(
                targetValue = 1.6f,
                animationSpec = tween(
                    durationMillis = ZbirkaMotion.SPLASH_SHIMMER_MS,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    val mascotLiftPx = with(density) { sizes.splashMascotLiftOffset.toPx() }
    val titleTopPx = with(density) { sizes.splashTitleTopOffset.toPx() }
    val titleSlidePx = with(density) { sizes.splashTitleSlideOffset.toPx() }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(
            animationSpec = tween(
                durationMillis = ZbirkaMotion.SPLASH_EXIT_MS,
                easing = FastOutSlowInEasing,
            ),
        ),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.splashSurface),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_launcher_foreground),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                    .size(sizes.splashIconSize)
                    .graphicsLayer {
                        translationY = -mascotLiftPx * liftProgress.value
                        scaleX = floatScale.value
                        scaleY = floatScale.value
                    },
            )

            val shimmerBrush = remember(
                shimmerProgress.value,
                titleWidthPx,
                colors.splashBrandBlue,
                colors.splashShimmerHighlight,
            ) {
                val width = titleWidthPx.coerceAtLeast(1f)
                val centerX = width * shimmerProgress.value
                val bandHalfWidth = width * 0.28f
                Brush.linearGradient(
                    colors = listOf(
                        colors.splashBrandBlue,
                        colors.splashBrandBlue,
                        colors.splashShimmerHighlight,
                        colors.splashBrandBlue,
                        colors.splashBrandBlue,
                    ),
                    start = Offset(centerX - bandHalfWidth, 0f),
                    end = Offset(centerX + bandHalfWidth, width * 0.22f),
                )
            }

            Text(
                text = stringResource(R.string.app_name),
                style = typography.wordmark.copy(brush = shimmerBrush),
                modifier = Modifier
                    .onSizeChanged { titleWidthPx = it.width.toFloat() }
                    .graphicsLayer {
                        alpha = titleProgress.value
                        translationY = titleTopPx + titleSlidePx * (1f - titleProgress.value)
                    },
            )
        }
    }
}
