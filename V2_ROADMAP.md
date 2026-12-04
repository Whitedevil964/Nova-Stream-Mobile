# NovaStream Mobile v2.0.0 — Roadmap & Architecture Plan

**Target Version:** `v2.0.0` (`versionCode = 10`)  
**Previous Live Release:** `v1.5.9.1` (`versionCode = 9`)  
**Goal:** Deliver a true `v2.0` leap centered on **Year-End NovaStream Wrapped**, **Google Sign-In Identity**, **Zero-Server-Storage Google Drive Cloud Backups**, and **Community Stats Leaderboard & Head-to-Head Compare** (laying the identity foundation for Watch Party Rooms in `v2.1.0`).

---

## Pre-Build Setup Checklist (Firebase & Google Cloud Console)

> Currently `app/google-services.json` has `"oauth_client": []`. Complete these steps in Firebase / Google Cloud before testing Google Sign-In & Drive Backup on a device:

- [x] **1. Add SHA Fingerprints** in **Firebase Console → `novastreammobile` → Project Settings → Your Apps (`com.example.novastreammobile`)**:
  - **Release SHA-1:** `66:9B:38:43:8C:D9:78:01:38:FA:C1:22:24:7D:D1:7A:DD:5B:D5:74`
  - **Release SHA-256:** `37:F4:2C:F1:B9:97:CF:8E:BC:F0:A3:F4:1F:48:97:E9:41:9D:84:8B:A1:B5:28:58:BB:14:10:07:28:92:58:B8`
  - **Debug SHA-1:** `AD:F3:48:16:DB:D8:1A:7C:4A:E4:8C:CF:36:B4:68:90:B2:A2:19:AE`
  - **Debug SHA-256:** `30:32:EF:10:35:2B:71:A7:C1:50:8B:1C:DF:1E:FC:DB:4A:B9:E8:1C:C9:13:7F:1E:41:A3:07:C0:F1:99:EE:FC`
- [x] **2. Enable Google Authentication** in **Firebase Console → Build → Authentication → Sign-in method → Google → Enable**.
- [x] **3. Enable Google Drive API & Scope** in **Google Cloud Console (`novastreammobile`)**:
  - Enable **Google Drive API** under *APIs & Services → Library*.
  - Add `https://www.googleapis.com/auth/drive.appdata` under *OAuth Consent Screen / Data Access* (and add your Gmail under *Test users* while in Testing mode, or publish to Production).
- [x] **4. Replace `app/google-services.json`** with the newly downloaded config from Firebase Console (containing populated `oauth_client` entries).
- [x] **5. Update Firebase Realtime Database Rules** so `/leaderboard` allows authenticated reads and user-scoped writes (`auth != null && auth.uid == $uid`).

---

## v2.0.0 Core Pillars

### 1. NovaStream Wrapped Story Mode & Visual Analytics (`#301`, `#304`, `#305`, `#306`, `#341`)
- [x] **Interactive Fullscreen Wrapped Slideshow** (launched from `StatsScreen` banner):
  - **Slide 1 — Year in Review:** Total hours watched, episodes completed, active days, and longest binge day.
  - **Slide 2 — Watch Personality Archetype:** Computed from watch patterns (`Night Owl`, `Weekend Binger`, `Marathon Titan`, `Hindi Enthusiast`, `Genre Explorer`).
  - **Slide 3 — Interactive 365-Day Streak Heatmap:** Tap any day block to inspect exact episodes watched that day (`HeatmapDay`).
  - **Slide 4 — Genre Mastery Hexagon Radar Chart:** Visual multi-axis spider chart of top watched genres (`GenreStat`).
  - **Slide 5 — Top 5 Most-Watched Anime & Rank Progression:** Spotlight `#1` favorite + current Rank tier (`RankTier`).
  - **Slide 6 — 1080×1920 Shareable Wrapped Story Card:** High-res PNG card export sized cleanly for Discord `#📊・flex-your-stats`, Instagram Stories, and WhatsApp.

### 2. Google Sign-In & Persistent User Identity (Foundation for Compare + `v2.1` Watch Party)
- [x] **Firebase Auth + Google Sign-In (`AuthManager.kt`):**
  - 1-tap **Sign in with Google** card in `SettingsScreen` and `StatsScreen` (plus clean Sign-Out & optional Guest/offline mode so the app always works without login).
  - Persists Firebase `uid`, Google Display Name, Avatar URL, and OAuth token scope for Drive `appDataFolder`.
  - Sets user identity cleanly so future **Watch Party Rooms (`v2.1`)** know every participant's name, avatar, and rank badge automatically.

### 3. Zero-Server-Storage Online Cloud Backup (`#274` + `BackupManager v2`)
- [x] **Google Drive Hidden App Folder Sync (`DriveBackupManager.kt`):**
  - Uses Google Drive REST API (`https://www.googleapis.com/drive/v3/files` + `upload/drive/v3/files` in `spaces=appDataFolder`) over `OkHttp` — **0 bytes stored on NovaStream servers**.
  - Backs up & restores full JSON (`BackupManager` `schemaVersion = 2`):
    - Watchlist (`AnimeEntity`)
    - Full Watch History (`WatchHistoryEntity` — preserves all XP, Ranks, Streaks, Heatmap & Achievements)
    - Preferences, Subtitle Styling & Hindi Metadata cache
    - Export timestamp & device label shown in UI (`"Last backed up: Today at 6:20 PM"`)
  - Supports **Merge** (combine safely across phones) or **Replace All** restore modes.
  - Optional **Auto-Backup Daily / On App Background** toggle over Wi-Fi.
- [x] **Portable `NOVA2:` Sync Code Fallback (Zero-Account Quick Share):**
  - Optional `GZIP + Base64` compact export/import code for moving backups quickly over Discord/Notes without logging in.

### 4. Community Stats Leaderboard & Head-to-Head Compare
- [x] **Public Stats Profile Publisher (`StatsLeaderboardManager.kt`):**
  - Opt-in toggle (`Share My Stats on Leaderboard`, enabled cleanly for signed-in users who opt in).
  - Syncs only a lightweight ~200-byte summary node to Firebase RTDB (`/leaderboard/<uid>`):
    - `uid`, `displayName`, `photoUrl`, `xp`, `rankTitle`, `rankEmoji`, `totalEpisodes`, `hoursWatched`, `currentStreak`, `bestStreak`, `completedCount`, `topGenre`, `updatedAt`.
- [x] **Stats Leaderboard & Compare UI (`StatsScreen.kt`):**
  - **Top Watchers Leaderboard:** Sortable by **XP**, **Episodes**, or **Best Streak** with highlighted row for `"You (#rank)"`.
  - **Head-to-Head Stats Compare Sheet:** Tap any player (or search by username) to view a side-by-side comparison (`You vs Player`): XP bar, Rank badge, Hours Watched, Total Episodes, Current/Best Streak, Completions, and Top Genre.

---

## Planned Target File Map

| Layer | Planned File(s) | Purpose |
| :--- | :--- | :--- |
| Dependencies | `app/build.gradle.kts` | Add `firebase-auth`, `play-services-auth` / Credential Manager |
| Auth & Identity | `data/sync/AuthManager.kt` | Google Sign-In + Firebase Auth + Drive `drive.appdata` token |
| Cloud Backup | `data/backup/BackupManager.kt`, `data/backup/DriveBackupManager.kt` | Schema `v2` JSON + Google Drive `appDataFolder` upload/restore + `NOVA2:` code |
| Leaderboard & Compare | `data/sync/StatsLeaderboardManager.kt` | Firebase RTDB `/leaderboard/<uid>` sync + query + compare model |
| Wrapped & Stats UI | `ui/stats/WrappedScreen.kt`, `ui/stats/StatsScreen.kt`, `ui/stats/StatsViewModel.kt`, `ui/stats/StatsShareCardGenerator.kt` | Story slides, Hexagon Radar, 365-Day Heatmap, Compare sheet, 1080×1920 PNG export |
| Settings UI | `ui/settings/SettingsScreen.kt` | Account card, 1-tap Google Drive Backup/Restore, Auto-Backup toggle, `v2.0.0` changelog |

---

## Deferred to `v2.1.0+` (Next Up After `v2.0.0`)
- [ ] **Live Watch Party Rooms (`#454`, `#455`)** — Real-time Play/Pause/Seek sync via Firebase RTDB using `v2.0.0` Google Auth profiles + Discord `/watchparty` invite integration.
- [ ] **Open Local Video / Folder (`#201`, `#202`)** — Play local `.mp4`/`.mkv` Hindi dubs saved from Telegram/storage directly in NovaStream's player + external `.srt`/`.ass` subtitle loader (`#052`).
- [ ] **PC ↔ Mobile LAN Sync (`#451`, `#452`, `#453`)** — QR-paired Wi-Fi handoff & library sync with NovaStream PC.
- [ ] **MyAnimeList (MAL) 2-Way Sync (`#351`)** — Alongside existing AniList sync.
- [ ] **Additional community picks** selected from the 500-Feature Explorer.
