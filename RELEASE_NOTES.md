# Zbirka (`ua.zbirka.app`) — Release `1.5.0` (`versionCode = 37`)

## What's New in `1.5.0`
- **ZIP Backup & Restore with Cover Photos:** Export and import `.zip` archives containing `backup.json` and `covers/`, while keeping full backward compatibility with legacy `.json` backups and `images/` archive entries.
- **Locale Fallback Policy:** When System default language is selected and the device locale is Russian (`ru` / `ru-*`), Zbirka forces Ukrainian (`uk`).
- **Stricter Recipe of the Day Filter:** Requires complete standalone dishes with both ingredients and steps, strictly excluding doughs, sauces, marinades, bases, and preps.
- **Smart Menu Auto-Linking:** Passes library `id: title` entries to the AI Menu Builder (`matchedRecipeId`) and adds smooth 300ms debounced manual recipe suggestions in the Menu Editor and Add Dish sheet.
- **Linked Recipes Inside Ingredients:** Pick existing Zbirka recipes directly inside `NewIngredientSheet` with a tappable badge in `UnifiedIngredientsCard` and `RecipeDetailScreen`.
- **Sections & Drag-and-Drop Steps:** Added `DashedLabelDivider` support for ingredient and step sections and replaced step `↑`/`↓` buttons with clean 2-line cards and long-press drag-and-drop reordering.

---

# Zbirka (`ua.zbirka.app`) — Release `1.0.0`

## Product & Feature Overview

**Zbirka** is a private, offline-first Android recipe, menu planning, and cooking companion crafted with a custom Jetpack Compose design system and full **Ukrainian** and **English** localization.

### Offline-First & Privacy by Design
- **100% Local Storage:** Every recipe, draft, menu, shopping list, cover photo, and preference stays on your device in Room + DataStore. No accounts, no cloud sync, no ads, no analytics, and no tracking SDKs.
- **Encrypted On-Device Secrets:** Optional Gemini API keys are stored encrypted via Android Keystore (`AES/GCM/NoPadding`), never logged, and strictly excluded from all backups.
- **Explicit AI Consent:** Network access is used only when you explicitly trigger a recipe import or link fetch — never in the background.

### Visual Identity & Custom Design System
- **Bundled Typography:** Local `Unbounded` (`SemiBold`, `Bold`) display headings paired with `Onest` (`Regular`, `Medium`, `SemiBold`, `Bold`) for clear kitchen readability up to 200% system font scale.
- **Themes & Accents:** `Light`, `Dark`, and `System` modes with six selectable high-contrast accents (`Persimmon`, `Blue`, `Lime`, `Lavender`, `Mint`, `Lemon`), branded `#16241C` / `#D8F36A` splash & adaptive icon, and opaque screen transitions.
- **Accessibility:** `>= 44dp` touch targets, WCAG AA (`>= 4.5:1`) text contrast across all accent and surface states, and localized TalkBack labels.

### Recipe Library, Search & Quick Preview
- **Grid & List Views:** Switch seamlessly between 2/3-column Grid cards and List rows with persisted view and density preferences.
- **Ukrainian-Aware Offline FTS Search:** Instant local full-text search with apostrophe normalization (`'`, `ʼ`, `’`), lenient `ґ`/`г` folding, diacritic insensitivity, and multi-term prefix matching across titles, ingredients, tags, and notes.
- **Quick Preview Sheet:** Inspect cover metadata, summary, and top ingredients via the card eye icon or long-press, with one-tap `Open recipe` and `Cook` actions.
- **Recipe of the Day:** Deterministic daily pick from your own library without consecutive-day repeats.

### Recipe Detail & Multi-Timer Cook Mode
- **Live Portion Rescaling:** Interactive servings stepper rescales weights, volumes, and pieces live with sensible rounding and friendly fractions (`¼`, `⅓`, `½`, `⅔`, `¾`).
- **Structured Cooking View:** Checkable grouped ingredients, numbered steps with optional timers, and many-to-many linked prep-recipes.
- **Foreground Multi-Timer Cook Mode:** Distraction-free swipeable step view with `keep-screen-on`, modal ingredient checklist, and parallel cooking timers backed by a foreground service with ongoing notifications and alarm/vibration alerts that survive leaving the screen.

### Occasion Menus & Merged Shopping Lists
- **Upcoming & Past Menus:** Prominent upcoming menu hero card with day countdown and overlapping dish thumbnails; past menus stay readable and can be duplicated for future occasions.
- **Custom Courses & Festival Notes:** Organize dishes into customizable courses (`Starters`, `Mains`, `Desserts`, `Drinks`, or custom), reorder/remove dishes, and keep occasion notes alongside each menu.
- **Merged Shopping Lists:** Automatically combines and rescales ingredients across all dishes in a menu, converting compatible units (`g <-> kg`, `ml <-> l`, `tsp <-> tbsp <-> cup`) while keeping incompatible units on separate lines, with persisted check-off state and one-tap Copy / Share as plain text.
- **Multi-Dish Cook Mode:** Launch a unified Cook Mode session across every dish in a menu with shared parallel timers.

### Recipe Creation, Drafts, Share Sheet & AI Review Gate
- **Flexible Intake:** Create recipes manually, from 1–5 photos, from video clips, from web/social links, or directly from the Android Share Sheet (`text`, `URL`, `image`, `video`).
- **On-Device JSON-LD & Caption Extraction:** Parses structured web recipes locally first and cleans social caption noise with an editable preview before calling AI.
- **Full-Resolution Image Pipeline:** Applies crop boxes on the original full-resolution image *before* downscaling to `<= 1600px` on the long edge in app-private storage.
- **Mandatory Review Gate:** Powered by a configurable Flash-class Gemini model (`gemini-3.5-flash-lite`) with an edge-only perimeter processing glow; nothing is saved to your library until you review flagged `Check` items and explicitly tap `Save to Zbirka`.
- **Automatic Local Drafts:** Incomplete recipes auto-save locally and can be resumed anytime, even offline.

### Local JSON & ZIP Backups
- **Portable & Safe:** Export and restore recipes, tags, links, menus, courses, notes, non-secret preferences, and images as JSON or ZIP archives with UUID-aware merging that never clobbers newer local edits.
