package com.example.novastreammobile.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.api.ApiClient
import com.example.novastreammobile.data.api.EpisodeCountResolver
import com.example.novastreammobile.data.api.JikanAnime
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.repository.AnimeRepository
import com.example.novastreammobile.data.repository.DownloadRepository
import com.example.novastreammobile.data.repository.WatchHistoryRepository
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for AnimeDetailScreen.
 * Encapsulates Jikan API detail fetching, episode count resolution,
 * bookmark toggling, and watch progress updates via repositories.
 */
class DetailViewModel(
    private val animeRepository: AnimeRepository = ServiceLocator.animeRepository,
    private val watchHistoryRepository: WatchHistoryRepository = ServiceLocator.watchHistoryRepository,
    private val downloadRepository: DownloadRepository = ServiceLocator.downloadRepository
) : ViewModel() {

    private val _animeDetails = MutableStateFlow<JikanAnime?>(null)
    val animeDetails: StateFlow<JikanAnime?> = _animeDetails.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _resolvedEpisodeCount = MutableStateFlow<Int?>(null)
    val resolvedEpisodeCount: StateFlow<Int?> = _resolvedEpisodeCount.asStateFlow()

    fun loadDetails(animeId: String, initialTitle: String) {
        val id = animeId.toIntOrNull() ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = ApiClient.api.getAnimeDetails(id)
                _animeDetails.value = res.data

                // Resolve episode count
                val title = res.data.title_english?.takeIf { it.isNotBlank() } ?: res.data.title ?: initialTitle
                val count = EpisodeCountResolver.resolve(id, title, res.data.episodes)
                if (count > 0) {
                    _resolvedEpisodeCount.value = count
                }
            } catch (_: Exception) {
                // Keep initial data fallback
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun getSavedAnimeFlow(animeId: String) = animeRepository.getAnimeFlow(animeId)

    fun getDownloadsFlow(animeId: String, title: String) = downloadRepository.getDownloadsForAnime(animeId, title)

    fun getHistoryFlow() = watchHistoryRepository.getAllHistory()

    fun toggleBookmark(
        animeId: String,
        displayTitle: String,
        displayPoster: String,
        isCurrentlyBookmarked: Boolean,
        totalEpisodes: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            if (isCurrentlyBookmarked) {
                animeRepository.deleteAnime(animeId)
            } else {
                animeRepository.upsertAnime(
                    AnimeEntity(
                        id = animeId,
                        title = displayTitle,
                        provider = "jikan",
                        poster = displayPoster,
                        status = "watching",
                        totalEpisodes = totalEpisodes,
                        watchedEpisodes = 1,
                        genres = "Anime",
                        addedAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun toggleEpisodeWatched(
        animeId: String,
        displayTitle: String,
        displayPoster: String,
        episodeNumber: Int,
        isCurrentlyCompleted: Boolean,
        currentDuration: Float
    ) {
        val newWatched = !isCurrentlyCompleted
        val videoId = "$animeId-ep$episodeNumber"
        val dur = if (currentDuration > 0) currentDuration else 1440f
        val prog = if (newWatched) dur else 0f

        viewModelScope.launch(Dispatchers.IO) {
            watchHistoryRepository.updateProgress(
                WatchHistoryEntity(
                    videoId = videoId,
                    animeId = animeId,
                    animeTitle = displayTitle,
                    episodeNumber = episodeNumber,
                    posterUrl = displayPoster,
                    progressTime = prog,
                    duration = dur,
                    isWatched = newWatched,
                    updatedAt = System.currentTimeMillis()
                )
            )

            val existingAnime = animeRepository.getAnime(animeId)
            if (existingAnime != null) {
                val newWatchedCount = if (newWatched) maxOf(existingAnime.watchedEpisodes, episodeNumber) else existingAnime.watchedEpisodes
                val newStatus = if (existingAnime.totalEpisodes in 1..newWatchedCount) "completed" else "watching"
                animeRepository.upsertAnime(
                    existingAnime.copy(
                        watchedEpisodes = newWatchedCount,
                        status = newStatus,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    fun updateAnimeTotalEpisodes(savedAnime: AnimeEntity, totalEpisodes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            animeRepository.upsertAnime(
                savedAnime.copy(
                    totalEpisodes = totalEpisodes,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }
}
