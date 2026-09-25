package com.example.novastreammobile.data.repository

import com.example.novastreammobile.data.local.DownloadDao
import com.example.novastreammobile.data.local.DownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository for episode download management.
 * Abstracts Room DAO access behind a clean API.
 */
class DownloadRepository(private val downloadDao: DownloadDao) {

    /** Observe all downloads, ordered by download date. */
    fun getAllDownloads(): Flow<List<DownloadEntity>> = downloadDao.getAllDownloads()

    /** Observe downloads for a specific anime. */
    fun getDownloadsForAnime(animeId: String): Flow<List<DownloadEntity>> =
        downloadDao.getDownloadsForAnime(animeId)

    /** Observe downloads for a specific anime (by ID or title). */
    fun getDownloadsForAnime(animeId: String, animeTitle: String): Flow<List<DownloadEntity>> =
        downloadDao.getDownloadsForAnime(animeId, animeTitle)

    /** Get a single download by ID (suspend, one-shot). */
    suspend fun getDownload(id: String): DownloadEntity? = withContext(Dispatchers.IO) {
        downloadDao.getDownload(id)
    }

    /** Get a download for a specific episode (suspend, one-shot). */
    suspend fun getDownloadForEpisode(animeId: String, episodeNumber: Int): DownloadEntity? =
        withContext(Dispatchers.IO) {
            downloadDao.getDownloadForEpisode(animeId, episodeNumber)
        }

    /** Insert or update a download entry. */
    suspend fun upsertDownload(download: DownloadEntity) = withContext(Dispatchers.IO) {
        downloadDao.insertOrUpdate(download)
    }

    /** Update download progress. */
    suspend fun updateProgress(id: String, progress: Float, downloadedBytes: Long, status: String) =
        withContext(Dispatchers.IO) {
            downloadDao.updateProgress(id, progress, downloadedBytes, status)
        }

    /** Update download status (e.g. FAILED, COMPLETED). */
    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null) =
        withContext(Dispatchers.IO) {
            downloadDao.updateStatus(id, status, errorMessage)
        }

    /** Delete a download entry. */
    suspend fun deleteDownload(id: String) = withContext(Dispatchers.IO) {
        downloadDao.deleteDownload(id)
    }

    /** Clear all downloads. */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        downloadDao.clearAllDownloads()
    }
}
