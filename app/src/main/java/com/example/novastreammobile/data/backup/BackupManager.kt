package com.example.novastreammobile.data.backup

import android.content.Context
import android.net.Uri
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class BackupExportSummary(
    val libraryCount: Int,
    val historyCount: Int
)

data class BackupImportSummary(
    val libraryImported: Int,
    val historyImported: Int,
    val preferencesRestored: Boolean
)

/**
 * Exports and restores local Watchlist, Watch History, and User Preferences
 * as portable JSON via Android Storage Access Framework URIs.
 */
object BackupManager {
    private const val SCHEMA_VERSION = 2
    private const val SYNC_CODE_PREFIX = "NOVA2:"

    suspend fun buildBackupJson(context: Context): Pair<String, BackupExportSummary> = withContext(Dispatchers.IO) {
        val db = AppDatabase.getDatabase(context)
        val libraryList = db.animeDao().getAllAnime().first()
        val historyList = db.watchHistoryDao().getAllHistory().first()

        val libArray = JSONArray()
        libraryList.forEach { anime ->
            libArray.put(
                JSONObject().apply {
                    put("id", anime.id)
                    put("title", anime.title)
                    put("provider", anime.provider ?: JSONObject.NULL)
                    put("poster", anime.poster ?: JSONObject.NULL)
                    put("status", anime.status)
                    put("totalEpisodes", anime.totalEpisodes)
                    put("watchedEpisodes", anime.watchedEpisodes)
                    put("genres", anime.genres ?: JSONObject.NULL)
                    put("addedAt", anime.addedAt)
                    put("updatedAt", anime.updatedAt)
                }
            )
        }

        val histArray = JSONArray()
        historyList.forEach { hist ->
            histArray.put(
                JSONObject().apply {
                    put("videoId", hist.videoId)
                    put("animeId", hist.animeId)
                    put("animeTitle", hist.animeTitle)
                    put("episodeNumber", hist.episodeNumber)
                    put("posterUrl", hist.posterUrl ?: JSONObject.NULL)
                    put("progressTime", hist.progressTime.toDouble())
                    put("duration", hist.duration.toDouble())
                    put("isWatched", hist.isWatched)
                    put("updatedAt", hist.updatedAt)
                }
            )
        }

        val prefsObj = JSONObject().apply {
            put("preferredAudio", UserPreferences.getPreferredAudioLanguage(context))
            put("autoplayNext", UserPreferences.getAutoPlayNext(context))
            put("hardwareAccel", UserPreferences.getHardwareAcceleration(context))
            put("defaultQuality", UserPreferences.getDefaultQuality(context))
            put("seekDuration", UserPreferences.getSeekDuration(context))
            put("autoSkipIntro", UserPreferences.getAutoSkipIntro(context))
            put("wifiOnlyDownloads", UserPreferences.getDownloadOverWifiOnly(context))
            put("oledMode", UserPreferences.getPureBlackOledMode(context))
            put("subtitleFontSize", UserPreferences.getSubtitleFontSize(context).toDouble())
            put("subtitleTextColor", UserPreferences.getSubtitleTextColor(context))
            put("subtitleBgStyle", UserPreferences.getSubtitleBgStyle(context))
            put("subtitleEdgeStyle", UserPreferences.getSubtitleEdgeStyle(context))
            put("dailyEpisodeGoal", UserPreferences.getDailyEpisodeGoal(context))
            put("weeklyEpisodeGoal", UserPreferences.getWeeklyEpisodeGoal(context))
            put("shareLeaderboard", UserPreferences.getShareStatsLeaderboard(context))
            put("autoCloudBackup", UserPreferences.getAutoCloudBackupEnabled(context))
            put("recentSearches", JSONArray(UserPreferences.getRecentSearches(context)))
        }

        val hindiMetaObj = try {
            JSONObject(UserPreferences.exportHindiMetaCacheJson(context))
        } catch (_: Exception) {
            JSONObject()
        }

        val root = JSONObject().apply {
            put("app", "NovaStreamMobile")
            put("schemaVersion", SCHEMA_VERSION)
            put("appVersion", BuildConfig.VERSION_NAME)
            put("exportedAt", System.currentTimeMillis())
            put("library", libArray)
            put("history", histArray)
            put("preferences", prefsObj)
            put("hindiMetadata", hindiMetaObj)
        }

        root.toString(2) to BackupExportSummary(libraryList.size, historyList.size)
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun compressJsonToSyncCode(rawJson: String): String {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { gzip ->
            gzip.write(rawJson.toByteArray(Charsets.UTF_8))
        }
        val b64 = Base64.UrlSafe.encode(baos.toByteArray()).trimEnd('=')
        return "$SYNC_CODE_PREFIX$b64"
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun decompressSyncCodeToJson(code: String): String {
        val trimmed = code.trim()
        require(trimmed.startsWith(SYNC_CODE_PREFIX)) { "Invalid sync code (must start with NOVA2:)" }
        val rawPayload = trimmed.removePrefix(SYNC_CODE_PREFIX).trim()
        val pad = (4 - rawPayload.length % 4) % 4
        val padded = rawPayload + "=".repeat(pad)
        val compressed = Base64.UrlSafe.decode(padded)
        return GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    suspend fun encodeSyncCode(context: Context): Result<Pair<String, BackupExportSummary>> = withContext(Dispatchers.IO) {
        try {
            val (json, summary) = buildBackupJson(context)
            val compactJson = JSONObject(json).toString()
            Result.success(compressJsonToSyncCode(compactJson) to summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun decodeAndImportSyncCode(
        context: Context,
        syncCode: String,
        replaceExisting: Boolean = false
    ): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        try {
            val rawJson = decompressSyncCodeToJson(syncCode)
            importFromJsonString(context, rawJson, replaceExisting)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportToUri(context: Context, uri: Uri): Result<BackupExportSummary> = withContext(Dispatchers.IO) {
        try {
            val (json, summary) = buildBackupJson(context)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: return@withContext Result.failure(Exception("Could not open destination file"))
            Result.success(summary)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        replaceExisting: Boolean = false
    ): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        try {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext Result.failure(Exception("Could not read backup file"))

            importFromJsonString(context, raw, replaceExisting)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun importFromJsonString(
        context: Context,
        rawJson: String,
        replaceExisting: Boolean = false
    ): Result<BackupImportSummary> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(rawJson)
            if (!root.has("library") && !root.has("history")) {
                return@withContext Result.failure(Exception("Invalid NovaStream backup JSON"))
            }

            val parsedLib = mutableListOf<AnimeEntity>()
            val libArr = root.optJSONArray("library") ?: JSONArray()
            for (i in 0 until libArr.length()) {
                val o = libArr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val title = o.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                parsedLib.add(
                    AnimeEntity(
                        id = id,
                        title = title,
                        provider = o.optString("provider").takeIf { it.isNotBlank() && it != "null" },
                        poster = o.optString("poster").takeIf { it.isNotBlank() && it != "null" },
                        status = o.optString("status", "plan_to_watch"),
                        totalEpisodes = o.optInt("totalEpisodes", 0),
                        watchedEpisodes = o.optInt("watchedEpisodes", 0),
                        genres = o.optString("genres").takeIf { it.isNotBlank() && it != "null" },
                        addedAt = o.optLong("addedAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val parsedHist = mutableListOf<WatchHistoryEntity>()
            val histArr = root.optJSONArray("history") ?: JSONArray()
            for (i in 0 until histArr.length()) {
                val o = histArr.optJSONObject(i) ?: continue
                val videoId = o.optString("videoId")
                if (videoId.isBlank()) continue
                parsedHist.add(
                    WatchHistoryEntity(
                        videoId = videoId,
                        animeId = o.optString("animeId", videoId.substringBefore("-ep")),
                        animeTitle = o.optString("animeTitle", ""),
                        episodeNumber = o.optInt("episodeNumber", 1),
                        posterUrl = o.optString("posterUrl").takeIf { it.isNotBlank() && it != "null" },
                        progressTime = o.optDouble("progressTime", 0.0).toFloat(),
                        duration = o.optDouble("duration", 1440.0).toFloat(),
                        isWatched = o.optBoolean("isWatched", false),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }

            val db = AppDatabase.getDatabase(context)
            val animeDao = db.animeDao()
            val histDao = db.watchHistoryDao()

            if (replaceExisting) {
                animeDao.clearAll()
                histDao.clearAll()
                if (parsedLib.isNotEmpty()) animeDao.insertAll(parsedLib)
                parsedHist.forEach { histDao.updateWatchProgress(it) }
            } else {
                parsedLib.forEach { incoming ->
                    val existing = animeDao.getAnime(incoming.id)
                    val merged = if (existing == null) {
                        incoming
                    } else {
                        existing.copy(
                            watchedEpisodes = maxOf(existing.watchedEpisodes, incoming.watchedEpisodes),
                            totalEpisodes = maxOf(existing.totalEpisodes, incoming.totalEpisodes),
                            status = if (incoming.updatedAt >= existing.updatedAt) incoming.status else existing.status,
                            updatedAt = maxOf(existing.updatedAt, incoming.updatedAt)
                        )
                    }
                    animeDao.insertAnime(merged)
                }
                parsedHist.forEach { incoming ->
                    val existing = histDao.getWatchHistory(incoming.videoId)
                    val merged = if (existing == null || incoming.updatedAt >= existing.updatedAt) {
                        incoming.copy(isWatched = incoming.isWatched || (existing?.isWatched == true))
                    } else {
                        existing.copy(isWatched = existing.isWatched || incoming.isWatched)
                    }
                    histDao.updateWatchProgress(merged)
                }
            }

            var prefsRestored = false
            root.optJSONObject("preferences")?.let { prefs ->
                prefsRestored = true
                if (prefs.has("preferredAudio")) UserPreferences.setPreferredAudioLanguage(context, prefs.optString("preferredAudio"))
                if (prefs.has("autoplayNext")) UserPreferences.setAutoPlayNext(context, prefs.optBoolean("autoplayNext"))
                if (prefs.has("hardwareAccel")) UserPreferences.setHardwareAcceleration(context, prefs.optBoolean("hardwareAccel"))
                if (prefs.has("defaultQuality")) UserPreferences.setDefaultQuality(context, prefs.optString("defaultQuality"))
                if (prefs.has("seekDuration")) UserPreferences.setSeekDuration(context, prefs.optInt("seekDuration", 10))
                if (prefs.has("autoSkipIntro")) UserPreferences.setAutoSkipIntro(context, prefs.optBoolean("autoSkipIntro"))
                if (prefs.has("wifiOnlyDownloads")) UserPreferences.setDownloadOverWifiOnly(context, prefs.optBoolean("wifiOnlyDownloads"))
                if (prefs.has("oledMode")) UserPreferences.setPureBlackOledMode(context, prefs.optBoolean("oledMode"))
                if (prefs.has("subtitleFontSize")) UserPreferences.setSubtitleFontSize(context, prefs.optDouble("subtitleFontSize", 18.0).toFloat())
                if (prefs.has("subtitleTextColor")) UserPreferences.setSubtitleTextColor(context, prefs.optString("subtitleTextColor"))
                if (prefs.has("subtitleBgStyle")) UserPreferences.setSubtitleBgStyle(context, prefs.optString("subtitleBgStyle"))
                if (prefs.has("subtitleEdgeStyle")) UserPreferences.setSubtitleEdgeStyle(context, prefs.optString("subtitleEdgeStyle"))
                if (prefs.has("dailyEpisodeGoal")) UserPreferences.setDailyEpisodeGoal(context, prefs.optInt("dailyEpisodeGoal", 3))
                if (prefs.has("weeklyEpisodeGoal")) UserPreferences.setWeeklyEpisodeGoal(context, prefs.optInt("weeklyEpisodeGoal", 15))
                if (prefs.has("shareLeaderboard")) UserPreferences.setShareStatsLeaderboard(context, prefs.optBoolean("shareLeaderboard", true))
                if (prefs.has("autoCloudBackup")) UserPreferences.setAutoCloudBackupEnabled(context, prefs.optBoolean("autoCloudBackup", true))
                prefs.optJSONArray("recentSearches")?.let { arr ->
                    if (replaceExisting) UserPreferences.clearRecentSearches(context)
                    for (idx in arr.length() - 1 downTo 0) {
                        val term = arr.optString(idx)
                        if (term.isNotBlank()) UserPreferences.addRecentSearch(context, term)
                    }
                }
            }

            root.optJSONObject("hindiMetadata")?.let { metaObj ->
                UserPreferences.importHindiMetaCacheJson(context, metaObj.toString(), replaceExisting)
            }

            Result.success(BackupImportSummary(parsedLib.size, parsedHist.size, prefsRestored))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
