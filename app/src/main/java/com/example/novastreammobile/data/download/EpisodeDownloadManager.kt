package com.example.novastreammobile.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import com.example.novastreammobile.data.sync.AppDiagnosticsLog
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

object EpisodeDownloadManager {
    private const val TAG = "EpisodeDownloadManager"

    private val downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun getDownloadId(animeId: String, episodeNumber: Int, seasonNumber: Int = 1): String =
        if (animeId.startsWith("hindi_")) "$animeId-s${seasonNumber}-ep$episodeNumber" else "$animeId-ep$episodeNumber"

    fun parseSeasonFromDownloadId(downloadId: String): Int {
        val match = Regex("""-s(\d+)-ep\d+$""").find(downloadId)
        return match?.groupValues?.get(1)?.toIntOrNull() ?: 1
    }

    fun getDestinationFile(context: Context, animeId: String, episodeNumber: Int, seasonNumber: Int = 1): File {
        val dir = UserPreferences.getDownloadDirectory(context)
        if (!dir.exists()) dir.mkdirs()
        return if (animeId.startsWith("hindi_")) {
            File(dir, "${animeId}_s${seasonNumber}_ep${episodeNumber}.mp4")
        } else {
            File(dir, "${animeId}_ep${episodeNumber}.mp4")
        }
    }

    fun isEpisodeDownloaded(context: Context, animeId: String, episodeNumber: Int, seasonNumber: Int = 1): Boolean {
        val file = getDestinationFile(context, animeId, episodeNumber, seasonNumber)
        if (file.exists() && file.length() > 1024 * 1024) return true
        // Check legacy default folder as fallback
        val legacyDir = File(context.getExternalFilesDir(null), "downloads")
        val legacyFile = if (animeId.startsWith("hindi_")) {
            File(legacyDir, "${animeId}_s${seasonNumber}_ep${episodeNumber}.mp4")
        } else {
            File(legacyDir, "${animeId}_ep${episodeNumber}.mp4")
        }
        return legacyFile.exists() && legacyFile.length() > 1024 * 1024
    }

    fun hasActiveDownloads(): Boolean = activeJobs.values.any { it.isActive }

    fun startDownload(
        context: Context,
        animeId: String,
        animeTitle: String,
        episodeNumber: Int,
        posterUrl: String?,
        audioLanguage: String = "ja-JP",
        episodePageUrl: String? = null,
        seasonNumber: Int = 1,
        onProgress: ((Int) -> Unit)? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val downloadId = getDownloadId(animeId, episodeNumber, seasonNumber)
        val appContext = context.applicationContext
        if (!episodePageUrl.isNullOrBlank()) {
            UserPreferences.saveDownloadPageHint(appContext, downloadId, episodePageUrl)
        }
        val db = AppDatabase.getDatabase(appContext)
        val downloadDao = db.downloadDao()

        // If job already running, ignore
        if (activeJobs[downloadId]?.isActive == true) {
            Log.d(TAG, "Download already in progress for $downloadId")
            return
        }

        val destinationFile = getDestinationFile(appContext, animeId, episodeNumber, seasonNumber)
        val partFile = File(destinationFile.parentFile, "${destinationFile.name}.part")
        val metaFile = File(destinationFile.parentFile, "${destinationFile.name}.meta")

        // Check if Wi-Fi only mode is enabled
        if (UserPreferences.getDownloadOverWifiOnly(appContext)) {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            if (!isWifi) {
                Log.w(TAG, "Download blocked: Wi-Fi only mode is enabled in Settings")
                downloadScope.launch {
                    downloadDao.insertOrUpdate(
                        DownloadEntity(
                            id = downloadId,
                            animeId = animeId,
                            animeTitle = animeTitle,
                            episodeNumber = episodeNumber,
                            posterUrl = posterUrl,
                            streamUrl = null,
                            filePath = destinationFile.absolutePath,
                            status = "PAUSED",
                            errorMessage = "Paused: Wi-Fi only mode enabled in Settings",
                            downloadedAt = System.currentTimeMillis(),
                            audioLanguage = audioLanguage
                        )
                    )
                }
                return
            }
        }

        val job = downloadScope.launch {
            try {
                // 1. Initial State in DB
                val existingEntity = downloadDao.getDownload(downloadId)
                val initialEntity = existingEntity?.copy(
                    status = "RESOLVING",
                    errorMessage = null,
                    audioLanguage = audioLanguage
                ) ?: DownloadEntity(
                    id = downloadId,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    episodeNumber = episodeNumber,
                    posterUrl = posterUrl,
                    streamUrl = null,
                    filePath = destinationFile.absolutePath,
                    totalBytes = 0L,
                    downloadedBytes = 0L,
                    progress = 0.05f,
                    status = "RESOLVING",
                    downloadedAt = System.currentTimeMillis(),
                    audioLanguage = audioLanguage
                )
                downloadDao.insertOrUpdate(initialEntity)

                // 2. Resolve Stream via Scraper (or reuse active streamUrl if resuming)
                var sourceUrl = initialEntity.streamUrl
                var referer = "https://krussdomi.com"
                var userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

                val isResuming = partFile.exists() && metaFile.exists() && !sourceUrl.isNullOrBlank()

                if (!isResuming) {
                    val effectivePageUrl = episodePageUrl ?: UserPreferences.getDownloadPageHint(appContext, downloadId)
                    val resolveResult = if (animeId.startsWith("hindi_") && !effectivePageUrl.isNullOrBlank()) {
                        Log.d(TAG, "Resolving Hindi stream for $animeTitle S$seasonNumber Ep $episodeNumber...")
                        HindiAnimeRepository.resolveHindiEpisodeStream(effectivePageUrl)
                    } else {
                        Log.d(TAG, "Resolving stream for $animeTitle Ep $episodeNumber ($audioLanguage)...")
                        AnimeStreamResolver.resolve(
                            title = animeTitle,
                            episodeNumber = episodeNumber,
                            audioLanguage = audioLanguage,
                            animeId = animeId,
                            context = appContext
                        )
                    }

                    if (resolveResult.isFailure) {
                        val err = resolveResult.exceptionOrNull()?.message ?: "Stream resolution failed"
                        Log.e(TAG, "Failed resolving stream for $downloadId: $err")
                        AppDiagnosticsLog.recordError(TAG, "Resolve failed for $downloadId: $err")
                        downloadDao.updateStatus(downloadId, "FAILED", err)
                        return@launch
                    }

                    val resolved = resolveResult.getOrThrow()
                    if (resolved.sources.isEmpty()) {
                        downloadDao.updateStatus(downloadId, "FAILED", "No stream sources available")
                        return@launch
                    }

                    sourceUrl = resolved.sources.first().url
                    referer = resolved.referer
                    userAgent = resolved.userAgent
                }

                Log.d(TAG, "Using stream URL: $sourceUrl (isResuming=$isResuming)")

                downloadDao.insertOrUpdate(
                    initialEntity.copy(
                        streamUrl = sourceUrl,
                        status = "DOWNLOADING"
                    )
                )

                // 3. Download HLS Playlist and segments
                downloadHlsStream(
                    sourceUrl = sourceUrl,
                    referer = referer,
                    userAgent = userAgent,
                    partFile = partFile,
                    metaFile = metaFile,
                    destinationFile = destinationFile,
                    downloadId = downloadId,
                    downloadDao = downloadDao,
                    initialEntity = initialEntity,
                    onProgress = onProgress,
                    onComplete = onComplete
                )

            } catch (e: CancellationException) {
                Log.i(TAG, "Download job cancelled for $downloadId")
                onComplete?.invoke(false)
                val status = downloadDao.getDownload(downloadId)?.status
                if (status != "PAUSED") {
                    if (partFile.exists()) partFile.delete()
                    if (metaFile.exists()) metaFile.delete()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Download error for $downloadId", e)
                AppDiagnosticsLog.recordError(TAG, "Download error for $downloadId", e)
                onComplete?.invoke(false)
                val status = downloadDao.getDownload(downloadId)?.status
                if (status != "PAUSED") {
                    if (partFile.exists()) partFile.delete()
                    if (metaFile.exists()) metaFile.delete()
                }
                downloadDao.updateStatus(downloadId, "FAILED", e.message ?: "Download failed")
            } finally {
                activeJobs.remove(downloadId)
            }
        }

        activeJobs[downloadId] = job
    }

    private suspend fun downloadHlsStream(
        sourceUrl: String,
        referer: String,
        userAgent: String,
        partFile: File,
        metaFile: File,
        destinationFile: File,
        downloadId: String,
        downloadDao: com.example.novastreammobile.data.local.DownloadDao,
        initialEntity: DownloadEntity,
        onProgress: ((Int) -> Unit)? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val origin = try {
            val parsed = Uri.parse(referer)
            if (!parsed.scheme.isNullOrBlank() && !parsed.host.isNullOrBlank()) {
                "${parsed.scheme}://${parsed.host}"
            } else {
                "https://krussdomi.com"
            }
        } catch (_: Exception) {
            "https://krussdomi.com"
        }

        // Fetch root playlist
        val playlistRequest = Request.Builder()
            .url(sourceUrl)
            .header("User-Agent", userAgent)
            .header("Referer", referer)
            .header("Origin", origin)
            .build()

        val playlistContent = executeWithRetry("Playlist fetch for $downloadId") {
            okHttpClient.newCall(playlistRequest).execute().use { resp ->
                if (resp.code in listOf(429, 502, 503, 504)) {
                    throw RetryableHttpException(resp.code, "Transient HTTP ${resp.code} fetching playlist")
                }
                if (!resp.isSuccessful) throw Exception("HTTP ${resp.code} fetching playlist")
                resp.body?.string() ?: throw Exception("Empty playlist body")
            }
        }

        // Check if master playlist
        var mediaPlaylistUrl = sourceUrl
        var mediaPlaylistContent = playlistContent

        if (playlistContent.contains("#EXT-X-STREAM-INF")) {
            val lines = playlistContent.lines()
            var subPlaylistUrl: String? = null
            for (i in lines.indices) {
                if (lines[i].startsWith("#EXT-X-STREAM-INF")) {
                    for (j in (i + 1) until lines.size) {
                        val candidate = lines[j].trim()
                        if (candidate.isNotEmpty() && !candidate.startsWith("#")) {
                            subPlaylistUrl = candidate
                            break
                        }
                    }
                    if (subPlaylistUrl != null) break
                }
            }

            if (subPlaylistUrl != null) {
                mediaPlaylistUrl = resolveUrl(sourceUrl, subPlaylistUrl)
                Log.d(TAG, "Fetching sub-media playlist: $mediaPlaylistUrl")
                val subReq = Request.Builder()
                    .url(mediaPlaylistUrl)
                    .header("User-Agent", userAgent)
                    .header("Referer", referer)
                    .header("Origin", origin)
                    .build()
                mediaPlaylistContent = executeWithRetry("Sub-playlist fetch for $downloadId") {
                    okHttpClient.newCall(subReq).execute().use { resp ->
                        if (resp.code in listOf(429, 502, 503, 504)) {
                            throw RetryableHttpException(resp.code, "Transient HTTP ${resp.code} fetching sub-playlist")
                        }
                        if (!resp.isSuccessful) throw Exception("HTTP ${resp.code} fetching sub-playlist")
                        resp.body?.string() ?: throw Exception("Empty sub-playlist body")
                    }
                }
            }
        }

        // Extract segment URLs
        val segmentLines = mediaPlaylistContent.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }

        if (segmentLines.isEmpty()) {
            throw Exception("No video segments found in playlist")
        }

        val segmentUrls = segmentLines.map { resolveUrl(mediaPlaylistUrl, it) }
        val totalSegments = segmentUrls.size
        Log.d(TAG, "Beginning download of $totalSegments segments into ${partFile.name}")

        // Check resuming state from metaFile
        val savedIndex = try {
            if (metaFile.exists() && partFile.exists()) {
                val lines = metaFile.readLines()
                if (lines.size >= 3) lines[2].toIntOrNull() else null
            } else null
        } catch (_: Exception) {
            null
        }

        val startIndex = if (savedIndex != null && savedIndex in 0 until totalSegments) savedIndex + 1 else 0
        val appendMode = startIndex > 0

        if (!appendMode) {
            if (partFile.exists()) partFile.delete()
            if (metaFile.exists()) metaFile.delete()
        }
        if (destinationFile.exists()) destinationFile.delete()

        FileOutputStream(partFile, appendMode).use { outputStream ->
            for (index in startIndex until totalSegments) {
                if (!isActive) break

                val segUrl = segmentUrls[index]
                val segReq = Request.Builder()
                    .url(segUrl)
                    .header("User-Agent", userAgent)
                    .header("Referer", referer)
                    .header("Origin", origin)
                    .build()

                executeWithRetry("Segment $index/$totalSegments for $downloadId") {
                    okHttpClient.newCall(segReq).execute().use { segResp ->
                        if (segResp.code in listOf(429, 502, 503, 504)) {
                            throw RetryableHttpException(segResp.code, "Transient HTTP ${segResp.code} on segment $index")
                        }
                        if (!segResp.isSuccessful) {
                            throw Exception("Segment $index failed: HTTP ${segResp.code}")
                        }
                        segResp.body?.byteStream()?.copyTo(outputStream)
                    }
                }

                // Update segment metadata
                try {
                    metaFile.writeText("$sourceUrl\n$mediaPlaylistUrl\n$index\n$totalSegments")
                } catch (_: Exception) {}

                // Calculate progress: 10% to 99%
                val currentProgress = 0.10f + 0.89f * ((index + 1).toFloat() / totalSegments)

                // Update DB every 4 segments or on last segment
                if (index % 4 == 0 || index == totalSegments - 1) {
                    val currentBytes = partFile.length()
                    downloadDao.updateProgress(
                        id = downloadId,
                        progress = currentProgress,
                        downloadedBytes = currentBytes,
                        status = "DOWNLOADING"
                    )
                    onProgress?.invoke((currentProgress * 100).toInt())
                }
            }
        }

        if (isActive) {
            // Delete metadata file and rename .part to final destination
            if (metaFile.exists()) metaFile.delete()

            if (partFile.renameTo(destinationFile)) {
                val finalSize = destinationFile.length()
                Log.d(TAG, "Download completed successfully: ${destinationFile.name} ($finalSize bytes)")
                downloadDao.insertOrUpdate(
                    initialEntity.copy(
                        streamUrl = sourceUrl,
                        filePath = destinationFile.absolutePath,
                        status = "COMPLETED",
                        progress = 1.0f,
                        downloadedBytes = finalSize,
                        totalBytes = finalSize,
                        downloadedAt = System.currentTimeMillis()
                    )
                )
                onComplete?.invoke(true)
            } else {
                throw Exception("Failed to rename temporary part file")
            }
        }
    }

    fun pauseDownload(context: Context, downloadId: String) {
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        downloadScope.launch {
            db.downloadDao().updateStatus(downloadId, "PAUSED", null)
            activeJobs[downloadId]?.cancel()
            activeJobs.remove(downloadId)
            Log.d(TAG, "Paused download for $downloadId")
        }
    }

    fun resumeDownload(context: Context, downloadId: String) {
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        downloadScope.launch {
            val entity = db.downloadDao().getDownload(downloadId) ?: return@launch
            if (entity.status == "COMPLETED") return@launch
            if (activeJobs[downloadId]?.isActive == true) return@launch

            val seasonNum = parseSeasonFromDownloadId(downloadId)
            val pageHint = UserPreferences.getDownloadPageHint(appContext, downloadId)
            startDownload(
                context = appContext,
                animeId = entity.animeId,
                animeTitle = entity.animeTitle,
                episodeNumber = entity.episodeNumber,
                posterUrl = entity.posterUrl,
                audioLanguage = entity.audioLanguage.ifBlank {
                    if (entity.animeId.startsWith("hindi_")) "hi-IN" else UserPreferences.getPreferredAudioLanguage(appContext)
                },
                episodePageUrl = pageHint,
                seasonNumber = seasonNum
            )
            Log.d(TAG, "Resumed download for $downloadId")
        }
    }

    fun cancelDownload(context: Context, downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        downloadScope.launch {
            db.downloadDao().updateStatus(downloadId, "FAILED", "Cancelled by user")
            val entity = db.downloadDao().getDownload(downloadId)
            entity?.let {
                val partFile = File("${it.filePath}.part")
                if (partFile.exists()) partFile.delete()
                val metaFile = File("${it.filePath}.meta")
                if (metaFile.exists()) metaFile.delete()
            }
        }
    }

    fun deleteDownload(context: Context, downloadId: String) {
        activeJobs[downloadId]?.cancel()
        activeJobs.remove(downloadId)
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        downloadScope.launch {
            val entity = db.downloadDao().getDownload(downloadId)
            if (entity != null) {
                val file = File(entity.filePath)
                if (file.exists()) file.delete()
                val partFile = File("${entity.filePath}.part")
                if (partFile.exists()) partFile.delete()
                val metaFile = File("${entity.filePath}.meta")
                if (metaFile.exists()) metaFile.delete()
                db.downloadDao().deleteDownload(downloadId)
            }
        }
    }

    fun deleteAllDownloads(context: Context) {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        downloadScope.launch {
            try {
                val dir = UserPreferences.getDownloadDirectory(context)
                dir.listFiles()?.forEach { it.delete() }
                val legacyDir = File(context.getExternalFilesDir(null), "downloads")
                legacyDir.listFiles()?.forEach { it.delete() }
                db.downloadDao().clearAllDownloads()
            } catch (_: Exception) {}
        }
    }

    private fun resolveUrl(baseUrl: String, candidate: String): String {
        return when {
            candidate.startsWith("http://") || candidate.startsWith("https://") -> candidate
            candidate.startsWith("//") -> "https:$candidate"
            candidate.startsWith("/") -> {
                val uri = Uri.parse(baseUrl)
                "${uri.scheme}://${uri.host}$candidate"
            }
            else -> {
                val lastSlash = baseUrl.lastIndexOf('/')
                if (lastSlash != -1) {
                    "${baseUrl.substring(0, lastSlash + 1)}$candidate"
                } else {
                    "$baseUrl/$candidate"
                }
            }
        }
    }

    private class RetryableHttpException(val code: Int, message: String) : IOException(message)

    /**
     * #241: Exponential backoff helper in milliseconds (1s, 2s, 4s, capped at 16s).
     */
    internal fun computeRetryBackoffMs(attemptIndex: Int): Long {
        return 1000L * (1L shl attemptIndex.coerceIn(0, 4))
    }

    private suspend fun <T> executeWithRetry(
        operationLabel: String,
        maxRetries: Int = 3,
        block: () -> T
    ): T {
        var lastError: Exception? = null
        for (attempt in 0..maxRetries) {
            if (!coroutineContext.isActive) throw CancellationException()
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val isTransient = e is SocketTimeoutException ||
                    e is InterruptedIOException ||
                    e is RetryableHttpException ||
                    (e is IOException && (e.message?.contains("timeout", ignoreCase = true) == true ||
                        e.message?.contains("reset", ignoreCase = true) == true))
                if (!isTransient || attempt >= maxRetries) {
                    throw e
                }
                lastError = e
                val waitMs = computeRetryBackoffMs(attempt)
                Log.w(TAG, "$operationLabel timed out (retry ${attempt + 1}/$maxRetries in ${waitMs}ms): ${e.message}")
                AppDiagnosticsLog.recordInfo(TAG, "Retrying $operationLabel (${attempt + 1}/$maxRetries) after ${waitMs}ms")
                delay(waitMs)
            }
        }
        throw lastError ?: IOException("$operationLabel failed after $maxRetries retries")
    }

    fun isOnWifi(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * #208: Smart Downloads — when enabled and on Wi-Fi, queues the next 2 unwatched episodes
     * after the user completes an episode.
     */
    fun triggerSmartDownloadsIfEnabled(
        context: Context,
        animeId: String,
        animeTitle: String,
        completedEpisode: Int,
        totalEpisodes: Int? = null,
        posterUrl: String?,
        audioLanguage: String = "ja-JP",
        hindiNextEpisodes: List<Triple<Int, Int, String>> = emptyList() // (season, epNum, pageUrl)
    ) {
        val appContext = context.applicationContext
        if (!UserPreferences.getSmartDownloadsEnabled(appContext)) return
        if (!isOnWifi(appContext)) return

        downloadScope.launch {
            try {
                val db = AppDatabase.getDatabase(appContext)
                val historyDao = db.watchHistoryDao()
                val downloadDao = db.downloadDao()

                if (animeId.startsWith("hindi_") && hindiNextEpisodes.isNotEmpty()) {
                    var queued = 0
                    for ((seasonNum, epNum, pageUrl) in hindiNextEpisodes) {
                        if (queued >= 2) break
                        val videoId = HindiAnimeRepository.toVideoId(animeId, seasonNum, epNum)
                        val history = historyDao.getWatchHistory(videoId)
                        if (history?.isWatched == true) continue
                        val dlId = getDownloadId(animeId, epNum, seasonNum)
                        if (isEpisodeDownloaded(appContext, animeId, epNum, seasonNum)) continue
                        if (activeJobs[dlId]?.isActive == true) continue
                        if (downloadDao.getDownload(dlId)?.status == "DOWNLOADING") continue

                        NovaStreamDownloadService.startDownload(
                            context = appContext,
                            animeId = animeId,
                            animeTitle = animeTitle,
                            episodeNumber = epNum,
                            posterUrl = posterUrl,
                            audioLanguage = "hi-IN",
                            episodePageUrl = pageUrl,
                            seasonNumber = seasonNum
                        )
                        queued++
                    }
                    return@launch
                }

                var queued = 0
                val maxCandidates = 4
                for (offset in 1..maxCandidates) {
                    if (queued >= 2) break
                    val nextEp = completedEpisode + offset
                    if (totalEpisodes != null && totalEpisodes > 0 && nextEp > totalEpisodes) break
                    val videoId = "$animeId-ep$nextEp"
                    val history = historyDao.getWatchHistory(videoId)
                    if (history?.isWatched == true) continue
                    val dlId = getDownloadId(animeId, nextEp)
                    if (isEpisodeDownloaded(appContext, animeId, nextEp)) continue
                    if (activeJobs[dlId]?.isActive == true) continue
                    if (downloadDao.getDownload(dlId)?.status == "DOWNLOADING") continue

                    NovaStreamDownloadService.startDownload(
                        context = appContext,
                        animeId = animeId,
                        animeTitle = animeTitle,
                        episodeNumber = nextEp,
                        posterUrl = posterUrl,
                        audioLanguage = audioLanguage
                    )
                    queued++
                }
            } catch (e: Exception) {
                Log.w(TAG, "Smart Downloads trigger error: ${e.message}")
            }
        }
    }

    /**
     * #209: Pure rule evaluator for Auto-Delete Watched Downloads ("keep_last_1" | "after_24h" | "off").
     */
    internal fun computeDownloadsToAutoDelete(
        mode: String,
        downloads: List<DownloadEntity>,
        historyByVideoId: Map<String, WatchHistoryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<DownloadEntity> {
        if (mode == UserPreferences.AUTO_DELETE_OFF) return emptyList()
        val completed = downloads.filter { it.status == "COMPLETED" }
        if (completed.isEmpty()) return emptyList()

        fun findHistory(dl: DownloadEntity): WatchHistoryEntity? {
            if (dl.animeId.startsWith("hindi_")) {
                val season = parseSeasonFromDownloadId(dl.id)
                val vId = HindiAnimeRepository.toVideoId(dl.animeId, season, dl.episodeNumber)
                return historyByVideoId[vId] ?: historyByVideoId["${dl.animeId}-ep${dl.episodeNumber}"]
            }
            return historyByVideoId["${dl.animeId}-ep${dl.episodeNumber}"]
        }

        return when (mode) {
            UserPreferences.AUTO_DELETE_KEEP_LAST_1 -> {
                completed
                    .mapNotNull { dl ->
                        val hist = findHistory(dl)
                        if (hist?.isWatched == true) dl to hist.updatedAt else null
                    }
                    .groupBy { (dl, _) -> dl.animeId }
                    .values
                    .flatMap { group ->
                        group.sortedWith(
                            compareByDescending<Pair<DownloadEntity, Long>> { it.second }
                                .thenByDescending { it.first.episodeNumber }
                        )
                            .drop(1)
                            .map { it.first }
                    }
            }
            UserPreferences.AUTO_DELETE_AFTER_24H -> {
                val thresholdMs = 24L * 60L * 60L * 1000L
                completed.filter { dl ->
                    val hist = findHistory(dl)
                    hist?.isWatched == true && (nowMs - hist.updatedAt) >= thresholdMs
                }
            }
            else -> emptyList()
        }
    }

    /**
     * #209: Executes auto-delete cleanup of watched downloads on IO thread.
     */
    fun cleanupWatchedDownloadsAsync(context: Context) {
        val appContext = context.applicationContext
        val mode = UserPreferences.getAutoDeleteDownloadsMode(appContext)
        if (mode == UserPreferences.AUTO_DELETE_OFF) return

        downloadScope.launch {
            try {
                val db = AppDatabase.getDatabase(appContext)
                val downloads = db.downloadDao().getAllDownloadsSnapshot()
                if (downloads.isEmpty()) return@launch
                val historyMap = db.watchHistoryDao().getAllHistorySnapshot().associateBy { it.videoId }
                val toDelete = computeDownloadsToAutoDelete(mode, downloads, historyMap)
                toDelete.forEach { dl ->
                    Log.d(TAG, "Auto-deleting watched download ($mode): ${dl.id}")
                    val file = File(dl.filePath)
                    if (file.exists()) file.delete()
                    val partFile = File("${dl.filePath}.part")
                    if (partFile.exists()) partFile.delete()
                    val metaFile = File("${dl.filePath}.meta")
                    if (metaFile.exists()) metaFile.delete()
                    db.downloadDao().deleteDownload(dl.id)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Auto-delete watched downloads failed: ${e.message}")
            }
        }
    }
}

