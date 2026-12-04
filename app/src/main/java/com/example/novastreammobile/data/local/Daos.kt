package com.example.novastreammobile.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AnimeDao {
    @Query("SELECT * FROM anime_library ORDER BY updatedAt DESC")
    fun getAllAnime(): Flow<List<AnimeEntity>>

    @Query("SELECT * FROM anime_library WHERE id = :id")
    suspend fun getAnime(id: String): AnimeEntity?

    @Query("SELECT * FROM anime_library WHERE id = :id")
    fun getAnimeFlow(id: String): Flow<AnimeEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAnime(anime: AnimeEntity)
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(animeList: List<AnimeEntity>)

    @Query("UPDATE anime_library SET status = :status, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateAnimeStatus(id: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM anime_library WHERE id = :id")
    suspend fun deleteAnime(id: String)

    @Query("DELETE FROM anime_library")
    suspend fun clearAll()
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE videoId = :videoId")
    suspend fun getWatchHistory(videoId: String): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history ORDER BY updatedAt DESC")
    fun getAllHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history")
    suspend fun getAllHistorySnapshot(): List<WatchHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateWatchProgress(history: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE videoId = :videoId")
    suspend fun deleteHistoryItem(videoId: String)

    @Query("DELETE FROM watch_history WHERE animeId = :animeId OR videoId LIKE :videoPrefix")
    suspend fun deleteHistoryForAnime(animeId: String, videoPrefix: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM episode_downloads ORDER BY downloadedAt DESC")
    fun getAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM episode_downloads ORDER BY downloadedAt DESC")
    suspend fun getAllDownloadsSnapshot(): List<DownloadEntity>

    @Query("SELECT * FROM episode_downloads WHERE id = :id")
    suspend fun getDownload(id: String): DownloadEntity?

    @Query("SELECT * FROM episode_downloads WHERE animeId = :animeId AND episodeNumber = :episodeNumber")
    suspend fun getDownloadForEpisode(animeId: String, episodeNumber: Int): DownloadEntity?

    @Query("SELECT * FROM episode_downloads WHERE animeId = :animeId")
    fun getDownloadsForAnime(animeId: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM episode_downloads WHERE animeId = :animeId OR LOWER(animeTitle) = LOWER(:animeTitle)")
    fun getDownloadsForAnime(animeId: String, animeTitle: String): Flow<List<DownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(download: DownloadEntity)

    @Query("UPDATE episode_downloads SET progress = :progress, downloadedBytes = :downloadedBytes, status = :status WHERE id = :id")
    suspend fun updateProgress(id: String, progress: Float, downloadedBytes: Long, status: String)

    @Query("UPDATE episode_downloads SET status = :status, errorMessage = :errorMessage WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, errorMessage: String? = null)

    @Query("DELETE FROM episode_downloads WHERE id = :id")
    suspend fun deleteDownload(id: String)

    @Query("DELETE FROM episode_downloads")
    suspend fun clearAllDownloads()
}

