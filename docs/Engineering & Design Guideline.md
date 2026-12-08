# Zbirka (`ua.zbirka.app`) — Technical & Visual Guideline

## Visual Identity & Themes

### Logo and App Icon
- **Canvas & Safe Zone**: 108×108 adaptive icon canvas on a solid warm-paper `#F4F3EF` background, with the symbol bounding box at ~58 of 108 units centred inside the safe zone for generous breathing room.
- **Foreground Shapes**: Uppercase Cyrillic letter «З» (Unbounded Bold converted to outlines) and one large four-point sparkle both filled in `#3355FF`; the large sparkle touches the top-right of the letter so they read as a single silhouette. One small four-point sparkle in ink `#1B1D16` sits to the right, close to the large sparkle.
- **Monochrome Layer**: The exact same three shapes rendered in a single colour for Android 13+ themed icons.
- **Splash Screen**: Uses the Android 12+ `SplashScreen` API with `windowSplashScreenAnimatedIcon` pointing to `@drawable/ic_launcher_foreground` on a plain `#F4F3EF` `windowSplashScreenBackground`, matched in-app by `ZbirkaSplashOverlay` at the same size with a fade-only exit (no scale jump, no outer card, no outline).
- **Palette**: `#F4F3EF` (background), `#3355FF` (letter «З» and large sparkle), `#1B1D16` (small sparkle).
- **Asset Rule**: Icon assets are copied verbatim from `refs/icon-v4/`; they are never regenerated, redrawn, traced, resized, recolored, or repositioned. Play Store 512 px listing asset lives at `docs/store/ic_launcher_512.png`.

- **Theme Modes**: Six core themes (**Light**, **Lavender**, **Mint**, **Burgundy**, **Dark**, **OLED**) plus harmonious **System** (`Як у системі`) mapping, with no Material You `dynamicColorScheme`, ensuring `>= 4.5:1` text contrast across all states.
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
   - Bottom action area with primary `New recipe` action and secondary AI action.
2. **Quick Preview Sheet**:
   - Triggered via card eye icon or long-press over a dimmed list; opens to ~50% screen height, clipping overflowing bottom content behind a smooth gradient fade above pinned `Open recipe` + `Cook` actions; swiping up on the sheet transitions directly into full `Recipe Detail`.
3. **Recipe Detail & Cook Mode**:
   - Recipe Detail: overlapping rounded content sheet over cover, tags, title, 3 stat cards (time, servings, difficulty), description, interactive servings stepper (`-`/`+`) that rescales quantities with friendly fractions/rounding, checkable ingredients (grouped by section), numbered steps with optional timers, many-to-many linked prep-recipes, and `Cook` + `Add to shopping list` actions.
   - Cook Mode: step-by-step full-screen view with wake-lock, swipe/button navigation, ingredient sheet access, and parallel foreground timers with notifications + alarm/sound/vibration that survive screen exits and support multi-dish menu cooking.
4. **Create Recipe, Drafts, AI Import & Review Gate**:
   - Entry chooser (`Manual`, `From photo`, `From video`, `From link`), quick paste field, AI disclosure & review explanation, and `Resume draft` row with automatic local draft persistence plus Android Share Sheet intake (`text`, `URL`, `image`, `video`).
   - Full-resolution cropping before downscaling (`<= 1600px`), web/JSON-LD parsing and caption extraction (auto-expanding collapsed sections, prioritizing post/description text over chrome/login noise, with editable preview before AI call).
   - Soft-feathered inward/outward edge-only AI glow indicator (zero hard corner cut lines, zero interior band across content) + `Review Gate` showing counts, yellow `Check` badges with conflict explanations, inline editing, and explicit `Save to Zbirka` confirmation.
5. **Menus & Merged Shopping List**:
   - `Upcoming` (prominent dark card with countdown, date, guests, dish count, overlapping thumbs) and `Past` sections; create from scratch or duplicate prior menus; customizable courses (`Starters`, `Mains`, `Desserts`, `Drinks`, etc.), reorderable/removable dishes, festival notes, combined Cook Mode launch, and merged/rescaled shopping list (`g<->kg`, `ml<->l`, `tsp/tbsp/cup` where compatible; separate lines for incompatible units).
6. **Settings, Localization & Local Backup**:
   - Privacy notice card, Appearance (Light/Dark/System, uniform circular accent swatches, language: System / Ukrainian / English without black flash or theme reset, view preferences), Data (JSON/ZIP backup export & UUID-aware restore without overwriting newer items or exporting secrets), AI Import (encrypted Keystore API key, configurable Flash-class model constant, `Always show review` toggle, recognition language), and compact centered footer (`Zbirka • Version <versionName>`) where tapping `Zbirka` opens an info sheet and 3 rapid taps on `Version` opens the hidden Engineering Menu (Changelog & App Logs).