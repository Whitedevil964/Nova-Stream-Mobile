package com.example.novastreammobile.data.local

import android.content.Context
import android.content.SharedPreferences

object UserPreferences {
    private const val PREFS_NAME = "novastream_user_preferences"
    private const val KEY_PREFERRED_AUDIO = "preferred_audio_language"
    private const val KEY_AUTOPLAY_NEXT = "autoplay_next_episode"
    private const val KEY_HARDWARE_ACCEL = "hardware_acceleration_enabled"
    private const val KEY_DEFAULT_QUALITY = "default_video_quality"
    private const val KEY_SEEK_DURATION = "seek_jump_duration_seconds"
    private const val KEY_AUTO_SKIP_INTRO = "auto_skip_intro_enabled"
    private const val KEY_WIFI_ONLY_DOWNLOADS = "download_wifi_only_enabled"
    private const val KEY_OLED_MODE = "pure_black_oled_mode_enabled"
    private const val KEY_ANIME4K_MODE = "inapp_anime4k_upscale_mode"

    const val AUDIO_SUB = "ja-JP"
    const val AUDIO_DUB = "en-US"

    const val QUALITY_AUTO = "auto"
    const val QUALITY_1080 = "1080"
    const val QUALITY_720 = "720"
    const val QUALITY_480 = "480"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getPreferredAudioLanguage(context: Context): String {
        val saved = getPrefs(context).getString(KEY_PREFERRED_AUDIO, AUDIO_SUB) ?: AUDIO_SUB
        return if (saved == AUDIO_DUB) AUDIO_DUB else AUDIO_SUB
    }

    fun setPreferredAudioLanguage(context: Context, lang: String) {
        val valid = if (lang == AUDIO_DUB) AUDIO_DUB else AUDIO_SUB
        getPrefs(context).edit().putString(KEY_PREFERRED_AUDIO, valid).apply()
    }

    fun isDubPreferred(context: Context): Boolean {
        return getPreferredAudioLanguage(context) == AUDIO_DUB
    }

    fun getAutoPlayNext(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_AUTOPLAY_NEXT, true)
    }

    fun setAutoPlayNext(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_AUTOPLAY_NEXT, enabled).apply()
    }

    fun getHardwareAcceleration(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_HARDWARE_ACCEL, true)
    }

    fun setHardwareAcceleration(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_HARDWARE_ACCEL, enabled).apply()
    }

    fun getDefaultQuality(context: Context): String {
        return getPrefs(context).getString(KEY_DEFAULT_QUALITY, QUALITY_AUTO) ?: QUALITY_AUTO
    }

    fun setDefaultQuality(context: Context, quality: String) {
        getPrefs(context).edit().putString(KEY_DEFAULT_QUALITY, quality).apply()
    }

    fun getSeekDuration(context: Context): Int {
        return getPrefs(context).getInt(KEY_SEEK_DURATION, 10)
    }

    fun setSeekDuration(context: Context, seconds: Int) {
        getPrefs(context).edit().putInt(KEY_SEEK_DURATION, seconds).apply()
    }

    fun getAutoSkipIntro(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_AUTO_SKIP_INTRO, true)
    }

    fun setAutoSkipIntro(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_SKIP_INTRO, enabled).apply()
    }

    fun getDownloadOverWifiOnly(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_WIFI_ONLY_DOWNLOADS, false)
    }

    fun setDownloadOverWifiOnly(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_WIFI_ONLY_DOWNLOADS, enabled).apply()
    }

    fun getPureBlackOledMode(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_OLED_MODE, false)
    }

    fun setPureBlackOledMode(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_OLED_MODE, enabled).apply()
    }

    private const val KEY_THEME_PRESET = "app_theme_preset"
    const val DEFAULT_THEME_PRESET = "VIVID_PRISM_DARK"

    fun getThemePreset(context: Context): String {
        return getPrefs(context).getString(KEY_THEME_PRESET, DEFAULT_THEME_PRESET) ?: DEFAULT_THEME_PRESET
    }

    fun setThemePreset(context: Context, presetId: String) {
        getPrefs(context).edit().putString(KEY_THEME_PRESET, presetId).apply()
    }

    private const val KEY_DOWNLOAD_LOCATION_TYPE = "download_location_type"

    const val LOCATION_APP_INTERNAL = "app_internal"
    const val LOCATION_MOVIES = "movies"
    const val LOCATION_DOWNLOADS = "downloads"
    const val LOCATION_SD_CARD = "sd_card"

    fun getDownloadLocationType(context: Context): String {
        return getPrefs(context).getString(KEY_DOWNLOAD_LOCATION_TYPE, LOCATION_APP_INTERNAL) ?: LOCATION_APP_INTERNAL
    }

    fun setDownloadLocationType(context: Context, type: String) {
        getPrefs(context).edit().putString(KEY_DOWNLOAD_LOCATION_TYPE, type).apply()
    }

    fun hasExternalSdCard(context: Context): Boolean {
        val dirs = context.getExternalFilesDirs(null)
        return dirs.size > 1 && dirs[1] != null
    }

    fun getDownloadDirectory(context: Context): java.io.File {
        val type = getDownloadLocationType(context)
        val dir = when (type) {
            LOCATION_MOVIES -> {
                val base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
                    ?: context.getExternalFilesDir(null)
                    ?: context.filesDir
                java.io.File(base, "NovaStream")
            }
            LOCATION_DOWNLOADS -> {
                val base = context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                    ?: context.getExternalFilesDir(null)
                    ?: context.filesDir
                java.io.File(base, "NovaStream")
            }
            LOCATION_SD_CARD -> {
                val dirs = context.getExternalFilesDirs(null)
                if (dirs.size > 1 && dirs[1] != null) {
                    java.io.File(dirs[1], "NovaStream")
                } else {
                    java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
                }
            }
            else -> {
                java.io.File(context.getExternalFilesDir(null) ?: context.filesDir, "downloads")
            }
        }
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getStorageStats(dir: java.io.File): Pair<Long, Long> {
        return try {
            val stat = android.os.StatFs(dir.absolutePath)
            val available = stat.availableBytes
            val total = stat.totalBytes
            available to total
        } catch (_: Exception) {
            0L to 0L
        }
    }

    fun formatStorageSize(bytes: Long): String {
        val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) {
            String.format(java.util.Locale.US, "%.1f GB", gb)
        } else {
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            String.format(java.util.Locale.US, "%.0f MB", mb)
        }
    }

    private const val KEY_CACHED_DISCOVER = "cached_discover_json"

    fun getCachedDiscoverJson(context: Context): String? {
        return getPrefs(context).getString(KEY_CACHED_DISCOVER, null)
    }

    fun setCachedDiscoverJson(context: Context, json: String) {
        getPrefs(context).edit().putString(KEY_CACHED_DISCOVER, json).apply()
    }

    private const val KEY_RECENT_SEARCHES = "recent_search_queries"

    fun getRecentSearches(context: Context): List<String> {
        val raw = getPrefs(context).getString(KEY_RECENT_SEARCHES, "") ?: ""
        if (raw.isBlank()) return emptyList()
        val list = raw.split(";;;").filter { it.isNotBlank() }
        // Clean out partial typing fragments (e.g. if 'Naruto' exists, drop 'na' and 'nar')
        return list.filter { item ->
            list.none { longer -> longer.length > item.length && longer.startsWith(item, ignoreCase = true) }
        }
    }

    fun addRecentSearch(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val current = getRecentSearches(context).toMutableList()
        // Remove exact matches (case-insensitive) and any partial prefixes
        current.removeAll { existing ->
            existing.equals(trimmed, ignoreCase = true) ||
            (trimmed.length > existing.length && trimmed.startsWith(existing, ignoreCase = true)) ||
            (existing.length > trimmed.length && existing.startsWith(trimmed, ignoreCase = true))
        }
        current.add(0, trimmed)
        val trimmedList = current.take(8)
        getPrefs(context).edit().putString(KEY_RECENT_SEARCHES, trimmedList.joinToString(";;;")).apply()
    }

    fun removeRecentSearch(context: Context, query: String) {
        val current = getRecentSearches(context).toMutableList()
        current.remove(query)
        getPrefs(context).edit().putString(KEY_RECENT_SEARCHES, current.joinToString(";;;")).apply()
    }

    fun clearRecentSearches(context: Context) {
        getPrefs(context).edit().remove(KEY_RECENT_SEARCHES).apply()
    }

    // --- Subtitle Customization Preferences ---
    private const val KEY_SUBTITLE_FONT_SIZE = "subtitle_font_size_sp"
    private const val KEY_SUBTITLE_TEXT_COLOR = "subtitle_text_color"
    private const val KEY_SUBTITLE_BG_STYLE = "subtitle_bg_style"
    private const val KEY_SUBTITLE_EDGE_STYLE = "subtitle_edge_style"

    const val SUBTITLE_SIZE_SMALL = 14f
    const val SUBTITLE_SIZE_MEDIUM = 18f
    const val SUBTITLE_SIZE_LARGE = 22f
    const val SUBTITLE_SIZE_XLARGE = 26f

    const val SUBTITLE_COLOR_WHITE = "white"
    const val SUBTITLE_COLOR_YELLOW = "yellow"
    const val SUBTITLE_COLOR_CYAN = "cyan"
    const val SUBTITLE_COLOR_GREEN = "green"

    const val SUBTITLE_BG_NONE = "none"
    const val SUBTITLE_BG_SEMI = "semi"
    const val SUBTITLE_BG_SOLID = "solid"

    const val SUBTITLE_EDGE_OUTLINE = "outline"
    const val SUBTITLE_EDGE_SHADOW = "shadow"
    const val SUBTITLE_EDGE_NONE = "none"

    fun getSubtitleFontSize(context: Context): Float {
        return getPrefs(context).getFloat(KEY_SUBTITLE_FONT_SIZE, SUBTITLE_SIZE_MEDIUM)
    }

    fun setSubtitleFontSize(context: Context, sizeSp: Float) {
        getPrefs(context).edit().putFloat(KEY_SUBTITLE_FONT_SIZE, sizeSp).apply()
    }

    fun getSubtitleTextColor(context: Context): String {
        return getPrefs(context).getString(KEY_SUBTITLE_TEXT_COLOR, SUBTITLE_COLOR_WHITE) ?: SUBTITLE_COLOR_WHITE
    }

    fun setSubtitleTextColor(context: Context, color: String) {
        getPrefs(context).edit().putString(KEY_SUBTITLE_TEXT_COLOR, color).apply()
    }

    fun getSubtitleBgStyle(context: Context): String {
        return getPrefs(context).getString(KEY_SUBTITLE_BG_STYLE, SUBTITLE_BG_SEMI) ?: SUBTITLE_BG_SEMI
    }

    fun setSubtitleBgStyle(context: Context, style: String) {
        getPrefs(context).edit().putString(KEY_SUBTITLE_BG_STYLE, style).apply()
    }

    fun getSubtitleEdgeStyle(context: Context): String {
        return getPrefs(context).getString(KEY_SUBTITLE_EDGE_STYLE, SUBTITLE_EDGE_OUTLINE) ?: SUBTITLE_EDGE_OUTLINE
    }

    fun setSubtitleEdgeStyle(context: Context, style: String) {
        getPrefs(context).edit().putString(KEY_SUBTITLE_EDGE_STYLE, style).apply()
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun getCaptionStyle(context: Context): androidx.media3.ui.CaptionStyleCompat {
        val colorKey = getSubtitleTextColor(context)
        val fgColor = when (colorKey) {
            SUBTITLE_COLOR_YELLOW -> android.graphics.Color.parseColor("#FFFFE600")
            SUBTITLE_COLOR_CYAN -> android.graphics.Color.parseColor("#FF00E5FF")
            SUBTITLE_COLOR_GREEN -> android.graphics.Color.parseColor("#FF10B981")
            else -> android.graphics.Color.WHITE
        }

        val bgKey = getSubtitleBgStyle(context)
        val bgColor = when (bgKey) {
            SUBTITLE_BG_NONE -> android.graphics.Color.TRANSPARENT
            SUBTITLE_BG_SOLID -> android.graphics.Color.BLACK
            else -> android.graphics.Color.argb(160, 0, 0, 0)
        }

        val edgeKey = getSubtitleEdgeStyle(context)
        val edgeType = when (edgeKey) {
            SUBTITLE_EDGE_NONE -> androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE
            SUBTITLE_EDGE_SHADOW -> androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
            else -> androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_OUTLINE
        }

        val edgeColor = if (edgeType != androidx.media3.ui.CaptionStyleCompat.EDGE_TYPE_NONE) {
            android.graphics.Color.BLACK
        } else {
            android.graphics.Color.TRANSPARENT
        }

        return androidx.media3.ui.CaptionStyleCompat(
            fgColor,
            bgColor,
            android.graphics.Color.TRANSPARENT,
            edgeType,
            edgeColor,
            android.graphics.Typeface.DEFAULT_BOLD
        )
    }

    // --- Hindi Metadata Cache & Download Hints ---
    private const val KEY_HINDI_ITEM_CACHE = "hindi_item_meta_cache_v1"
    private const val KEY_DOWNLOAD_PAGE_HINTS = "download_page_hints_v1"

    fun saveHindiItemMeta(context: Context, item: com.example.novastreammobile.data.hindi.HindiAnimeItem) {
        try {
            val prefs = getPrefs(context)
            val root = try {
                org.json.JSONObject(prefs.getString(KEY_HINDI_ITEM_CACHE, "{}") ?: "{}")
            } catch (_: Exception) {
                org.json.JSONObject()
            }
            val key = com.example.novastreammobile.data.hindi.HindiAnimeRepository.toLibraryId(item)
            val obj = org.json.JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("posterUrl", item.posterUrl)
                put("pageUrl", item.pageUrl)
                put("isMovie", item.isMovie)
                put("sourceName", item.sourceName)
            }
            root.put(key, obj)
            // Cap cached metadata entries cleanly
            while (root.length() > 80) {
                val oldestKey = root.keys().next()
                root.remove(oldestKey)
            }
            prefs.edit().putString(KEY_HINDI_ITEM_CACHE, root.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getHindiItemMeta(context: Context, hindiAnimeId: String): com.example.novastreammobile.data.hindi.HindiAnimeItem? {
        return try {
            val raw = getPrefs(context).getString(KEY_HINDI_ITEM_CACHE, null) ?: return null
            val root = org.json.JSONObject(raw)
            val obj = root.optJSONObject(hindiAnimeId)
                ?: root.optJSONObject("hindi_${hindiAnimeId.removePrefix("hindi_")}")
                ?: return null
            com.example.novastreammobile.data.hindi.HindiAnimeItem(
                id = obj.optString("id"),
                title = obj.optString("title"),
                posterUrl = obj.optString("posterUrl"),
                pageUrl = obj.optString("pageUrl"),
                isMovie = obj.optBoolean("isMovie", false),
                sourceName = obj.optString("sourceName", "AnimeSalt")
            ).takeIf { it.id.isNotBlank() && it.pageUrl.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    fun saveDownloadPageHint(context: Context, downloadId: String, episodePageUrl: String) {
        try {
            val prefs = getPrefs(context)
            val root = try {
                org.json.JSONObject(prefs.getString(KEY_DOWNLOAD_PAGE_HINTS, "{}") ?: "{}")
            } catch (_: Exception) {
                org.json.JSONObject()
            }
            root.put(downloadId, episodePageUrl)
            while (root.length() > 150) {
                root.remove(root.keys().next())
            }
            prefs.edit().putString(KEY_DOWNLOAD_PAGE_HINTS, root.toString()).apply()
        } catch (_: Exception) {}
    }

    fun getDownloadPageHint(context: Context, downloadId: String): String? {
        return try {
            val raw = getPrefs(context).getString(KEY_DOWNLOAD_PAGE_HINTS, null) ?: return null
            org.json.JSONObject(raw).optString(downloadId).takeIf { it.startsWith("http") }
        } catch (_: Exception) {
            null
        }
    }

    // --- Tracker Sync Preferences (AniList & MyAnimeList) ---
    private const val KEY_ANILIST_USERNAME = "anilist_username"
    private const val KEY_ANILIST_TOKEN = "anilist_access_token"
    private const val KEY_ANILIST_CLIENT_ID = "anilist_client_id"
    private const val KEY_ANILIST_AUTO_SYNC = "anilist_auto_sync"
    private const val KEY_MAL_USERNAME = "mal_username"
    private const val KEY_MAL_TOKEN = "mal_access_token"
    private const val KEY_MAL_CLIENT_ID = "mal_client_id"
    private const val KEY_MAL_PKCE_VERIFIER = "mal_pkce_verifier"
    private const val KEY_LAST_SYNC_TIME = "tracker_last_sync_ts"

    fun getAniListUsername(context: Context): String =
        getPrefs(context).getString(KEY_ANILIST_USERNAME, "") ?: ""

    fun setAniListUsername(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_ANILIST_USERNAME, value.trim()).apply()
    }

    fun getAniListToken(context: Context): String =
        getPrefs(context).getString(KEY_ANILIST_TOKEN, "") ?: ""

    fun setAniListToken(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_ANILIST_TOKEN, value.trim()).apply()
    }

    fun getAniListClientId(context: Context): String =
        getPrefs(context).getString(KEY_ANILIST_CLIENT_ID, "") ?: ""

    fun setAniListClientId(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_ANILIST_CLIENT_ID, value.trim()).apply()
    }

    fun getAutoSyncAniList(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_ANILIST_AUTO_SYNC, true)

    fun setAutoSyncAniList(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_ANILIST_AUTO_SYNC, enabled).apply()
    }

    fun getMalUsername(context: Context): String =
        getPrefs(context).getString(KEY_MAL_USERNAME, "") ?: ""

    fun setMalUsername(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_MAL_USERNAME, value.trim()).apply()
    }

    fun getMalToken(context: Context): String =
        getPrefs(context).getString(KEY_MAL_TOKEN, "") ?: ""

    fun setMalToken(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_MAL_TOKEN, value.trim()).apply()
    }

    fun getMalClientId(context: Context): String =
        getPrefs(context).getString(KEY_MAL_CLIENT_ID, "") ?: ""

    fun setMalClientId(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_MAL_CLIENT_ID, value.trim()).apply()
    }

    fun getMalPkceVerifier(context: Context): String =
        getPrefs(context).getString(KEY_MAL_PKCE_VERIFIER, "") ?: ""

    fun setMalPkceVerifier(context: Context, value: String) {
        getPrefs(context).edit().putString(KEY_MAL_PKCE_VERIFIER, value).apply()
    }

    fun getLastSyncTimestamp(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_SYNC_TIME, 0L)

    fun setLastSyncTimestamp(context: Context, ts: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_SYNC_TIME, ts).apply()
    }

    // --- App Update Preferences ---
    private const val KEY_SKIPPED_UPDATE_TAG = "skipped_app_update_tag"
    private const val KEY_LAST_NOTIFIED_UPDATE_TAG = "last_notified_app_update_tag"
    private const val KEY_LAST_UPDATE_CHECK_TS = "last_app_update_check_ts"

    fun getSkippedUpdateVersion(context: Context): String =
        getPrefs(context).getString(KEY_SKIPPED_UPDATE_TAG, "") ?: ""

    fun setSkippedUpdateVersion(context: Context, tag: String) {
        getPrefs(context).edit().putString(KEY_SKIPPED_UPDATE_TAG, tag).apply()
    }

    fun getLastNotifiedUpdateVersion(context: Context): String =
        getPrefs(context).getString(KEY_LAST_NOTIFIED_UPDATE_TAG, "") ?: ""

    fun setLastNotifiedUpdateVersion(context: Context, tag: String) {
        getPrefs(context).edit().putString(KEY_LAST_NOTIFIED_UPDATE_TAG, tag).apply()
    }

    fun getLastUpdateCheckTimestamp(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_UPDATE_CHECK_TS, 0L)

    fun setLastUpdateCheckTimestamp(context: Context, ts: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK_TS, ts).apply()
    }

    private const val KEY_CACHED_UPDATE_JSON = "cached_pending_update_json"

    fun getCachedUpdateJson(context: Context): String? =
        getPrefs(context).getString(KEY_CACHED_UPDATE_JSON, null)

    fun setCachedUpdateJson(context: Context, json: String?) {
        val editor = getPrefs(context).edit()
        if (json.isNullOrBlank()) editor.remove(KEY_CACHED_UPDATE_JSON) else editor.putString(KEY_CACHED_UPDATE_JSON, json)
        editor.apply()
    }

    // --- Anonymous Install ID for Live Presence ---
    private const val KEY_INSTALL_ID = "anonymous_install_uuid"

    fun getOrCreateInstallId(context: Context): String {
        val prefs = getPrefs(context)
        val existing = prefs.getString(KEY_INSTALL_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = java.util.UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALL_ID, created).apply()
        return created
    }

    // --- Watch Goal Preferences ---
    private const val KEY_DAILY_EP_GOAL = "daily_episode_goal"
    private const val KEY_WEEKLY_EP_GOAL = "weekly_episode_goal"

    fun getDailyEpisodeGoal(context: Context): Int =
        getPrefs(context).getInt(KEY_DAILY_EP_GOAL, 3).coerceIn(1, 20)

    fun setDailyEpisodeGoal(context: Context, goal: Int) {
        getPrefs(context).edit().putInt(KEY_DAILY_EP_GOAL, goal.coerceIn(1, 20)).apply()
    }

    fun getWeeklyEpisodeGoal(context: Context): Int =
        getPrefs(context).getInt(KEY_WEEKLY_EP_GOAL, 15).coerceIn(1, 100)

    fun setWeeklyEpisodeGoal(context: Context, goal: Int) {
        getPrefs(context).edit().putInt(KEY_WEEKLY_EP_GOAL, goal.coerceIn(1, 100)).apply()
    }

    // --- Google Drive Cloud Backup & Leaderboard Preferences (v2.0.0) ---
    private const val KEY_AUTO_CLOUD_BACKUP = "auto_cloud_backup_enabled"
    private const val KEY_LAST_CLOUD_BACKUP_TS = "last_cloud_backup_timestamp"
    private const val KEY_LAST_CLOUD_BACKUP_SUMMARY = "last_cloud_backup_summary"
    private const val KEY_SHARE_LEADERBOARD = "share_stats_on_leaderboard"
    private const val KEY_LAST_LEADERBOARD_SYNC_TS = "last_leaderboard_sync_ts"

    fun getAutoCloudBackupEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_AUTO_CLOUD_BACKUP, true)

    fun setAutoCloudBackupEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_CLOUD_BACKUP, enabled).apply()
    }

    fun getLastCloudBackupTimestamp(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_CLOUD_BACKUP_TS, 0L)

    fun setLastCloudBackupTimestamp(context: Context, ts: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_CLOUD_BACKUP_TS, ts).apply()
    }

    fun getLastCloudBackupSummary(context: Context): String =
        getPrefs(context).getString(KEY_LAST_CLOUD_BACKUP_SUMMARY, "") ?: ""

    fun setLastCloudBackupSummary(context: Context, summary: String) {
        getPrefs(context).edit().putString(KEY_LAST_CLOUD_BACKUP_SUMMARY, summary).apply()
    }

    fun getShareStatsLeaderboard(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_SHARE_LEADERBOARD, true)

    fun setShareStatsLeaderboard(context: Context, share: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SHARE_LEADERBOARD, share).apply()
    }

    fun getLastLeaderboardSyncTimestamp(context: Context): Long =
        getPrefs(context).getLong(KEY_LAST_LEADERBOARD_SYNC_TS, 0L)

    fun setLastLeaderboardSyncTimestamp(context: Context, ts: Long) {
        getPrefs(context).edit().putLong(KEY_LAST_LEADERBOARD_SYNC_TS, ts).apply()
    }

    fun exportHindiMetaCacheJson(context: Context): String =
        getPrefs(context).getString(KEY_HINDI_ITEM_CACHE, "{}") ?: "{}"

    fun importHindiMetaCacheJson(context: Context, rawJson: String, replaceExisting: Boolean) {
        try {
            val incoming = org.json.JSONObject(rawJson)
            if (replaceExisting) {
                getPrefs(context).edit().putString(KEY_HINDI_ITEM_CACHE, incoming.toString()).apply()
                return
            }
            val current = try {
                org.json.JSONObject(exportHindiMetaCacheJson(context))
            } catch (_: Exception) {
                org.json.JSONObject()
            }
            val keys = incoming.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                if (!current.has(k)) {
                    current.put(k, incoming.opt(k))
                }
            }
            getPrefs(context).edit().putString(KEY_HINDI_ITEM_CACHE, current.toString()).apply()
        } catch (_: Exception) {}
    }

    // --- v2.0.0 Quality-of-Life & Performance Features (#013, #208, #209, #463, Auto-Rotate) ---
    private const val KEY_SPOILER_FREE_MODE = "spoiler_free_mode"
    private const val KEY_SHOW_MATURE_HINDI = "show_mature_hindi"
    private const val KEY_SMART_DOWNLOADS = "smart_downloads_enabled"
    private const val KEY_AUTO_DELETE_DOWNLOADS = "auto_delete_downloads_mode"
    private const val KEY_LOW_RAM_MODE = "low_ram_optimization_mode"
    private const val KEY_PLAYER_AUTO_ROTATE = "player_auto_rotate_enabled"

    const val AUTO_DELETE_OFF = "off"
    const val AUTO_DELETE_KEEP_LAST_1 = "keep_last_1"
    const val AUTO_DELETE_AFTER_24H = "after_24h"

    fun getSpoilerFreeMode(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_SPOILER_FREE_MODE, false)

    fun setSpoilerFreeMode(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SPOILER_FREE_MODE, enabled).apply()
    }

    fun getShowMatureHindi(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_SHOW_MATURE_HINDI, false)

    fun setShowMatureHindi(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SHOW_MATURE_HINDI, enabled).apply()
    }

    fun getSmartDownloadsEnabled(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_SMART_DOWNLOADS, false)

    fun setSmartDownloadsEnabled(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_SMART_DOWNLOADS, enabled).apply()
    }

    fun getAutoDeleteDownloadsMode(context: Context): String =
        getPrefs(context).getString(KEY_AUTO_DELETE_DOWNLOADS, AUTO_DELETE_OFF) ?: AUTO_DELETE_OFF

    fun setAutoDeleteDownloadsMode(context: Context, mode: String) {
        val sanitized = when (mode) {
            AUTO_DELETE_KEEP_LAST_1, AUTO_DELETE_AFTER_24H -> mode
            else -> AUTO_DELETE_OFF
        }
        getPrefs(context).edit().putString(KEY_AUTO_DELETE_DOWNLOADS, sanitized).apply()
    }

    fun isDeviceNaturallyLowRam(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
            am?.isLowRamDevice == true
        } catch (_: Exception) {
            false
        }
    }

    fun getLowRamMode(context: Context): Boolean {
        val prefs = getPrefs(context)
        return if (prefs.contains(KEY_LOW_RAM_MODE)) {
            prefs.getBoolean(KEY_LOW_RAM_MODE, false)
        } else {
            isDeviceNaturallyLowRam(context)
        }
    }

    fun setLowRamMode(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_LOW_RAM_MODE, enabled).apply()
    }

    fun getPlayerAutoRotate(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_PLAYER_AUTO_ROTATE, true)

    fun setPlayerAutoRotate(context: Context, enabled: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_PLAYER_AUTO_ROTATE, enabled).apply()
    }

    // --- Custom Profile & Privacy Mode (synced via RTDB /users/$uid/sync_v2/profile) ---
    private const val KEY_USER_PROFILE_JSON = "user_profile_json"

    data class UserProfilePrefs(
        val username: String = "",
        val displayName: String = "",
        val avatarId: String = "torii",
        val avatarColor: String = "#A855F7",
        val avatarUrl: String = "",
        val bio: String = "",
        val hidePersonalInfo: Boolean = true,
        val updatedAt: Long = 0L
    )

    data class EffectiveProfile(
        val username: String,
        val handle: String,
        val displayName: String,
        val maskedEmail: String?,
        val photoUrl: String?,
        val avatarId: String,
        val avatarEmoji: String?,
        val avatarColor: String,
        val bio: String,
        val hidePersonalInfo: Boolean
    )

    val AVATAR_PRESETS: Map<String, String> = mapOf(
        "torii" to "⛩️",
        "kitsune" to "🦊",
        "katana" to "⚔️",
        "shinobi" to "🥷",
        "dragon" to "🐉",
        "sakura" to "🌸",
        "mecha" to "🤖"
    )

    fun sanitizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "").take(20)

    private fun maskEmail(email: String?): String? {
        val raw = email?.trim().orEmpty()
        val atIdx = raw.indexOf('@')
        if (atIdx <= 0) return null
        return "${raw.first()}***@${raw.substring(atIdx + 1)}"
    }

    fun getUserProfile(context: Context): UserProfilePrefs {
        val raw = getPrefs(context).getString(KEY_USER_PROFILE_JSON, null) ?: return UserProfilePrefs()
        return try {
            val obj = org.json.JSONObject(raw)
            UserProfilePrefs(
                username = sanitizeUsername(obj.optString("username", "")),
                displayName = obj.optString("displayName", "").trim().take(32),
                avatarId = obj.optString("avatarId", "torii").ifBlank { "torii" },
                avatarColor = obj.optString("avatarColor", "#A855F7").ifBlank { "#A855F7" },
                avatarUrl = obj.optString("avatarUrl", "").trim().take(400),
                bio = obj.optString("bio", "").trim().take(80),
                hidePersonalInfo = obj.optBoolean("hidePersonalInfo", true),
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            UserProfilePrefs()
        }
    }

    fun saveUserProfile(
        context: Context,
        profile: UserProfilePrefs,
        preserveTimestamp: Boolean = false
    ): UserProfilePrefs {
        val clean = profile.copy(
            username = sanitizeUsername(profile.username),
            displayName = profile.displayName.trim().take(32),
            bio = profile.bio.trim().take(80),
            avatarUrl = profile.avatarUrl.trim().take(400),
            updatedAt = if (preserveTimestamp && profile.updatedAt > 0L) profile.updatedAt else System.currentTimeMillis()
        )
        val obj = org.json.JSONObject().apply {
            put("username", clean.username)
            put("displayName", clean.displayName)
            put("avatarId", clean.avatarId)
            put("avatarColor", clean.avatarColor)
            put("avatarUrl", clean.avatarUrl)
            put("bio", clean.bio)
            put("hidePersonalInfo", clean.hidePersonalInfo)
            put("updatedAt", clean.updatedAt)
        }
        getPrefs(context).edit().putString(KEY_USER_PROFILE_JSON, obj.toString()).apply()
        return clean
    }

    fun mergeUserProfileFromCloud(context: Context, map: Map<*, *>): Boolean {
        val remTs = (map["updatedAt"] as? Number)?.toLong() ?: 0L
        val local = getUserProfile(context)
        if (remTs <= local.updatedAt) return false
        val incoming = UserProfilePrefs(
            username = (map["username"] as? String).orEmpty(),
            displayName = (map["displayName"] as? String).orEmpty(),
            avatarId = (map["avatarId"] as? String).orEmpty().ifBlank { "torii" },
            avatarColor = (map["avatarColor"] as? String).orEmpty().ifBlank { "#A855F7" },
            avatarUrl = (map["avatarUrl"] as? String).orEmpty(),
            bio = (map["bio"] as? String).orEmpty(),
            hidePersonalInfo = (map["hidePersonalInfo"] as? Boolean) ?: true,
            updatedAt = remTs
        )
        saveUserProfile(context, incoming, preserveTimestamp = true)
        return true
    }

    fun resolveEffectiveProfile(
        context: Context,
        uid: String,
        googleDisplayName: String,
        googleEmail: String,
        googlePhotoUrl: String?
    ): EffectiveProfile {
        val p = getUserProfile(context)
        val handle = if (p.username.isNotBlank()) "@${p.username}" else if (uid.isNotBlank()) "@otaku_${uid.take(5).lowercase()}" else "@otaku"
        val effectiveName = if (p.hidePersonalInfo) {
            p.displayName.ifBlank { handle }
        } else {
            p.displayName.ifBlank { if (p.username.isNotBlank()) handle else googleDisplayName.ifBlank { "Otaku" } }
        }
        val effectivePhoto: String?
        val emoji: String?
        when {
            p.avatarId == "custom" && p.avatarUrl.startsWith("http") -> {
                effectivePhoto = p.avatarUrl
                emoji = null
            }
            p.avatarId == "google" && !p.hidePersonalInfo && !googlePhotoUrl.isNullOrBlank() -> {
                effectivePhoto = googlePhotoUrl
                emoji = null
            }
            p.avatarId == "monogram" -> {
                effectivePhoto = null
                val seed = (p.displayName.ifBlank { p.username }).ifBlank { "N" }.trimStart('@')
                emoji = (seed.firstOrNull() ?: 'N').uppercaseChar().toString()
            }
            else -> {
                effectivePhoto = null
                emoji = AVATAR_PRESETS[p.avatarId] ?: "⛩️"
            }
        }
        return EffectiveProfile(
            username = p.username,
            handle = handle,
            displayName = effectiveName,
            maskedEmail = if (p.hidePersonalInfo) maskEmail(googleEmail) else googleEmail.ifBlank { null },
            photoUrl = effectivePhoto,
            avatarId = if (p.hidePersonalInfo && p.avatarId == "google") "torii" else p.avatarId,
            avatarEmoji = emoji,
            avatarColor = p.avatarColor,
            bio = p.bio,
            hidePersonalInfo = p.hidePersonalInfo
        )
    }

    // --- First Launch & App Update Onboarding Tracking ---
    private const val KEY_LAST_SEEN_ONBOARDING_VERSION_CODE = "last_seen_onboarding_version_code"
    private const val KEY_GUEST_MODE_ACCEPTED = "guest_mode_accepted"

    fun getLastSeenOnboardingVersionCode(context: Context): Int =
        getPrefs(context).getInt(KEY_LAST_SEEN_ONBOARDING_VERSION_CODE, 0)

    fun setLastSeenOnboardingVersionCode(context: Context, versionCode: Int) {
        getPrefs(context).edit().putInt(KEY_LAST_SEEN_ONBOARDING_VERSION_CODE, versionCode).apply()
    }

    fun getGuestModeAccepted(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_GUEST_MODE_ACCEPTED, false)

    fun setGuestModeAccepted(context: Context, accepted: Boolean) {
        getPrefs(context).edit().putBoolean(KEY_GUEST_MODE_ACCEPTED, accepted).apply()
    }

    // --- Gamification Cosmetics & Rare Drops ---
    data class RareDropItem(val id: String, val kind: String, val label: String, val emoji: String)

    val RARE_DROP_POOL = listOf(
        RareDropItem("frame_sakura_drift", "frame", "Sakura Drift Frame", "🌸"),
        RareDropItem("frame_cyber_pulse", "frame", "Cyber Pulse Frame", "⚡"),
        RareDropItem("frame_void_monarch", "frame", "Void Monarch Frame", "🌑"),
        RareDropItem("palette_cyberpunk", "palette", "Cyberpunk Neon Heatmap", "🌆"),
        RareDropItem("palette_sakura", "palette", "Sakura Pink Heatmap", "🌸"),
        RareDropItem("palette_hollow_purple", "palette", "Hollow Purple Heatmap", "🔮"),
        RareDropItem("palette_ember_gold", "palette", "Ember Gold Heatmap", "🔥"),
        RareDropItem("title_rare_chosen", "title", "RNG Chosen One", "🎲"),
        RareDropItem("title_night_phantom", "title", "Midnight Phantom", "🌙")
    )

    private const val KEY_HEATMAP_PALETTE = "heatmap_palette"
    private const val KEY_EQUIPPED_TITLE = "equipped_title"
    private const val KEY_UNLOCKED_COSMETICS = "unlocked_cosmetics_json"
    private const val KEY_RARE_DROP_DAY = "rare_drop_day"
    private const val KEY_RARE_DROP_ROLLS = "rare_drop_rolls"

    fun getHeatmapPalette(context: Context): String =
        getPrefs(context).getString(KEY_HEATMAP_PALETTE, "default") ?: "default"

    fun setHeatmapPalette(context: Context, palette: String) {
        getPrefs(context).edit().putString(KEY_HEATMAP_PALETTE, palette).apply()
    }

    fun getEquippedTitle(context: Context): String =
        getPrefs(context).getString(KEY_EQUIPPED_TITLE, "") ?: ""

    fun setEquippedTitle(context: Context, title: String) {
        getPrefs(context).edit().putString(KEY_EQUIPPED_TITLE, title).apply()
    }

    fun getUnlockedCosmetics(context: Context): Set<String> {
        val raw = getPrefs(context).getString(KEY_UNLOCKED_COSMETICS, "[]") ?: "[]"
        return try {
            val arr = org.json.JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun rollRareDrop(context: Context): RareDropItem? {
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val prefs = getPrefs(context)
        val lastDay = prefs.getString(KEY_RARE_DROP_DAY, "")
        val rolls = if (lastDay == today) prefs.getInt(KEY_RARE_DROP_ROLLS, 0) else 0
        if (rolls >= 2) return null

        prefs.edit()
            .putString(KEY_RARE_DROP_DAY, today)
            .putInt(KEY_RARE_DROP_ROLLS, rolls + 1)
            .apply()

        if (java.util.Random().nextDouble() > 0.05) return null
        val unlocked = getUnlockedCosmetics(context)
        val locked = RARE_DROP_POOL.filter { it.id !in unlocked }
        if (locked.isEmpty()) return null
        val chosen = locked.random()
        val updated = unlocked + chosen.id
        val arr = org.json.JSONArray().apply { updated.forEach { put(it) } }
        prefs.edit().putString(KEY_UNLOCKED_COSMETICS, arr.toString()).apply()
        return chosen
    }

    // --- Custom Theme Maker ---
    data class CustomThemeSpec(
        val primaryHex: String = "#8B5CF6",
        val secondaryHex: String = "#EC4899",
        val bgHex: String = "#090910",
        val surfaceHex: String = "#12121D",
        val isLight: Boolean = false
    )

    private const val KEY_CUSTOM_THEME_JSON = "custom_theme_json"

    fun getCustomThemeSpec(context: Context): CustomThemeSpec {
        val raw = getPrefs(context).getString(KEY_CUSTOM_THEME_JSON, null) ?: return CustomThemeSpec()
        return try {
            val obj = org.json.JSONObject(raw)
            CustomThemeSpec(
                primaryHex = obj.optString("primary", "#8B5CF6").takeIf { it.startsWith("#") && it.length == 7 } ?: "#8B5CF6",
                secondaryHex = obj.optString("secondary", "#EC4899").takeIf { it.startsWith("#") && it.length == 7 } ?: "#EC4899",
                bgHex = obj.optString("bg", "#090910").takeIf { it.startsWith("#") && it.length == 7 } ?: "#090910",
                surfaceHex = obj.optString("surface", "#12121D").takeIf { it.startsWith("#") && it.length == 7 } ?: "#12121D",
                isLight = obj.optBoolean("isLight", false)
            )
        } catch (_: Exception) {
            CustomThemeSpec()
        }
    }

    fun setCustomThemeSpec(context: Context, spec: CustomThemeSpec) {
        val json = org.json.JSONObject().apply {
            put("primary", spec.primaryHex)
            put("secondary", spec.secondaryHex)
            put("bg", spec.bgHex)
            put("surface", spec.surfaceHex)
            put("isLight", spec.isLight)
        }.toString()
        getPrefs(context).edit().putString(KEY_CUSTOM_THEME_JSON, json).apply()
    }

    fun getAnime4KMode(context: Context): String {
        return getPrefs(context).getString(KEY_ANIME4K_MODE, "crisp") ?: "crisp"
    }

    fun setAnime4KMode(context: Context, mode: String) {
        getPrefs(context).edit().putString(KEY_ANIME4K_MODE, mode).apply()
    }
}


