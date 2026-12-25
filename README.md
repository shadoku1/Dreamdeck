# DreamDeck

> **Completely built by Gemini Neon** — a lightweight, controller-first **Android Handheld & Samsung DeX gaming launcher** inspired by Steam Big Picture / SteamOS, built in pure Java + Android SDK with zero heavy dependencies (~1.2 MB).

![DreamDeck home screen with floating clear logos, bold hero titles, and dynamic accent](docs/screenshot_home.png)

## Which Edition Should I Download? (Standard vs. DeX)

Every release ships **two signed APKs**. Pick the one that matches your device:

- **Standard (`DreamDeck-vX.Y.apk`) — Recommended for most users.** Best for Android phones, tablets, and dedicated handhelds (Abxylute S9, Retroid, AYN, etc.). You get **100% of DreamDeck's core gaming experience** while requesting **only 2 basic permissions** (`INTERNET` and `QUERY_ALL_PACKAGES`) — no Accessibility service, no All Files Access, and no unknown-app installer permission — to keep sideload / Google Play Protect warnings to a minimum.
- **DeX Edition (`DreamDeck-vX.Y-dex.apk`) — For Samsung DeX & power users.** Adds external-monitor automation (auto-launch on HDMI/USB-C connect, borderless Accessibility auto-fullscreen for DreamDeck and launched games, and quick HDMI ↔ Phone audio switching), legacy `/sdcard/BubLauncher/` artwork access, and one-tap in-app `PackageInstaller` self-updates.

> **Seamless switching:** Both editions share package ID `com.bubline.dexhub` and the same signing key, so you can install one over the other anytime without losing settings, favorites, playtime, or cached artwork.

| Feature / Permission | Standard (`DreamDeck-vX.Y.apk`) | DeX Edition (`DreamDeck-vX.Y-dex.apk`) |
| :--- | :---: | :---: |
| **Core launcher, floating Clear Logos, themes & live wallpapers** | Yes | Yes |
| **Multi-emulator ROM & Peanuts Native direct launching (SAF)** | Yes | Yes |
| **Game Details, Artwork Picker, Trailers, ScreenScraper & Update Checker** | Yes | Yes |
| **Controller Remapping, Quick Sliders & JSON Backup/Restore** | Yes | Yes |
| **Samsung DeX auto-launch on HDMI/USB-C connect** | — | Yes |
| **Accessibility auto-fullscreen for launcher & games (`DeXAutoService`)** | — | Yes |
| **Quick HDMI ↔ Phone audio output toggle** | — | Yes |
| **Legacy `/sdcard/BubLauncher/` shared media cache access** | — | Yes |
| **In-app `PackageInstaller` self-updates** | Browser download | One-tap in-app |
| **Permissions requested** | `INTERNET`, `QUERY_ALL_PACKAGES` | Adds `MANAGE_EXTERNAL_STORAGE`, `WRITE_SECURE_SETTINGS`, `REQUEST_INSTALL_PACKAGES` |
| **Play Protect / sideload friction** | Lowest (minimal permissions) | Higher (power-user permissions) |

---

## Features

### Library, Discovery & Launching
- **Clean `GAMES` / `FAVORITES` / `APPS` separation + Console Glass App Tiles:** Games live in `GAMES`, emulators and non-game apps live in `APPS`, and `FAVORITES` appears dynamically once at least one item is pinned. App tiles use `4:5` brand-tinted glass cards with uniform squircle icon frames.
- **Automatic Peanuts Native Game Discovery (`PeanutsManager`):** Syncs automatically with Peanuts Native's official `.nutshell` Frontend folder (plus `.nup` files and optional manual Title ID quick-add in **Library & Artwork → Peanuts Native Games**) — no manual wrapper APKs required, with automatic deduplication against legacy `com.bubline.*` wrappers.
- **Multi-Emulator ROM Launching (`RomScanner`):** Uses Android's native system folder browser (`ACTION_OPEN_DOCUMENT_TREE` / SAF) plus default `/sdcard/ROMs/<System>` folders to directly launch **Dolphin** (Wii/GC), **PPSSPP** (PSP), **DuckStation** (PS1), **NetherSX2/AetherSX2** (PS2), **Azahar/Lime3DS/Citra** (3DS), **melonDS/DraStic** (NDS), **Yuzu/Eden/Sudachi/Citron** (Switch), and **RetroArch** (NES/SNES/GBA/GBC/GB/N64/Genesis/PCE).
- **Sort, Filter, Fast Jump & Custom Overrides:** `RECENT` / `MOST PLAYED` / `A–Z` sorting, **Horizontal / Vertical Carousel** layout toggle, **Instant Search** (`SEARCH` chip / `L3` / A–Z strip), **Custom Collections** & **Smart Shelves** (*Playing*, *Backlog*, *Completed*, *Never Played*, *Updates Available*), per-game **Play Status** badges, `LT`/`RT` fast jump, custom display title & platform tag editing, play-time tracking, and JSON **Export/Restore Backup**.

### Artwork, Metadata, Trailers & Updates
- **Floating Clear Logos & Dynamic Ambient Accent:** Games with cached transparent SteamGridDB logos render as alpha-trimmed floating logos directly on the carousel (toggleable via **Carousel Clear Logos**) above bold jitter-free hero titles, while ambient UI accents adapt to the focused game.
- **Game Settings / Details Menu (`GameMetadata`):** Controller-navigable full-screen glass overlay (`X` / `Square`) holding all per-game options — cover/logo/icon fallback, year, genre, developer, player count, rating, playtime history, description, gameplay screenshot, live **SteamGridDB** & **ScreenScraper** health checks with one-tap `SETUP` / `EDIT` buttons, quick `PLAY`, `FAVORITE`, `ARTWORK`, and `SCRAPE` pills, plus categorically grouped **Game Settings** (**Library & Organization**, **Artwork & Metadata**, **Launch & Updates**, **App Management**) and an inline styled **Launch Settings** submenu. The main Quick Access menu (`Y` / `Triangle`) stays clean for global launcher settings, with **Auto-Launch Service** setup under **System & Updates**.
- **Manual Artwork Picker (`Choose Artwork`):** Browse up to 12 options per slot across **PORTRAIT GRID**, **HERO BACKDROP**, and **CLEAR LOGO** from SteamGridDB, ScreenScraper, and Steam CDN — or import any local image.
- **Free, Zero-Key Descriptions & ScreenScraper.fr:** Built-in **`OpenMetadataScraper`** automatically pulls game descriptions, release years, genres, and developers from **Wikipedia** (MediaWiki API) with a **Google Play Store** public metadata fallback — no API key required — alongside zero-key Steam `appdetails` metadata, screenshots, and `480p` trailers. Optional **ScreenScraper Account** setup adds retro box art, clear logos, fanart, ratings, and preview snap videos (`15 MB` cap).
- **Hover Preview Trailers (5 s delay):** Muted looping snap trailers fade in after `5 s` of hover (ARZOPA-safe) behind the scrims and release immediately on scroll, overlay open, pause, or launch. Fetch trailers individually via **Game Settings → Scrape Trailer** or in bulk via **Library & Artwork → Scrape Missing Art & Trailers**, and watch them inside the **Fullscreen Screenshot & Trailer Viewer** (up to 4 shots per game).
- **RetroAchievements & Library Stats Dashboard:** Optional free **RetroAchievements** API integration shows live earned trophies, completion %, gold progress bar, and next recommended unlockable achievement inside the Game Menu for retro ROMs. **System & Updates → Library Stats & Recap** displays total playtime, launches, played/completed counts, daily play streaks, top 5 chart, and platform breakdown.
- **Kids / Guest Lock Mode & Batch App Updates:** Lock Quick Access, Uninstall, Hide, edits, and unapproved apps behind a salted SHA-256 4-digit PIN (**System & Updates → Kids / Guest Mode**). **Check App Updates** shows a clean pending list with one-tap **Update All** sequential batch updating.
- **Recomp, Emulator & Launcher Update Checker (`ExternalUpdateChecker`):** Quietly checks **28+ supported apps** when installed — including **Peanuts Native**, **Banana Native**, **MHGU Native**, **Wind Waker HD**, **Ship of Harkinian**, **2Ship2Harkinian**, **Zelda64Recomp**, **SpaghettiKart**, **Starship**, **DevilutionX**, **OpenMW**, **Dolphin** (official beta API), **Eden**, **Azahar**, **PPSSPP**, **DuckStation**, **NetherSX2**, **melonDS**, **Flycast**, **Vita3K**, **Cemu**, **RetroArch**, **Winlator**, **Wave Launcher**, and **Daijisho** (6 h cache) — keeping the bottom line clean when up to date or Play Store-managed and surfacing **`Update available (vX.Y.Z)`** only when a newer release exists. From **Game Settings (`X` / `Square`)**, DeX Edition can download and install updates in place via `PackageInstaller` (smart `arm64-v8a` APK matching, multi-variant picker, and browser fallback on Standard Edition or non-APK releases), while Play Store-managed apps automatically route straight to Google Play. Includes custom per-app GitHub repo overrides and **System & Updates → Check App Updates**.
- **Variant-Aware DreamDeck Updates:** Automatically selects the matching Standard or DeX APK from `shadoku1/Dreamdeck` releases.

### Visuals, Audio & Controls
- **Obsidian Glass UI (v8.0):** Real Android 12+ GPU frosted-glass backdrop blur (`RenderEffect`) with depth scale-back while overlays are open, floating translucent edge-to-edge header & footer chrome, sliding tab & menu focus highlight pills, directional submenu slide transitions, smooth `ArgbEvaluator` accent morphing, scroll-edge fading, tactile button press feedback, console launch zoom transition, and a cinematic hero-banner **Game Settings** card with zero portrait clipping.
- **Minimalist 2000s-Console Boot Intro (`BootSplashView`):** Smooth, banding-free 60/120 fps frosted-glass `D▸` intro with clean `DreamDeck` typography, warm stereo `Cmaj9` glassy-bell chime (`≥210 Hz`, ARZOPA-safe), and seamless alpha-dissolve handoff directly into the live launcher (automatically skipped when restarting to apply a wallpaper).
- **Live Video Wallpapers + Local `.mp4` Import:** Curated SFW **`Featured`** tab plus 8 clean scenic/gaming categories with strict SFW token filtering, offline single-file cache, and local `.mp4` import.
- **OpenGL ES 2.0 PS3 XMB Wave Noir Shader:** Four sweeping 3D silk-cloth ribbons with 6 selectable themes (*PS3 Noir*, *Steam Blue*, *Crimson*, *Emerald*, *Cyber Violet*, *Auto-Match Selected Game*). **XMB Wave Theme** automatically hides when a live/custom video wallpaper is active.
- **Per-Game Launch Settings:** Override **Fullscreen**, **Audio Output (HDMI/Phone)**, **Controller Glyphs**, and **Brightness** per game (auto-restored on return to DreamDeck).
- **Optional Telemetry Stats & UI Sound Packs:** Temperature and battery charge/discharge wattage readouts are off by default for a cleaner header and drawer — toggle **Display & Wallpaper → Temp & Power Stats** anytime. Connected gamepads show live **battery %** (`InputDevice.getBatteryState()`). Choose between 4 synthesized **UI Sound Packs** (*Minimalist*, *PS3 XMB*, *Switch Click*, *Retro 8-Bit*) and enjoy subtle **Ken Burns** motion on static/blended hero artwork.
- **Adaptive Controllers, Remapping & Quick Sliders:** Detects USB-C **Abxylute S9** (including DualSense USB mode), Xbox/handheld gamepads, and Bluetooth DualSense/DualShock with manual glyph override, **Controller Remapping** (**Default**, **Nintendo `A/B` & `X/Y` swap**, or **Custom** live button capture), **Hold `Select` → Game Details**, and SteamOS-style Brightness & Media Volume sliders.
- **Dual-Mode Home + DeX Shell (DeX Edition):** Runs as your Android Phone Home screen (`MainActivity`) and isolated Samsung DeX external-monitor launcher (`DeXActivity`) with optional `DeXAutoService` borderless auto-fullscreen.

---

## Screenshots

| GAMES Home — Obsidian Glass & Floating Clear Logos | Vertical Carousel & Right-Pane Hero Showcase |
| :---: | :---: |
| ![DreamDeck GAMES home](docs/screenshot_home.png) | ![DreamDeck Vertical Carousel](docs/screenshot_vertical.png) |
| **APPS — Console Glass Tiles** | **Quick Access — Live GPU Frosted-Glass Blur** |
| ![DreamDeck APPS Console Glass tiles](docs/screenshot_apps.png) | ![DreamDeck Quick Access frosted glass menu](docs/screenshot_menu.png) |
| **Game Settings — Blended Hero Banner & Categorized Options** | **Inline Launch Settings Submenu** |
| ![DreamDeck Game Settings card](docs/screenshot_game_settings.png) | ![DreamDeck inline Launch Settings submenu](docs/screenshot_launch_settings.png) |

## Controls

| Action | Xbox / Handheld | PlayStation |
| :--- | :--- | :--- |
| Browse carousel / grid | D-Pad / Left Stick | D-Pad / Left Stick |
| Launch / Select | `A` / `Enter` | `Cross` |
| Switch tabs / categories | `LB` / `RB` | `L1` / `R1` |
| Fast jump (5 cards or A–Z letter) | `LT` / `RT` | `L2` / `R2` |
| Adjust menu sliders | `D-Pad Left / Right` | `D-Pad Left / Right` |
| Pin / unpin favorite | `Select` | `Select` |
| Open Game Settings / Details | `X` *(or Hold `Select`)* | `Square` *(or Hold `Share`)* |
| Audio output (when DeX monitor attached) | `X` | `Square` |
| Open Quick Access `MENU` | `Y` / `Start` / `Menu` | `Triangle` |
| Close overlay / go back | `B` / `Back` | `Circle` |

*(All primary buttons can be customized or swapped Nintendo-style in **MENU → Audio & Controls → Controller Remapping**.)*

## Building from Source

DreamDeck builds directly with `aapt2`, `javac` (JDK 17, `--release 8`), `d8`, `zipalign`, and `apksigner` — no Gradle daemon required.

### Prerequisites
- **JDK 17+** (`JAVA_HOME`)
- **Android SDK** API 35 platform (`android.jar`) + Build-Tools 35+ (`ANDROID_HOME`)

### Build Steps (Windows PowerShell)
```powershell
git clone https://github.com/shadoku1/Dreamdeck.git
cd Dreamdeck
# Standard (No-DeX, minimal permissions):
.\build.ps1 -Variant standard -OutputName DreamDeck-standard.apk
# DeX Edition (full power-user):
.\build.ps1 -Variant dex
```
- To use custom SDK paths or your own release keystore, copy `build.local.ps1.example` to `build.local.ps1` (gitignored) and fill in your paths.
- If no keystore is configured, `build.ps1` automatically creates an untracked `build\debug.jks` debug keystore so you can build immediately.
- Output APK: `build\DreamDeck.apk`

### Install
```powershell
adb install -r build\DreamDeck.apk
```
*(DeX Edition only — optional for DeX auto-fullscreen & legacy artwork cache access)*:
- Enable **DreamDeck Auto-Fullscreen** in **Android Settings → Accessibility**.
- Note: Android sometimes unbinds Accessibility services after an in-place `adb install -r` update — if auto-fullscreen stops triggering, toggle **DreamDeck Auto-Fullscreen** **OFF → ON** once.

## License

Released under the [MIT License](LICENSE).
