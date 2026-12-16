package ua.zbirka.app.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf

val LocalZbirkaColors = staticCompositionLocalOf { zbirkaLightColors() }
val LocalZbirkaTypography = staticCompositionLocalOf { ZbirkaTypography() }
val LocalZbirkaSpacing = staticCompositionLocalOf { ZbirkaSpacing() }
val LocalZbirkaRadii = staticCompositionLocalOf { ZbirkaRadii() }
val LocalZbirkaSizes = staticCompositionLocalOf { ZbirkaSizes() }
val LocalZbirkaShapes = staticCompositionLocalOf { ZbirkaShapes() }

@Composable
fun ZbirkaTheme(
    themeMode: ZbirkaThemeMode = ZbirkaThemeMode.Light,
    accent: ZbirkaAccent? = null,
    customAccentArgb: Long = 0xFF3355FFL,
    customThemeBase: ua.zbirka.app.domain.model.CustomThemeBase = ua.zbirka.app.domain.model.CustomThemeBase.LIGHT,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val targetColors = zbirkaThemeColors(
        mode = themeMode,
        isSystemDark = systemDark,
        accentOverride = accent,
        customAccentArgb = customAccentArgb,
        customThemeBase = customThemeBase,
    )
    val themeColorSpec = tween<androidx.compose.ui.graphics.Color>(
        durationMillis = ZbirkaMotion.THEME_TRANSITION_MS,
        easing = FastOutSlowInEasing,
    )
    val animBackground by animateColorAsState(targetColors.background, themeColorSpec, label = "theme_bg")
    val animSurface by animateColorAsState(targetColors.surface, themeColorSpec, label = "theme_surface")
    val animSurfaceMuted by animateColorAsState(targetColors.surfaceMuted, themeColorSpec, label = "theme_surface_muted")
    val animSurfaceElevated by animateColorAsState(targetColors.surfaceElevated, themeColorSpec, label = "theme_surface_elev")
    val animCardBorder by animateColorAsState(targetColors.cardBorder, themeColorSpec, label = "theme_card_border")
    val animBlockBorder by animateColorAsState(targetColors.blockBorder, themeColorSpec, label = "theme_block_border")
    val animBannerBg by animateColorAsState(targetColors.bannerBackground, themeColorSpec, label = "theme_banner_bg")
    val animBannerText by animateColorAsState(targetColors.bannerText, themeColorSpec, label = "theme_banner_text")
    val animMascotBtnBg by animateColorAsState(targetColors.mascotButtonBackground, themeColorSpec, label = "theme_mascot_btn_bg")
    val animMascotBadgeBg by animateColorAsState(targetColors.mascotBadgeBackground, themeColorSpec, label = "theme_mascot_badge_bg")
    val animMascotBadgeBorder by animateColorAsState(targetColors.mascotBadgeBorder, themeColorSpec, label = "theme_mascot_badge_border")
    val animSnackbarSurface by animateColorAsState(targetColors.snackbarSurface, themeColorSpec, label = "theme_snackbar_surface")
    val animSnackbarBorder by animateColorAsState(targetColors.snackbarBorder, themeColorSpec, label = "theme_snackbar_border")
    val animSnackbarText by animateColorAsState(targetColors.snackbarText, themeColorSpec, label = "theme_snackbar_text")
    val animInactiveSelector by animateColorAsState(targetColors.inactiveSelectorSurface, themeColorSpec, label = "theme_inactive_selector")
    val animInk by animateColorAsState(targetColors.ink, themeColorSpec, label = "theme_ink")
    val animInkMuted by animateColorAsState(targetColors.inkMuted, themeColorSpec, label = "theme_ink_muted")
    val animOutline by animateColorAsState(targetColors.outline, themeColorSpec, label = "theme_outline")
    val animAccent by animateColorAsState(targetColors.accent, themeColorSpec, label = "theme_accent")
    val animOnAccent by animateColorAsState(targetColors.onAccent, themeColorSpec, label = "theme_on_accent")
    val animSnackbarAction by animateColorAsState(targetColors.snackbarAction, themeColorSpec, label = "theme_snackbar_action")

    val colors = targetColors.copy(
        background = animBackground,
        surface = animSurface,
        surfaceMuted = animSurfaceMuted,
        surfaceElevated = animSurfaceElevated,
        cardBorder = animCardBorder,
        blockBorder = animBlockBorder,
        bannerBackground = animBannerBg,
        bannerText = animBannerText,
        mascotButtonBackground = animMascotBtnBg,
        mascotBadgeBackground = animMascotBadgeBg,
        mascotBadgeBorder = animMascotBadgeBorder,
        snackbarSurface = animSnackbarSurface,
        snackbarBorder = animSnackbarBorder,
        snackbarText = animSnackbarText,
        inactiveSelectorSurface = animInactiveSelector,
        ink = animInk,
        inkMuted = animInkMuted,
        outline = animOutline,
        accent = animAccent,
        onAccent = animOnAccent,
        snackbarAction = animSnackbarAction,
    )
    val useDarkTheme = colors.isDark

    val typography = ZbirkaTypography()
    val spacing = ZbirkaSpacing()
    val radii = ZbirkaRadii()
    val sizes = ZbirkaSizes()
    val shapes = ZbirkaShapes()

    // Bridge custom Zbirka tokens into MaterialTheme without Material You dynamicColorScheme.
    val materialColorScheme = if (useDarkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            tertiary = colors.bannerBackground,
            onTertiary = colors.bannerText,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkMuted,
            inverseSurface = colors.surfaceInverse,
            inverseOnSurface = colors.inkOnInverse,
            inversePrimary = colors.snackbarAction,
            outline = colors.outline,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            secondary = colors.accent,
            onSecondary = colors.onAccent,
            tertiary = colors.bannerBackground,
            onTertiary = colors.bannerText,
            background = colors.background,
            onBackground = colors.ink,
            surface = colors.surface,
            onSurface = colors.ink,
            surfaceVariant = colors.surfaceMuted,
            onSurfaceVariant = colors.inkMuted,
            inverseSurface = colors.surfaceInverse,
            inverseOnSurface = colors.inkOnInverse,
            inversePrimary = colors.snackbarAction,
            outline = colors.outline,
        )
    }

    val materialTypography = Typography(
        displaySmall = typography.wordmark,
        headlineMedium = typography.screenTitle,
        titleMedium = typography.sectionHeading,
        titleSmall = typography.cardTitle,
        bodyLarge = typography.body,
        bodyMedium = typography.bodyMedium,
        labelLarge = typography.button,
        labelMedium = typography.caption,
        labelSmall = typography.overline,
    )

    CompositionLocalProvider(
        LocalZbirkaColors provides colors,
        LocalZbirkaTypography provides typography,
        LocalZbirkaSpacing provides spacing,
        LocalZbirkaRadii provides radii,
        LocalZbirkaSizes provides sizes,
        LocalZbirkaShapes provides shapes,
        LocalContentColor provides colors.ink,
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = materialTypography,
            content = content,
        )
    }
}

object ZbirkaTheme {
    val colors: ZbirkaColors
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaColors.current

    val typography: ZbirkaTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaTypography.current

    val spacing: ZbirkaSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaSpacing.current

    val radii: ZbirkaRadii
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaRadii.current

    val sizes: ZbirkaSizes
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaSizes.current

    val shapes: ZbirkaShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalZbirkaShapes.current
}
