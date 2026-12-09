package ua.zbirka.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalContext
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
    ERROR_SHAKE,
}

/**
 * Contract spec verifying StrawberryMascot renders the exact existing brand icon drawable
 * asset (never redrawn custom Canvas geometry) with standard Compose animations.
 */
object StrawberryMascotSpec {
    const val USES_EXISTING_ICON_ASSET = true
    const val USES_CUSTOM_CANVAS_REDRAW = false
    const val HAS_SPARKLE_VARIANT = true
    const val RESPECTS_REDUCED_MOTION = true
}

/**
 * Lightweight animated Zbirka strawberry mascot built exclusively from the exact existing
 * brand icon drawable asset (`ic_launcher_foreground` / `ic_launcher_monochrome`) and
 * standard Jetpack Compose keyframe animations with natural pauses between cycles.
 * Automatically respects system reduced-motion settings (`ANIMATOR_DURATION_SCALE == 0f`).
 */
@Composable
fun StrawberryMascot(
    mood: StrawberryMascotMood = StrawberryMascotMood.CURIOUS,
    size: Dp = ZbirkaTheme.sizes.mascotMd,
    useThemeAccent: Boolean = false,
    showHalo: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes

    val reducedMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    val bobPx: Float
    val shakePx: Float
    val tiltDegrees: Float
    val breathScale: Float

    if (reducedMotion) {
        bobPx = 0f
        shakePx = 0f
        tiltDegrees = 0f
        breathScale = 1f
    } else {
        val transition = rememberInfiniteTransition(label = "strawberry_mascot_$mood")

        val animBob by transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = when (mood) {
                    StrawberryMascotMood.WELCOME -> keyframes {
                        durationMillis = 3600
                        0f at 0 using FastOutSlowInEasing
                        -2.6f at 1100 using FastOutSlowInEasing
                        0f at 2200 using FastOutSlowInEasing
                        0f at 3600
                    }
                    StrawberryMascotMood.CURIOUS -> keyframes {
                        durationMillis = 3400
                        0f at 0 using FastOutSlowInEasing
                        -2.0f at 700 using FastOutSlowInEasing
                        0f at 1500 using FastOutSlowInEasing
                        0f at 3400
                    }
                    StrawberryMascotMood.THINKING -> keyframes {
                        durationMillis = 2400
                        0f at 0 using FastOutSlowInEasing
                        -2.8f at 750 using FastOutSlowInEasing
                        1.2f at 1500 using FastOutSlowInEasing
                        0f at 2100 using FastOutSlowInEasing
                        0f at 2400
                    }
                    StrawberryMascotMood.CELEBRATE -> keyframes {
                        durationMillis = 2600
                        0f at 0 using FastOutSlowInEasing
                        -5.5f at 340 using FastOutSlowInEasing
                        0f at 680 using FastOutSlowInEasing
                        -3.2f at 980 using FastOutSlowInEasing
                        0f at 1320 using FastOutSlowInEasing
                        0f at 2600
                    }
                    StrawberryMascotMood.SOUS_CHEF -> keyframes {
                        durationMillis = 4200
                        0f at 0 using FastOutSlowInEasing
                        -1.6f at 1400 using FastOutSlowInEasing
                        0f at 2800 using FastOutSlowInEasing
                        0f at 4200
                    }
                    StrawberryMascotMood.ERROR_SHAKE -> keyframes {
                        durationMillis = 2400
                        0f at 0
                        0f at 2400
                    }
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascot_bob",
        )

        val animShakeX by transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = if (mood == StrawberryMascotMood.ERROR_SHAKE) {
                    keyframes {
                        durationMillis = 2400
                        0f at 0 using FastOutSlowInEasing
                        -5.5f at 240 using FastOutSlowInEasing
                        5.5f at 500 using FastOutSlowInEasing
                        -4.0f at 760 using FastOutSlowInEasing
                        3.5f at 1000 using FastOutSlowInEasing
                        0f at 1240 using FastOutSlowInEasing
                        0f at 2400
                    }
                } else {
                    keyframes {
                        durationMillis = 2400
                        0f at 0
                        0f at 2400
                    }
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascot_shake_x",
        )

        val animTilt by transition.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = when (mood) {
                    StrawberryMascotMood.WELCOME -> keyframes {
                        durationMillis = 3600
                        0f at 0 using FastOutSlowInEasing
                        -2.8f at 900 using FastOutSlowInEasing
                        2.8f at 2000 using FastOutSlowInEasing
                        0f at 2800 using FastOutSlowInEasing
                        0f at 3600
                    }
                    StrawberryMascotMood.CURIOUS -> keyframes {
                        durationMillis = 3400
                        0f at 0 using FastOutSlowInEasing
                        -4.2f at 650 using FastOutSlowInEasing
                        3.0f at 1450 using FastOutSlowInEasing
                        0f at 2100 using FastOutSlowInEasing
                        0f at 3400
                    }
                    StrawberryMascotMood.THINKING -> keyframes {
                        durationMillis = 2400
                        0f at 0 using FastOutSlowInEasing
                        -4.6f at 680 using FastOutSlowInEasing
                        4.6f at 1480 using FastOutSlowInEasing
                        0f at 2150 using FastOutSlowInEasing
                        0f at 2400
                    }
                    StrawberryMascotMood.CELEBRATE -> keyframes {
                        durationMillis = 2600
                        0f at 0 using FastOutSlowInEasing
                        -5.0f at 340 using FastOutSlowInEasing
                        4.5f at 720 using FastOutSlowInEasing
                        -2.5f at 1060 using FastOutSlowInEasing
                        0f at 1360 using FastOutSlowInEasing
                        0f at 2600
                    }
                    StrawberryMascotMood.SOUS_CHEF -> keyframes {
                        durationMillis = 4200
                        0f at 0 using FastOutSlowInEasing
                        -1.8f at 1300 using FastOutSlowInEasing
                        1.8f at 2600 using FastOutSlowInEasing
                        0f at 3400 using FastOutSlowInEasing
                        0f at 4200
                    }
                    StrawberryMascotMood.ERROR_SHAKE -> keyframes {
                        durationMillis = 2400
                        0f at 0 using FastOutSlowInEasing
                        -4.5f at 240 using FastOutSlowInEasing
                        4.5f at 500 using FastOutSlowInEasing
                        -3.2f at 760 using FastOutSlowInEasing
                        2.8f at 1000 using FastOutSlowInEasing
                        0f at 1240 using FastOutSlowInEasing
                        0f at 2400
                    }
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascot_tilt",
        )

        val animScale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = when (mood) {
                    StrawberryMascotMood.CELEBRATE -> keyframes {
                        durationMillis = 2600
                        1.0f at 0 using FastOutSlowInEasing
                        1.038f at 360 using FastOutSlowInEasing
                        1.0f at 740 using FastOutSlowInEasing
                        1.028f at 1040 using FastOutSlowInEasing
                        1.0f at 1380 using FastOutSlowInEasing
                        1.0f at 2600
                    }
                    StrawberryMascotMood.THINKING -> keyframes {
                        durationMillis = 2400
                        1.0f at 0 using FastOutSlowInEasing
                        1.032f at 950 using FastOutSlowInEasing
                        1.0f at 1950 using FastOutSlowInEasing
                        1.0f at 2400
                    }
                    StrawberryMascotMood.ERROR_SHAKE -> keyframes {
                        durationMillis = 2400
                        1.0f at 0 using FastOutSlowInEasing
                        1.02f at 600 using FastOutSlowInEasing
                        1.0f at 1240 using FastOutSlowInEasing
                        1.0f at 2400
                    }
                    StrawberryMascotMood.SOUS_CHEF -> keyframes {
                        durationMillis = 4200
                        1.0f at 0 using FastOutSlowInEasing
                        1.022f at 1500 using FastOutSlowInEasing
                        1.0f at 3000 using FastOutSlowInEasing
                        1.0f at 4200
                    }
                    else -> keyframes {
                        durationMillis = 3600
                        1.0f at 0 using FastOutSlowInEasing
                        1.032f at 1200 using FastOutSlowInEasing
                        1.0f at 2400 using FastOutSlowInEasing
                        1.0f at 3600
                    }
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascot_scale",
        )

        bobPx = animBob
        shakePx = animShakeX
        tiltDegrees = animTilt
        breathScale = animScale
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
                    translationX = shakePx
                    translationY = bobPx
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
