package com.example.novastreammobile.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.api.ApiClient
import com.example.novastreammobile.data.api.EpisodeCountResolver
import com.example.novastreammobile.data.api.JikanAnime
import com.example.novastreammobile.data.api.JikanRecommendationItem
import com.example.novastreammobile.data.api.WatchOrderResult
import com.example.novastreammobile.data.api.WatchOrderResolver
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.repository.AnimeRepository
import com.example.novastreammobile.data.repository.DownloadRepository
import com.example.novastreammobile.data.repository.WatchHistoryRepository
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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

    private val _recommendations = MutableStateFlow<List<JikanRecommendationItem>>(emptyList())
    val recommendations: StateFlow<List<JikanRecommendationItem>> = _recommendations.asStateFlow()

    private val _watchOrder = MutableStateFlow<WatchOrderResult?>(null)
    val watchOrder: StateFlow<WatchOrderResult?> = _watchOrder.asStateFlow()

    private val _watchOrderLoading = MutableStateFlow(false)
    val watchOrderLoading: StateFlow<Boolean> = _watchOrderLoading.asStateFlow()

    private var currentLoadedAnimeId: String? = null
    private var loadJob: Job? = null

    fun loadDetails(animeId: String, initialTitle: String) {
        if (currentLoadedAnimeId != animeId) {
            loadJob?.cancel()
            currentLoadedAnimeId = animeId
            _animeDetails.value = null
            _resolvedEpisodeCount.value = EpisodeCountResolver.getCachedCount(animeId)
            _recommendations.value = emptyList()
            _watchOrder.value = null
            _watchOrderLoading.value = false
            _isLoading.value = true
        } else if (loadJob?.isActive == true) {
            return
        }

        val id = animeId.toIntOrNull()
        loadJob = viewModelScope.launch(Dispatchers.IO) {
            // Run AniList & Jikan concurrently so slow Jikan timeouts never freeze the UI at 12 episodes!
            val aniListDeferred = async {
                try {
                    EpisodeCountResolver.fetchAniListAnimeDetails(id, initialTitle)
                } catch (_: Exception) {
                    null
                }
            }

            val jikanDeferred = async {
                if (id == null) return@async null
                try {
                    withTimeoutOrNull(4500L) {
                        val res = ApiClient.api.getAnimeDetails(id)
                        val matchesTitle = initialTitle.isBlank() ||
                            initialTitle.equals("Anime Details", ignoreCase = true) ||
                            EpisodeCountResolver.titlesMatch(
                                initialTitle,
                                null,
                                listOfNotNull(res.data.title_english, res.data.title)
                            )
                        if (matchesTitle) res.data else null
                    }
                } catch (_: Exception) {
                    null
                }
            }

            // Await AniList first (~150-300ms) and immediately update UI
            val aniListDetails = aniListDeferred.await()
            if (aniListDetails != null) {
                _animeDetails.value = aniListDetails
                val aniEps = aniListDetails.episodes
                if (aniEps != null && aniEps > 0) {
                    _resolvedEpisodeCount.value = aniEps
                    EpisodeCountResolver.cacheKnownCount(animeId, aniEps)
                }
            }

            // Await Jikan (capped at 4.5s) and refine if richer
            val jikanDetails = jikanDeferred.await()
            if (jikanDetails != null) {
                val merged = jikanDetails.copy(
                    episodes = jikanDetails.episodes ?: aniListDetails?.episodes,
                    nextAiringEpisode = aniListDetails?.nextAiringEpisode ?: jikanDetails.nextAiringEpisode,
                    nextAiringAtSec = aniListDetails?.nextAiringAtSec ?: jikanDetails.nextAiringAtSec
                )
                _animeDetails.value = merged
            }

            val finalTitle = (_animeDetails.value?.title_english?.takeIf { it.isNotBlank() }
                ?: _animeDetails.value?.title
                ?: initialTitle).ifBlank { initialTitle }
            val currentKnownEps = _animeDetails.value?.episodes ?: _resolvedEpisodeCount.value

            // Resolve accurate count if still missing or <= 24 (e.g., to verify ongoing/long-running series)
            if (_resolvedEpisodeCount.value == null || (_resolvedEpisodeCount.value ?: 0) <= 0) {
                try {
                    val count = EpisodeCountResolver.resolve(id, finalTitle, currentKnownEps)
                    if (count > 0) {
                        _resolvedEpisodeCount.value = count
                        EpisodeCountResolver.cacheKnownCount(animeId, count)
                    }
                } catch (_: Exception) {}
            }

            _isLoading.value = false

            // Fetch chronological Watch Order Roadmap concurrently
            if (id != null && _watchOrder.value == null) {
                launch(Dispatchers.IO) {
                    _watchOrderLoading.value = true
                    try {
                        _watchOrder.value = WatchOrderResolver.fetchWatchOrder(id)
                    } catch (_: Exception) {
                        _watchOrder.value = WatchOrderResult(emptyList(), 0, 0, 0)
                    } finally {
                        _watchOrderLoading.value = false
                    }
                }
            }

            // Fetch recommendations
            try {
                if (id != null && jikanDetails != null) {
                    val recsRes = withTimeoutOrNull(4000L) {
                        ApiClient.api.getAnimeRecommendations(id)
                    }
                    if (recsRes != null && recsRes.data.isNotEmpty()) {
                        _recommendations.value = recsRes.data.take(12)
                    } else {
                        loadFallbackRecommendations()
                    }
                } else {
                    loadFallbackRecommendations()
                }
            } catch (_: Exception) {
                loadFallbackRecommendations()
            }
        }
    }

    private suspend fun loadFallbackRecommendations() {
        try {
            val topRes = withTimeoutOrNull(4000L) { ApiClient.api.getTopAnime(limit = 12) } ?: return
            val mapped = topRes.data.map { anime ->
                JikanRecommendationItem(
                    entry = com.example.novastreammobile.data.api.JikanRecommendationEntry(
                        mal_id = anime.mal_id,
                        title = anime.title_english?.takeIf { it.isNotBlank() } ?: anime.title,
                        images = anime.images
                    )
                )
            }
            _recommendations.value = mapped
        } catch (_: Exception) {
            // Keep empty if network completely down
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
        val dur = 0f
        val prog = 0f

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

    fun markAllEpisodesWatched(
        animeId: String,
        displayTitle: String,
        displayPoster: String,
        totalEpisodes: Int
    ) {
        if (totalEpisodes <= 0) return
        val cappedCount = totalEpisodes.coerceAtMost(2000)
        val now = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO) {
            for (ep in 1..cappedCount) {
                watchHistoryRepository.updateProgress(
                    WatchHistoryEntity(
                        videoId = "$animeId-ep$ep",
                        animeId = animeId,
                        animeTitle = displayTitle,
                        episodeNumber = ep,
                        posterUrl = displayPoster,
                        progressTime = 0f,
                        duration = 0f,
                        isWatched = true,
                        updatedAt = now
                    )
                )
            }
            val existingAnime = animeRepository.getAnime(animeId)
            if (existingAnime != null) {
                animeRepository.upsertAnime(
                    existingAnime.copy(
                        watchedEpisodes = maxOf(existingAnime.watchedEpisodes, cappedCount),
                        totalEpisodes = maxOf(existingAnime.totalEpisodes, cappedCount),
                        status = "completed",
                        updatedAt = now
                    )
                )
            }
        }
    }
}
