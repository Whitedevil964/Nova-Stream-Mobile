package com.example.novastreammobile.data.repository

import com.example.novastreammobile.data.local.WatchHistoryDao
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.sync.RealtimeCloudSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository for watch history and progress tracking.
 * Abstracts Room DAO access behind a clean API.
 */
class WatchHistoryRepository(private val watchHistoryDao: WatchHistoryDao) {

    /** Observe all watch history, ordered by last updated. */
    fun getAllHistory(): Flow<List<WatchHistoryEntity>> = watchHistoryDao.getAllHistory()

    /** Get watch progress for a specific video ID (suspend, one-shot). */
    suspend fun getWatchHistory(videoId: String): WatchHistoryEntity? = withContext(Dispatchers.IO) {
        watchHistoryDao.getWatchHistory(videoId)
    }

    /** Insert or update watch progress for an episode. */
    suspend fun updateProgress(entity: WatchHistoryEntity) = withContext(Dispatchers.IO) {
        watchHistoryDao.updateWatchProgress(entity)
        RealtimeCloudSyncManager.pushHistoryUpdate(entity)
    }

    /** Delete a single history entry. */
    suspend fun deleteHistoryItem(videoId: String) = withContext(Dispatchers.IO) {
        watchHistoryDao.deleteHistoryItem(videoId)
        RealtimeCloudSyncManager.pushDeleteHistory(listOf(videoId))
    }

    /** Remove all continue-watching / watch history entries for an anime. */
    suspend fun deleteHistoryForAnime(animeId: String) = withContext(Dispatchers.IO) {
        val cleanId = animeId.trim()
        if (cleanId.isNotEmpty()) {
            val matching = watchHistoryDao.getAllHistorySnapshot()
                .filter { it.animeId == cleanId || it.videoId.startsWith("$cleanId-") }
                .map { it.videoId }
            watchHistoryDao.deleteHistoryForAnime(cleanId, "$cleanId-%")
            RealtimeCloudSyncManager.pushDeleteHistory(matching)
        }
    }

    /** Clear all watch history. */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        watchHistoryDao.clearAll()
    }
}
