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
        return getPrefs(context).getString(KEY_PREFERRED_AUDIO, AUDIO_SUB) ?: AUDIO_SUB
    }

    fun setPreferredAudioLanguage(context: Context, lang: String) {
        getPrefs(context).edit().putString(KEY_PREFERRED_AUDIO, lang).apply()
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
        return raw.split(";;;").filter { it.isNotBlank() }
    }

    fun addRecentSearch(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val current = getRecentSearches(context).toMutableList()
        current.remove(trimmed)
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
}


