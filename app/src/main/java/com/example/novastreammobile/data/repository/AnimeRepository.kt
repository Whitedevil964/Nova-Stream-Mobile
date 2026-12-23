package com.example.novastreammobile.data.repository

import com.example.novastreammobile.data.local.AnimeDao
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.sync.RealtimeCloudSyncManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Repository for anime library operations (bookmarks, watchlist status).
 * Abstracts Room DAO access behind a clean API.
 */
class AnimeRepository(private val animeDao: AnimeDao) {

    /** Observe all anime in the library, ordered by last updated. */
    fun getAllAnime(): Flow<List<AnimeEntity>> = animeDao.getAllAnime()

    /** Observe a single anime by ID. */
    fun getAnimeFlow(id: String): Flow<AnimeEntity?> = animeDao.getAnimeFlow(id)

    /** Get a single anime by ID (suspend, one-shot). */
    suspend fun getAnime(id: String): AnimeEntity? = withContext(Dispatchers.IO) {
        animeDao.getAnime(id)
    }

    /** Insert or update an anime entry in the library. */
    suspend fun upsertAnime(anime: AnimeEntity) = withContext(Dispatchers.IO) {
        animeDao.insertAnime(anime)
        RealtimeCloudSyncManager.pushLibraryUpdate(anime)
    }

    /** Update just the watchlist status. */
    suspend fun updateStatus(id: String, status: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        animeDao.updateAnimeStatus(id, status, now)
        RealtimeCloudSyncManager.pushStatusUpdate(id, status, now)
    }

    /** Remove an anime from the library. */
    suspend fun deleteAnime(id: String) = withContext(Dispatchers.IO) {
        animeDao.deleteAnime(id)
        RealtimeCloudSyncManager.pushDeleteLibrary(id)
    }

    /** Clear the entire library. */
    suspend fun clearAll() = withContext(Dispatchers.IO) {
        animeDao.clearAll()
    }
}
