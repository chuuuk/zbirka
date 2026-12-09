package ua.zbirka.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import ua.zbirka.app.ui.theme.ZbirkaTheme

enum class StrawberryMascotMood {
    CURIOUS,
    THINKING,
    WELCOME,
    CELEBRATE,
    SOUS_CHEF,
}

/**
 * Lightweight animated Zbirka strawberry mascot built exclusively with standard Jetpack Compose
 * animation APIs and Canvas drawing (zero Lottie or third-party dependencies).
 * Adapts fill, contrast outline, and soft halo automatically across Light, Lavender, Mint,
 * Burgundy, Dark, and OLED themes.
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
    val spacing = ZbirkaTheme.spacing

    val transition = rememberInfiniteTransition(label = "strawberry_mascot_$mood")

    val bobFraction by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    StrawberryMascotMood.CELEBRATE -> 520
                    StrawberryMascotMood.THINKING -> 900
                    StrawberryMascotMood.SOUS_CHEF -> 1600
                    else -> 1400
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_bob",
    )

    val tiltDegrees by transition.animateFloat(
        initialValue = when (mood) {
            StrawberryMascotMood.THINKING -> -7f
            StrawberryMascotMood.CELEBRATE -> -8f
            StrawberryMascotMood.CURIOUS -> -4f
            StrawberryMascotMood.WELCOME -> -3f
            StrawberryMascotMood.SOUS_CHEF -> -2f
        },
        targetValue = when (mood) {
            StrawberryMascotMood.THINKING -> 7f
            StrawberryMascotMood.CELEBRATE -> 8f
            StrawberryMascotMood.CURIOUS -> 4f
            StrawberryMascotMood.WELCOME -> 3f
            StrawberryMascotMood.SOUS_CHEF -> 2f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (mood) {
                    StrawberryMascotMood.THINKING -> 1100
                    StrawberryMascotMood.CELEBRATE -> 640
                    else -> 1900
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_tilt",
    )

    val blinkScaleY by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3600
                1f at 0
                1f at 2950
                0.12f at 3080
                1f at 3220
                1f at 3600
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "mascot_blink",
    )

    val pulseScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (mood == StrawberryMascotMood.CELEBRATE) 1.08f else 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (mood == StrawberryMascotMood.CELEBRATE) 520 else 1300,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascot_scale",
    )

    // Theme-adaptive colors ensuring crisp contrast across all 6 themes
    val bodyColor = if (useThemeAccent) {
        colors.accent
    } else {
        if (colors.isDark) lerp(colors.splashBrandBlue, colors.accent, 0.25f) else colors.splashBrandBlue
    }
    val crownColor = lerp(bodyColor, colors.ink, if (colors.isDark) 0.15f else 0.22f)
    val outlineColor = if (colors.isDark) colors.onAccent.copy(alpha = 0.28f) else colors.ink.copy(alpha = 0.14f)
    val seedColor = colors.onAccent.copy(alpha = 0.52f)
    val eyeColor = colors.onAccent
    val haloFill = bodyColor.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
    val haloBorder = bodyColor.copy(alpha = if (colors.isDark) 0.34f else 0.22f)

    val bobAmplitudePx = when (mood) {
        StrawberryMascotMood.CELEBRATE -> 6f
        StrawberryMascotMood.THINKING -> 3.5f
        StrawberryMascotMood.SOUS_CHEF -> 1.5f
        else -> 3f
    }

    Box(
        modifier = modifier
            .size(size)
            .let { base ->
                if (showHalo) {
                    base
                        .clip(CircleShape)
                        .background(haloFill)
                        .border(sizes.borderThin, haloBorder, CircleShape)
                        .padding(spacing.xs)
                } else {
                    base
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = bobFraction * bobAmplitudePx
                    rotationZ = tiltDegrees
                    scaleX = pulseScale
                    scaleY = pulseScale
                },
        ) {
            val w = this.size.width
            val h = this.size.height

            // Strawberry body silhouette (rounded heart-like berry)
            val bodyPath = Path().apply {
                moveTo(w * 0.50f, h * 0.26f)
                cubicTo(w * 0.84f, h * 0.24f, w * 0.90f, h * 0.56f, w * 0.72f, h * 0.80f)
                cubicTo(w * 0.62f, h * 0.93f, w * 0.38f, h * 0.93f, w * 0.28f, h * 0.80f)
                cubicTo(w * 0.10f, h * 0.56f, w * 0.16f, h * 0.24f, w * 0.50f, h * 0.26f)
                close()
            }
            drawPath(path = bodyPath, color = bodyColor)
            drawPath(
                path = bodyPath,
                color = outlineColor,
                style = Stroke(width = (w * 0.035f).coerceAtLeast(1.2f)),
            )

            // Leafy strawberry crown
            val crownPath = Path().apply {
                moveTo(w * 0.28f, h * 0.30f)
                quadraticTo(w * 0.38f, h * 0.15f, w * 0.46f, h * 0.26f)
                quadraticTo(w * 0.50f, h * 0.10f, w * 0.54f, h * 0.26f)
                quadraticTo(w * 0.62f, h * 0.15f, w * 0.72f, h * 0.30f)
                quadraticTo(w * 0.50f, h * 0.36f, w * 0.28f, h * 0.30f)
                close()
            }
            drawPath(path = crownPath, color = crownColor)

            // Subtle seeds around lower cheeks
            val seedRadius = (w * 0.026f).coerceAtLeast(1f)
            drawCircle(seedColor, radius = seedRadius, center = Offset(w * 0.29f, h * 0.60f))
            drawCircle(seedColor, radius = seedRadius, center = Offset(w * 0.71f, h * 0.60f))
            drawCircle(seedColor, radius = seedRadius, center = Offset(w * 0.50f, h * 0.77f))
            drawCircle(seedColor, radius = seedRadius, center = Offset(w * 0.38f, h * 0.72f))
            drawCircle(seedColor, radius = seedRadius, center = Offset(w * 0.62f, h * 0.72f))

            // Expressive blinking eyes
            val eyeW = w * 0.085f
            val eyeH = (h * 0.11f * blinkScaleY).coerceAtLeast(1.5f)
            val eyeY = h * 0.48f - eyeH / 2f
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(w * 0.36f - eyeW / 2f, eyeY),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f),
            )
            drawRoundRect(
                color = eyeColor,
                topLeft = Offset(w * 0.64f - eyeW / 2f, eyeY),
                size = Size(eyeW, eyeH),
                cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f),
            )

            // Warm smile (joyful open arc for CELEBRATE, gentle smile otherwise)
            val smilePath = Path().apply {
                val smileWidth = if (mood == StrawberryMascotMood.CELEBRATE) 0.14f else 0.09f
                val smileDepth = if (mood == StrawberryMascotMood.CELEBRATE) 0.69f else 0.64f
                moveTo(w * (0.50f - smileWidth), h * 0.59f)
                quadraticTo(w * 0.50f, h * smileDepth, w * (0.50f + smileWidth), h * 0.59f)
            }
            drawPath(
                path = smilePath,
                color = eyeColor,
                style = Stroke(width = (w * 0.042f).coerceAtLeast(1.5f), cap = StrokeCap.Round),
            )
        }
    }
}
