<div align="center">

# NovaStream Mobile (`v2.0.0`)

**Ad-free, open-source Android anime streaming, offline downloads, Hindi Dub, NovaStream Wrapped & cloud-synced watchlist app.**  
*Built by Zaid (`Whitedevil964`) — for anime fans, with zero paywalls or clutter.*

[![Version](https://img.shields.io/badge/Version-v2.0.0-6D28D9?style=for-the-badge)](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases)
[![Discord](https://img.shields.io/badge/Discord-Join%20Community-5865F2?style=for-the-badge&logo=discord&logoColor=white)](https://discord.gg/jQ2xYVj77r)

</div>

---

## Screenshots

| Discover (Vivid Prism Dark) | Hindi Dub Catalog | Anime Detail | Library & Vault |
| :---: | :---: | :---: | :---: |
| <img src="./screenshots/01_discover.png" width="195" alt="Discover Home"/> | <img src="./screenshots/02_hindi_dub.png" width="195" alt="Hindi Dub"/> | <img src="./screenshots/06_anime_detail.png" width="195" alt="Anime Detail"/> | <img src="./screenshots/03_library.png" width="195" alt="Library"/> |

| Stats & Wrapped | Settings (Vivid Prism Dark) | Settings (Vivid Prism Light) |
| :---: | :---: | :---: |
| <img src="./screenshots/04_stats.png" width="210" alt="Stats & Wrapped"/> | <img src="./screenshots/05_settings.png" width="210" alt="Settings Dark"/> | <img src="./screenshots/07_settings_light_theme.png" width="210" alt="Settings Light"/> |

---

## What's New in `v2.0.0`

### 1. Stitch UI/UX Redesign & 6 Live Color Themes
- Switch live between **6 crafted color palettes** (`Vivid Prism Dark`, `Vivid Prism Light`, `Midnight Cyan`, `Sunset Ember`, `Crimson & Sky`, `Forest & Amber`) + **Pure Black OLED Mode** in **Settings → Theme & Appearance**.
- **Screen-Tuned Skeleton Shimmers (`#422`)** matched to every screen's exact card grid (`Discover`, `Search`, `Hindi Dub`, `Episode Rows`, `Stats Leaderboard`).
- **Low-RAM Optimization (`#463`)** disables heavy RenderEffect blur and caps Coil memory cache at `10%`.

### 2. Hold-on-Tile Quick Context Menu & Shelf Controls
- **PC Right-Click Style Menu:** Hold any anime poster, featured hero card, continue-watching card, schedule row, Hindi Dub card, or Watchlist card to open `NovaAnimeContextMenu` with **Play / Resume Ep X**, **View Details**, **Download Ep X**, instant **Watchlist Status** (`Watching` / `Plan` / `Completed` / `Remove`), **Copy Title**, and **Share**.
- **Remove from Continue Watching:** 1-tap `X` button on Discover & Hindi Continue Watching cards (plus a hold-menu option) clears resume progress cleanly without touching your Watchlist.

### 3. Netflix-Style Cinema Player & Stream Pre-Fetching
- **Auto Fullscreen Landscape on Play:** Episodes launch straight into `SCREEN_ORIENTATION_SENSOR_LANDSCAPE` with edge-to-edge immersive bars and return cleanly to Portrait on exit (toggleable in Settings or Player Crop sheet).
- **Long-Press `2.0x` Turbo (`#003`):** Press and hold anywhere on the video for temporary `2.0x` playback; release to restore speed.
- **Pinch-to-Zoom & 5 Crop Presets (`#004`):** Two-finger pinch zoom/pan (`100%–250%`) plus `Fit (16:9)`, `Fill Screen`, `Zoom Crop`, `Original Width`, and `Ultra-Wide 21:9`.
- **Smart Pre-fetch Resolver (`#498`):** Warms up Episode `N+1` into a 20-minute cache once playback passes `85%` (`<= 120s` remaining).
- **Subtitles & AniSkip:** Fixed Japanese Sub soft-subtitle parsing (`kaa.lt` Astro + MegaPlay) and `TrackSelectionOverride` track binding, plus custom subtitle styling & Auto-Skip Openings.

### 4. WatchAnimeWorld-Primary Hindi Dub & Offline Vault
- **Progressive Multi-Site Hindi Search:** Prioritizes `watchanimeworld.one` alongside `animesalt.cx` & `animesalt.at`, returning whichever responds first and racing mirrors concurrently on playback.
- **Smart Downloads (`#208`) & Auto-Delete (`#209`):** Auto-downloads next 2 unwatched episodes on Wi-Fi and supports `Off` / `Keep Last 1` / `After 24h` watched cleanup.
- **Download Audio Badges (`#231`) & Retry Backoff (`#241`):** Every offline card shows `SUB`, `DUB`, or `HINDI` badges (Room DB v4 migration) with 3x exponential-backoff timeout retries.
- **Watchlist Remaining Time (`#271`) & Spoiler-Free Mode (`#013`):** Displays remaining watch time (`"7 eps left · ~2h 48m"`) and optionally hides unwatched episode thumbnails.

### 5. Wrapped, Cloud Sync, Leaderboard & Discord Support
- **2026 NovaStream Wrapped & Leaderboard:** Interactive fullscreen Wrapped story slides, 365-day streak heatmap, genre hexagon radar, 1080×1920 PNG export, and Firebase RTDB Leaderboard + Head-to-Head Compare.
- **Zero-Server Google Drive Backup & `NOVA2:` Codes:** Google Sign-In (`appDataFolder` hidden Drive sync) + portable `NOVA2:` GZIP transfer codes + AniList & MyAnimeList sync.
- **Report Bug to Discord (`#456`) & Community Support (`#482`):** Pre-fills app version, Android OS, device model, active theme, and recent error logs directly into a **Copy Report & Open Discord** sheet ([discord.gg/jQ2xYVj77r](https://discord.gg/jQ2xYVj77r)).

> Full feature checklist & implementation map: [FEATURES_IMPLEMENTED.md](./FEATURES_IMPLEMENTED.md) · [novastream_500_features.md](./novastream_500_features.md)

---

## Building from Source

```bash
# Run unit tests
./gradlew testDebugUnitTest --no-daemon

# Build release APK
./gradlew assembleRelease --no-daemon
```

> **Note:** Signing keys (`keystore/`, `keystore.properties`) and Firebase config (`app/google-services.json`) are intentionally gitignored. Add your own `google-services.json` from Firebase Console to build with Google Sign-In / Analytics.

---

## Community & Downloads
- **Latest Releases:** [GitHub Releases](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases)
- **Discord Server (`#support-help`):** [https://discord.gg/jQ2xYVj77r](https://discord.gg/jQ2xYVj77r)
