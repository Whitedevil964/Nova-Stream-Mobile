package com.example.novastreammobile.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "anime_library")
data class AnimeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val provider: String?,
    val poster: String?,
    val status: String, // "plan_to_watch", "watching", "completed"
    val totalEpisodes: Int,
    val watchedEpisodes: Int,
    val genres: String?,
    val addedAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val videoId: String,
    val animeId: String = "",
    val animeTitle: String = "",
    val episodeNumber: Int = 1,
    val posterUrl: String? = null,
    val progressTime: Float,
    val duration: Float,
    val isWatched: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "episode_downloads")
data class DownloadEntity(
    @PrimaryKey val id: String, // "$animeId-ep$episodeNumber"
    val animeId: String,
    val animeTitle: String,
    val episodeNumber: Int,
    val posterUrl: String?,
    val streamUrl: String?,
    val filePath: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progress: Float = 0.0f,
    val status: String = "DOWNLOADING", // "RESOLVING", "DOWNLOADING", "COMPLETED", "FAILED"
    val errorMessage: String? = null,
    val downloadedAt: Long = System.currentTimeMillis(),
    val audioLanguage: String = "ja-JP"
) {
    fun audioDisplayBadge(): String {
        return formatDownloadAudioBadge(audioLanguage)
    }
}

fun formatDownloadAudioBadge(audioLanguage: String): String {
    val norm = audioLanguage.trim().lowercase()
    return when {
        norm.startsWith("hi") || norm.contains("hindi") -> "HINDI"
        norm.startsWith("en") || norm.contains("dub") -> "DUB"
        else -> "SUB"
    }
}

