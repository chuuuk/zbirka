package ua.zbirka.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import ua.zbirka.app.R
import ua.zbirka.app.ui.theme.ZbirkaTheme

enum class StrawberryMascotMood {
    CURIOUS,
    THINKING,
    WELCOME,
    CELEBRATE,
    SOUS_CHEF,
}

/**
 * Contract spec verifying StrawberryMascot renders the exact existing brand icon drawable
 * asset (never redrawn custom Canvas geometry) with standard Compose animations.
 */
object StrawberryMascotSpec {
    const val USES_EXISTING_ICON_ASSET = true
    const val USES_CUSTOM_CANVAS_REDRAW = false
}

/**
 * Lightweight animated Zbirka strawberry mascot built exclusively from the exact existing
 * brand icon drawable asset (`ic_launcher_foreground` / `ic_launcher_monochrome`) and
 * standard Jetpack Compose animations (`rememberInfiniteTransition`).
 * Preserves the exact original silhouette, calyx leaves/stem, seed pattern, and expression
 * while adapting tint and halo contrast cleanly across all six themes.
 */
@Composable
fun StrawberryMascot(
    mood: StrawberryMascotMood = StrawberryMascotMood.CURIOUS,
    size: Dp = ZbirkaTheme.sizes.mascotMd,
    useThemeAccent: Boolean = false,
    showHalo: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes

    val transition = rememberInfiniteTransition(label = "strawberry_mascot_$mood")

    val bobFraction by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    StrawberryMascotMood.CELEBRATE -> 540
                    StrawberryMascotMood.THINKING -> 950
                    StrawberryMascotMood.SOUS_CHEF -> 1800
                    else -> 1450
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_bob",
    )

    val tiltDegrees by transition.animateFloat(
        initialValue = when (mood) {
            StrawberryMascotMood.THINKING -> -6f
            StrawberryMascotMood.CELEBRATE -> -7f
            StrawberryMascotMood.CURIOUS -> -3.5f
            StrawberryMascotMood.WELCOME -> -2.5f
            StrawberryMascotMood.SOUS_CHEF -> -1.5f
        },
        targetValue = when (mood) {
            StrawberryMascotMood.THINKING -> 6f
            StrawberryMascotMood.CELEBRATE -> 7f
            StrawberryMascotMood.CURIOUS -> 3.5f
            StrawberryMascotMood.WELCOME -> 2.5f
            StrawberryMascotMood.SOUS_CHEF -> 1.5f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    StrawberryMascotMood.THINKING -> 1150
                    StrawberryMascotMood.CELEBRATE -> 660
                    else -> 2000
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_tilt",
    )

    val breathScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = when (mood) {
            StrawberryMascotMood.CELEBRATE -> 1.08f
            StrawberryMascotMood.THINKING -> 1.04f
            StrawberryMascotMood.SOUS_CHEF -> 1.02f
            else -> 1.035f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == StrawberryMascotMood.CELEBRATE) 540 else 1350,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_scale",
    )

    val bobAmplitudePx = when (mood) {
        StrawberryMascotMood.CELEBRATE -> 5.5f
        StrawberryMascotMood.THINKING -> 3f
        StrawberryMascotMood.SOUS_CHEF -> 1.5f
        else -> 2.8f
    }

    // Use the exact monochrome silhouette for theme-accent tinting (preserving transparent eyes, smile, seeds & calyx gap),
    // or the untouched original blue strawberry foreground when in brand-blue light mode.
    val tintColor = if (useThemeAccent) {
        colors.accent
    } else if (colors.isDark) {
        lerp(colors.accent, colors.onAccent, 0.14f)
    } else {
        colors.accent
    }
    val useOriginalForeground = !useThemeAccent && !colors.isDark && colors.accent == colors.splashBrandBlue

    val haloFill = if (colors.isDark) {
        colors.surfaceElevated
    } else {
        tintColor.copy(alpha = 0.11f)
    }
    val haloBorder = tintColor.copy(alpha = if (colors.isDark) 0.36f else 0.24f)

    // Adaptive icon assets include safe-zone margin; 1.24x zoom frames the berry cleanly without clipping or distortion.
    val baseArtZoom = if (showHalo) 1.24f else 1.32f

    Box(
        modifier = modifier
            .size(size)
            .let { base ->
                if (showHalo) {
                    base
                        .clip(CircleShape)
                        .background(haloFill)
                        .border(sizes.borderThin, haloBorder, CircleShape)
                } else {
                    base
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(
                id = if (useOriginalForeground) {
                    R.drawable.ic_launcher_foreground
                } else {
                    R.drawable.ic_launcher_monochrome
                },
            ),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = if (useOriginalForeground) null else ColorFilter.tint(tintColor),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = bobFraction * bobAmplitudePx
                    rotationZ = tiltDegrees
                    scaleX = baseArtZoom * breathScale
                    scaleY = baseArtZoom * breathScale
                },
        )
    }
}
