# NovaStream Mobile - Project Log

Comprehensive architecture documentation, engineering decisions, and chronological change log for the **NovaStream Mobile** standalone Android application.

---

## Project Overview

- **Repository**: `NovaStreamMobile` (Android native client)
- **Upstream / Reference**: `NovaStream` PC (`Whitedevil964/NovaStream`)
- **Core Architecture**:
  - **100% Standalone Native Android**: Completely severed dependence on desktop Python/Flask backends.
  - **UI / Design System**: Jetpack Compose with custom **Modern Dark Cinema** theme (deep obsidian `#020203`, indigo accent `#5E6AD2`, ambient radial backdrop, razor-sharp translucent glass dock).
  - **Video Playback**: Media3 ExoPlayer 1.3.1 with HLS (`androidx.media3:media3-exoplayer-hls:1.3.1`) & custom header spoofing (`Origin`, `Referer`, Chrome UA).
  - **Local Persistence**: AndroidX Room SQLite 2.7.2 with KSP (`AppDatabase`, `AnimeDao`, `WatchHistoryDao`).
  - **Anime Metadata**: Jikan API v4 (top airing, top popular, anime details, episodes).
  - **Streaming Engine**: On-device native HLS scraper (`AnimeStreamResolver.kt`) scraping KickAssAnime & CatPlayer without external proxies.

---

## Chronological Log

### Date: 2026-09-20
- **Feature / Fix**: **Native 1080p HLS Video Streaming & ExoPlayer Engine**
- **Files Modified**: 
  - `app/build.gradle.kts`
  - `app/src/main/java/com/example/novastreammobile/data/scraper/AnimeStreamResolver.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/main/MainScreen.kt`
- **Root Cause & Issues Solved**:
  1. *Broken Pirate Embeds*: Legacy WebView players (`vidsrc.sh`, `hianimes.ru`, `anitaku.bz`) returned 404, monetization walls, or blank screens due to missing MAL ID support and dead domains.
  2. *SvelteKit Devalue Payload*: CatPlayer payloads store JSON in SvelteKit devalue / SuperJSON format (`[1, [[0, {...}]]]`). Calling `getJSONObject(0)` on integer type tags crashed stream extraction. Resolved with safe unmarshaling for both manifests and subtitle arrays.
  3. *Cloudflare 403 on HLS Segments*: Video segment `.jpg` (raw MPEG-TS with `0x47` sync byte) URLs on CDNs like `advancedairesearchlab.xyz` rejected empty or malformed referers. Bypassed by configuring `DefaultHttpDataSource` with `Referer: https://krussdomi.com/` and `Origin: https://krussdomi.com`.
  4. *Missing ExoPlayer HLS Extension*: Added `androidx.media3:media3-exoplayer-hls:1.3.1` to enable playback of `.m3u8` playlists.
- **Verification**:
  - *Re:ZERO Season 4 Episode 1 & 2* streamed in full 1080p HD on `emulator-5554` and physical phone `RZCX62CM0GZ`.
  - Seekbar timeline, play/pause, 15s forward, 5s rewind, and episode navigation verified with zero buffering crashes.

---

### Date: 2026-09-20
- **Feature / Fix**: **System Navigation & BackHandler Integration**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
- **Decisions Made**:
  - Attached `BackHandler` composables to both `PlayerScreen` and `AnimeDetailScreen` to guarantee hardware/gesture back events seamlessly step back: `PlayerScreen` &rarr; `AnimeDetailScreen` &rarr; `MainFeed (Discover)` without accidentally terminating the application.

---

### Date: 2026-09-19
- **Feature / Fix**: **Modern Dark Cinema UI Overhaul & Translucent Dock Blur Fix**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/theme/Color.kt`
  - `app/src/main/java/com/example/novastreammobile/theme/Theme.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/components/AmbientBackground.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/main/MainScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/library/LibraryScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/stats/StatsScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsScreen.kt`
- **Root Cause & Issues Solved**:
  - Applying `RenderEffect.createBlurEffect` directly to parent containers caused all child icons and text inside the bottom navigation dock to blur into illegibility.
  - Replaced container blur with a floating elevated glass surface (`#EE0E0F17`) with a 1px hairline border (`Color.White.copy(alpha = 0.12f)`), resulting in razor-sharp iconography and text.
  - Created 4 dedicated tabs: Discover (Jikan v4 Feed + 3D carousel), Library (Room SQLite Watchlist), Stats (7-Day streaks & Badges), and Settings (hardware acceleration & cache clearing).

---

### Date: 2026-09-19
- **Feature / Fix**: **Network Permissions & Jikan v4 Metadata Migration**
- **Files Modified**:
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/example/novastreammobile/data/api/NovaStreamApi.kt`
  - `app/src/main/java/com/example/novastreammobile/data/api/ApiClient.kt`
- **Root Cause & Issues Solved**:
  - App crashed on startup with `SecurityException: Permission denied (missing INTERNET permission?)`. Added `android.permission.INTERNET`, `ACCESS_NETWORK_STATE`, and `usesCleartextTraffic="true"`.
  - Migrated legacy Flask discovery endpoints (`/api/discover`) to official Jikan API v4 (`top/anime?filter=airing`, `top/anime?filter=bypopularity`, `anime/{id}`).

---

### Date: 2026-09-19
- **Feature / Fix**: **KAPT to KSP Migration (AGP 9.0 Compatibility)**
- **Files Modified**:
  - `build.gradle.kts` (Root)
  - `app/build.gradle.kts`
  - `gradle.properties`
- **Decisions Made**:
  - Replaced deprecated `kotlin-kapt` with `com.google.devtools.ksp` for Room compiler code generation to prevent build clashes with Android Gradle Plugin 9.0.

---

## Verified Device Checklist

| Component / Feature | Emulator (`emulator-5554`) | Physical Phone (`RZCX62CM0GZ`) | Status |
| :--- | :---: | :---: | :---: |
| App Installation & Launch | ✅ | ✅ | **Working** |
| Discover Feed (Jikan v4) | ✅ | ✅ | **Working** |
### Date: 2026-09-20
- **Feature / Fix**: **Global Real-Time Anime Search in Discover Screen**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverViewModel.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverScreen.kt`
- **Architecture & Highlights**:
  - Implemented 350ms debounced reactive search pipeline (`_searchQuery` &rarr; `delay(350)` &rarr; `searchJob`).
  - **Dual-Source Fallback**: Primary search hits official Jikan API v4 (`/v4/anime?q={query}&limit=24`). If Jikan times out or throws HTTP 504 Gateway Timeout, automatically falls back to AniList GraphQL (`https://graphql.anilist.co`) without failing user experience.
  - Rendered obsidian translucent search bar (`#14141E`) with clear (`X`) button, real-time loading indicator, and 3-column `LazyVerticalGrid` navigating directly into `AnimeDetailScreen`.

---

### Date: 2026-09-20
- **Feature / Fix**: **In-Player Fullscreen & Auto-Rotate Landscape Controller**
- **Files Modified**:
  - `app/src/main/AndroidManifest.xml`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - Added `android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboardHidden"` to `MainActivity` to prevent destructive activity recreation on device rotation.
  - Created `setFullscreenMode(Boolean)` utility using `WindowInsetsControllerCompat` to hide/show `WindowInsetsCompat.Type.systemBars()` with `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`.
  - Added in-player fullscreen toggle button (`Icons.Filled.Fullscreen` / `FullscreenExit`) locking `ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE` for landscape streaming and restoring `SCREEN_ORIENTATION_PORTRAIT`.
  - Implemented smart tiered `BackHandler`: pressing hardware back in landscape mode gracefully exits back to portrait fullscreen first without leaving the video.

---

### Date: 2026-09-20
- **Feature / Fix**: **Audio Sub/Dub & Multi-Language Subtitle Switcher**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/scraper/AnimeStreamResolver.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - Extended stream resolver with `audioLanguage: String = "ja-JP"` parameter ("ja-JP" for Sub, "en-US" for Dub).
  - Unmarshaled WebVTT subtitle track objects and bound them into ExoPlayer via `MediaItem.SubtitleConfiguration.Builder(Uri.parse(it.file))`.
  - Designed Modern Dark Cinema modal bottom sheet (`[CC]` button in top player bar) with glassmorphism styling, allowing instant switching between Japanese (Sub) and English (Dub) audio streams with state preservation, and track selection across available subtitle languages.

---

### Date: 2026-09-20
- **Feature / Fix**: **Offline Episode Download Manager & Standalone Disk Player**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/local/Entities.kt` (`DownloadEntity`)
  - `app/src/main/java/com/example/novastreammobile/data/local/Daos.kt` (`DownloadDao`, `AnimeDao`)
  - `app/src/main/java/com/example/novastreammobile/data/local/AppDatabase.kt` (Upgraded to v2 with `downloadDao()`)
  - `app/src/main/java/com/example/novastreammobile/data/download/EpisodeDownloadManager.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/library/LibraryScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/main/MainScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - Built 100% on-device HLS segment scraper and background downloader: resolves root `.m3u8` & sub-media playlist, downloads all `.jpg`/`.ts` MPEG-TS chunks sequentially with spoofed headers (`Referer: https://krussdomi.com/`), tracks byte progress in Room SQLite (`downloadedBytes`, `totalBytes`, `progress`), and writes atomic `.mp4` file to `context.getExternalFilesDir(null)/downloads`.
  - Added **Downloads (N)** tab to `LibraryScreen` showing live downloading progress cards, completed status (`Offline Ready • {size} MB`), play button, retry, and delete actions.
  - Integrated reactive download indicators on `AnimeDetailScreen` (hero download button + episode chips transition from download arrow &rarr; rotating circular progress &rarr; emerald green `CheckCircle`).
  - Added `localFilePath: String?` support to `PlayerScreen`: when playing offline, bypasses network scraping and streams directly from local storage with `MediaItem.fromUri(Uri.fromFile(file))`, zero network buffering, and an emerald `• Offline` badge.

---

### Date: 2026-09-20
- **Feature / Fix**: **English Dub Playback & Instant Multi-Audio Track Switching**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - **Root Cause Resolution**: Resolved issue where ExoPlayer defaulted to the Japanese audio track (`DEFAULT=YES`) despite user selecting English Dub. Implemented `applyAudioTrackSelection(player, langCode)` using `TrackSelectionOverride` on `player.trackSelectionParameters` to force the English (`eng`/`en`/`dub`) audio track.
  - **Zero-Buffering Instant Switching**: Decoupled audio switching from network stream re-resolution. When multi-audio tracks are embedded in the HLS manifest (e.g. VidStreaming / CatPlayer), ExoPlayer switches audio stream demuxing in <100ms without restarting the video or buffering.
  - **Multi-Dub Language Ingestion**: Dynamically parses and displays all additional language audio tracks found in the HLS manifest (German, Spanish, French, Italian, Portuguese) directly inside the Cinema bottom sheet.
  - **Offline Audio Compatibility**: Audio selection and track override support fully enabled for local offline file playback.

### Date: 2026-09-20
- **Feature / Fix**: **Live Reactive Stats & Dynamic Achievements Engine**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/stats/StatsScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Root Cause & Issues Solved**:
  - Previously, `StatsScreen.kt` was a static mockup rendering hardcoded dummy values: `"7 Days Streak"`, `"84 Episodes"`, `"36.5h Hours Watched"`, `"6 Anime Completed"`, `"8.9 Mean Score"`, and pre-unlocked achievements ("The Binger", "Night Owl").
  - `PlayerScreen.kt` only wrote a static 1-second stub upon episode launch without continuous progress synchronization or updating the anime in `anime_library`.
- **Architecture & Highlights**:
  - **Live Room Database Binding**: `StatsScreen.kt` reactively observes `watchHistoryDao().getAllHistory()`, `animeDao().getAllAnime()`, and `downloadDao().getAllDownloads()` with Compose `collectAsState()`.
  - **Consecutive Watch Streak Engine**: Calculates true consecutive active days using `Calendar.DAY_OF_YEAR`. Displays dynamic badges (`ACTIVE` in Emerald `#10B981`, `KEEP ALIVE` in Indigo `#5E6AD2`, `START TODAY`) and motivating context subtitles.
  - **Accurate 2x2 Metric Cards**: Computes live episodes watched, total watch time formatted cleanly (`Xm` if under an hour, `%.1fh` if over), completed anime series count, and saved library titles.
  - **Dynamic Achievements System**: Evaluates real conditions with live progress counters:
    - ⚡ *First Step*: Watched 1st episode (`1 / 1`).
    - 🏆 *The Binger*: Watched 3+ episodes in a single calendar day (live `X / 3` progress).
    - 🌙 *Night Owl*: Watched during midnight hours (1:00 AM - 5:00 AM).
    - 👑 *Otaku Master*: Watched 25+ episodes (live `X / 25` progress).
    - 💾 *Offline Collector*: Downloaded an episode for offline watching.
    - 🌟 *Completionist*: Finished an entire anime series.
  - **Continuous Playback Syncing (`PlayerScreen.kt`)**: Added a 5-second periodic position ticker while playing to update `progressTime` and `duration` in `watch_history`, plus `onDispose` hooks for offline and online players, automatically marking `isWatched = true` at >80% completion.

---

### Date: 2026-09-20
- **Feature / Fix**: **Official NovaStream Logo & Brand Identity Integration**
- **Files Modified**:
  - `app/src/main/res/drawable/ic_novastream_logo.png` [NEW]
  - `app/src/main/res/drawable/ic_launcher_foreground.png` [NEW]
  - `app/src/main/res/drawable/ic_launcher_background.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
  - `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`
  - `app/src/main/res/mipmap-*/ic_launcher.png` (mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi)
  - `app/src/main/res/mipmap-*/ic_launcher_round.png` (mdpi, hdpi, xhdpi, xxhdpi, xxxhdpi)
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsScreen.kt`
- **Architecture & Highlights**:
  - **Asset Ingestion**: Ingested high-resolution 1024x1024 NovaStream logo from desktop project assets (`NovaStream/static/img/logo.png`).
  - **Adaptive Launcher Icon**: Replaced default Android robot across all DPI buckets with the custom planetary orbit and play triangle logo. Structured adaptive icon with deep obsidian `#020203` background and centered 432x432 safe zone foreground.
  - **In-App Top Bar Branding**: Rendered branded logo in `DiscoverScreen` top header alongside the `NovaStream HD` title.
  - **About NovaStream Card**: Integrated full branding card into `SettingsScreen` with the official logo, version details, and architecture summary.

### Date: 2026-09-20
- **Feature / Fix**: **Hero Card Anime Title Clarity & Gradient Scrim Overhaul**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverScreen.kt`
- **Root Cause & Issues Solved**:
  - The hero carousel card in `DiscoverScreen.kt` previously applied `.glassmorphismBlur(radius = 25f)` to the container enclosing the anime title. In Android Skia / Compose `RenderEffect`, applying blur to a parent container renders all child composables into an offscreen buffer and raster-blurs them, causing the text to look fuzzy, unreadable, and distorted.
- **Architecture & Highlights**:
  - Completely removed the destructive container blur modifier from the text container.
  - Replaced it with a cinema-grade dark gradient scrim (`Brush.verticalGradient`) fading smoothly from transparent to `0xCC05060A` and `0xF50A0B10`.
  - Added an indigo `TRENDING` pill tag and high-contrast bold typography (`15.sp`, `FontWeight.Bold`, `lineHeight = 20.sp`), delivering razor-sharp text legibility on both light and dark anime banner art.

### Date: 2026-09-20
- **Feature / Fix**: **Global Preferred Audio Language (Sub vs Dub) Setting & Persistence**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/local/UserPreferences.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - **UserPreferences Data Layer**: Created persistent preferences utility backed by Android `SharedPreferences` storing `preferred_audio_language` (`"ja-JP"` for Sub, `"en-US"` for Dub), `autoplay_next_episode`, and `hardware_acceleration_enabled`.
  - **Settings UI (Sub vs Dub Selector)**: Added dedicated `AUDIO & LANGUAGE` section to `SettingsScreen.kt` with modern Cinema cards for 🇯🇵 **Sub (Japanese)** (Original voice + English subtitles) and 🇺🇸 **Dub (English)** (English voiceover with fallback to Sub).
  - **Visual Selection & Feedback**: Active selection displays glowing indigo border (`CinemaAccent`), `ACTIVE` badge, and immediate Toast confirmation (`Default audio set to English Dub` / `Japanese Sub`).
  - **Automatic Player Integration**: `PlayerScreen.kt` initializes `selectedAudioLang` directly from `UserPreferences.getPreferredAudioLanguage(context)`. When launching any episode, the player automatically searches for the preferred language stream, overrides ExoPlayer's audio tracks to match, and renders `Episode X • Dub` or `Episode X • Sub` in the player header.
  - **Settings Persistence**: Connected `Auto-play Next Episode` and `Hardware Acceleration` switches to `UserPreferences` so all user options persist across app reboots.

### Date: 2026-09-20
- **Feature / Fix**: **Comprehensive Settings Suite & In-Player Control Enhancements**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/local/UserPreferences.kt`
  - `app/src/main/java/com/example/novastreammobile/data/local/Daos.kt`
  - `app/src/main/java/com/example/novastreammobile/data/download/EpisodeDownloadManager.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - **Quality & Bandwidth Limits**: Added `KEY_DEFAULT_QUALITY` (`Auto`, `1080p Full HD`, `720p HD`, `480p Data Saver`) driving ExoPlayer's `setMaxVideoSize(w, h)` and dynamic top bar resolution badge.
  - **Custom Seek Duration**: Added `KEY_SEEK_DURATION` (`5s`, `10s`, `15s`, `30s`) driving `setSeekBackIncrementMs` and `setSeekForwardIncrementMs` on ExoPlayer.
  - **Auto-Skip Anime Openings (+85s)**: Added `KEY_AUTO_SKIP_INTRO` toggle and a floating `Skip Intro (+85s)` pill button in `PlayerScreen.kt` appearing during opening credits (`2s..100s`), allowing instant jump with 1 tap.
  - **Download Over Wi-Fi Only**: Added `KEY_WIFI_ONLY_DOWNLOADS` toggle checked against `NetworkCapabilities.TRANSPORT_WIFI` in `EpisodeDownloadManager`.
  - **Cache Clear & Room DB Reset**: Integrated Coil memory/disk cache purge and Room SQLite wipe (`AnimeDao.clearAll()` and `WatchHistoryDao.clearAll()`) protected by a dark Cinema confirmation dialog.
  - **Pure Black OLED Mode**: Added battery-saving toggle in `UserPreferences`.

---

### Date: 2026-09-20
- **Feature / Fix**: **Configurable Episode Download Location & Storage Monitor**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/local/UserPreferences.kt`
  - `app/src/main/java/com/example/novastreammobile/data/download/EpisodeDownloadManager.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsScreen.kt`
- **Architecture & Highlights**:
  - **Scoped Storage Directory Mapping**: Added `KEY_DOWNLOAD_LOCATION_TYPE` supporting App Storage sandbox, Movies folder, Downloads folder, and External SD card via Android Scoped Storage compliant APIs (`context.getExternalFilesDir(...)` and `context.getExternalFilesDirs(...)`), ensuring zero permission denials across Android 10-15.
  - **Real-Time Storage Calculation**: Added `getStorageStats(dir)` calculating free and total device storage using `android.os.StatFs`.
  - **Modern Cinema Settings UI**: Added **Episode Download Location** card with current folder badge, full path preview, one-tap copy-to-clipboard button with Toast feedback, and real-time device storage usage bar (`X GB free of Y GB`).
  - **Location Picker Modal Bottom Sheet**: Interactive dark cinema bottom sheet displaying selectable folder options with path previews and `ACTIVE` tags.
  - **Seamless Download Manager Integration**: `EpisodeDownloadManager.getDestinationFile()` writes directly to the selected directory, and `isEpisodeDownloaded()` checks both active and legacy locations so previous downloads remain 100% accessible.

---

## Verified Device Checklist

| Component / Feature | Emulator (`emulator-5554`) | Physical Phone (`RZCX62CM0GZ`) | Status |
| :--- | :--- | :--- | :--- |
| App Installation & Launch | ✅ | ✅ | **Working** |
| Discover Feed (Jikan v4) | ✅ | ✅ | **Working** |
| 3D Carousel & Popular Grid | ✅ | ✅ | **Working** |
| Floating Cinema Navbar | ✅ | ✅ | **Working** |
| Global Real-Time Search (Jikan + AniList) | ✅ | ✅ | **Working** |
| Anime Detail Screen & Synopsis | ✅ | ✅ | **Working** |
| Room DB Bookmark Watchlist | ✅ | ✅ | **Working** |
| Episode Chip Grid Selector | ✅ | ✅ | **Working** |
| Native Stream Resolver (`.m3u8`) | ✅ | ✅ | **Working** |
| 1080p ExoPlayer Video Playback | ✅ | ✅ | **Working** |
| Landscape Fullscreen & Auto-Rotate | ✅ | ✅ | **Working** |
| In-Player Sub/Dub & Subtitles Switcher | ✅ | ✅ | **Working** |
| English Dub Audio Track Override | ✅ | ✅ | **Working** |
| Multi-Audio Track Detection (Ger/Spa/Fre/Ita) | ✅ | ✅ | **Working** |
| Offline Episode Downloader (HLS &rarr; MP4) | ✅ | ✅ | **Working** |
| Zero-Buffering Offline Playback from Disk | ✅ | ✅ | **Working** |
| Scrubber & Audio Synchronization | ✅ | ✅ | **Working** |
| Hardware / System Back Button | ✅ | ✅ | **Working** |
| Live Watch Streak & Stats Grid | ✅ | ✅ | **Working** |
| Dynamic Achievements with Live Progress | ✅ | ✅ | **Working** |
| Official NovaStream Branding & Icons | ✅ | ✅ | **Working** |
| Preferred Audio Language Setting (Sub vs Dub) | ✅ | ✅ | **Working** |
| Default Video Resolution Caps (1080p/720p/480p) | ✅ | ✅ | **Working** |
| Custom Seek Jump Duration (5s-30s) | ✅ | ✅ | **Working** |
| Auto-Skip Openings (+85s Floating Button) | ✅ | ✅ | **Working** |
| Wi-Fi Only Downloads & Cache Purge | ✅ | ✅ | **Working** |
| Reset Watch History & Library Alert Dialog | ✅ | ✅ | **Working** |
| Configurable Download Location & Storage Bar | ✅ | ✅ | **Working** |
| Library Overhaul (Watchlist, Downloads, History) | ✅ | ✅ | **Working** |
| Episode Single-Line List with Anime Name | ✅ | ✅ | **Working** |

---

### Date: 2026-09-22
- **Feature / Fix**: **Episode Completion Marking, Tracking & Visual Indicator Overhaul**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - **Instant Visual Identification**:
    - **Emerald Ribbon Badge**: `[✓ COMPLETED]` ribbon on the top-left of each completed episode thumbnail.
    - **Full Progress Bar**: High-contrast emerald green linear progress indicator along the bottom of the thumbnail.
    - **Play Button Accent**: High-contrast obsidian circle with emerald play arrow.
    - **Pill Badge**: `[✓ Watched]` emerald pill badge alongside the highlighted green `Episode {N}` title.
    - **Card Glowing Border**: `#10B981` emerald stroke with a subtle emerald background tint (`#1F10B981`).
  - **1-Tap Interactive Toggle**:
    - Users can tap the check circle icon button anytime to mark or unmark an episode as completed, updating Room SQLite `watch_history` (`isWatched = true/false`) and `anime_library` (`watchedEpisodes`, `status`) in real time with immediate Toast feedback.
  - **Automatic Playback Tracking**:
    - Handled `Player.STATE_ENDED` and `onDispose` progress checks (`pos / duration >= 0.80f`) across both offline and online ExoPlayer modes to automatically mark episodes as watched and advance library progress.

---

### Date: 2026-09-22
- **Feature / Fix**: **Single-Line Downward Episode List with Full Anime Name**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
- **Architecture & Highlights**:
  - **Single-Line Vertical Architecture**: Replaced the 4-column episode grid with full-width horizontal cards flowing downward using `items(epCount)` in `LazyColumn`.
  - **Prominent Anime Title**: Each episode card renders `displayTitle` with 2-line wrapping and clean ellipsis, ensuring users always see the anime title alongside the episode number.
  - **16:9 Cinema Thumbnail**: Features poster image with gradient overlay, centered play button, and reactive Room SQLite watch progress bar on the bottom edge.
  - **Quick Controls**: Per-episode download action (spinner / checkmark), Sub/Dub tags, and 1-tap playback launch.

---

### Date: 2026-09-20
- **Feature / Fix**: **Complete Library Screen Overhaul (Watchlist, Downloads & History)**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/local/Entities.kt`
  - `app/src/main/java/com/example/novastreammobile/data/local/Daos.kt`
  - `app/src/main/java/com/example/novastreammobile/data/local/AppDatabase.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/library/LibraryScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/main/MainScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
- **Architecture & Highlights**:
  - **Watchlist Tab**: Added status filter chips (`All`, `Watching`, `Plan to Watch`, `Completed`), debounced search filtering (`Search watchlist...`), sorting dropdown menu (Recently Added, Title, Progress), and count badge.
  - **Downloads Tab**: Implemented storage consumption calculation banner (`formatStorageSize`), bulk "Delete All" with confirmation alert dialog, live search, and individual episode cards supporting 1-tap direct offline playback and disk file cleanup.
  - **History Tab**: Upgraded `WatchHistoryEntity` schema to v3 with `animeTitle`, `posterUrl`, and `episodeNumber`. Added 1-tap instant playback resumption into `PlayerScreen` (`initialSeekMs`), relative timestamps (*"Just now"*, *"Xm ago"*, etc.), progress bar indicators, single item deletion, and "Clear History" bulk dialog.
  - **Modern Obsidian Styling**: Replaced default layouts with sleek Cinema theme (`#020203` background, `#0E0F17` cards, `#5E6AD2` electric indigo active indicators).

### Date: 2026-09-22
- **Feature / Fix**: **Dynamic Episode Count Resolution & Pagination for Long-Running Anime**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/data/api/EpisodeCountResolver.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
- **Root Cause & Issues Solved**:
  - Long-running anime (One Piece 1179+, Black Clover 170, Naruto 220, Naruto Shippuden 500) defaulted to only 12 episodes because Jikan / MyAnimeList returns `episodes: null` for currently airing titles and frequently times out (HTTP 504) on popular titles.
  - Furthermore, saving to Room SQLite recorded `totalEpisodes = 12`, erroneously triggering "completed" status when reaching episode 12.
- **Architecture & Highlights**:
  - **Multi-Strategy AniList GraphQL Resolver**: Queries AniList by `idMal`, `id` (handling AniList IDs from fallback searches like Black Clover 97940), and cleaned search `title`. Correctly computes released episode counts for currently airing anime (`nextAiringEpisode.episode - 1`).
  - **Dynamic Range Pagination Chips**: For series with > 36 episodes, automatically generates sleek horizontal range chips (`[1 - 100]`, `[101 - 200]`, ..., `[All]`). For short seasonal anime (<= 36 episodes), range chips remain hidden to preserve a clean UI.
  - **Smart Range Selection**: Defaults to the chunk matching the user's latest watched or downloaded episode.
  - **Room Database Sync**: Updates `anime_library.totalEpisodes` to the true count (e.g. `1179` or `170`), displaying accurate progress in the Library (`Episode 1 / 1179`).

---

### Date: 2026-09-24
- **Feature / Fix**: **Phase 4 — Polish, Micro-Interactions, Speed Sheet & Diagnostics**
- **Files Modified**:
  - `app/src/main/java/com/example/novastreammobile/ui/player/PlayerScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/library/LibraryScreen.kt`
  - `app/src/main/java/com/example/novastreammobile/ui/detail/AnimeDetailScreen.kt`
- **Highlights**:
  - Haptic feedback across key touch points (like/bookmark, tab changes, download taps).
  - Modern bottom sheet for video playback speed adjustments (0.5x to 2.0x).
  - 10-second skip forward/backward with animated ripple bubbles.
  - Full screen lock overlay with unlock confirmation.

---

### Date: 2026-09-25
- **Feature / Fix**: **Phase 5 — Complete Architecture, Search, Offline Resumption, Notifications & Release Verification**
- **Files Modified / Added**:
  - `app/src/main/java/com/example/novastreammobile/ui/discover/DiscoverViewModel.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/detail/DetailViewModel.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/library/LibraryViewModel.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/stats/StatsViewModel.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/ui/settings/SettingsViewModel.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/data/download/EpisodeDownloadManager.kt`
  - `app/src/main/java/com/example/novastreammobile/data/sync/NewEpisodeWorker.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/data/notification/NovaStreamNotificationHelper.kt` [NEW]
  - `app/src/main/java/com/example/novastreammobile/MainActivity.kt`
  - `app/src/main/java/com/example/novastreammobile/NovaStreamApp.kt`
  - `app/src/main/java/com/example/novastreammobile/theme/Type.kt`
  - `app/src/main/AndroidManifest.xml`
  - `app/build.gradle.kts`
- **Highlights**:
  - **Clean MVVM Architecture**: Separated state logic into dedicated view models with reactive StateFlows.
  - **Advanced Search & Filtering**: 1-tap dynamic sort cycle (`Popular` → `Top Rated` → `Title A-Z`), genre chips, airing status chips, and DataStore search history with chips and removal.
  - **Resumable Downloads & Pause/Resume**: Byte-range HTTP requests with `.part` file preservation and `.meta` state tracking; integrated pause/resume controls in Library.
  - **Notifications & Deep Links**: Periodic 6-hour WorkManager background sync checking active watchlist anime via AniList GraphQL; BigTextStyle rich notifications; deep link intent filter `novastream://anime/{id}` navigating directly into `AnimeDetailScreen`.
  - **Picture-in-Picture (PiP)**: Seamless 16:9 auto-PiP mode on gesture with automated overlay suppression.
  - **Inter Font & Splash Screen**: Google Inter typography across all Material3 styles; Android 12+ Core Splash Screen API; vector adaptive launcher icon.
  - **Release Verification**: Verified clean compilation for both `assembleDebug` and `assembleRelease` (with `lintVitalRelease` and AAPT2 resource validation passing).

---

## Backlog & Future Polish (Phase 6 Candidates)

1. **Background Foreground Download Service**:
   - Wrap `EpisodeDownloadManager` in a foreground service with persistent progress notification for multi-gigabyte background downloads.
2. **Auto-Play Next Episode Overlay**:
   - In `PlayerScreen`, show a sleek "Playing Next in 5s" overlay with cancel/play now controls when within 10 seconds of episode finish.
3. **Offline Network State Banner**:
   - Observe network connectivity and display a subtle banner when offline, offering 1-tap jump to the Downloads tab.
4. **"More Like This" Recommendations Carousel**:
   - Add a recommendations section on `AnimeDetailScreen` using Jikan / AniList related recommendations.




