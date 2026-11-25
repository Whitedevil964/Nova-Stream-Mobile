package com.example.novastreammobile.ui.hindi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.hindi.HindiAnimeDetail
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.hindi.HindiEpisode
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class HindiCatalogState {
    object Loading : HindiCatalogState()
    data class Success(val items: List<HindiAnimeItem>, val hasMore: Boolean = true) : HindiCatalogState()
    data class Error(val message: String) : HindiCatalogState()
}

class HindiDubViewModel : ViewModel() {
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

    private var currentPage = 1
    private var searchJob: Job? = null

    init {
        loadCatalog()
    }

    fun loadCatalog() {
        viewModelScope.launch {
            _catalogState.value = HindiCatalogState.Loading
            currentPage = 1
            try {
                val items = HindiAnimeRepository.fetchHindiCatalog(page = 1)
                if (items.isNotEmpty()) {
                    _catalogState.value = HindiCatalogState.Success(items = items, hasMore = true)
                } else {
                    _catalogState.value = HindiCatalogState.Error("No Hindi dubbed titles returned. Check your connection and retry.")
                }
            } catch (e: Exception) {
                _catalogState.value = HindiCatalogState.Error(e.message ?: "Failed loading Hindi Dub catalog")
            }
        }
    }

    fun loadMore() {
        val current = (_catalogState.value as? HindiCatalogState.Success) ?: return
        if (_isLoadingMore.value || !current.hasMore) return

        viewModelScope.launch {
            _isLoadingMore.value = true
            try {
                val nextPage = currentPage + 1
                val moreItems = HindiAnimeRepository.fetchHindiCatalog(page = nextPage)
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

        searchJob = viewModelScope.launch {
            delay(350L)
            _isSearching.value = true
            try {
                _searchResults.value = HindiAnimeRepository.searchHindiAnime(trimmed)
            } catch (_: Exception) {
                _searchResults.value = emptyList()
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
}

class HindiDetailViewModel : ViewModel() {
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

    fun load(item: HindiAnimeItem) {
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
