# Zbirka (`ua.zbirka.app`) — Design Guideline & Token Standard

## 1. Visual Identity & Mascot
- **Canvas & Safe Zone**: 108×108 adaptive icon canvas on a solid warm-paper `#F4F3EF` background, with the strawberry mascot bounding box centered inside the safe zone.
- **Brand Mascot & AI Action Trigger**: Zbirka uses its original blue strawberry mascot as both the launcher emblem and the unified accent-colored strawberry mascot button for AI actions across the app (no sparkle-star AI button).
- **Splash Screen**: Uses the Android 12+ `SplashScreen` API with `windowSplashScreenAnimatedIcon` pointing to `@drawable/ic_launcher_foreground` on `#F4F3EF`, matched in-app by `ZbirkaSplashOverlay`.
- **Asset Rule**: Existing launcher and mascot icon assets are preserved verbatim.

## 2. Multi-Theme Color System (`ui/theme/ZbirkaColor.kt`)
All UI surfaces, borders, text, icons, and badges MUST read exclusively from `ZbirkaTheme.colors` (zero hardcoded hex `Color(0x...)` or `.dp` literals outside `ui/theme/`). Six core themes (**Light**, **Lavender**, **Mint**, **Burgundy**, **Dark**, **OLED**) plus **System** auto-follow, with no Material You `dynamicColorScheme`, maintaining `>= 4.5:1` text contrast:
- **Light Theme (Pure Blue Palette — zero lavender tints)**:
  - Background `#F5F4EF`, Surface `#FFFFFF`, Primary Accent `#3358FF` (rich saturated blue for time badges, primary buttons, and mascot icon).
  - **Recipe of the Day (`bannerBackground`)**: `#E4E9FF` with dark text `#1A1D18` and dark icon.
  - **Mascot Button (`mascotButtonBackground`)**: `#DCE3FF` so it stands out subtly from the cream background while remaining distinct from the primary `+ Add recipe` button.
  - **Mascot Circular Badge (`mascotBadgeBackground` / `mascotBadgeBorder`)**: `#DCE3FF` fill, thin translucent `#3358FF` border (`28%` alpha), and `#3358FF` icon (used in Culinary Notes, Cook Mode assistant, and dialogs).
- **Mint Theme**: Soft, light, harmonious sage-mint palette — Accent `#2F8055`, Banner `#D4ECDC` with dark ink `#16251C`, Mascot Button `#CDE7D5`.
- **Burgundy Theme**: Soft, light, harmonious rose-burgundy palette — Accent `#A83B59`, Banner `#F2D8DF` with dark ink `#2B161D`, Mascot Button `#EECFD8`.
- **Lavender Theme**: Cohesive lavender palette — Accent `#6A4FCB`, Banner `#DAD0F6` with `#231D3A` ink, Mascot Button `#E1D9F7`.
- **Dark & OLED Themes**: Restrained neutral slate/black surfaces with muted `inactiveSelectorSurface` (`#252831` in Dark, `#121317` in OLED) so inactive theme selector cards/pills never glow overly bright or lavender.

## 3. Unified Notification & Snackbar Standard (`ZbirkaNotificationBanner`)
All snackbars, undo banners (*"Рецепт видалено"*, *"Чернетку видалено"*, *"Меню видалено"* with *"Скасувати"* / *"Undo"*), saved confirmations (*"Збережено у Збірці!"*), and AI progress banners MUST use `ZbirkaNotificationBanner`:
- **Surface**: Elevated light/theme surface block (`colors.snackbarSurface`), rounded corners (`shapes.button`, `20dp`), subtle `1dp` border (`colors.snackbarBorder`), and `sizes.aiBannerElevation`.
- **Typography & Action**: Crisp `colors.snackbarText` message with optional pill-shaped action button (`colors.mascotButtonBackground` container + `colors.snackbarAction` text).
- **Gradient Layering**: Notification banners MUST always render **above** `AiAssistantProcessingOverlay` and `AiEdgeGlowOverlay` in z-order so gradient tinting never bleeds inside the banner.

## 4. Block Boundaries, Spacing, Typography & Motion
- **Subtle Block Borders**: Every card, note block, text input, segmented switcher, and pinned bottom action bar uses a delicate `1dp` border (`sizes.borderThin` with `colors.cardBorder` or `colors.blockBorder`) so adjacent blocks never visually merge during scrolling.
- **Typography Scale**:
  - `Unbounded` (`600`/`700`): wordmark, screen titles, section headings, step badges, stat figures.
  - `Onest` (`400`/`500`/`600`/`700`): card titles, recipe bodies, buttons, chips, metadata, captions.
- **Spacing & Overflow**: `20dp` horizontal margins, `>= 44dp` touch targets, `TextOverflow.Ellipsis` + right padding in banners and chip rows, wrapping `FlowRow` (up to 3 rows) for contextual assistant chips without edge clipping, and IME-safe `WindowInsets.ime.union(WindowInsets.navigationBars)` layouts so bottom bars never collide with inputs.
- **Motion**: Cohesive `FastOutSlowInEasing` tween animations via `ZbirkaMotion` constants and `SizeTransform(clip = false)` on route transitions without flicker or frame hitches.
