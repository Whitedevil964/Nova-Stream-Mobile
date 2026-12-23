package com.example.novastreammobile.ui.hindi

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.hindi.HindiAnimeDetail
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HindiFilter(val label: String) {
    ALL("All"),
    SERIES("Series"),
    MOVIES("Movies"),
    MATURE("🔞 18+ / Mature")
}

sealed class HindiCatalogState {
    object Loading : HindiCatalogState()
    data class Success(val items: List<HindiAnimeItem>, val hasMore: Boolean = true) : HindiCatalogState()
    data class Error(val message: String) : HindiCatalogState()
}

data class HindiContinueItem(
    val animeId: String,
    val title: String,
    val episodeNumber: Int,
    val seasonNumber: Int,
    val posterUrl: String?,
    val progressRatio: Float,
    val cachedItem: HindiAnimeItem?
)

class HindiDubViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val animeRepository = ServiceLocator.animeRepository
    private val watchHistoryRepository = ServiceLocator.watchHistoryRepository

    private val _catalogState = MutableStateFlow<HindiCatalogState>(HindiCatalogState.Loading)
    val catalogState: StateFlow<HindiCatalogState> = _catalogState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<HindiAnimeItem>>(emptyList())
    val searchResults: StateFlow<List<HindiAnimeItem>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _isLoadingMore = MutableStateFlow(false)
    val isLoadingMore: StateFlow<Boolean> = _isLoadingMore.asStateFlow()

    private val _selectedFilter = MutableStateFlow(HindiFilter.ALL)
    val selectedFilter: StateFlow<HindiFilter> = _selectedFilter.asStateFlow()

    fun setFilter(filter: HindiFilter) {
        if (_selectedFilter.value == filter) return
        _selectedFilter.value = filter
        loadCatalog()
    }

    val continueWatchingItems: StateFlow<List<HindiContinueItem>> = combine(
        watchHistoryRepository.getAllHistory(),
        animeRepository.getAllAnime()
    ) { historyList, libraryList ->
        val libraryMap = libraryList.associateBy { it.id }
        historyList
            .filter { it.animeId.startsWith("hindi_") }
            .groupBy { it.animeId }
            .mapNotNull { (_, items) ->
                val latest = items.maxByOrNull { it.updatedAt } ?: return@mapNotNull null
                val libAnime = libraryMap[latest.animeId]
                val cachedItem = HindiAnimeRepository.decodeProviderMeta(libAnime?.provider)
                    ?: UserPreferences.getHindiItemMeta(appContext, latest.animeId)
                val dur = if (latest.duration > 30f) latest.duration else 1440f
                val ratio = if (latest.isWatched) 1f else (latest.progressTime / dur).coerceIn(0.03f, 0.96f)
                val seasonNum = Regex("""-s(\d+)-ep\d+$""").find(latest.videoId)
                    ?.groupValues?.get(1)?.toIntOrNull() ?: 1
                latest.updatedAt to HindiContinueItem(
                    animeId = latest.animeId,
                    title = latest.animeTitle.ifBlank { libAnime?.title ?: cachedItem?.title ?: "Hindi Anime" },
                    episodeNumber = latest.episodeNumber,
                    seasonNumber = seasonNum,
                    posterUrl = latest.posterUrl ?: libAnime?.poster ?: cachedItem?.posterUrl,
                    progressRatio = ratio,
                    cachedItem = cachedItem
                )
            }
            .sortedByDescending { it.first }
            .map { it.second }
            .take(12)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var currentPage = 1
    private var searchJob: Job? = null

    init {
        loadCatalog()
    }

    fun loadCatalog() {
        val activeFilter = _selectedFilter.value
        val matureOnly = activeFilter == HindiFilter.MATURE
        val showMature = UserPreferences.getShowMatureHindi(appContext)
        if (matureOnly && !showMature) {
            _catalogState.value = HindiCatalogState.Success(items = emptyList(), hasMore = false)
            return
        }
        viewModelScope.launch {
            _catalogState.value = HindiCatalogState.Loading
            currentPage = 1
            var gotAny = false
            try {
                HindiAnimeRepository.fetchHindiCatalogProgressive(page = 1, matureOnly = matureOnly).collect { partial ->
                    val safe = HindiAnimeRepository.filterMatureIfNeeded(partial, showMature)
                    val filtered = when (activeFilter) {
                        HindiFilter.SERIES -> safe.filter { !it.isMovie }
                        HindiFilter.MOVIES -> safe.filter { it.isMovie }
                        else -> safe
                    }
                    if (filtered.isNotEmpty()) {
                        gotAny = true
                        _catalogState.value = HindiCatalogState.Success(items = filtered, hasMore = true)
                    }
                }
                if (!gotAny) {
                    _catalogState.value = HindiCatalogState.Error("No Hindi dubbed titles returned. Check your connection and retry.")
                }
            } catch (e: Exception) {
                if (!gotAny) {
                    _catalogState.value = HindiCatalogState.Error(e.message ?: "Failed loading Hindi Dub catalog")
                }
            }
        }
    }

    fun loadMore() {
        val current = (_catalogState.value as? HindiCatalogState.Success) ?: return
        if (_isLoadingMore.value || !current.hasMore) return
        val activeFilter = _selectedFilter.value
        val matureOnly = activeFilter == HindiFilter.MATURE
        val showMature = UserPreferences.getShowMatureHindi(appContext)

        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                val nextPage = currentPage + 1
                val rawMore = HindiAnimeRepository.filterMatureIfNeeded(
                    HindiAnimeRepository.fetchHindiCatalog(page = nextPage, matureOnly = matureOnly),
                    showMature
                )
                val moreItems = when (activeFilter) {
                    HindiFilter.SERIES -> rawMore.filter { !it.isMovie }
                    HindiFilter.MOVIES -> rawMore.filter { it.isMovie }
                    else -> rawMore
                }
                if (moreItems.isNotEmpty()) {
                    currentPage = nextPage
                    val existingKeys = current.items.map { it.title.lowercase().replace(Regex("[^a-z0-9]"), "") }.toHashSet()
                    val filteredNew = moreItems.filter {
                        existingKeys.add(it.title.lowercase().replace(Regex("[^a-z0-9]"), ""))
                    }
                    _catalogState.value = HindiCatalogState.Success(
                        items = current.items + filteredNew,
                        hasMore = moreItems.size >= 5
                    )
                } else {
                    _catalogState.value = current.copy(hasMore = false)
                }
            } catch (_: Exception) {
            } finally {
                _isLoadingMore.value = false
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }

        val showMature = UserPreferences.getShowMatureHindi(appContext)
        val matureOnly = _selectedFilter.value == HindiFilter.MATURE
        searchJob = viewModelScope.launch {
            delay(300L)
            _isSearching.value = true
            _searchResults.value = emptyList()
            try {
                HindiAnimeRepository.searchHindiAnimeProgressive(trimmed).collect { partial ->
                    val safe = HindiAnimeRepository.filterMatureIfNeeded(partial, showMature)
                    val filtered = if (matureOnly) safe.filter { HindiAnimeRepository.isMatureHindiItem(it.title) } else safe
                    if (filtered.isNotEmpty()) {
                        _searchResults.value = filtered
                        // Deliver whichever site responded first immediately without holding the spinner
                        _isSearching.value = false
                    }
                }
            } catch (_: Exception) {
                if (_searchResults.value.isEmpty()) {
                    _searchResults.value = emptyList()
                }
            } finally {
                _isSearching.value = false
            }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchQuery.value = ""
        _searchResults.value = emptyList()
        _isSearching.value = false
    }

    fun removeFromContinueWatching(animeId: String) {
        viewModelScope.launch {
            watchHistoryRepository.deleteHistoryForAnime(animeId)
        }
    }
}

class HindiDetailViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val animeRepository = ServiceLocator.animeRepository
    private val downloadRepository = ServiceLocator.downloadRepository
    private val watchHistoryRepository = ServiceLocator.watchHistoryRepository

    private val _detail = MutableStateFlow<HindiAnimeDetail?>(null)
    val detail: StateFlow<HindiAnimeDetail?> = _detail.asStateFlow()

    private val _episodes = MutableStateFlow<List<HindiEpisode>>(emptyList())
    val episodes: StateFlow<List<HindiEpisode>> = _episodes.asStateFlow()

    private val _selectedSeasonIndex = MutableStateFlow(0)
    val selectedSeasonIndex: StateFlow<Int> = _selectedSeasonIndex.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isSeasonLoading = MutableStateFlow(false)
    val isSeasonLoading: StateFlow<Boolean> = _isSeasonLoading.asStateFlow()

    private var loadedItemId: String? = null
    private var loadJob: Job? = null

    fun observeLibraryEntry(hindiId: String): Flow<AnimeEntity?> =
        animeRepository.getAnimeFlow(hindiId)

    fun observeDownloads(hindiId: String): Flow<List<DownloadEntity>> =
        downloadRepository.getDownloadsForAnime(hindiId)

    val allHistory: Flow<List<WatchHistoryEntity>> = watchHistoryRepository.getAllHistory()

    fun toggleWatchlist(
        item: HindiAnimeItem,
        genres: List<String>,
        totalEpisodes: Int,
        currentlyBookmarked: Boolean
    ) {
        val hindiId = HindiAnimeRepository.toLibraryId(item)
        viewModelScope.launch(Dispatchers.IO) {
            if (currentlyBookmarked) {
                animeRepository.deleteAnime(hindiId)
            } else {
                val now = System.currentTimeMillis()
                animeRepository.upsertAnime(
                    AnimeEntity(
                        id = hindiId,
                        title = item.title,
                        provider = HindiAnimeRepository.encodeProviderMeta(item),
                        poster = item.posterUrl,
                        status = "plan_to_watch",
                        totalEpisodes = totalEpisodes.coerceAtLeast(1),
                        watchedEpisodes = 0,
                        genres = genres.joinToString(", "),
                        addedAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    fun load(item: HindiAnimeItem) {
        UserPreferences.saveHindiItemMeta(appContext, item)
        if (loadedItemId == item.id && _detail.value != null) return
        loadJob?.cancel()
        loadedItemId = item.id
        _detail.value = null
        _episodes.value = emptyList()
        _selectedSeasonIndex.value = 0
        _isLoading.value = true

        loadJob = viewModelScope.launch {
            try {
                val res = HindiAnimeRepository.fetchDetail(item)
                UserPreferences.saveHindiItemMeta(appContext, res.item)
                _detail.value = res
                _episodes.value = res.episodes
            } catch (_: Exception) {
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun selectSeason(index: Int) {
        val currentDetail = _detail.value ?: return
        val season = currentDetail.seasons.getOrNull(index) ?: return
        if (_selectedSeasonIndex.value == index && _episodes.value.isNotEmpty()) return

        _selectedSeasonIndex.value = index
        viewModelScope.launch {
            _isSeasonLoading.value = true
            try {
                val eps = HindiAnimeRepository.fetchSeasonEpisodes(
                    seriesPageUrl = currentDetail.item.pageUrl,
                    postId = season.postId,
                    seasonNumber = season.seasonNumber
                )
                _episodes.value = eps
            } catch (_: Exception) {
                _episodes.value = emptyList()
            } finally {
                _isSeasonLoading.value = false
            }
        }
    }
}
