<div align="center">

<img src="./assets/logo.png" alt="NovaStream Logo" width="110" />

# NovaStream Mobile (`v2.6.5`)

**Ad-free Android anime streaming, Live Watch Party Rooms, Verified 100K XP Ranks, Local Subtitles, 1-Tap Handoff & real-time cloud-synced watchlist app.**  
*Built by Zaid (`Whitedevil964`) — free forever, zero paywalls, zero ads.*

[![Version](https://img.shields.io/badge/Version-v2.6.5-E11D48?style=for-the-badge)](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases/tag/v2.6.5)
[![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-10B981?style=for-the-badge&logo=android&logoColor=white)](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases/latest)
[![Website](https://img.shields.io/badge/Website-nova--stream.app-6D28D9?style=for-the-badge)](https://www.nova-stream.app)
[![Discord](https://img.shields.io/badge/Discord-Join%20Community-5865F2?style=for-the-badge&logo=discord&logoColor=white)](https://discord.gg/jQ2xYVj77r)

</div>

---

## Screenshots (`v2.5.0`)

| Cinema Onboarding | Discover (Vivid Prism Dark) | Hindi Dub Catalog | Anime Detail |
| :---: | :---: | :---: | :---: |
| <img src="./screenshots/00_onboarding.png" width="195" alt="Onboarding Collage"/> | <img src="./screenshots/01_discover.png" width="195" alt="Discover Home"/> | <img src="./screenshots/02_hindi_dub.png" width="195" alt="Hindi Dub"/> | <img src="./screenshots/06_anime_detail.png" width="195" alt="Anime Detail"/> |

| Library & Vault | Stats & 2026 Wrapped | Settings (Vivid Prism Dark) | Settings (Vivid Prism Light) |
| :---: | :---: | :---: | :---: |
| <img src="./screenshots/03_library.png" width="195" alt="Library"/> | <img src="./screenshots/04_stats.png" width="195" alt="Stats & Wrapped"/> | <img src="./screenshots/05_settings.png" width="195" alt="Settings Dark"/> | <img src="./screenshots/07_settings_light_theme.png" width="195" alt="Settings Light"/> |

---

## What's New in `v2.6.5`

### 🏴‍☠️ Arc Timeline, Canon/Filler Badges & Live Countdowns
- **Arc Timeline & Skip Fillers (`#136` / `#138`):** Filter multi-arc series (*One Piece*, *Naruto*, *Bleach*, *HxH*, *Black Clover*, etc.) by Story Arc, see inline **`CANON` / `MIXED` / `FILLER`** tags on episode rows, and toggle **`Skip Fillers`**.
- **Live Next-Episode Countdowns (`#114`):** Shows **`⏱ Ep N · Xd Xh`** pills directly on Trending cards, Weekly Schedule, and Anime Detail headers.
- **Dedicated What's New Screen:** Returning users see a concise **What's New** card highlighting this update's new features rather than re-running the 4-step new-user setup tour.

---

## `v2.6.4` — Unified Discover + Hindi Dub & 18+ Content Filter
- **Hindi Dub Merged Into Discover:** Access **`🇮🇳 Hindi`** right inside **Discover** alongside the **`🇮🇳 Newly Dubbed in Hindi`** shelf and **`🇮🇳 Also Available in Hindi Dub →`** links on Anime Detail pages.
- **18+ / Mature Hindi Filter & Settings Toggle:** Added **All / Series / Movies / `🔞 18+ / Mature`** chips gated by **`Show 18+ / Mature Hindi Content`** directly in **Settings → Playback & Quality** (default OFF, hiding mature titles from Hindi catalog, Discover shelf, and search when disabled while keeping *Shin-chan* safe).

---

## `v2.6.3` — Season 2 Leaderboard Reset & Stricter Anti-Cheat
- **Fresh Season 2 Leaderboard (`leaderboard_v2`):** Clears legacy inflated scores so only verified `v2.6.3+` players compete.
- **5-Minute Playback Floor & 24 Eps/Day Cap:** Requires `>= 300s` real playback, tightens bulk-burst filtering, and clamps leaderboard uploads to mathematical upper bounds.

---

## `v2.6.2` — 4 New Anime Themes & Custom Theme Studio
- **4 New Presets (10 Total):** **Shadow Monarch**, **Sakura Blossom**, **Cyberpunk Neon**, and **Nichirin Gold**.
- **Custom Theme Studio:** Customize your own live color palette (`Primary Accent`, `Secondary Accent`, `Background & Surface`) right in **Settings → Theme & Appearance**.

---

## `v2.6.1` — Verified Anti-Cheat XP, 100K Ranks & Rare Drops
- **Verified Playback Anti-Cheat:** Manual "Mark Watched" / "Mark All Watched" no longer farms XP or watch hours; requires real playback (`>= 120s`), filters bulk bursts, and awards `✓` **100% Verified** badges on the Leaderboard.
- **12-Tier Mid-Hard Ladder (up to 100,000 XP):** Climb from *Academy Student* (`0 XP`) to *Eternal Otaku God* (`100,000 XP`).
- **Addictive Stats & Alerts:** **5% Rare Drop** unlocks, **Streak Freezes**, **Weekend 2x XP**, **Near-Miss Discover Bar**, **5 Heatmap Palettes**, and evening **"Streak at Risk"** reminders.

---

## `v2.6.0` — Watch Party Rooms, Local Subtitles & 1-Tap Handoff
- **Live Watch Party Rooms:** Create or join 6-character rooms directly inside the player with synced Play/Pause/Seek, live member count, and `@username` chat across Mobile & PC.
- **Local Video + External Subtitles:** Pick any `.mp4` / `.mkv` video from Library and attach external `.srt` / `.ass` / `.vtt` subtitles in ExoPlayer.
- **Active 1-Tap Mobile ↔ PC Handoff:** Send your current episode & timestamp straight to NovaStream PC, or resume from PC with one tap.

---

## `v2.5.1` — Polished In-App Updater & Onboarding Flow
- **Clean Release Notes Formatter:** Update dialog now parses GitHub Markdown (`##`, `**`, `` ` ``, `[label](url)`) into styled section headings, `NEW` badge, and bold bullet items.
- **No More Overlapping Modals:** Update prompts wait cleanly until first-launch / update onboarding finishes.

---

## Highlights (`v2.5.0`)

### 1. Signature Torii Emblem & Full-Screen Poster Collage Onboarding
- **Refreshed Identity:** Updated launcher icon, One UI monochrome silhouette icon, splash screen, and in-app navigation emblem.
- **Cinema Setup Tour:** Automatically welcomes new installs and updates with drifting anime poster rows, interactive live **Theme** & **Default Audio (`Japanese Sub`, `English Dub`, `Hindi Dub`)** setup, and a **Continue with Google** or **Continue as Guest** prompt.

### 2. Real-Time Cloud Sync & Privacy Profiles
- **Instant Cross-Device Sync:** Watch progress, Watchlist, Hindi metadata, and stats stay synchronized in real time across **NovaStream Mobile**, **NovaStream PC**, and [nova-stream.app](https://www.nova-stream.app).
- **Custom Public Handles:** Choose a custom `@username` and anime avatar (`Torii`, `Kitsune`, `Ronin`, `Shinobi`, `Dragon`, `Sakura`, `Mecha`) while hiding your Google name, email, and photo from the public leaderboard.

### 3. 6 Live Stitch Color Themes + Pure OLED Mode
- Instant switching between `Vivid Prism Dark`, `Vivid Prism Light`, `Midnight Cyan`, `Sunset Ember`, `Crimson & Sky`, and `Forest & Amber`, plus `#000000` **Pure Black OLED Mode**.

### 4. Streaming, Hindi Dub & Offline Downloads
- **ExoPlayer HTTP/2 Engine:** Fast segment probing, **2.0x** long-press turbo speed, pinch-to-zoom (`100%–250%`), tilt Auto-Rotate, and **Ep N+1** next-episode pre-fetch.
- **Dedicated Hindi Dub Zone:** Multi-site progressive search (`WatchAnimeWorld` + `AnimeSalt`) with audio badges.
- **Offline Vault:** Download episodes directly as `.mp4` with smart Wi-Fi auto-downloads and Auto-Delete Watched cleanup.

### 5. 2026 NovaStream Wrapped & Leaderboard
- XP progression ranks (*Academy Student -> Pirate King*), 364-day streak heatmap, Genre Radar, `1080×1920` story export, and global Firebase leaderboard.

---

## Download

Grab the latest standalone APK from the **[Releases page](https://github.com/Whitedevil964/Nova-Stream-Mobile/releases/tag/v2.6.3)** (`app-release.apk`, Android 7.0+ universal) or visit **[nova-stream.app](https://www.nova-stream.app)**.

