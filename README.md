# DreamDeck

A lightweight, controller-first **Android Handheld & Samsung DeX gaming launcher** inspired by Steam Big Picture / SteamOS, built in pure Java + Android SDK with zero heavy dependencies.

![DreamDeck playing a cached 1080p looping video wallpaper](docs/screenshot_video.png)

## Features

- **Dual-mode Home + DeX launcher:** Runs seamlessly as your primary Android Phone Home screen (`MainActivity`) and as an isolated Samsung DeX external-monitor experience (`DeXActivity`) with responsive layouts for DeX (`1920×1080`), phone landscape (USB-C telescopic controllers), and phone portrait.
- **Clean `GAMES` / `FAVORITES` / `APPS` separation:** Games live exclusively in `GAMES`, emulators and non-game apps live in `APPS` (zero overlap), and `FAVORITES` merges pinned items from both. Includes recently played auto-sorting, hero `LAST PLAYED` card, and play-time tracking.
- **Looping live video wallpapers (offline single-file cache):**
  - Opens on a curated, SFW **`Featured`** tab (16 hand-verified abstract, space, nature, synthwave, and game-world loops) plus 8 clean scenic/gaming categories (`Abstract`, `Space`, `Nature`, `Landscape`, `Synthwave`, `Zelda`, `Minecraft`, `Hollow Knight`) with strict SFW token filtering to keep out NSFW/character art.
  - Selecting a wallpaper downloads the 1080p MP4 (with 540p fallback) to `/sdcard/DreamDeck/wallpaper/active_wallpaper.mp4`, replacing any previous file so **only one video wallpaper is ever cached on device** and plays **100% offline**.
  - Hardware-decoded via muted `MediaPlayer` + `TextureView` (`CENTER_CROP`) and fully released when backgrounded so zero decoder slots are held during gameplay.
- **Built-in OpenGL ES 2.0 PS3 XMB Wave Noir shader:** Four sweeping 3D silk-cloth ribbons with finite-difference normals, Fresnel fold glow, and floating bokeh sparkles—runs completely offline with instant switching from the wallpaper picker.
- **Adaptive controller support & audio:** Automatically switches glyphs between PlayStation (`Cross / Triangle / L1 / R1`) and Xbox/Abxylute (`A / Y / LB / RB`). Includes smooth accelerating hold-to-scroll, carousel wrapping, and synthesized high-passed UI sound cues (`≥190 Hz`) safe for bus-powered portable monitors.
- **Automatic game artwork scraping:** Supports SteamGridDB v2 (when an API key is supplied via Quick Access or `/sdcard/BubLauncher/steamgriddb.key`) with zero-key Steam Store / CDN fallback.
- **Optional DeX Auto-Fullscreen Accessibility Service:** Auto-launches DreamDeck when an external HDMI/USB-C display connects and snaps the launcher and launched games into borderless DeX fullscreen.

## Screenshots

| Live Video Wallpaper (`Ps3 Wave`) | Built-In OpenGL ES 2.0 XMB Wave Noir | Live Wallpaper Picker |
| :---: | :---: | :---: |
| ![Live video wallpaper](docs/screenshot_video.png) | ![Built-in XMB Wave Noir shader](docs/screenshot_xmb.png) | ![Live wallpaper picker](docs/screenshot_picker.png) |

## Controls

| Action | Xbox / Handheld | PlayStation |
| :--- | :--- | :--- |
| Browse carousel / grid | D-Pad / Left Stick | D-Pad / Left Stick |
| Launch / Select | `A` / `Enter` | `Cross` |
| Switch tabs / categories | `LB` / `RB` | `L1` / `R1` |
| Pin / unpin favorite | `Select` | `Select` |
| Toggle audio output (DeX) | `X` | `Square` |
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
.\build.ps1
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
