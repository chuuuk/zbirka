# Zbirka (`ua.zbirka.app`) — Phased Build & Release Plan

- **Phase 1 — Version `0.0.1`: Project Skeleton, Rules & Design Tokens**
  - Initialize clean Android project under package `ua.zbirka.app` with `domain/`, `data/`, `ui/` structure, `APP_RULES.md`, bundled `Unbounded` and `Onest` fonts, custom light/dark/accent tokens, locale handling (System default with Ukrainian / English switch), and Gradle task/script to copy APKs into `apk/`.
- **Phase 2 — Version `0.0.2`: Pure Domain Engine & Unit Tests**
  - Implement domain models, ingredient parser/normalizer, portion scaler, shopping-list unit converter & merger, draft validation, and daily recipe rotation policy; add comprehensive JVM unit tests and verify `0.0.2` APK in `apk/`.
- **Phase 3 — Version `0.0.3`: Room Storage, FTS Search, Settings & JSON/ZIP Backup**
  - Implement Room entities, FTS virtual table, migrations/schema export, DataStore settings, Keystore-encrypted Gemini key storage, and backup/restore flows; verify `0.0.3` APK in `apk/`.
- **Phase 4 — Version `0.0.4`: Recipes Home (Grid & List), Quick Preview, Recipe Detail & Cook Mode**
  - Build Recipes screen (grid + list views, search, tag chips, sort), Quick Preview sheet, Recipe Detail with live rescaling and linked recipes, and multi-timer Cook Mode with foreground service/notifications; verify `0.0.4` APK in `apk/`.
- **Phase 5 — Version `0.0.5`: Menus & Merged Shopping List**
  - Build Menus list (`Upcoming` / `Past`), menu creation/duplication, custom courses, dish reordering/removal, festival notes, and merged shopping list; verify `0.0.5` APK in `apk/`.
- **Phase 6 — Version `0.0.6`: Recipe Creation, Drafts, Share Sheet, Web/Photo/Video AI Import & Review Gate**
  - Build New Recipe screen, draft autosave/resume, Share Sheet handler, full-res crop before downscale, JSON-LD/caption parser, edge-only AI glow indicator, Gemini structured import, and Review Gate; verify `0.0.6` APK in `apk/`.
- **Phase 7 — Version `0.0.7`: Transition Polish, Splash Screen & Regression Hardening**
  - Audit opaque screen transitions, smooth tab/filter/view animations, splash icon/background/exit animation, offline airplane-mode behavior, and accessibility (`>= 44dp`, contrast, TalkBack, font scaling); verify `0.0.7` APK in `apk/`.
- **Phase 8 — GitHub Release `0.0`: Final Release Packaging**
  - Set final release version to `0.0` with an empty changelog and a complete product & feature overview ready for GitHub release.