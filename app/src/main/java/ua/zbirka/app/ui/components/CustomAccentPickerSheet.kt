package ua.zbirka.app.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import ua.zbirka.app.R
import ua.zbirka.app.domain.model.CustomThemeBase
import ua.zbirka.app.ui.theme.ZbirkaTheme
import ua.zbirka.app.ui.theme.ZbirkaThemeMode
import ua.zbirka.app.ui.theme.zbirkaThemeColors

/**
 * Native Jetpack Compose HSV Custom Accent Color Picker bottom sheet with:
 * - Curated one-tap accent presets
 * - Smooth Hue (0-360°), Saturation, and Brightness sliders
 * - Live UI preview card (button, chip, and official Zbirka StrawberryMascot)
 * - Base surface selector (Light / Dark / OLED)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomAccentPickerSheet(
    initialArgb: Long,
    initialBase: CustomThemeBase,
    onSave: (accentArgb: Long, base: CustomThemeBase) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ZbirkaTheme.colors
    val typography = ZbirkaTheme.typography
    val spacing = ZbirkaTheme.spacing
    val sizes = ZbirkaTheme.sizes
    val shapes = ZbirkaTheme.shapes
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialHsv = remember(initialArgb) {
        FloatArray(3).also { hsv ->
            AndroidColor.colorToHSV(initialArgb.toInt(), hsv)
        }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.15f, 1f)) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.25f, 1f)) }
    var selectedBase by remember { mutableStateOf(initialBase) }

    val selectedColor = remember(hue, saturation, brightness) {
        Color(AndroidColor.HSVToColor(floatArrayOf(hue, saturation, brightness)))
    }
    val selectedArgb = remember(selectedColor) {
        selectedColor.toArgb().toLong() and 0xFFFFFFFFL
    }
    val previewColors = remember(selectedArgb, selectedBase) {
        zbirkaThemeColors(
            mode = ZbirkaThemeMode.Custom,
            customAccentArgb = selectedArgb,
            customThemeBase = selectedBase,
        )
    }

    val presetArgbs = remember {
        listOf(
            0xFF3355FFL,
            0xFFD13B15L,
            0xFF2E8B57L,
            0xFF7B4BFFL,
            0xFF00897BL,
            0xFFC2185BL,
            0xFFE67E22L,
        )
    }
    val hueSpectrum = remember {
        (0..360 step 30).map { h ->
            Color(AndroidColor.HSVToColor(floatArrayOf(h.toFloat(), 0.9f, 0.95f)))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = shapes.sheetTop,
        containerColor = colors.background,
        scrimColor = colors.scrim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = spacing.screenHorizontal, vertical = spacing.md)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            Text(
                text = stringResource(R.string.theme_custom_sheet_title),
                style = typography.sectionHeading,
                color = colors.ink,
            )

            // Live UI preview card (button + chip + official Zbirka strawberry mascot)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shapes.card)
                    .background(previewColors.surface)
                    .border(sizes.borderThin, previewColors.cardBorder, shapes.card)
                    .padding(spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.minTouchTarget)
                            .clip(CircleShape)
                            .background(previewColors.mascotButtonBackground)
                            .border(sizes.borderThin, previewColors.mascotBadgeBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        ZbirkaTheme(
                            themeMode = ZbirkaThemeMode.Custom,
                            customAccentArgb = selectedArgb,
                            customThemeBase = selectedBase,
                        ) {
                            StrawberryMascot(
                                mood = StrawberryMascotMood.WELCOME,
                                size = sizes.iconLg,
                                useThemeAccent = true,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(shapes.chip)
                            .background(previewColors.mascotButtonBackground)
                            .border(sizes.borderThin, previewColors.mascotBadgeBorder, shapes.chip)
                            .padding(horizontal = spacing.sm, vertical = spacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.theme_custom_preview_chip),
                            style = typography.caption,
                            color = previewColors.accent,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(shapes.buttonLarge)
                        .background(previewColors.accent)
                        .padding(horizontal = spacing.md, vertical = spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.theme_custom_preview_btn),
                        style = typography.button,
                        color = previewColors.onAccent,
                    )
                }
            }

            // Curated accent presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                presetArgbs.forEach { preset ->
                    val presetColor = Color(preset)
                    val isCurrent = (preset == selectedArgb)
                    Box(
                        modifier = Modifier
                            .size(sizes.quickPreviewActionSize)
                            .clip(CircleShape)
                            .background(presetColor)
                            .border(
                                if (isCurrent) sizes.borderAccent else sizes.borderThin,
                                if (isCurrent) colors.ink else colors.cardBorder,
                                CircleShape,
                            )
                            .clickable {
                                val hsv = FloatArray(3)
                                AndroidColor.colorToHSV(preset.toInt(), hsv)
                                hue = hsv[0]
                                saturation = hsv[1].coerceIn(0.15f, 1f)
                                brightness = hsv[2].coerceIn(0.25f, 1f)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = previewColors.onAccent,
                                modifier = Modifier.size(sizes.iconSm),
                            )
                        }
                    }
                }
            }

            // Hue rainbow slider
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(R.string.theme_custom_hue),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(spacing.sm)
                        .clip(shapes.chip)
                        .background(Brush.horizontalGradient(hueSpectrum)),
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = selectedColor,
                        activeTrackColor = selectedColor,
                    ),
                )
            }

            // Saturation slider
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(R.string.theme_custom_saturation),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Slider(
                    value = saturation,
                    onValueChange = { saturation = it },
                    valueRange = 0.15f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = selectedColor,
                        activeTrackColor = selectedColor,
                    ),
                )
            }

            // Brightness slider
            Column(verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                Text(
                    text = stringResource(R.string.theme_custom_brightness),
                    style = typography.overline,
                    color = colors.inkMuted,
                )
                Slider(
                    value = brightness,
                    onValueChange = { brightness = it },
                    valueRange = 0.25f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = selectedColor,
                        activeTrackColor = selectedColor,
                    ),
                )
            }

            // Base surface selector (Light / Dark / OLED)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                val baseOptions = listOf(
                    CustomThemeBase.LIGHT to R.string.theme_custom_base_light,
                    CustomThemeBase.DARK to R.string.theme_custom_base_dark,
                    CustomThemeBase.OLED to R.string.theme_custom_base_oled,
                )
                baseOptions.forEach { (base, labelRes) ->
                    val active = selectedBase == base
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = sizes.minTouchTarget)
                            .clip(shapes.iconControl)
                            .background(if (active) selectedColor else colors.surface)
                            .border(
                                sizes.borderThin,
                                if (active) selectedColor else colors.cardBorder,
                                shapes.iconControl,
                            )
                            .clickable { selectedBase = base }
                            .padding(horizontal = spacing.xs),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            style = typography.caption,
                            color = if (active) previewColors.onAccent else colors.ink,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Primary Save action
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = sizes.primaryActionHeight)
                    .clip(shapes.buttonLarge)
                    .background(selectedColor)
                    .clickable {
                        onSave(selectedArgb, selectedBase)
                        onDismiss()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.theme_custom_save),
                    style = typography.button,
                    color = previewColors.onAccent,
                )
            }
            Spacer(modifier = Modifier.height(spacing.xs))
        }
    }
}
