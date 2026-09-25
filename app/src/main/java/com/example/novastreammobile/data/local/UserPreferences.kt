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
}


