# Release v1.4.1 Execution Progress

- [x] Section 1: Home Screen Header Settings Gear (`Icons.Filled.Settings`), `RoundedCornerShape(16.dp)` Search Bar, Swipe Clip Verification & Quick Preview Buttons (verified via `compileReleaseKotlin`)
- [x] Section 2: Settings Screen Custom Accent Color Theme (`Власний` / `Custom`) with Compose HSV Picker + `"System default"` → `"System"` Fix (verified via `compileReleaseKotlin`)
- [x] Section 3: Culinary Chat Pure Time/Season Starter Chips, `У Збірку` Button, Dynamic `quick_replies`, Unified `WarningAmber` Icons, Smart Import Servings `Перевір` Badge & Culinary Translation Cleanup (verified via `testDebugUnitTest assembleRelease`)
- [x] Section 4: Native Gesture-Driven `UnifiedIngredientsCard` (remove `⋮`, tap name → full-width inline rename + `✓`, tap qty → `4.dp` gap + single-row unit chips + `BringIntoView`, long-press drag reorder, smooth swipe-left delete with Undo) (verified via `testDebugUnitTest assembleRelease`)
- [x] Section 5: Seamless `MenuDishDetailSheet` Title Editing (no pencil icon, zero font jump) & Cached AI-Generated Menu Tips on `MenuDetailScreen` (verified via `testDebugUnitTest assembleRelease`)
- [x] Section 6: `CookModeScreen` Assistant ModalBottomSheet Layout, Step-Aware Chips (hidden after asking), `Крок 1 з 5` Spacing & Blue User Bubbles (verified via `testDebugUnitTest assembleRelease`)
- [x] Section 7: Local-First Graceful Degradation When `isAiConfigured == false` (Home quick-add locked AI rows + notice, hidden secondary AI triggers, Culinary Chat guard & helper sheet) (verified via `testDebugUnitTest assembleRelease`)
- [x] Section 8: Version Bump (`1.4.1`, `versionCode = 32`), `testDebugUnitTest assembleRelease` → `apk/Zbirka-v1.4.1-release.apk`, Git Push & GitHub Release `v1.4.1`
