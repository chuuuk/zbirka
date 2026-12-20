# Changelog

## [1.5.0] - 2026-12-20 (`versionCode = 37`)

### Shopping List Smart Merging & Packaging
- Filtered out section divider rows (`Коржі`, `Крем`, etc.) so they never appear as checkable shopping items.
- Fixed duplicate item blocks and empty-vs-descriptive merging; added Ukrainian genitive-to-nominative normalization fallback for legacy recipes.
- Added smart minimal retail package defaults for vague/descriptive amounts (`за смаком`, `для смаження`, `дрібка`, `щіпка`, `жменя`, etc.) with idempotent deduplication caps (`олія` → `1 л`, `молоко` → `1 л`, `картопля` → `1 кг`, `часник` → `1 головка`, `оцет` → `1 пляшка`, `зелень` → `1 пучок`, dry pantry staples → `1 пачка`), without multiplying defaults or overriding explicit numeric amounts.
- Prevented adding small explicit oil amounts on top of the `1 л` default (`1.06 л`).
- Fixed mid-word wrapping on long ingredient names (`Modifier.weight(1f)` + single-line right amount label).

### Unified "Add to Shopping List" Button
- Standardized button shape (`RoundedCornerShape(16.dp)`), reactive state, and behavior identically across `MenuDetailScreen.kt`, `RecipeDetailScreen.kt`, and `MenuDishDetailSheet.kt`: `ShoppingCart` + "Add to shopping list" (adds once with "Open list" snackbar) → `Check` + "In shopping list" (navigates directly to the Shopping List without duplicating quantities).

### Recipe Import & Review Gate
- Auto-routed bare `http://` / `https://` URLs pasted into the "Add Recipe" text dialog directly through `WebRecipeExtractor`.
- Decoded raw HTML entities (`&hellip;`, `&#8211;`, `&#8212;`, quotes, numeric entities) in imported recipe descriptions.
- Normalized imported ingredient names to nominative singular case (`Борошна` → `Борошно`, `Оцту` → `Оцет`, etc.).
- Added the contextual AI strawberry menu button directly to the `ReviewGateScreen.kt` top bar to group into sections, refine tags/description, and polish steps/timers before saving.
- Rendered `DashedLabelDivider` component sections on `ReviewGateScreen.kt`.

### Editor, Sections & UI Polish
- Removed duplicate `–` quantity pills next to section headers in `UnifiedIngredientsCard.kt`.
- Removed redundant solid `HorizontalDivider` lines immediately above and below `DashedLabelDivider` section headers.
- Added manual `+ Section` (`+ Розділ`) controls, rename/remove without data loss, and drag-and-drop across sections for both ingredients and steps.
- Added contextual AI strawberry menu inside `ManualRecipeEditorScreen.kt` and scroll-triggered top bar divider animation.
- Polished `DishPickerOverlay` layout and symmetry in `MenuEditorScreen.kt`.

### Onboarding & Localization
- Added secondary "Import" button to `GeminiApiOnboardingCard` on `RecipesHomeScreen.kt` to load existing AI config JSON directly from the home screen.
- Updated the AI API key dialog with 3 concise numbered steps and a clickable `Google AI Studio` link.
- Forced Ukrainian (`uk`) when System default language is selected and the device locale is Russian (`ru` / `ru-*`).
- Verified 100% EN/UK string parity (`879 / 879` keys, zero stray Cyrillic in EN).

### Backup & Restore
- Upgraded backup export/restore to `.zip` archives (`backup.json` + `covers/`), keeping full backward compatibility with legacy `.json` backups and `images/` entries.
