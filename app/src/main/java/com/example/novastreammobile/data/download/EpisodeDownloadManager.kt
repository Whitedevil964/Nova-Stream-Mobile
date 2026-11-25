package com.example.novastreammobile.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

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

    fun getDownloadId(animeId: String, episodeNumber: Int): String = "$animeId-ep$episodeNumber"

    fun getDestinationFile(context: Context, animeId: String, episodeNumber: Int): File {
        val dir = UserPreferences.getDownloadDirectory(context)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${animeId}_ep${episodeNumber}.mp4")
    }

    fun isEpisodeDownloaded(context: Context, animeId: String, episodeNumber: Int): Boolean {
        val file = getDestinationFile(context, animeId, episodeNumber)
        if (file.exists() && file.length() > 1024 * 1024) return true
        // Check legacy default folder as fallback
        val legacyDir = File(context.getExternalFilesDir(null), "downloads")
        val legacyFile = File(legacyDir, "${animeId}_ep${episodeNumber}.mp4")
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
        onProgress: ((Int) -> Unit)? = null,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val downloadId = getDownloadId(animeId, episodeNumber)
        val appContext = context.applicationContext
        val db = AppDatabase.getDatabase(appContext)
        val downloadDao = db.downloadDao()

        // If job already running, ignore
        if (activeJobs[downloadId]?.isActive == true) {
            Log.d(TAG, "Download already in progress for $downloadId")
            return
        }

        val destinationFile = getDestinationFile(appContext, animeId, episodeNumber)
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
                            downloadedAt = System.currentTimeMillis()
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
                    errorMessage = null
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
                    downloadedAt = System.currentTimeMillis()
                )
                downloadDao.insertOrUpdate(initialEntity)

                // 2. Resolve Stream via Scraper (or reuse active streamUrl if resuming)
                var sourceUrl = initialEntity.streamUrl
                var referer = "https://krussdomi.com"
                var userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

                val isResuming = partFile.exists() && metaFile.exists() && !sourceUrl.isNullOrBlank()

                if (!isResuming) {
                    Log.d(TAG, "Resolving stream for $animeTitle Ep $episodeNumber ($audioLanguage)...")
                    val resolveResult = AnimeStreamResolver.resolve(
                        title = animeTitle,
                        episodeNumber = episodeNumber,
                        audioLanguage = audioLanguage,
                        animeId = animeId,
                        context = appContext
                    )

                    if (resolveResult.isFailure) {
                        val err = resolveResult.exceptionOrNull()?.message ?: "Stream resolution failed"
                        Log.e(TAG, "Failed resolving stream for $downloadId: $err")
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

        val playlistContent = okHttpClient.newCall(playlistRequest).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("HTTP ${resp.code} fetching playlist")
            resp.body?.string() ?: throw Exception("Empty playlist body")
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
                mediaPlaylistContent = okHttpClient.newCall(subReq).execute().use { resp ->
                    if (!resp.isSuccessful) throw Exception("HTTP ${resp.code} fetching sub-playlist")
                    resp.body?.string() ?: throw Exception("Empty sub-playlist body")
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

                okHttpClient.newCall(segReq).execute().use { segResp ->
                    if (!segResp.isSuccessful) {
                        throw Exception("Segment $index failed: HTTP ${segResp.code}")
                    }
                    segResp.body?.byteStream()?.copyTo(outputStream)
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

            startDownload(
                context = appContext,
                animeId = entity.animeId,
                animeTitle = entity.animeTitle,
                episodeNumber = entity.episodeNumber,
                posterUrl = entity.posterUrl,
                audioLanguage = UserPreferences.getPreferredAudioLanguage(appContext)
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
}

