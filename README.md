<p align="center">
  <strong>English</strong> • <a href="README.uk.md">Українська</a>
</p>

<p align="center">
  <img src="refs/zbirka-icon.png" alt="Zbirka Mascot" width="132" />
</p>

<h1 align="center">Zbirka</h1>

<p align="center">
  <em>A cozy, offline-first home for your everyday cooking — recipes, menus, shopping lists, and smart AI import in one private place.</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AI-Google%20Gemini-1C4AFF?style=flat-square&logo=googlegemini&logoColor=white" alt="Gemini AI" />
  <img src="https://img.shields.io/badge/Release-1.5.0-3358FF?style=flat-square" alt="Release 1.5.0" />
</p>

---

**Zbirka** is a cozy space for home cooking, where all your favorite recipes, spontaneous finds from your feed, and dinner ideas finally live in one place instead of getting lost among screenshots and scattered notes. Rather than leaving you with the routine of recalculating portions and juggling shopping lists, the app gently takes care of the small details—neatly organizing ingredients, helping you plan menus, and suggesting what to cook today—leaving you with the best part: the cooking itself and the warmth of your kitchen.

---

> **Latest release (`v1.5.0`):** `.zip` backup/restore with cover photos (backward compatible with legacy `.json`), Russian system locale fallback to Ukrainian, stricter Recipe of the Day filter, AI + debounced manual menu auto-linking, linked recipes inside ingredients, `DashedLabelDivider` sections, and drag-and-drop step cards.

---

> [!IMPORTANT]
> ### 🔑 Gemini API Key Setup (Required for AI Features)
>
> Zbirka is **100% private and serverless** — there is no intermediary backend or subscription. To use **AI-powered features** (importing recipes from photos, videos, web links/Reels, raw text, voice dictation, AI cooking chat, and AI menu generation), you need to connect your own personal **Google Gemini API key**.
>
> **How to get a free key and connect it (takes ~1 minute):**
> 1. Open **[Google AI Studio](https://aistudio.google.com/apikey)** and sign in with your Google account.
> 2. Click **Create API key** and copy the generated key.
> 3. Open **Zbirka → Settings → AI Import → AI Key**.
> 4. Paste your key and tap **Save**. Your key is encrypted locally using **Android Keystore (`AES/GCM/NoPadding`)**, is never logged, and is strictly excluded from all backups.
>
> **No key? No problem!** Manual recipe creation, live portion scaling, cooking mode with timers, weekly/occasion menu planning, smart merged shopping lists, full-text offline search, and JSON/ZIP backups work **100% offline without any API key**.

---

## ✨ Features

### 🧠 Smart AI Recipe Import, Frame Picker & Review Gate
- Two streamlined Home popovers (**`+ Add recipe`** for *Create manually* / *Paste text (AI)*, and the **accent-colored strawberry mascot AI button** for *Culinary chat*, *By voice*, *Take photo* via camera, unified *Photo or video*, and *From link*) plus direct **Android Share Sheet** intake.
- Supports **recipe websites (JSON-LD)**, **YouTube videos**, **Instagram Reels**, **camera & gallery photos**, **local videos**, **pasted text**, and **voice dictation** — with a **manual stop-frame cover picker carousel** for video imports, clean play-icon-free Instagram covers, **AI tag auto-generation**, and strict **anti-hallucination detection** that shows a friendly animated error screen instead of inventing fake recipes.
- Always routes AI extractions through a mandatory **Review Gate** and smart **duplicate recipe detection** (*Open existing* / *Update existing* / *Save as copy*) before saving.

### 🍓 Animated Strawberry Mascot & Theme-Accent AI Glow
- Features Zbirka's original strawberry mascot animated with lightweight Jetpack Compose transitions across empty states, AI formatting/import banners, Culinary Chat, recipe notes, active timers, and cooking completion.
- Displays a vivid, soft-feathered **theme-accent perimeter glow** dynamically colored to match your active theme while AI works.

### 🗂️ Structured Dish Component Grouping
- Automatically organizes multi-part dishes into clean component sections (e.g., *Marinade*, *Sauce*, *Breading*, *Filling*, *Dough*) while keeping simple single-list recipes clean and clutter-free.

### ⚖️ Live Portion Scaling, Recipe Swiping, Ingredient Tooltips & Smart Cook Mode
- Swipe horizontally between recipes right from the Recipe Detail screen, use the interactive servings stepper to recalculate quantities in real time with friendly fractions (`¼`, `⅓`, `½`, `⅔`, `¾`), and tap dashed-underlined specialty ingredients for instant cached **What it is** & **Substitutes** tooltips.
- Distraction-free **Cook Mode** keeps the screen awake, features a top-bar **Ask AI** accent strawberry mascot button for the embedded contextual **AI Assistant** mini-chat, highlights uncommon ingredients inline, and runs **parallel foreground cooking timers** for active thermal cooking steps.

### 📅 Weekly & Occasion Menu + Drinks Planner
- Plan upcoming dinners, holidays, or weekly menus with customizable courses (*Starters*, *Mains*, *Desserts*, *Drinks*, or custom sections), guest counts, dish reordering, occasion notes, and one-tap menu duplication from past events.
- Launch a combined multi-dish Cook Mode session for an entire menu.

### 🛒 Smart Merged Shopping List
- Automatically combines and rescales ingredients from individual recipes or entire menus into one unified checklist.
- Converts compatible units (`g ↔ kg`, `ml ↔ l`, `tsp ↔ tbsp ↔ cup`), keeps incompatible units cleanly separated, persists check-off state, and supports one-tap **Copy / Share**.

### 💾 Local Backup & Restore
- Export and restore your entire library (recipes, tags, linked prep-recipes, menus, courses, notes, and non-secret settings) as portable **JSON** or **ZIP** archives with UUID-aware merging that never clobbers newer local edits.

### 🎨 Six Harmonized Themes & Bilingual UI
- Custom Jetpack Compose design system featuring bundled **Unbounded** display typography and **Onest** body typography—completely independent of Material You `dynamicColorScheme`.
- Choose from six handcrafted themes (**Light**, **Lavender**, **Mint**, **Burgundy**, **Dark**, **OLED**) plus **System** auto-follow, with silky-smooth theme and tab transitions.
- Full **Ukrainian (`uk`, default)** and **English (`en`)** localization with instant in-app language switching (no black flash or Activity restart) and Ukrainian-aware offline FTS search (apostrophe normalization and lenient `ґ`/`г` matching).

### 🔄 In-App OTA Updater (GitHub Releases)
- Automatically checks for newer releases on launch (silently failing when offline), shows clean language-matched release notes without raw Markdown, streams `.apk` updates in-app with a live progress bar, and launches the Android system package installer directly.

---

## 🏗️ Tech Stack & Architecture

Zbirka follows strict **Clean Architecture** boundaries with zero third-party analytics, ads, or cloud tracking:

| Layer | Responsibility | Key Technologies |
| :--- | :--- | :--- |
| **`domain/`** | 100% pure Kotlin models, business policies (ingredient parsing, grouping, portion scaling, unit merging, Ukrainian FTS normalization, semantic version comparison), repository interfaces, and use cases. Zero Android/Compose/Room imports. | Pure Kotlin, Coroutines |
| **`data/`** | Local persistence, FTS4 full-text search, DataStore settings, Android Keystore encrypted API key storage, JSON/ZIP backup codec, web/JSON-LD extraction, Gemini AI client, and GitHub Releases checker. | Room + FTS, DataStore, Keystore (`AES/GCM`), `kotlinx.serialization` |
| **`ui/`** | Custom tokenized design system (`ui/theme/`), zero hardcoded `.dp` or hex colors in feature screens, smooth `HorizontalPager` tab navigation, Cook Mode foreground timers, and Compose launch animation. | Jetpack Compose, Material 3, AndroidX SplashScreen |

---

## 🚀 Building from Source

```bash
# Clone the repository
git clone https://github.com/chuuuk/zbirka.git
cd zbirka

# Run JVM unit tests
./gradlew testDebugUnitTest

# Build Debug & Release APKs (automatically copied into apk/)
./gradlew assembleDebug assembleRelease
```

---

## 👤 Author & Links

<p>
  <a href="https://www.linkedin.com/in/overchuk/">
    <img src="https://img.shields.io/badge/LinkedIn-overchuk-0A66C2?style=flat-square&logo=linkedin&logoColor=white" alt="LinkedIn" />
  </a>
  <a href="https://github.com/chuuuk/">
    <img src="https://img.shields.io/badge/GitHub-chuuuk-181717?style=flat-square&logo=github&logoColor=white" alt="GitHub" />
  </a>
</p>
