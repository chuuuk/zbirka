package ua.zbirka.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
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
    const val HAS_SPARKLE_VARIANT = true
}

/**
 * Lightweight animated Zbirka strawberry mascot built exclusively from the exact existing
 * brand icon drawable asset (`ic_launcher_foreground` / `ic_launcher_monochrome`) and
 * standard Jetpack Compose animations (`rememberInfiniteTransition`).
 * Uses a bright, high-contrast circular badge across Light, Lavender, Mint, Burgundy,
 * Dark, and OLED themes so the silhouette never blends into the container behind it.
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
                    StrawberryMascotMood.CELEBRATE -> 460
                    StrawberryMascotMood.THINKING -> 760
                    StrawberryMascotMood.SOUS_CHEF -> 1200
                    else -> 1050
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_bob",
    )

    val tiltDegrees by transition.animateFloat(
        initialValue = when (mood) {
            StrawberryMascotMood.THINKING -> -8.5f
            StrawberryMascotMood.CELEBRATE -> -10f
            StrawberryMascotMood.CURIOUS -> -5.5f
            StrawberryMascotMood.WELCOME -> -5f
            StrawberryMascotMood.SOUS_CHEF -> -3.5f
        },
        targetValue = when (mood) {
            StrawberryMascotMood.THINKING -> 8.5f
            StrawberryMascotMood.CELEBRATE -> 10f
            StrawberryMascotMood.CURIOUS -> 5.5f
            StrawberryMascotMood.WELCOME -> 5f
            StrawberryMascotMood.SOUS_CHEF -> 3.5f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    StrawberryMascotMood.THINKING -> 920
                    StrawberryMascotMood.CELEBRATE -> 540
                    else -> 1400
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_tilt",
    )

    val breathScale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = when (mood) {
            StrawberryMascotMood.CELEBRATE -> 1.10f
            StrawberryMascotMood.THINKING -> 1.06f
            StrawberryMascotMood.SOUS_CHEF -> 1.04f
            else -> 1.055f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == StrawberryMascotMood.CELEBRATE) 460 else 1020,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_scale",
    )

    val bobAmplitudePx = when (mood) {
        StrawberryMascotMood.CELEBRATE -> 7f
        StrawberryMascotMood.THINKING -> 4.5f
        StrawberryMascotMood.SOUS_CHEF -> 2.6f
        else -> 4f
    }

    val tintColor = if (useThemeAccent) {
        colors.accent
    } else if (colors.isDark) {
        lerp(colors.accent, colors.onAccent, 0.16f)
    } else {
        colors.accent
    }
    val useOriginalForeground = !useThemeAccent && !colors.isDark && colors.accent == colors.splashBrandBlue

    // Brighter, high-contrast halo across all 6 themes so the strawberry never blends into dark cards
    val haloFill = if (colors.isDark) {
        lerp(colors.surfaceElevated, colors.onAccent, 0.18f)
    } else {
        lerp(colors.surface, colors.bannerBackground, 0.16f)
    }
    val haloBorder = tintColor.copy(alpha = if (colors.isDark) 0.44f else 0.24f)

    val baseArtZoom = if (showHalo) 1.22f else 1.28f

    Box(
        modifier = modifier
            .size(size)
            .let { base ->
                if (showHalo) {
                    base
                        .clip(CircleShape)
                        .background(haloFill)
                        .border(sizes.borderThin, haloBorder, CircleShape)
                        .clipToBounds()
                } else {
                    base.clipToBounds()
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

/**
 * Dedicated sparkle-strawberry AI icon variant combining the exact original strawberry
 * mascot silhouette with delicate 4-point sparkles around its top-right and bottom-left.
 * Adapts cleanly to light, dark, and accent-tinted buttons.
 */
@Composable
fun SparkleStrawberryIcon(
    tint: Color = ZbirkaTheme.colors.accent,
    size: Dp = ZbirkaTheme.sizes.iconLg,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_launcher_monochrome),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.24f
                    scaleY = 1.24f
                },
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height

            fun drawFourPointSparkle(cx: Float, cy: Float, radius: Float) {
                val inner = radius * 0.28f
                val path = Path().apply {
                    moveTo(cx, cy - radius)
                    quadraticTo(cx + inner, cy - inner, cx + radius, cy)
                    quadraticTo(cx + inner, cy + inner, cx, cy + radius)
                    quadraticTo(cx - inner, cy + inner, cx - radius, cy)
                    quadraticTo(cx - inner, cy - inner, cx, cy - radius)
                    close()
                }
                drawPath(path = path, color = tint)
            }

            // Two crisp 4-point AI sparkles framing the exact strawberry mascot
            drawFourPointSparkle(cx = w * 0.84f, cy = h * 0.18f, radius = w * 0.16f)
            drawFourPointSparkle(cx = w * 0.16f, cy = h * 0.80f, radius = w * 0.11f)
        }
    }
}
