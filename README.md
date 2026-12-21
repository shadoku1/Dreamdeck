# DreamDeck

> **Completely built by Gemini Neon** — a lightweight, controller-first **Android Handheld & Samsung DeX gaming launcher** inspired by Steam Big Picture / SteamOS, built in pure Java + Android SDK with zero heavy dependencies.

![DreamDeck v5.3 home screen with floating clear logos, bold hero titles, and dynamic accent](docs/screenshot_home.png)

## Editions (Standard vs. DeX)

DreamDeck ships **two signed APKs** per release (same package ID `com.bubline.dexhub` so settings stay intact when upgrading):

| Edition | Asset | Permissions | Best For |
| :--- | :--- | :--- | :--- |
| **Standard (No-DeX)** | `DreamDeck-vX.Y.apk` | `INTERNET`, `QUERY_ALL_PACKAGES` | Android phones, tablets & handhelds — minimal permissions to minimize sideload/Play Protect warnings. Uses browser update downloads, zero-permission artwork scraping, and SAF folder browsing. |
| **DeX Edition** | `DreamDeck-vX.Y-dex.apk` | Adds `MANAGE_EXTERNAL_STORAGE`, `WRITE_SECURE_SETTINGS`, `REQUEST_INSTALL_PACKAGES`, and `DeXAutoService` Accessibility | Samsung DeX power users — adds DeX auto-launch, Accessibility auto-fullscreen, HDMI/Phone audio toggle, legacy `/sdcard/BubLauncher/` art access, and in-app `PackageInstaller` self-updates. |

## Features

- **Dual-mode Home + DeX launcher:** Runs seamlessly as your primary Android Phone Home screen (`MainActivity`) and as an isolated Samsung DeX external-monitor experience (`DeXActivity`) with responsive layouts for DeX (`1920×1080`), phone landscape (USB-C telescopic controllers), and phone portrait.
- **Clean `GAMES` / `FAVORITES` / `APPS` separation + Console Glass App Tiles:** Games live exclusively in `GAMES`, emulators and non-game apps live in `APPS` (zero overlap), and the `FAVORITES` tab appears dynamically once at least one item is pinned. App tiles use balanced `4:5` brand-tinted glass cards with uniform squircle launcher icon frames (no stretched icon dumps). Includes custom display title & platform tag editing, **Direct Dolphin ROM launching** (auto-scans `/sdcard/ROMs/{Wii,GC,GameCube,Dolphin}` + custom folders via `AutoStartFile`), `Sort` toggle (`RECENT` / `MOST PLAYED` / `A–Z`), `Platform Filter` pill, recently played auto-sorting, hero `LAST PLAYED` card, and play-time tracking.
- **Organized Quick Access Submenus + SteamOS Quick Sliders:** Grouped cleanly into **Selected App** (favorite, Game/App toggle, Edit Title/Tag, Scrape Art, App Info, Uninstall, Hide), **Display & Wallpaper** (Live Wallpapers, Import Local `.mp4`, XMB Wave Theme, Dynamic Accent, Hero Clear Logos, **Screen Brightness slider**, Wallpaper Mode, Display/DeX settings), **Audio & Controls** (**Media Volume slider**, Audio Output, UI Sounds, Controller Glyphs), **Library & Artwork** (Sort Order, Platform Filter, Dolphin ROM Folders, Scraper, Unhide, Refresh), and **System & Updates** (quiet daily update check + `NEW` badge, JSON **Export/Restore Backup** to `/sdcard/DreamDeck/backup.json`).
- **Looping live video wallpapers (offline single-file cache + local `.mp4` import):**
  - Opens on a curated, SFW **`Featured`** tab (16 hand-verified abstract, space, nature, synthwave, and game-world loops) plus 8 clean scenic/gaming categories (`Abstract`, `Space`, `Nature`, `Landscape`, `Synthwave`, `Zelda`, `Minecraft`, `Hollow Knight`) with strict SFW token filtering to keep out NSFW/character art.
  - Supports **importing any local `.mp4`** from device storage directly into the offline single-file cache (`/sdcard/DreamDeck/wallpaper/active_wallpaper.mp4`), purging previous cached files across external and internal storage.
  - Hardware-decoded via muted `MediaPlayer` + `TextureView` (`CENTER_CROP`) and fully released when backgrounded so zero decoder slots are held during gameplay.
- **Built-in OpenGL ES 2.0 PS3 XMB Wave Noir shader + Color Themes:** Four sweeping 3D silk-cloth ribbons with finite-difference normals, Fresnel fold glow, and floating bokeh sparkles, with **6 selectable shader themes** (*PS3 Noir*, *Steam Blue*, *Crimson*, *Emerald*, *Cyber Violet*, and *Auto-Match Selected Game*) and smooth RGB transitions.
- **Hero Clear Logos & Floating Carousel Clear Logos:** Games with cached SteamGridDB transparent logos display alpha-trimmed, floating clear logos directly on the carousel (no rectangular box, border, or shadow) with uniform framing, radial accent aura, and crisp bold game titles centered below in a jitter-free hero slot (toggleable via **Carousel Clear Logos** in **Display & Wallpaper**). Dynamic ambient accent samples focused game/app art to subtly tint the glow orb, top hairline, active tab underline, and progress dots.
- **Adaptive controller support & audio:** Automatically detects USB-C **Abxylute S9** (even when in DualSense USB mode), Xbox/handheld gamepads, and Bluetooth DualSense/DualShock with a manual **Controller Glyphs** override (`Auto` / `S9 / Xbox` / `PlayStation`) in **Audio & Controls**. Includes smooth accelerating hold-to-scroll, carousel wrapping, and synthesized high-passed UI sound cues (`≥190 Hz`) safe for bus-powered portable monitors.
- **Direct Multi-Emulator ROM Launching (Native Folder Browser):** Uses Android's native system folder browser (`ACTION_OPEN_DOCUMENT_TREE` / SAF) to add ROM folders (plus auto-scanning `/sdcard/ROMs/<System>`), directly launching **Dolphin** (Wii/GC), **PPSSPP** (PSP), **DuckStation** (PS1), **NetherSX2/AetherSX2** (PS2), **Azahar/Lime3DS/Citra** (3DS), **melonDS/DraStic** (NDS), **Yuzu/Eden/Sudachi/Citron** (Switch), and **RetroArch** (NES/SNES/GBA/GBC/GB/N64/Genesis/PCE).
- **Minimalist 2000s-Console Boot Animation & Chime:** Features a smooth, banding-free 60/120 fps frosted-glass `D▸` intro (`BootSplashView`) with clean `DreamDeck` typography, a warm stereo `Cmaj9` glassy-bell startup chime (`≥210 Hz`, ARZOPA-safe), and a seamless alpha-dissolve handoff directly into the live launcher (automatically skipped when restarting to apply a wallpaper). Includes **Boot Animation** (`ON`/`OFF`) in **Display & Wallpaper** (tap or press `A`/`B`/`Start` to skip).
- **In-app GitHub updates (variant-aware):** Automatically selects the matching Standard or DeX APK from `shadoku1/Dreamdeck` releases (**DeX Edition** installs in-place via `PackageInstaller`; **Standard** opens the release APK in your browser).
- **Game Details, Manual Artwork Picker, Preview Trailers & ScreenScraper.fr:** Rich metadata overlay (description, year, genre, developer, players, rating, screenshot, playtime) accessible via `X` / Hold `Select` / **Game Details**, a visual **Choose Artwork** picker supporting SteamGridDB, ScreenScraper, Steam CDN, and local image import, muted looping **Preview Trailers** (`1.5 s` hover delay, ARZOPA-safe), and optional **ScreenScraper.fr** integration for retro ROMs (plus zero-key Steam `appdetails` metadata & trailers).
- **Per-Game Launch Settings & Controller Remapping:** Override **Fullscreen**, **Audio Output (HDMI/Phone)**, **Controller Glyphs**, and **Brightness** per game (auto-restored on return to DreamDeck), and customize button bindings with **Default**, **Nintendo (`A/B` & `X/Y` swap)**, or **Custom** press-any-button capture plus **Hold `Select` → Game Details**.
- **Optional DeX Auto-Fullscreen Accessibility Service:** Auto-launches DreamDeck when an external HDMI/USB-C display connects and snaps the launcher and launched games into borderless DeX fullscreen.

## Screenshots

| GAMES Home (Hero Clear Logo & Dynamic Accent) | APPS Console Glass Tiles |
| :---: | :---: |
| ![DreamDeck v5.3 GAMES home](docs/screenshot_home.png) | ![DreamDeck v5.0 APPS Console Glass tiles](docs/screenshot_apps.png) |
| **Quick Access — Display & Wallpaper** | **Live Wallpaper Picker (`FEATURED` + Local `.mp4`)** |
| ![DreamDeck v5.0 Display & Wallpaper menu](docs/screenshot_menu.png) | ![DreamDeck v5.0 Live Wallpaper picker](docs/screenshot_picker.png) |

## Controls

| Action | Xbox / Handheld | PlayStation |
| :--- | :--- | :--- |
| Browse carousel / grid | D-Pad / Left Stick | D-Pad / Left Stick |
| Launch / Select | `A` / `Enter` | `Cross` |
| Switch tabs / categories | `LB` / `RB` | `L1` / `R1` |
| Fast jump (5 cards or A–Z letter) | `LT` / `RT` | `L2` / `R2` |
| Adjust menu sliders | `D-Pad Left / Right` | `D-Pad Left / Right` |
| Pin / unpin favorite | `Select` | `Select` |
| Audio output (DeX) / Filter (`GAMES`) | `X` | `Square` |
| Open Quick Access `MENU` | `Y` / `Start` / `Menu` | `Triangle` |
| Close drawer / cancel download | `B` / `Back` | `Circle` |

## Building from Source

DreamDeck builds directly with `aapt2`, `javac` (JDK 17, `--release 8`), `d8`, `zipalign`, and `apksigner`—no Gradle daemon required.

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
*(Optional, for DeX auto-fullscreen & artwork cache access)*:
- Enable **DreamDeck Auto-Fullscreen** in **Android Settings → Accessibility**.
- Note: Android sometimes unbinds Accessibility services after an in-place `adb install -r` update—if auto-fullscreen stops triggering, toggle **DreamDeck Auto-Fullscreen** **OFF → ON** once.

## License

Released under the [MIT License](LICENSE).
