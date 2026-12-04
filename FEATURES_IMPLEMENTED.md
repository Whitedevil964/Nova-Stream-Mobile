# NovaStream Mobile — Implemented Features Log

> Living changelog & inventory of every feature implemented in **NovaStream Mobile** (`com.example.novastreammobile`, current version `v2.0.0` / `versionCode = 10`).  
> New features added in future sessions will be appended directly to this document and checked off in [novastream_500_features.md](./novastream_500_features.md).

---

## Quick Feature Index

| ID / Tag | Feature | Category | Key Files | Added In |
| :--- | :--- | :--- | :--- | :--- |
| `v2.0` | **Stitch UI/UX v2 Redesign & 6 Color Themes** | Theme & UI | `Color.kt`, `Theme.kt`, `SettingsScreen.kt` | `v2.0.0` | (Working)
| `v2.0` | **Unified Release Channel (No Beta Split)** | Build | `app/build.gradle.kts` | `v2.0.0` | (Working)
| `v2.0` | **NovaStream Wrapped Story Mode & Analytics** | Stats & Social | `WrappedScreen.kt`, `StatsScreen.kt`, `StatsShareCardGenerator.kt` | `v2.0.0` | (Working)
| `v2.0` | **Google Sign-In, Drive Cloud Backup & `NOVA2:` Codes** | Sync & Backup | `AuthManager.kt`, `DriveBackupManager.kt`, `BackupManager.kt` | `v2.0.0` | (Working)
| `v2.0` | **Community Leaderboard & Head-to-Head Compare** | Stats & Social | `StatsLeaderboardManager.kt`, `StatsScreen.kt` | `v2.0.0` | (Working)
| `hindi` | **WatchAnimeWorld Primary + Multi-Site First-Responder Hindi Dub** | Streaming (Hindi) | `HindiAnimeRepository.kt`, `HindiDubViewModel.kt` | `v2.0.0` | (Working)
| `fix` | **Japanese Sub Soft-Subtitle Fix (KAA Astro + TrackSelection)** | Player & Scraper | `AnimeStreamResolver.kt`, `PlayerScreen.kt` | `v2.0.0` | (Working)
| `custom` | **Auto Fullscreen Landscape on Play (Netflix Style)** | Video Player | `PlayerScreen.kt`, `MainScreen.kt`, `UserPreferences.kt`, `SettingsScreen.kt` | `v2.0.0` |
| `custom` | **Long-Press Anime Tile Context Menu (PC Right-Click Shortcuts)** | Discover, Hindi & Library UI | `BouncingClickable.kt`, `NovaStitchComponents.kt`, `DiscoverScreen.kt`, `HindiDubScreen.kt`, `LibraryScreen.kt` | `v2.0.0` |
| `custom` | **Remove Anime from Continue Watching (1-Tap `X` & Hold Menu)** | Discover & Hindi UI | `Daos.kt`, `WatchHistoryRepository.kt`, `DiscoverScreen.kt`, `HindiDubScreen.kt`, `NovaStitchComponents.kt` | `v2.0.0` | 
| `#003` | **Long-Press `2.0x` Turbo Playback** | Video Player | `PlayerScreen.kt` | `v2.0.0` | (Working)
| `#004` | **Pinch-to-Zoom & 5 Crop Presets (`Fit`, `Fill`, `Zoom Crop`, `Original Width`, `Ultra-Wide 21:9`)** | Video Player | `PlayerScreen.kt` | `v2.0.0` | (Working)
| `#013` | **Spoiler-Free Mode (Hides Unwatched Episode Thumbnails)** | Player & Detail UI | `AnimeDetailScreen.kt`, `HindiDetailScreen.kt`, `SettingsScreen.kt` | `v2.0.0` | (Working)
| `#208` | **Smart Downloads (Auto-Download Next 2 Unwatched on Wi-Fi)** | Downloads | `EpisodeDownloadManager.kt`, `SettingsScreen.kt` | `v2.0.0` |
| `#209` | **Auto-Delete Watched Downloads (`Off`, `Keep Last 1`, `After 24h`)** | Downloads & Storage | `EpisodeDownloadManager.kt`, `Daos.kt`, `NovaStreamApp.kt`, `SettingsScreen.kt` | `v2.0.0` |
| `#231` | **Offline Download Audio Language Badge (`SUB`, `DUB`, `HINDI`)** | Downloads & Library | `Entities.kt`, `AppDatabase.kt`, `EpisodeDownloadManager.kt`, `LibraryScreen.kt` | `v2.0.0` |
| `#241` | **Background Download Timeout Retry with Exponential Backoff (3x)** | Downloads | `EpisodeDownloadManager.kt` | `v2.0.0` |(Working)
| `#271` | **Watchlist Remaining Watch Time (`"7 eps left · ~2h 48m"`)** | Library & Lists | `LibraryScreen.kt` | `v2.0.0` |(Working)
| `#422` | **Screen-Tuned Skeleton Shimmer Loaders** | Polish & UX | `Shimmer.kt`, `HindiDubScreen.kt`, `AnimeDetailScreen.kt`, `HindiDetailScreen.kt`, `StatsScreen.kt` | `v2.0.0` |(Working)
| `#456` | **Report Bug to Discord Sheet (Pre-filled OS, Version, Device & Logs)** | Diagnostics & Discord | `AppDiagnosticsLog.kt`, `SettingsScreen.kt` | `v2.0.0` |(Working)
| `#463` | **Low-RAM Device Optimization (Disable Blur + Cap Coil Memory at 10%)** | Performance | `Glassmorphism.kt`, `NovaStreamApp.kt`, `UserPreferences.kt`, `SettingsScreen.kt` | `v2.0.0` |
| `#482` | **Direct Discord Support Launcher in Settings** | Community & Support | `AppDiagnosticsLog.kt`, `SettingsScreen.kt` | `v2.0.0` |(Working)
| `#498` | **Smart Pre-fetch Episode Resolver (Warms Up Ep `N+1` at 85%+)** | Player & Scraper | `AnimeStreamResolver.kt`, `HindiAnimeRepository.kt`, `PlayerScreen.kt` | `v2.0.0` |(Working)

---

## Detailed Feature Breakdown

### 1. Theme System & UI Redesign (`v2.0.0`)
- **6 Built-In Stitch Color Themes + Pure OLED Mode:** `Vivid Prism Dark`, `Vivid Prism Light`, `Midnight Cyan`, `Sunset Ember`, `Crimson & Sky`, and `Forest & Amber`, switchable live in **Settings → Theme & Appearance** (`NovaThemePreset`, `NovaThemeState`).
- **Unified Single Release App:** Consolidated onto `com.example.novastreammobile` (`versionCode = 10`, `versionName = "2.0.0"`, `IS_BETA = false`) without a separate beta flavor.
- **Screen-Tuned Shimmer Loaders (`#422`):** Dedicated skeletons matching exact card dimensions across Discover (`DiscoverSkeletonFeed`), Search (`SearchSkeletonGrid`), Hindi Dub 3-column grid (`HindiCatalogSkeletonGrid`), Episode lists (`EpisodeRowSkeleton`), and Stats Leaderboard (`StatsLeaderboardSkeletonRow`).
- **Hold-on-Tile Quick Context Menu (PC Right-Click Style):** Long-pressing any anime poster, schedule card, continue-watching card, Hindi tile, or watchlist card opens `NovaAnimeContextMenu` with Play/Resume Ep X, View Details, Download Episode X, instant Watchlist status switcher (`Watching` / `Plan` / `Completed` / `Remove`), Copy Title, and Share.
- **Remove from Continue Watching:** 1-tap `X` pill on Discover & Hindi Continue Watching cards (plus a **Remove from Continue Watching** entry in the hold context menu) clears `watch_history` for that anime cleanly without removing it from your Watchlist.

### 2. Video Player & Streaming Engine
- **Auto Fullscreen Landscape on Play (Netflix Style):** Episodes automatically open in edge-to-edge fullscreen landscape (`SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, rotating between left/right sides) and smoothly return to Portrait when exiting the player (`UserPreferences.getPlayerAutoRotate`), with a toggle in both **Settings → Player Controls & Subtitles** and the player **Screen Crop & Rotation** sheet plus manual **Exit Fullscreen** collapse option.
- **Long-Press `2.0x` Turbo (`#003`):** Press and hold anywhere on the player gesture surface to speed up playback to `2.0x` with a `2.0x Turbo` indicator; releasing restores the previous playback speed.
- **Pinch-to-Zoom & 5 Crop Presets (`#004`):** Two-finger pinch zoom & pan (`100%–250%`) plus quick crop preset sheet (`Fit (16:9)`, `Fill Screen`, `Zoom Crop`, `Original Width`, `Ultra-Wide 21:9`) wired to Media3 `AspectRatioFrameLayout` and `graphicsLayer`.
- **Smart Pre-fetch Episode Resolver (`#498`):** Automatically pre-resolves Episode `N+1` into a 20-minute cache once current playback passes `85%` (or `<= 120s` remaining) for faster **Next** / Auto-Advance transitions.
- **Japanese Sub Soft-Subtitle Fix:** Updated KAA Astro devalue array decoding (`unwrapAstroValue`, `extractKaaSubtitles`) and MegaPlay subtitle extraction in `AnimeStreamResolver.kt`, paired with explicit `TrackSelectionOverride` + ISO language matching in `PlayerScreen.kt`.
- **WatchAnimeWorld-First Progressive Hindi Dub Search:** Prioritizes `https://watchanimeworld.one` (`priority = 0`) ahead of `animesalt.cx` (`priority = 1`) and `animesalt.at` (`priority = 2`), streaming progressive catalog/search results as each source responds first (`fetchHindiCatalogProgressive`, `searchHindiAnimeProgressive`, concurrent `buildMirrorEpisodeUrls` race).
- **Spoiler-Free Mode (`#013`):** Hides episode thumbnails on unwatched episodes inside `AnimeDetailScreen` and `HindiDetailScreen`.

### 3. Downloads, Vault & Library
- **Download Audio Language Badge (`#231`):** Room DB `version = 4` (`MIGRATION_3_4`) stores `audioLanguage` on `episode_downloads` and renders `SUB`, `DUB`, or `HINDI` pills on every offline card in `LibraryScreen`.
- **Timeout Retries with Exponential Backoff (`#241`):** Retries playlist and TS segment fetches up to 3 times (`1s`, `2s`, `4s`) on network timeouts and transient HTTP `429/502/503/504` failures.
- **Smart Downloads on Wi-Fi (`#208`):** Auto-queues the next 2 unwatched episodes when an episode is completed on Wi-Fi (`triggerSmartDownloadsIfEnabled`).
- **Auto-Delete Watched Downloads (`#209`):** Supports `Off`, `Keep Last 1`, and `After 24h` retention policies (`computeDownloadsToAutoDelete`) executed on startup, setting update, and episode completion.
- **Watchlist Remaining Watch Time (`#271`):** Displays remaining episodes and approximate watch duration on each watchlist card (e.g., `7 eps left · ~2h 48m`).

### 4. Performance, Cloud Sync, Analytics & Diagnostics
- **Low-RAM Device Optimization (`#463`):** Auto-detects `ActivityManager.isLowRamDevice` (or manual toggle in Settings) to skip heavy `RenderEffect` blur in `Glassmorphism.kt`, disable Coil hardware bitmaps/crossfade, and cap Coil's memory cache at `10%` instead of `25%`.
- **Report Bug to Discord (`#456`) & Support Launcher (`#482`):** In-memory session log ring buffer (`AppDiagnosticsLog`, up to 40 warning/error entries) plus **Report Bug to Discord** sheet in **Settings → Updates & About** pre-filling App Version, Android OS, Device Model, Active Theme, and recent logs with 1-tap **Copy Report & Open Discord** and direct Discord server invite link (`https://discord.gg/jQ2xYVj77r`).
- **Unobtrusive Creator Note Footer (`SettingsScreen.kt`):** Subtle "Built by Me, For You" card tucked quietly at the bottom of Settings (zero interruptions elsewhere) with a tap-to-open creator letter & Discord greeting.
- **NovaStream Wrapped & Leaderboard (`v2.0.0`):** Fullscreen interactive Wrapped slides, 365-day streak heatmap, genre hexagon radar, 1080×1920 shareable card export, Google Sign-In (`AuthManager`), zero-server Google Drive `appDataFolder` backup (`DriveBackupManager`), `NOVA2:` portable transfer codes, and Firebase RTDB Leaderboard & Head-to-Head Compare.

---

## Future Feature Additions Log

> Add every newly implemented feature below as development continues.

```markdown
### [YYYY-MM-DD] Feature Batch Title (e.g., `v2.1.0`)
- [x] **#XXX** Short feature description — `AffectedFile.kt`
```
