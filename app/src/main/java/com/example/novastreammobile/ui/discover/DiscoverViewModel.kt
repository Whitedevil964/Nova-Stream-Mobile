package com.example.novastreammobile.ui.discover

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.api.ApiClient
import com.example.novastreammobile.data.api.AnimeSearchResult
import com.example.novastreammobile.data.api.DiscoverResponse
import com.example.novastreammobile.data.api.EpisodeCountResolver
import com.example.novastreammobile.data.api.toAnimeSearchResult
import com.example.novastreammobile.data.local.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class DiscoverUiState {
    object Loading : DiscoverUiState()
    data class Success(val data: DiscoverResponse) : DiscoverUiState()
    data class Error(val message: String) : DiscoverUiState()
}

enum class AnimeSortOption(val label: String) {
    POPULARITY("Popular"),
    SCORE("Top Rated"),
    TITLE("Title A-Z")
}

class DiscoverViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext

    private val _uiState = MutableStateFlow<DiscoverUiState>(DiscoverUiState.Loading)
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedGenre = MutableStateFlow("All")
    val selectedGenre: StateFlow<String> = _selectedGenre.asStateFlow()

    private val _selectedStatus = MutableStateFlow("All")
    val selectedStatus: StateFlow<String> = _selectedStatus.asStateFlow()

    private val _selectedSort = MutableStateFlow(AnimeSortOption.POPULARITY)
    val selectedSort: StateFlow<AnimeSortOption> = _selectedSort.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _searchResults = MutableStateFlow<List<AnimeSearchResult>>(emptyList())
    val searchResults: StateFlow<List<AnimeSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var searchJob: Job? = null

    private val fallbackHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    companion object {
        val GENRES = listOf("All", "Action", "Romance", "Fantasy", "Sci-Fi", "Shounen", "Comedy", "Drama", "Mystery", "Supernatural", "Adventure")
        val STATUSES = listOf("All", "Airing", "Completed", "Upcoming")

        val GENRE_MAP = mapOf(
            "Action" to 1,
            "Adventure" to 2,
            "Comedy" to 4,
            "Drama" to 8,
            "Fantasy" to 10,
            "Mystery" to 7,
            "Romance" to 22,
            "Sci-Fi" to 24,
            "Shounen" to 27,
            "Supernatural" to 37
        )
    }

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val searches = UserPreferences.getRecentSearches(context)
            _recentSearches.value = searches

            val cachedJson = UserPreferences.getCachedDiscoverJson(context)
            if (!cachedJson.isNullOrBlank()) {
                val cachedData = parseDiscoverJson(cachedJson)
                if (cachedData != null && cachedData.trending.isNotEmpty()) {
                    primeEpisodeCache(cachedData.trending)
                    primeEpisodeCache(cachedData.popular)
                    _uiState.value = DiscoverUiState.Success(cachedData)
                }
            }
        }
        loadDiscover()
    }

    fun retry() {
        loadDiscover()
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        triggerSearchDebounced()
    }

    fun selectRecentSearch(query: String) {
        _searchQuery.value = query
        triggerSearchImmediate()
    }

    fun removeRecentSearch(query: String) {
        UserPreferences.removeRecentSearch(context, query)
        _recentSearches.value = UserPreferences.getRecentSearches(context)
    }

    fun clearRecentSearches() {
        UserPreferences.clearRecentSearches(context)
        _recentSearches.value = emptyList()
    }

    fun commitSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            UserPreferences.addRecentSearch(context, trimmed)
            _recentSearches.value = UserPreferences.getRecentSearches(context)
        }
    }

    fun setGenre(genre: String) {
        if (_selectedGenre.value == genre) return
        _selectedGenre.value = genre
        triggerSearchImmediate()
    }

    fun setStatus(status: String) {
        if (_selectedStatus.value == status) return
        _selectedStatus.value = status
        triggerSearchImmediate()
    }

    fun setSort(sort: AnimeSortOption) {
        if (_selectedSort.value == sort) return
        _selectedSort.value = sort
        if (_searchResults.value.isNotEmpty()) {
            _searchResults.value = applySort(_searchResults.value, sort)
        } else {
            triggerSearchImmediate()
        }
    }

    fun clearFilters() {
        _selectedGenre.value = "All"
        _selectedStatus.value = "All"
        _selectedSort.value = AnimeSortOption.POPULARITY
        if (_searchQuery.value.trim().isEmpty()) {
            clearSearch()
        } else {
            triggerSearchImmediate()
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _searchQuery.value = ""
        _selectedGenre.value = "All"
        _selectedStatus.value = "All"
        _selectedSort.value = AnimeSortOption.POPULARITY
        _searchResults.value = emptyList()
        _isSearching.value = false
    }

    private fun triggerSearchDebounced() {
        searchJob?.cancel()
        val query = _searchQuery.value.trim()
        val genre = _selectedGenre.value
        val status = _selectedStatus.value

        if (query.isEmpty() && genre == "All" && status == "All") {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }

        searchJob = viewModelScope.launch {
            delay(350)
            executeSearch()
        }
    }

    private fun triggerSearchImmediate() {
        searchJob?.cancel()
        val query = _searchQuery.value.trim()
        val genre = _selectedGenre.value
        val status = _selectedStatus.value

        if (query.isEmpty() && genre == "All" && status == "All") {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }

        searchJob = viewModelScope.launch {
            executeSearch()
        }
    }

    private suspend fun executeSearch() {
        val query = _searchQuery.value.trim()
        val genre = _selectedGenre.value
        val status = _selectedStatus.value
        val sort = _selectedSort.value

        _isSearching.value = true
        try {
            // 1. Try Jikan search with query and filters
            val genreId = GENRE_MAP[genre]?.toString()
            val jikanStatus = when (status) {
                "Airing" -> "airing"
                "Completed" -> "complete"
                "Upcoming" -> "upcoming"
                else -> null
            }
            val (orderBy, sortDir) = when (sort) {
                AnimeSortOption.SCORE -> "score" to "desc"
                AnimeSortOption.TITLE -> "title" to "asc"
                AnimeSortOption.POPULARITY -> "popularity" to "asc"
            }

            val jikanResults = try {
                val response = ApiClient.api.searchAnime(
                    query = query.ifEmpty { null },
                    genres = genreId,
                    orderBy = orderBy,
                    sort = sortDir,
                    status = jikanStatus,
                    limit = 24
                )
                response.data.map { it.toAnimeSearchResult() }
            } catch (e: Exception) {
                emptyList()
            }

            val results = if (jikanResults.isNotEmpty()) {
                jikanResults
            } else {
                // 2. Fallback to AniList GraphQL
                searchAniList(query, genre, status, sort)
            }

            val finalSorted = applySort(results, sort)
            primeEpisodeCache(finalSorted)
            _searchResults.value = finalSorted

            // Save successful query to recent searches (minimum 3 chars and cleaned by prefix filter)
            if (query.length >= 3 && finalSorted.isNotEmpty()) {
                UserPreferences.addRecentSearch(context, query)
                _recentSearches.value = UserPreferences.getRecentSearches(context)
            }
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) {
                _searchResults.value = emptyList()
            }
        } finally {
            _isSearching.value = false
        }
    }

    private fun applySort(list: List<AnimeSearchResult>, sort: AnimeSortOption): List<AnimeSearchResult> {
        return when (sort) {
            AnimeSortOption.SCORE -> list.sortedByDescending { it.score ?: 0.0 }
            AnimeSortOption.TITLE -> list.sortedBy { it.title.lowercase() }
            AnimeSortOption.POPULARITY -> list
        }
    }

    private suspend fun searchAniList(
        query: String,
        genre: String,
        status: String,
        sort: AnimeSortOption
    ): List<AnimeSearchResult> = withContext(Dispatchers.IO) {
        try {
            val aniSort = when (sort) {
                AnimeSortOption.SCORE -> "SCORE_DESC"
                AnimeSortOption.TITLE -> "TITLE_ENGLISH_DESC"
                AnimeSortOption.POPULARITY -> "POPULARITY_DESC"
            }
            val aniStatus = when (status) {
                "Airing" -> "RELEASING"
                "Completed" -> "FINISHED"
                "Upcoming" -> "NOT_YET_RELEASED"
                else -> null
            }
            val aniGenre = if (genre != "All") genre else null

            val variables = JSONObject().apply {
                if (query.isNotEmpty()) put("q", query)
                if (aniGenre != null) put("genre", aniGenre)
                if (aniStatus != null) put("status", aniStatus)
                put("sort", aniSort)
            }

            val graphql = JSONObject().apply {
                put("query", """
                    query (${'$'}q: String, ${'$'}genre: String, ${'$'}status: MediaStatus, ${'$'}sort: [MediaSort]) {
                      Page(page: 1, perPage: 24) {
                        media(search: ${'$'}q, genre: ${'$'}genre, status: ${'$'}status, sort: ${'$'}sort, type: ANIME, isAdult: false) {
                          id
                          idMal
                          title { english romaji userPreferred native }
                          coverImage { large extraLarge }
                          averageScore
                          status
                          episodes
                          nextAiringEpisode { episode }
                          genres
                        }
                      }
                    }
                """.trimIndent())
                put("variables", variables)
            }

            val request = Request.Builder()
                .url("https://graphql.anilist.co")
                .post(graphql.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "NovaStream/1.0")
                .build()

            fallbackHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList()
                val body = response.body?.string() ?: return@withContext emptyList()
                val json = JSONObject(body)
                val mediaList = json.optJSONObject("data")?.optJSONObject("Page")?.optJSONArray("media") 
                    ?: return@withContext emptyList()
                
                val results = mutableListOf<AnimeSearchResult>()
                for (i in 0 until mediaList.length()) {
                    val item = mediaList.getJSONObject(i)
                    val malId = item.optInt("idMal", -1).takeIf { it > 0 }?.toString()
                    val id = malId ?: item.optString("id")
                    val titleObj = item.optJSONObject("title")
                    val englishTitle = titleObj?.optCleanString("english")
                    val romajiTitle = titleObj?.optCleanString("romaji")
                    val userPreferredTitle = titleObj?.optCleanString("userPreferred")
                    val nativeTitle = titleObj?.optCleanString("native")
                    val title = englishTitle ?: romajiTitle ?: userPreferredTitle ?: nativeTitle ?: "Unknown Anime"
                    
                    val cover = item.optJSONObject("coverImage")?.optCleanString("large")
                        ?: item.optJSONObject("coverImage")?.optCleanString("extraLarge")
                        ?: ""

                    val avgScore = item.optDouble("averageScore", 0.0).takeIf { it > 0.0 }?.let { it / 10.0 }
                    val itemStatus = item.optString("status", "")
                    val epCount = item.optInt("episodes", -1).takeIf { it > 0 }
                        ?: item.optJSONObject("nextAiringEpisode")?.optInt("episode", -1)?.takeIf { it > 1 }?.let { it - 1 }
                    val genresArr = item.optJSONArray("genres") ?: JSONArray()
                    val genreList = mutableListOf<String>()
                    for (g in 0 until genresArr.length()) {
                        genreList.add(genresArr.getString(g))
                    }

                    results.add(
                        AnimeSearchResult(
                            id = id,
                            title = title,
                            image = cover,
                            provider = "anilist",
                            score = avgScore,
                            status = itemStatus,
                            genres = genreList,
                            episodes = epCount
                        )
                    )
                }
                results
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun loadDiscover() {
        viewModelScope.launch {
            if (_uiState.value !is DiscoverUiState.Success) {
                _uiState.value = DiscoverUiState.Loading
            }

            var fetchedData: DiscoverResponse? = null

            // 1. Attempt Jikan API with fast timeout so AniList takes over rapidly if Jikan stalls
            try {
                val trendingResponse = withTimeoutOrNull(4500L) {
                    ApiClient.api.getTopAnime(filter = "airing", limit = 10)
                }

                if (trendingResponse != null) {
                    val popularResponse = try {
                        withTimeoutOrNull(4500L) {
                            ApiClient.api.getTopAnime(filter = "bypopularity", limit = 24)
                        } ?: trendingResponse
                    } catch (e: Exception) {
                        trendingResponse
                    }

                    val trendingList = trendingResponse.data.map { it.toAnimeSearchResult() }
                    val popularList = popularResponse.data.map { it.toAnimeSearchResult() }

                    if (trendingList.isNotEmpty() || popularList.isNotEmpty()) {
                        fetchedData = DiscoverResponse(
                            trending = trendingList,
                            popular = popularList,
                            recent = emptyList()
                        )
                    }
                }
            } catch (_: Exception) {
                // Jikan failed, will try AniList fallback
            }

            // 2. Fallback to AniList GraphQL if Jikan was rate-limited or timed out
            if (fetchedData == null) {
                fetchedData = fetchAniListDiscover()
            }

            if (fetchedData != null && (fetchedData.trending.isNotEmpty() || fetchedData.popular.isNotEmpty())) {
                primeEpisodeCache(fetchedData.trending)
                primeEpisodeCache(fetchedData.popular)
                _uiState.value = DiscoverUiState.Success(fetchedData)
                // Cache for offline resilience
                try {
                    UserPreferences.setCachedDiscoverJson(context, fetchedData.toJson())
                } catch (_: Exception) {}
                return@launch
            }

            // 3. Fallback to cached content if still in loading
            if (_uiState.value !is DiscoverUiState.Success) {
                val cachedJson = UserPreferences.getCachedDiscoverJson(context)
                if (!cachedJson.isNullOrBlank()) {
                    val cachedData = parseDiscoverJson(cachedJson)
                    if (cachedData != null && cachedData.trending.isNotEmpty()) {
                        _uiState.value = DiscoverUiState.Success(cachedData)
                        return@launch
                    }
                }

                // 4. Fallback to local database saved library anime
                try {
                    val localList = withContext(Dispatchers.IO) {
                        com.example.novastreammobile.di.ServiceLocator.animeRepository.getAllAnime().firstOrNull() ?: emptyList()
                    }
                    if (localList.isNotEmpty()) {
                        val mapped = localList.map {
                            AnimeSearchResult(
                                id = it.id,
                                title = it.title,
                                image = it.poster ?: "",
                                provider = it.provider ?: "jikan"
                            )
                        }
                        _uiState.value = DiscoverUiState.Success(
                            DiscoverResponse(
                                trending = mapped.take(10),
                                popular = mapped,
                                recent = emptyList()
                            )
                        )
                        return@launch
                    }
                } catch (_: Exception) {}

                _uiState.value = DiscoverUiState.Error("Unable to connect. Please check your internet connection.")
            }
        }
    }

    private suspend fun fetchAniListDiscover(): DiscoverResponse? = withContext(Dispatchers.IO) {
        try {
            val graphql = JSONObject().apply {
                put("query", """
                    query {
                      trending: Page(page: 1, perPage: 12) {
                        media(sort: TRENDING_DESC, type: ANIME, isAdult: false) {
                          id
                          idMal
                          title { english romaji userPreferred native }
                          coverImage { large extraLarge }
                          averageScore
                          status
                          episodes
                          nextAiringEpisode { episode }
                          genres
                        }
                      }
                      popular: Page(page: 1, perPage: 24) {
                        media(sort: POPULARITY_DESC, type: ANIME, isAdult: false) {
                          id
                          idMal
                          title { english romaji userPreferred native }
                          coverImage { large extraLarge }
                          averageScore
                          status
                          episodes
                          nextAiringEpisode { episode }
                          genres
                        }
                      }
                    }
                """.trimIndent())
            }

            val request = Request.Builder()
                .url("https://graphql.anilist.co")
                .post(graphql.toString().toRequestBody("application/json".toMediaType()))
                .header("User-Agent", "NovaStream/1.0")
                .build()

            fallbackHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val json = JSONObject(body)
                val dataObj = json.optJSONObject("data") ?: return@withContext null
                
                val trendingMedia = dataObj.optJSONObject("trending")?.optJSONArray("media") ?: JSONArray()
                val popularMedia = dataObj.optJSONObject("popular")?.optJSONArray("media") ?: JSONArray()

                fun parseMediaList(arr: JSONArray): List<AnimeSearchResult> {
                    val list = mutableListOf<AnimeSearchResult>()
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val malId = item.optInt("idMal", -1).takeIf { it > 0 }?.toString()
                        val id = malId ?: item.optString("id")
                        val titleObj = item.optJSONObject("title")
                        val title = titleObj?.optCleanString("english")
                            ?: titleObj?.optCleanString("romaji")
                            ?: titleObj?.optCleanString("userPreferred")
                            ?: titleObj?.optCleanString("native")
                            ?: "Unknown Anime"
                        val cover = item.optJSONObject("coverImage")?.optCleanString("large")
                            ?: item.optJSONObject("coverImage")?.optCleanString("extraLarge")
                            ?: ""
                        val avgScore = item.optDouble("averageScore", 0.0).takeIf { it > 0.0 }?.let { it / 10.0 }
                        val itemStatus = item.optString("status", "")
                        val epCount = item.optInt("episodes", -1).takeIf { it > 0 }
                            ?: item.optJSONObject("nextAiringEpisode")?.optInt("episode", -1)?.takeIf { it > 1 }?.let { it - 1 }
                        val genresArr = item.optJSONArray("genres") ?: JSONArray()
                        val genreList = mutableListOf<String>()
                        for (g in 0 until genresArr.length()) {
                            genreList.add(genresArr.getString(g))
                        }

                        list.add(
                            AnimeSearchResult(
                                id = id,
                                title = title,
                                image = cover,
                                provider = "anilist",
                                score = avgScore,
                                status = itemStatus,
                                genres = genreList,
                                episodes = epCount
                            )
                        )
                    }
                    return list
                }

                val trendingList = parseMediaList(trendingMedia)
                val popularList = parseMediaList(popularMedia)

                if (trendingList.isNotEmpty() || popularList.isNotEmpty()) {
                    DiscoverResponse(trending = trendingList, popular = popularList, recent = emptyList())
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun DiscoverResponse.toJson(): String {
        val obj = JSONObject()
        val tArr = JSONArray()
        trending.forEach {
            tArr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("image", it.image)
                put("provider", it.provider)
                it.score?.let { s -> put("score", s) }
                it.status?.let { st -> put("status", st) }
                it.episodes?.let { ep -> put("episodes", ep) }
            })
        }
        val pArr = JSONArray()
        popular.forEach {
            pArr.put(JSONObject().apply {
                put("id", it.id)
                put("title", it.title)
                put("image", it.image)
                put("provider", it.provider)
                it.score?.let { s -> put("score", s) }
                it.status?.let { st -> put("status", st) }
                it.episodes?.let { ep -> put("episodes", ep) }
            })
        }
        obj.put("trending", tArr)
        obj.put("popular", pArr)
        return obj.toString()
    }

    private fun parseDiscoverJson(jsonStr: String): DiscoverResponse? {
        return try {
            val obj = JSONObject(jsonStr)
            val tArr = obj.optJSONArray("trending") ?: JSONArray()
            val pArr = obj.optJSONArray("popular") ?: JSONArray()
            val tList = mutableListOf<AnimeSearchResult>()
            for (i in 0 until tArr.length()) {
                val item = tArr.getJSONObject(i)
                tList.add(AnimeSearchResult(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    image = item.optString("image"),
                    provider = item.optString("provider", "jikan"),
                    score = if (item.has("score")) item.optDouble("score") else null,
                    status = item.optCleanString("status"),
                    episodes = if (item.has("episodes")) item.optInt("episodes").takeIf { it > 0 } else null
                ))
            }
            val pList = mutableListOf<AnimeSearchResult>()
            for (i in 0 until pArr.length()) {
                val item = pArr.getJSONObject(i)
                pList.add(AnimeSearchResult(
                    id = item.optString("id"),
                    title = item.optString("title"),
                    image = item.optString("image"),
                    provider = item.optString("provider", "jikan"),
                    score = if (item.has("score")) item.optDouble("score") else null,
                    status = item.optCleanString("status"),
                    episodes = if (item.has("episodes")) item.optInt("episodes").takeIf { it > 0 } else null
                ))
            }
            DiscoverResponse(trending = tList, popular = pList, recent = emptyList())
        } catch (_: Exception) {
            null
        }
    }

    private fun primeEpisodeCache(items: List<AnimeSearchResult>) {
        items.forEach { EpisodeCountResolver.cacheKnownCount(it.id, it.episodes) }
    }

    private fun JSONObject.optCleanString(key: String): String? {
        if (isNull(key)) return null
        val v = optString(key).trim()
        return if (v.isEmpty() || v.equals("null", ignoreCase = true)) null else v
    }
}
