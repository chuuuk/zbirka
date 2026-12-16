# Zbirka (`ua.zbirka.app`) — Engineering \& Development Rules

## 1\. Language \& Documentation Rule

* **All engineering artifacts MUST be written strictly in English:** prompts, rules, guidelines, plans, build scripts, git commits, log messages, code identifiers, comments, and test names.
* **User-facing content in the app** supports **Ukrainian** (default, following system locale when Ukrainian) and **English**, with an in-app language selector to switch between Ukrainian and English. All UI strings must live in Android string resources (`res/values/strings.xml`, `res/values-uk/strings.xml`).

## 2\. Clean Start \& Architecture Boundaries

* Build from a clean slate in a new project directory under package `ua.zbirka.app`. Do **not** blindly copy legacy `.kt` or XML files from prior experiments; transfer only proven logic, data contracts, user flows, and unit tests.
* Enforce strict layer separation:

  * `domain/`: Pure Kotlin business logic, models, policies (ingredient parsing/normalization, portion scaling, shopping list merging, daily recipe rotation, draft validation), and use cases. **Zero** Android, Compose, Room, or network SDK imports.
  * `data/`: Room database + FTS search, DataStore preferences, local media/image processing (`<= 1600px` long edge, cropping on original full-resolution source before downscaling), JSON/ZIP backup \& restore, web/JSON-LD/caption extraction, and Gemini AI client.
  * `ui/`: Custom Jetpack Compose design system (no Material You `dynamicColorScheme`, no default Material 3 chrome where custom components are specified), screens, sheets, cook mode, and animations.

## 2.1 Project Directory Map \& Reference Assets

Do **not** move, rename, or ignore these root-level directories during development:

* `APP\\\_RULES.md` — primary project rules (project root).
* `docs/` — permanent engineering documentation:

  * `docs/DESIGN\\\_GUIDELINE.md` — visual system, typography, colors, and screen specs.
  * `docs/RELEASE\\\_PLAN.md` — phased roadmap from `0.0.1` to `0.0`.
* `refs/` (`C:\Users\thefa\Desktop\ua,zbirka,app\refs\`) — UI visual mockups and icon assets to consult on every UI step:

  * `refs/ic_launcher.png`, `refs/ic_launcher_foreground.png`, `refs/ic_launcher_background.png`, `refs/ic_launcher_monochrome.png`, `refs/ic_launcher_round.png`
  * `refs/home.png`, `refs/ricepes-list.png`, `refs/quick-view.png`, `refs/recipe.png`
  * `refs/menu.png`, `refs/menu-list.png`, `refs/create.png`, `refs/create-check.png`, `refs/setting.png`
*(Keep `refs/` intact.)*
* `apk/` — output directory where every versioned build artifact (`0.0.1`, `0.0.2`, ...) must be copied automatically upon build.

## 3\. Design System \& Token Discipline

* **No hardcoded `.dp` dimensions or raw hex `Color(0x...)` literals inside `ui/` screens or feature components.** All colors, spacing, shapes, typography, and motion tokens must be defined in `ui/theme/`.
* **Fonts bundled locally in the APK** (`res/font/`):

  * **Unbounded** (`SemiBold 600`, `Bold 700`): brand wordmark («Збірка» / "Zbirka"), screen titles, section headings, step numbers, stat values, and the «з» logo glyph.
  * **Onest** (`Regular 400`, `Medium 500`, `SemiBold 600`, `Bold 700`): recipe bodies, card titles, buttons, tags, captions, and settings.
* Every top-level route, screen, sheet, and overlay must render an **opaque** background surface so underlying screens never bleed through during transitions.

## 4\. Offline-First, Privacy \& AI Safety

* All recipes, drafts, menus, shopping lists, and preferences stay local on the device. No accounts, analytics, ad SDKs, crash trackers, or backend servers.
* Gemini is used **only** on explicit user-initiated import actions (never in background polling or silently over existing library items). The encrypted API key is stored locally (Android Keystore) and **never** logged or included in backup exports.
* AI import always routes through a human **Review Gate** before writing to the library, highlighting low-confidence or conflicting items for user confirmation.

## 4.1 Gemini Integration \& Lessons-Learned Guardrails
* To avoid repeating past debugging cycles, strictly enforce these AI rules:
* \- \*\*Model Selection:\*\* Default to \*\*`gemini-3.5-flash-lite`\*\* (stored in a single config constant, never hardcoded across business logic). \*\*Never\*\* use deprecated/obsolete `gemini-2.5-\*` or `gemini-1.5-\*` models.
* \- \*\*Full-Resolution Image Cropping:\*\* Always apply AI-returned `cropBox` (`\[ymin, xmin, ymax, xmax]` in `0..1000`) to the \*\*original full-resolution source bitmap/URI\*\* \*before\* downscaling/compressing the final cover (`<= 1600px` long edge). Never crop an already-downscaled image.
* \- \*\*WebView / Social Media Caption Extraction:\*\* When importing links via WebView (including Instagram), auto-click `"ще"` / `"more"` / `"більше"` buttons in JS first, prioritize actual post/Reel captions (`og:description`, `h1`, caption containers) while stripping login/navigation noise, and provide an editable text preview before calling Gemini.
* \- \*\*Soft-Feathered Edge-Only AI Glow:\*\* Render any AI processing glow strictly along the outer rounded screen perimeter with soft inward and outward blur/feathering fading smoothly to transparent toward the interior and corners — zero hard cut lines at corners and zero horizontal bands across content.
* \- \*\*Accent Strawberry Mascot AI Trigger:\*\* Standardize all AI assistant and AI action triggers exclusively on the accent-colored strawberry mascot button (never use a sparkle-star icon for AI buttons).
* \- \*\*Half-Height Quick Preview Sheet:\*\* Open Quick Preview to ~50% of screen height with bottom content fading smoothly under pinned `Open recipe` / `Cook` actions, and support swiping up on the sheet to transition directly into `RecipeDetailScreen`.
* \- \*\*Compact About Footer & Engineering Menu:\*\* Replace bulky About cards with a centered `Zbirka • Version <versionName>` footer where tapping `Zbirka` opens a concise info sheet and 3 rapid taps on `Version` opens the engineering menu (Changelog & App Logs).



## 5\. Versioning, APK Output \& Release Rule

* Start development versioning at **`0.0.1`** and increment patch by `+1` for each build/update iteration (`0.0.1` -> `0.0.2` -> `0.0.3`, etc.).
* **Do NOT build or save `debug` APKs (`assembleDebug`)** and **do NOT create duplicate release APK copies** in `apk/`.
* Every release build must output a **single** signed release APK named **`apk/Zbirka-v<version>-release.apk`** (automatically copied by Gradle `copyReleaseApkToRoot` after `assembleRelease`).
* For the final product release on GitHub, set version to **`0.0`** with an **empty changelog** and provide a **product \& feature description** instead.
* **Mandatory GitHub Release Publication for Every Version Bump:** Every version bump release (`vX.Y.Z`) MUST NOT stop at pushing the git commit/tag — it MUST also publish a **non-draft, non-prerelease GitHub Release** (`vX.Y.Z`) on `https://github.com/chuuuk/zbirka` with the single signed **`apk/Zbirka-vX.Y.Z-release.apk`** attached as a release asset (and verified via `gh release view vX.Y.Z`) so the in-app OTA update checker detects the new release immediately.

## 6\. Verification Gate

* Before marking any release step complete, run and pass:

  * `./gradlew testDebugUnitTest assembleRelease` (no `assembleDebug`, no duplicate APK copies).
  * Automatic single artifact placement at `apk/Zbirka-v<version>-release.apk`.
  * For version bump releases (`vX.Y.Z`): publish the non-draft GitHub Release (`gh release create vX.Y.Z apk/Zbirka-vX.Y.Z-release.apk ... --latest`) and verify the attached `.apk` asset via `gh release view vX.Y.Z`.
* Remove temporary reference folders (such as `design\\\_refs/`) before finishing UI alignment passes.

