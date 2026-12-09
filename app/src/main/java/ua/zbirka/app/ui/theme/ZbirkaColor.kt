package ua.zbirka.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class ZbirkaThemeMode {
    Light,
    Lavender,
    Mint,
    Burgundy,
    Dark,
    Oled,
    System,
}

enum class ZbirkaAccent(
    val color: Color,
    val onColor: Color,
    val onInverseColor: Color,
) {
    Persimmon(
        color = Color(0xFFD13B15),
        onColor = Color(0xFFFFFFFF),
        onInverseColor = Color(0xFFFFA085),
    ),
    Blue(
        color = Color(0xFF3358FF),
        onColor = Color(0xFFFFFFFF),
        onInverseColor = Color(0xFF9EB0FF),
    ),
    Lime(
        color = Color(0xFFD8F36A),
        onColor = Color(0xFF181A17),
        onInverseColor = Color(0xFFD8F36A),
    ),
    Lavender(
        color = Color(0xFF6A4FCB),
        onColor = Color(0xFFFFFFFF),
        onInverseColor = Color(0xFFD4C9F3),
    ),
    Mint(
        color = Color(0xFF277A4E),
        onColor = Color(0xFFFFFFFF),
        onInverseColor = Color(0xFF9FE3BC),
    ),
    Lemon(
        color = Color(0xFFF5D547),
        onColor = Color(0xFF181A17),
        onInverseColor = Color(0xFFF5D547),
    ),
}

@Immutable
data class ZbirkaCardTints(
    val peach: Color,
    val butter: Color,
    val mint: Color,
    val lavender: Color,
    val peachSoft: Color,
    val mintSoft: Color,
    val lavenderSoft: Color,
)

@Immutable
data class ZbirkaColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val surfaceElevated: Color,
    val surfaceInverse: Color,
    val cardBorder: Color,
    val bannerBackground: Color,
    val bannerText: Color,
    val bannerSubtext: Color,
    val sparkleIcon: Color,
    val darkCardSurface: Color,
    val darkCardTitle: Color,
    val darkCardSecondary: Color,
    val darkCardSoftLabel: Color,
    val ink: Color,
    val inkMuted: Color,
    val inkOnInverse: Color,
    val outline: Color,
    val outlineStrong: Color,
    val lime: Color,
    val onLime: Color,
    val brandSurface: Color,
    val splashSurface: Color = ZbirkaPalette.SplashPaper,
    val splashBrandBlue: Color = ZbirkaPalette.SplashBrandBlue,
    val splashShimmerHighlight: Color = ZbirkaPalette.SplashShimmerHighlight,
    val warning: Color,
    val warningContainer: Color,
    val onWarning: Color,
    val accent: Color,
    val onAccent: Color,
    val snackbarAction: Color,
    val accentOption: ZbirkaAccent,
    val scrim: Color,
    val favorite: Color,
    val cardTints: ZbirkaCardTints,
    val isDark: Boolean,
)

object ZbirkaPalette {
    val DeepForestInk = Color(0xFF16241C)
    val SplashPaper = Color(0xFFF6F3EE)
    val SplashBrandBlue = Color(0xFF1C4AFF)
    val SplashShimmerHighlight = Color(0xFFDCE6FF)
    val NeutralDarkCard = Color(0xFF181A17)
    val DarkCardTitle = Color(0xFFF5F4EF)
    val DarkCardSecondary = Color(0xFFB8BBB3)
    val DarkCardSoftLabel = Color(0xB3F5F4EF)
    val BrandLime = Color(0xFFD8F36A)
    val WarningYellow = Color(0xFFF5D547)
    val FavoriteCoral = Color(0xFFFF5B2E)
    val ScrimLight = Color(0x881A1D18)
    val ScrimDark = Color(0xB3000000)

    // 1. Light theme
    val LightBackground = Color(0xFFF5F4EF)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceMuted = Color(0xFFE9E8E2)
    val LightInk = Color(0xFF1A1D18)
    val LightInkMuted = Color(0xFF666A61)
    val LightAccent = Color(0xFF3358FF)
    val LightOnAccent = Color(0xFFFFFFFF)
    val LightBannerBg = Color(0xFFDAD5F3)
    val LightBannerText = Color(0xFF1A1D18)
    val LightSparkle = Color(0xFF2440D6)
    val LightTile1 = Color(0xFFCFC8EE)
    val LightTile2 = Color(0xFFF3DFA0)
    val LightOutline = Color(0xFFDCDAD2)
    val LightWarningContainer = Color(0xFFFDF2C4)

    // 2. Lavender theme
    val LavenderBackground = Color(0xFFEFEBF8)
    val LavenderSurface = Color(0xFFFAF8FF)
    val LavenderSurfaceMuted = Color(0xFFE1DAF2)
    val LavenderInk = Color(0xFF231D3A)
    val LavenderInkMuted = Color(0xFF6A6384)
    val LavenderAccent = Color(0xFF6A4FCB)
    val LavenderOnAccent = Color(0xFFFFFFFF)
    val LavenderBannerBg = Color(0xFFDAD0F6)
    val LavenderBannerText = Color(0xFF231D3A)
    val LavenderInverseSurface = Color(0xFF473A75)
    val LavenderInverseText = Color(0xFFFFFFFF)
    val LavenderTile1 = Color(0xFFD4C9F3)
    val LavenderTile2 = Color(0xFFF0D9E6)

    // 3. Mint theme
    val MintBackground = Color(0xFFEAF2EC)
    val MintSurface = Color(0xFFF8FCF9)
    val MintSurfaceMuted = Color(0xFFD8E7DD)
    val MintInk = Color(0xFF16251C)
    val MintInkMuted = Color(0xFF586C5F)
    val MintAccent = Color(0xFF277A4E)
    val MintOnAccent = Color(0xFFFFFFFF)
    val MintBannerBg = Color(0xFF1F3B2C)
    val MintBannerText = Color(0xFFFFFFFF)
    val MintTile1 = Color(0xFFBFE0CB)
    val MintTile2 = Color(0xFFE8E2B5)

    // 4. Burgundy theme
    val BurgundyBackground = Color(0xFFF7EFF1)
    val BurgundySurface = Color(0xFFFFFAFB)
    val BurgundySurfaceMuted = Color(0xFFECDCE0)
    val BurgundyInk = Color(0xFF2B161D)
    val BurgundyInkMuted = Color(0xFF6F535C)
    val BurgundyAccent = Color(0xFF8E2442)
    val BurgundyOnAccent = Color(0xFFFFFFFF)
    val BurgundyBannerBg = Color(0xFF381622)
    val BurgundyBannerText = Color(0xFFFFFFFF)
    val BurgundyTile1 = Color(0xFFEBC5CF)
    val BurgundyTile2 = Color(0xFFE7D3C5)
    val BurgundySnackbarAction = Color(0xFFF2B8C6)

    // 5. Dark theme
    val DarkBackground = Color(0xFF16181D)
    val DarkSurface = Color(0xFF21242B)
    val DarkSurfaceMuted = Color(0xFF2C3039)
    val DarkInk = Color(0xFFECEEF2)
    val DarkInkMuted = Color(0xFFA0A5B0)
    val DarkAccent = Color(0xFF7C93FF)
    val DarkOnAccent = Color(0xFF0E1330)
    val DarkBannerBg = Color(0xFF0D0F12)
    val DarkBannerText = Color(0xFFECEEF2)
    val DarkTile1 = Color(0xFF3A3F66)
    val DarkTile2 = Color(0xFF5A4E2E)
    val DarkWarningContainer = Color(0xFF3E3618)

    // 6. OLED theme
    val OledBackground = Color(0xFF000000)
    val OledSurface = Color(0xFF0C0C0E)
    val OledSurfaceMuted = Color(0xFF1A1B1F)
    val OledBorder = Color(0xFF1E1F24)
    val OledInk = Color(0xFFF2F2F4)
    val OledInkMuted = Color(0xFF92949D)
    val OledAccent = Color(0xFF8A9CFF)
    val OledOnAccent = Color(0xFF000000)
    val OledBannerBg = Color(0xFF17181C)
    val OledBannerText = Color(0xFFF2F2F4)
    val OledTile1 = Color(0xFF25284A)
    val OledTile2 = Color(0xFF3D3522)

    val LightCardTints = ZbirkaCardTints(
        peach = LightTile1,
        butter = LightTile2,
        mint = LightTile1,
        lavender = LightTile1,
        peachSoft = LightTile1,
        mintSoft = LightTile2,
        lavenderSoft = LightTile1,
    )

    val LavenderCardTints = ZbirkaCardTints(
        peach = LavenderTile1,
        butter = LavenderTile2,
        mint = LavenderTile1,
        lavender = LavenderTile1,
        peachSoft = LavenderTile1,
        mintSoft = LavenderTile2,
        lavenderSoft = LavenderTile1,
    )

    val MintCardTints = ZbirkaCardTints(
        peach = MintTile1,
        butter = MintTile2,
        mint = MintTile1,
        lavender = MintTile1,
        peachSoft = MintTile1,
        mintSoft = MintTile2,
        lavenderSoft = MintTile1,
    )

    val BurgundyCardTints = ZbirkaCardTints(
        peach = BurgundyTile1,
        butter = BurgundyTile2,
        mint = BurgundyTile1,
        lavender = BurgundyTile1,
        peachSoft = BurgundyTile1,
        mintSoft = BurgundyTile2,
        lavenderSoft = BurgundyTile1,
    )

    val DarkCardTints = ZbirkaCardTints(
        peach = DarkTile1,
        butter = DarkTile2,
        mint = DarkTile1,
        lavender = DarkTile1,
        peachSoft = DarkTile1,
        mintSoft = DarkTile2,
        lavenderSoft = DarkTile1,
    )

    val OledCardTints = ZbirkaCardTints(
        peach = OledTile1,
        butter = OledTile2,
        mint = OledTile1,
        lavender = OledTile1,
        peachSoft = OledTile1,
        mintSoft = OledTile2,
        lavenderSoft = OledTile1,
    )
}

fun resolveThemeModeSafely(rawName: String?): ZbirkaThemeMode {
    val clean = rawName?.trim().orEmpty()
    if (clean.isEmpty()) return ZbirkaThemeMode.System
    if (clean.equals("amber", ignoreCase = true)) return ZbirkaThemeMode.Burgundy
    return ZbirkaThemeMode.entries.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        ?: ZbirkaThemeMode.System
}

fun zbirkaThemeColors(
    mode: ZbirkaThemeMode,
    isSystemDark: Boolean = false,
    accentOverride: ZbirkaAccent? = null,
): ZbirkaColors {
    val resolved = if (mode == ZbirkaThemeMode.System) {
        if (isSystemDark) ZbirkaThemeMode.Dark else ZbirkaThemeMode.Light
    } else {
        mode
    }
    return when (resolved) {
        ZbirkaThemeMode.Light -> zbirkaLightColors(accentOverride)
        ZbirkaThemeMode.Lavender -> ZbirkaColors(
            background = ZbirkaPalette.LavenderBackground,
            surface = ZbirkaPalette.LavenderSurface,
            surfaceMuted = ZbirkaPalette.LavenderSurfaceMuted,
            surfaceElevated = ZbirkaPalette.LavenderSurface,
            surfaceInverse = ZbirkaPalette.LavenderInverseSurface,
            cardBorder = Color.Transparent,
            bannerBackground = ZbirkaPalette.LavenderBannerBg,
            bannerText = ZbirkaPalette.LavenderBannerText,
            bannerSubtext = ZbirkaPalette.LavenderInkMuted,
            sparkleIcon = ZbirkaPalette.LavenderAccent,
            darkCardSurface = ZbirkaPalette.LavenderBannerBg,
            darkCardTitle = ZbirkaPalette.LavenderBannerText,
            darkCardSecondary = ZbirkaPalette.LavenderInkMuted,
            darkCardSoftLabel = ZbirkaPalette.LavenderInkMuted,
            ink = ZbirkaPalette.LavenderInk,
            inkMuted = ZbirkaPalette.LavenderInkMuted,
            inkOnInverse = ZbirkaPalette.LavenderInverseText,
            outline = ZbirkaPalette.LavenderInkMuted.copy(alpha = 0.35f),
            outlineStrong = ZbirkaPalette.LavenderInkMuted,
            lime = ZbirkaPalette.BrandLime,
            onLime = ZbirkaPalette.NeutralDarkCard,
            brandSurface = ZbirkaPalette.DeepForestInk,
            warning = ZbirkaPalette.WarningYellow,
            warningContainer = ZbirkaPalette.LightWarningContainer,
            onWarning = ZbirkaPalette.NeutralDarkCard,
            accent = accentOverride?.color ?: ZbirkaPalette.LavenderAccent,
            onAccent = accentOverride?.onColor ?: ZbirkaPalette.LavenderOnAccent,
            snackbarAction = accentOverride?.onInverseColor ?: ZbirkaPalette.LavenderTile1,
            accentOption = accentOverride ?: ZbirkaAccent.Lavender,
            scrim = ZbirkaPalette.ScrimLight,
            favorite = ZbirkaPalette.FavoriteCoral,
            cardTints = ZbirkaPalette.LavenderCardTints,
            isDark = false,
        )
        ZbirkaThemeMode.Mint -> ZbirkaColors(
            background = ZbirkaPalette.MintBackground,
            surface = ZbirkaPalette.MintSurface,
            surfaceMuted = ZbirkaPalette.MintSurfaceMuted,
            surfaceElevated = ZbirkaPalette.MintSurface,
            surfaceInverse = ZbirkaPalette.MintBannerBg,
            cardBorder = Color.Transparent,
            bannerBackground = ZbirkaPalette.MintBannerBg,
            bannerText = ZbirkaPalette.MintBannerText,
            bannerSubtext = ZbirkaPalette.MintBannerText.copy(alpha = 0.72f),
            sparkleIcon = ZbirkaPalette.MintAccent,
            darkCardSurface = ZbirkaPalette.MintBannerBg,
            darkCardTitle = ZbirkaPalette.MintBannerText,
            darkCardSecondary = ZbirkaPalette.DarkCardSecondary,
            darkCardSoftLabel = ZbirkaPalette.MintBannerText.copy(alpha = 0.72f),
            ink = ZbirkaPalette.MintInk,
            inkMuted = ZbirkaPalette.MintInkMuted,
            inkOnInverse = ZbirkaPalette.MintBannerText,
            outline = ZbirkaPalette.MintInkMuted.copy(alpha = 0.35f),
            outlineStrong = ZbirkaPalette.MintInkMuted,
            lime = ZbirkaPalette.BrandLime,
            onLime = ZbirkaPalette.NeutralDarkCard,
            brandSurface = ZbirkaPalette.DeepForestInk,
            warning = ZbirkaPalette.WarningYellow,
            warningContainer = ZbirkaPalette.LightWarningContainer,
            onWarning = ZbirkaPalette.NeutralDarkCard,
            accent = accentOverride?.color ?: ZbirkaPalette.MintAccent,
            onAccent = accentOverride?.onColor ?: ZbirkaPalette.MintOnAccent,
            snackbarAction = accentOverride?.onInverseColor ?: ZbirkaAccent.Mint.onInverseColor,
            accentOption = accentOverride ?: ZbirkaAccent.Mint,
            scrim = ZbirkaPalette.ScrimLight,
            favorite = ZbirkaPalette.FavoriteCoral,
            cardTints = ZbirkaPalette.MintCardTints,
            isDark = false,
        )
        ZbirkaThemeMode.Burgundy -> ZbirkaColors(
            background = ZbirkaPalette.BurgundyBackground,
            surface = ZbirkaPalette.BurgundySurface,
            surfaceMuted = ZbirkaPalette.BurgundySurfaceMuted,
            surfaceElevated = ZbirkaPalette.BurgundySurface,
            surfaceInverse = ZbirkaPalette.BurgundyBannerBg,
            cardBorder = Color.Transparent,
            bannerBackground = ZbirkaPalette.BurgundyBannerBg,
            bannerText = ZbirkaPalette.BurgundyBannerText,
            bannerSubtext = ZbirkaPalette.BurgundyBannerText.copy(alpha = 0.72f),
            sparkleIcon = ZbirkaPalette.BurgundyAccent,
            darkCardSurface = ZbirkaPalette.BurgundyBannerBg,
            darkCardTitle = ZbirkaPalette.BurgundyBannerText,
            darkCardSecondary = ZbirkaPalette.DarkCardSecondary,
            darkCardSoftLabel = ZbirkaPalette.BurgundyBannerText.copy(alpha = 0.72f),
            ink = ZbirkaPalette.BurgundyInk,
            inkMuted = ZbirkaPalette.BurgundyInkMuted,
            inkOnInverse = ZbirkaPalette.BurgundyBannerText,
            outline = ZbirkaPalette.BurgundyInkMuted.copy(alpha = 0.35f),
            outlineStrong = ZbirkaPalette.BurgundyInkMuted,
            lime = ZbirkaPalette.BrandLime,
            onLime = ZbirkaPalette.NeutralDarkCard,
            brandSurface = ZbirkaPalette.DeepForestInk,
            warning = ZbirkaPalette.WarningYellow,
            warningContainer = ZbirkaPalette.LightWarningContainer,
            onWarning = ZbirkaPalette.NeutralDarkCard,
            accent = accentOverride?.color ?: ZbirkaPalette.BurgundyAccent,
            onAccent = accentOverride?.onColor ?: ZbirkaPalette.BurgundyOnAccent,
            snackbarAction = accentOverride?.onInverseColor ?: ZbirkaPalette.BurgundySnackbarAction,
            accentOption = accentOverride ?: ZbirkaAccent.Persimmon,
            scrim = ZbirkaPalette.ScrimLight,
            favorite = ZbirkaPalette.FavoriteCoral,
            cardTints = ZbirkaPalette.BurgundyCardTints,
            isDark = false,
        )
        ZbirkaThemeMode.Dark -> zbirkaDarkColors(accentOverride)
        ZbirkaThemeMode.Oled -> ZbirkaColors(
            background = ZbirkaPalette.OledBackground,
            surface = ZbirkaPalette.OledSurface,
            surfaceMuted = ZbirkaPalette.OledSurfaceMuted,
            surfaceElevated = ZbirkaPalette.OledSurface,
            surfaceInverse = ZbirkaPalette.OledBannerBg,
            cardBorder = ZbirkaPalette.OledBorder,
            bannerBackground = ZbirkaPalette.OledBannerBg,
            bannerText = ZbirkaPalette.OledBannerText,
            bannerSubtext = ZbirkaPalette.OledBannerText.copy(alpha = 0.72f),
            sparkleIcon = ZbirkaPalette.OledAccent,
            darkCardSurface = ZbirkaPalette.OledBannerBg,
            darkCardTitle = ZbirkaPalette.OledBannerText,
            darkCardSecondary = ZbirkaPalette.OledInkMuted,
            darkCardSoftLabel = ZbirkaPalette.OledBannerText.copy(alpha = 0.72f),
            ink = ZbirkaPalette.OledInk,
            inkMuted = ZbirkaPalette.OledInkMuted,
            inkOnInverse = ZbirkaPalette.OledBannerText,
            outline = ZbirkaPalette.OledBorder,
            outlineStrong = ZbirkaPalette.OledInkMuted,
            lime = ZbirkaPalette.BrandLime,
            onLime = ZbirkaPalette.NeutralDarkCard,
            brandSurface = ZbirkaPalette.DeepForestInk,
            warning = ZbirkaPalette.WarningYellow,
            warningContainer = ZbirkaPalette.DarkWarningContainer,
            onWarning = ZbirkaPalette.NeutralDarkCard,
            accent = accentOverride?.color ?: ZbirkaPalette.OledAccent,
            onAccent = accentOverride?.onColor ?: ZbirkaPalette.OledOnAccent,
            snackbarAction = accentOverride?.onInverseColor ?: ZbirkaPalette.OledAccent,
            accentOption = accentOverride ?: ZbirkaAccent.Blue,
            scrim = ZbirkaPalette.ScrimDark,
            favorite = ZbirkaPalette.FavoriteCoral,
            cardTints = ZbirkaPalette.OledCardTints,
            isDark = true,
        )
        ZbirkaThemeMode.System -> zbirkaLightColors(accentOverride)
    }
}

fun zbirkaLightColors(accent: ZbirkaAccent? = null): ZbirkaColors = ZbirkaColors(
    background = ZbirkaPalette.LightBackground,
    surface = ZbirkaPalette.LightSurface,
    surfaceMuted = ZbirkaPalette.LightSurfaceMuted,
    surfaceElevated = ZbirkaPalette.LightSurface,
    surfaceInverse = ZbirkaPalette.NeutralDarkCard,
    cardBorder = Color.Transparent,
    bannerBackground = ZbirkaPalette.LightBannerBg,
    bannerText = ZbirkaPalette.LightBannerText,
    bannerSubtext = ZbirkaPalette.LightInkMuted,
    sparkleIcon = ZbirkaPalette.LightSparkle,
    darkCardSurface = ZbirkaPalette.NeutralDarkCard,
    darkCardTitle = ZbirkaPalette.DarkCardTitle,
    darkCardSecondary = ZbirkaPalette.DarkCardSecondary,
    darkCardSoftLabel = ZbirkaPalette.DarkCardSoftLabel,
    ink = ZbirkaPalette.LightInk,
    inkMuted = ZbirkaPalette.LightInkMuted,
    inkOnInverse = ZbirkaPalette.DarkCardTitle,
    outline = ZbirkaPalette.LightOutline,
    outlineStrong = ZbirkaPalette.LightInkMuted,
    lime = ZbirkaPalette.BrandLime,
    onLime = ZbirkaPalette.NeutralDarkCard,
    brandSurface = ZbirkaPalette.DeepForestInk,
    warning = ZbirkaPalette.WarningYellow,
    warningContainer = ZbirkaPalette.LightWarningContainer,
    onWarning = ZbirkaPalette.NeutralDarkCard,
    accent = accent?.color ?: ZbirkaPalette.LightAccent,
    onAccent = accent?.onColor ?: ZbirkaPalette.LightOnAccent,
    snackbarAction = accent?.onInverseColor ?: ZbirkaAccent.Blue.onInverseColor,
    accentOption = accent ?: ZbirkaAccent.Blue,
    scrim = ZbirkaPalette.ScrimLight,
    favorite = ZbirkaPalette.FavoriteCoral,
    cardTints = ZbirkaPalette.LightCardTints,
    isDark = false,
)

fun zbirkaDarkColors(accent: ZbirkaAccent? = null): ZbirkaColors = ZbirkaColors(
    background = ZbirkaPalette.DarkBackground,
    surface = ZbirkaPalette.DarkSurface,
    surfaceMuted = ZbirkaPalette.DarkSurfaceMuted,
    surfaceElevated = ZbirkaPalette.DarkSurface,
    surfaceInverse = ZbirkaPalette.DarkBannerBg,
    cardBorder = Color.Transparent,
    bannerBackground = ZbirkaPalette.DarkBannerBg,
    bannerText = ZbirkaPalette.DarkBannerText,
    bannerSubtext = ZbirkaPalette.DarkInkMuted,
    sparkleIcon = ZbirkaPalette.DarkAccent,
    darkCardSurface = ZbirkaPalette.DarkBannerBg,
    darkCardTitle = ZbirkaPalette.DarkBannerText,
    darkCardSecondary = ZbirkaPalette.DarkInkMuted,
    darkCardSoftLabel = ZbirkaPalette.DarkInkMuted,
    ink = ZbirkaPalette.DarkInk,
    inkMuted = ZbirkaPalette.DarkInkMuted,
    inkOnInverse = ZbirkaPalette.DarkBannerText,
    outline = ZbirkaPalette.DarkSurfaceMuted,
    outlineStrong = ZbirkaPalette.DarkInkMuted,
    lime = ZbirkaPalette.BrandLime,
    onLime = ZbirkaPalette.NeutralDarkCard,
    brandSurface = ZbirkaPalette.DeepForestInk,
    warning = ZbirkaPalette.WarningYellow,
    warningContainer = ZbirkaPalette.DarkWarningContainer,
    onWarning = ZbirkaPalette.NeutralDarkCard,
    accent = accent?.color ?: ZbirkaPalette.DarkAccent,
    onAccent = accent?.onColor ?: ZbirkaPalette.DarkOnAccent,
    snackbarAction = accent?.onInverseColor ?: ZbirkaPalette.DarkAccent,
    accentOption = accent ?: ZbirkaAccent.Blue,
    scrim = ZbirkaPalette.ScrimDark,
    favorite = ZbirkaPalette.FavoriteCoral,
    cardTints = ZbirkaPalette.DarkCardTints,
    isDark = true,
)
