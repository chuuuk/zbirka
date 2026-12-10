# Zbirka (`ua.zbirka.app`) — Technical & Visual Guideline

## Visual Identity & Themes

### Logo, Mascot, and App Icon
- **Canvas & Safe Zone**: 108×108 adaptive icon canvas on a solid warm-paper `#F4F3EF` background, with the strawberry mascot bounding box centred inside the safe zone for generous breathing room.
- **Brand Mascot & AI Action Trigger**: Zbirka uses its original blue strawberry mascot as both the launcher/brand emblem and the unified **accent-colored strawberry mascot button** for AI actions across the app (no sparkle-star AI button).
- **Monochrome Layer**: Clean single-colour silhouette for Android 13+ themed icons.
- **Splash Screen**: Uses the Android 12+ `SplashScreen` API with `windowSplashScreenAnimatedIcon` pointing to `@drawable/ic_launcher_foreground` on a plain `#F4F3EF` `windowSplashScreenBackground`, matched in-app by `ZbirkaSplashOverlay` at the same size with a smooth exit.
- **Asset Rule**: Existing launcher and mascot icon assets are preserved verbatim; they are never regenerated or replaced with external raster drawings. Play Store 512 px listing asset lives at `docs/store/ic_launcher_512.png`.

- **Theme Modes**: Six core themes (**Light**, **Lavender**, **Mint**, **Burgundy**, **Dark**, **OLED**) plus harmonious **System** (`Як у системі`) mapping, with no Material You `dynamicColorScheme`, ensuring `>= 4.5:1` text contrast across all states. See [DESIGN_GUIDELINE.md](DESIGN_GUIDELINE.md) for locked Light blue palette tokens (`#E4E9FF` Recipe of the Day, `#DCE3FF` mascot button/badge), softened Mint/Burgundy palettes, restrained Dark/OLED inactive selectors, subtle `1dp` block borders (`blockBorder`/`cardBorder`), and the unified `ZbirkaNotificationBanner` standard rendered strictly above any AI gradient overlay.
- **Typography Scale**:
  - `Unbounded` (600/700): wordmark (~34sp), screen titles (26–30sp), section headings (17–19sp), step badges, stat figures, with subtle tight tracking on large display text.
  - `Onest` (400/500/600/700): card titles (15sp Bold), body/ingredients/steps (15–16sp, ~1.5 line height), captions/chips/metadata (12–13sp).
- **Spacing & Radii**: 20dp horizontal screen margins, 24dp card corners, 32dp large sheet/detail overlap corners, 20–22dp buttons, full-pill chips, 48x48dp icon controls (16dp radius), minimum 44dp touch targets.

## Core Screens & Functional Flows
1. **Recipes Home (`Grid` & `List`)**:
   - Header with wordmark, item count (e.g., `128 рецептів` / `128 recipes`), and filter/settings access.
   - Segmented switch between `Recipes` and `Menus`.
   - Offline instant search (Room FTS prefix matching with Ukrainian apostrophe normalization, `ґ`/`г` leniency, diacritic insensitivity, multi-term AND, tags, and ingredient queries).
   - Horizontally scrollable filter chips (`All`, `Favorites`, user tags), sort selector (`Recent`, `A–Z`, `Time`, `Favorites first`), and persisted `Grid` (2-column cards with eye quick-preview button / long-press) vs. `List` (76dp thumbnail row with metadata, single tag, favorite toggle) switcher.
   - Bottom action area with primary `+ Add recipe` action and secondary accent-colored strawberry mascot AI button.
2. **Quick Preview Sheet**:
   - Triggered via card eye icon or long-press over a dimmed list; opens to ~50% screen height above pinned `Open recipe` + `Cook` actions; swiping up on the sheet transitions directly into full `Recipe Detail`.
3. **Recipe Detail & Cook Mode**:
   - Recipe Detail: horizontal swipe navigation between recipes in the active list context, overlapping rounded content sheet over cover, tags, title, 3 stat cards (time, servings, difficulty), description, interactive servings stepper (`-`/`+`) that rescales quantities with friendly fractions/rounding, checkable ingredients (grouped by section) with interactive uncommon-ingredient tooltips, numbered steps with optional timers, many-to-many linked prep-recipes, and `Edit` + `Cook` actions.
   - Cook Mode: step-by-step full-screen view with wake-lock, swipe/button navigation, top-bar `Ask AI` accent strawberry mascot button for the embedded contextual AI assistant, inline uncommon-ingredient tooltips, and parallel foreground timers with notifications + alarm/sound/vibration that survive screen exits.
4. **Create Recipe, Drafts, AI Import & Review Gate**:
   - Entry chooser (`Manual`, `From photo`, `From video`, `From link`), quick paste field, AI disclosure & review explanation, and `Resume draft` row with automatic local draft persistence plus Android Share Sheet intake (`text`, `URL`, `image`, `video`).
   - Full-resolution cropping before downscaling (`<= 1600px`), web/JSON-LD parsing and caption extraction (auto-expanding collapsed sections, prioritizing post/description text over chrome/login noise, with editable preview before AI call).
   - Soft-feathered inward/outward edge-only AI glow indicator (zero hard corner cut lines, zero interior band across content) + `Review Gate` showing counts, yellow `Check` badges with conflict explanations, inline editing, and explicit `Save to Zbirka` confirmation.
5. **Menus & Merged Shopping List**:
   - `Upcoming` (prominent dark card with countdown, date, guests, dish count, overlapping thumbs) and `Past` sections; create from scratch or duplicate prior menus; customizable courses (`Starters`, `Mains`, `Desserts`, `Drinks`, etc.), reorderable/removable dishes, festival notes, combined Cook Mode launch, and merged/rescaled shopping list (`g<->kg`, `ml<->l`, `tsp/tbsp/cup` where compatible; separate lines for incompatible units).
6. **Settings, Localization & Local Backup**:
   - Privacy notice card, Appearance (Light/Dark/System, uniform circular accent swatches, language: System / Ukrainian / English without black flash or theme reset, view preferences), Data (JSON/ZIP backup export & UUID-aware restore without overwriting newer items or exporting secrets), AI Import (encrypted Keystore API key, configurable Flash-class model constant, `Always show review` toggle, recognition language), and compact centered footer (`Zbirka • Version <versionName>`) where tapping `Zbirka` opens an info sheet and 3 rapid taps on `Version` opens the hidden Engineering Menu (Changelog & App Logs).