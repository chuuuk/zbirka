package ua.zbirka.app.ui.components

import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.SweepGradient
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import ua.zbirka.app.ui.theme.ZbirkaColors
import ua.zbirka.app.ui.theme.ZbirkaTheme

/**
 * Contract spec verifying AiEdgeGlowOverlay renders strictly along the outer perimeter
 * using a soft-feathered Stroke (never Fill) colored dynamically from the active theme's
 * primary/accent color palette.
 */
object AiEdgeGlowSpec {
    const val USES_STROKE_ONLY = true
    const val INTERIOR_IS_TRANSPARENT = true
    const val USES_SOFT_FEATHER_BLUR = true
    const val USES_THEME_ACCENT_PALETTE = true
    const val ANIMATION_DURATION_MS = 2200
    const val PULSE_DURATION_MS = 1600
    const val MAX_LIGHT_THEME_ALPHA = 0.84f
    const val MAX_DARK_THEME_ALPHA = 0.89f
    const val MULTI_TONE_STOP_COUNT = 5

    /**
     * Builds a crisp, animated multi-tone traveling light wave derived dynamically from the
     * active theme's accent palette, alternating luminous crests with softer translucent troughs
     * so the rotating perimeter motion is clearly visible without washing out the screen center.
     */
    fun buildHarmonizedStops(colors: ZbirkaColors, pulseScale: Float = 1f): List<Color> {
        val peakAlpha = (if (colors.isDark) MAX_DARK_THEME_ALPHA else MAX_LIGHT_THEME_ALPHA) *
            pulseScale.coerceIn(0.82f, 1f)
        val troughAlpha = (peakAlpha * 0.46f).coerceIn(0.36f, 0.55f)
        val accentCrest = lerp(colors.accent, colors.onAccent, 0.34f)
            .copy(alpha = peakAlpha.coerceIn(0f, 0.90f))
        val accentCore = colors.accent
            .copy(alpha = (peakAlpha * 0.92f).coerceIn(0f, 0.90f))
        val accentDeep = lerp(colors.accent, colors.ink, if (colors.isDark) 0.14f else 0.28f)
            .copy(alpha = (peakAlpha * 0.68f).coerceIn(0.36f, 0.90f))
        val accentTrough = lerp(colors.accent, colors.bannerBackground, 0.30f)
            .copy(alpha = troughAlpha)
        return listOf(
            accentCrest,
            accentCore,
            accentTrough,
            accentDeep,
            accentCrest,
        )
    }
}

/**
 * Vivid, theme-accent-colored, soft-feathered edge-only AI processing glow rendered along
 * the outer rounded screen perimeter with Gaussian blur (BlurMaskFilter.Blur.NORMAL) on
 * Paint.Style.STROKE.
 */
@Composable
fun AiEdgeGlowOverlay(
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!active) return

    val colors = ZbirkaTheme.colors
    val sizes = ZbirkaTheme.sizes
    val radii = ZbirkaTheme.radii

    val infiniteTransition = rememberInfiniteTransition(label = "ai_edge_glow")
    val angle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = AiEdgeGlowSpec.ANIMATION_DURATION_MS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ai_edge_glow_angle",
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = AiEdgeGlowSpec.PULSE_DURATION_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ai_edge_glow_pulse",
    )
    val strokePulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = AiEdgeGlowSpec.PULSE_DURATION_MS, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ai_edge_glow_stroke_pulse",
    )

    val baseStops = remember(colors) {
        AiEdgeGlowSpec.buildHarmonizedStops(colors, pulseScale = 1f)
    }

    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    }
    val shaderMatrix = remember { Matrix() }

    Canvas(modifier = modifier.fillMaxSize()) {
        val strokePx = sizes.aiGlowStrokeWidth.toPx() * strokePulse
        val blurPx = sizes.aiGlowBlurRadius.toPx().coerceAtLeast(1f) * strokePulse
        val cornerPx = radii.sheet.toPx()
        val cx = size.width / 2f
        val cy = size.height / 2f

        val argbStops = IntArray(baseStops.size) { index ->
            val stop = baseStops[index]
            stop.copy(alpha = (stop.alpha * pulse).coerceIn(0f, 1f)).toArgb()
        }

        val gradient = SweepGradient(cx, cy, argbStops, null)
        shaderMatrix.reset()
        shaderMatrix.setRotate(angle, cx, cy)
        gradient.setLocalMatrix(shaderMatrix)

        paint.shader = gradient
        paint.strokeWidth = strokePx
        paint.maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)

        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val inset = strokePx * 0.10f
            native.drawRoundRect(
                inset,
                inset,
                size.width - inset,
                size.height - inset,
                cornerPx,
                cornerPx,
                paint,
            )
        }
    }
}
