package com.example.novastreammobile.ui.discover

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.novastreammobile.ui.components.bounceClick
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.novastreammobile.R
import com.example.novastreammobile.data.api.AnimeSearchResult
import com.example.novastreammobile.data.api.DiscoverResponse
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.ui.components.DiscoverSkeletonFeed
import com.example.novastreammobile.ui.components.SearchSkeletonGrid
import kotlin.math.absoluteValue

data class ContinueWatchingItem(
    val animeId: String,
    val animeTitle: String,
    val episodeNumber: Int,
    val posterUrl: String?,
    val progressRatio: Float,
    val progressTimeSec: Float,
    val durationSec: Float,
    val isUpNext: Boolean = false
)

private fun buildContinueWatchingList(
    historyList: List<WatchHistoryEntity>,
    animeList: List<AnimeEntity>
): List<ContinueWatchingItem> {
    if (historyList.isEmpty()) return emptyList()

    val animeMap = animeList.associateBy { it.id }
    val grouped = historyList.groupBy { item ->
        item.animeId.ifBlank { item.videoId.substringBefore("-ep") }
    }

    val results = mutableListOf<Pair<Long, ContinueWatchingItem>>()

    for ((animeId, items) in grouped) {
        if (items.isEmpty()) continue
        val latest = items.maxByOrNull { it.updatedAt } ?: continue
        val matchingAnime = animeMap[animeId]

        val title = latest.animeTitle.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: matchingAnime?.title?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: "Anime"

        val poster = latest.posterUrl ?: matchingAnime?.poster
        val totalEp = matchingAnime?.totalEpisodes ?: 0

        if (!latest.isWatched && latest.progressTime > 15f) {
            val dur = if (latest.duration > 30f) latest.duration else 1440f
            val ratio = (latest.progressTime / dur).coerceIn(0.02f, 0.95f)
            results.add(
                latest.updatedAt to ContinueWatchingItem(
                    animeId = animeId,
                    animeTitle = title,
                    episodeNumber = latest.episodeNumber,
                    posterUrl = poster,
                    progressRatio = ratio,
                    progressTimeSec = latest.progressTime,
                    durationSec = dur,
                    isUpNext = false
                )
            )
        } else if (latest.isWatched) {
            val nextEp = latest.episodeNumber + 1
            val isFinished = totalEp in 1..latest.episodeNumber
            if (!isFinished) {
                val nextHistory = items.find { it.episodeNumber == nextEp }
                if (nextHistory != null && !nextHistory.isWatched && nextHistory.progressTime > 15f) {
                    val dur = if (nextHistory.duration > 30f) nextHistory.duration else 1440f
                    val ratio = (nextHistory.progressTime / dur).coerceIn(0.02f, 0.95f)
                    results.add(
                        nextHistory.updatedAt to ContinueWatchingItem(
                            animeId = animeId,
                            animeTitle = title,
                            episodeNumber = nextEp,
                            posterUrl = poster,
                            progressRatio = ratio,
                            progressTimeSec = nextHistory.progressTime,
                            durationSec = dur,
                            isUpNext = false
                        )
                    )
                } else if (nextHistory == null || !nextHistory.isWatched) {
                    results.add(
                        latest.updatedAt to ContinueWatchingItem(
                            animeId = animeId,
                            animeTitle = title,
                            episodeNumber = nextEp,
                            posterUrl = poster,
                            progressRatio = 0f,
                            progressTimeSec = 0f,
                            durationSec = 1440f,
                            isUpNext = true
                        )
                    )
                }
            }
        }
    }

    return results.sortedByDescending { it.first }.map { it.second }.take(10)
}

@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel = viewModel(),
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onResumeEpisode: ((animeId: String, title: String, episodeNumber: Int, posterUrl: String?, seekMs: Long) -> Unit)? = null
) {
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()
    val selectedSort by viewModel.selectedSort.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    val historyList by com.example.novastreammobile.di.ServiceLocator.watchHistoryRepository.getAllHistory().collectAsState(initial = emptyList())
    val animeList by com.example.novastreammobile.di.ServiceLocator.animeRepository.getAllAnime().collectAsState(initial = emptyList())

    val continueWatchingList = remember(historyList, animeList) {
        buildContinueWatchingList(historyList, animeList)
    }

    val focusManager = LocalFocusManager.current

    val isSearchOrFilterActive = searchQuery.trim().isNotEmpty() || selectedGenre != "All" || selectedStatus != "All"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Top Header with Logo, Title & HD Badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_novastream_logo),
                contentDescription = "NovaStream Logo",
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "NovaStream",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(CinemaAccent.copy(alpha = 0.2f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "HD",
                    color = CinemaAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Modern Dark Cinema Search Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            TextField(
                value = searchQuery,
                onValueChange = { viewModel.onSearchQueryChanged(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xDD12131D))
                    .border(1.dp, if (searchQuery.isNotEmpty()) CinemaAccent.copy(alpha = 0.6f) else CinemaBorder, RoundedCornerShape(16.dp)),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        viewModel.commitSearchQuery(searchQuery)
                        focusManager.clearFocus()
                    }
                ),
                placeholder = {
                    Text(
                        text = "Search anime by name...",
                        color = Color.White.copy(alpha = 0.45f),
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search Icon",
                        tint = if (searchQuery.isNotEmpty()) CinemaAccent else Color.White.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearSearch() }) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Clear",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = CinemaAccent
                )
            )
        }

        // 1. Genre Filter Chips Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
        ) {
            items(DiscoverViewModel.GENRES) { genre ->
                val isSelected = selectedGenre == genre
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isSelected) CinemaAccent else Color(0xFF161824)
                        )
                        .border(
                            1.dp,
                            if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(20.dp)
                        )
                        .bounceClick { viewModel.setGenre(genre) }
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = genre,
                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // 2. Filter & Sort Secondary Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Sort Pill with Instant Tap-to-Cycle UX
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selectedSort != AnimeSortOption.POPULARITY) CinemaAccent.copy(alpha = 0.15f) else Color(0xFF141522))
                    .border(0.8.dp, if (selectedSort != AnimeSortOption.POPULARITY) CinemaAccent else CinemaBorder, RoundedCornerShape(8.dp))
                    .bounceClick {
                        val nextOption = when (selectedSort) {
                            AnimeSortOption.POPULARITY -> AnimeSortOption.SCORE
                            AnimeSortOption.SCORE -> AnimeSortOption.TITLE
                            AnimeSortOption.TITLE -> AnimeSortOption.POPULARITY
                        }
                        viewModel.setSort(nextOption)
                    }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = "Sort",
                    tint = if (selectedSort != AnimeSortOption.POPULARITY) CinemaAccent else CinemaAccent.copy(alpha = 0.7f),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = selectedSort.label,
                    color = if (selectedSort != AnimeSortOption.POPULARITY) CinemaAccent else Color.White.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Status Filter Chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscoverViewModel.STATUSES.take(3).forEach { status ->
                    val isSelected = selectedStatus == status
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) CinemaAccent.copy(alpha = 0.25f) else Color.Transparent)
                            .border(0.8.dp, if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
                            .bounceClick { viewModel.setStatus(status) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = status,
                            color = if (isSelected) CinemaAccent else Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }

                if (selectedGenre != "All" || selectedStatus != "All" || selectedSort != AnimeSortOption.POPULARITY) {
                    IconButton(
                        onClick = { viewModel.clearFilters() },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset Filters",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // 3. Recent Searches Row (shown when on default discover and searches exist)
        AnimatedVisibility(
            visible = !isSearchOrFilterActive && recentSearches.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(CinemaAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = CinemaAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "RECENT SEARCHES",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                    Text(
                        text = "Clear All",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CinemaAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { viewModel.clearRecentSearches() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 2.dp)
                ) {
                    items(recentSearches, key = { it }) { term ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xFF161826),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                            modifier = Modifier.bounceClick { viewModel.selectRecentSearch(term) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = CinemaAccent.copy(alpha = 0.75f),
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = term,
                                    fontSize = 12.sp,
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                        .clickable { viewModel.removeRecentSearch(term) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove",
                                        tint = Color.White.copy(alpha = 0.5f),
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Content Area: Search/Filter Mode vs Default Feed Mode
        Box(modifier = Modifier.fillMaxSize()) {
            if (isSearchOrFilterActive) {
                // Search Results / Filter Explore View
                when {
                    isSearching -> {
                        SearchSkeletonGrid()
                    }

                    searchResults.isNotEmpty() -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            val headerTitle = when {
                                searchQuery.isNotBlank() && selectedGenre != "All" -> "Results for \"$searchQuery\" in $selectedGenre"
                                searchQuery.isNotBlank() -> "Found ${searchResults.size} results for \"$searchQuery\""
                                selectedGenre != "All" -> "$selectedGenre Anime (${searchResults.size})"
                                else -> "Filtered Results (${searchResults.size})"
                            }
                            Text(
                                text = headerTitle,
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(searchResults) { item ->
                                    val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
                                    AnimeGridItem(
                                        item = item.copy(title = safeTitle),
                                        onClick = {
                                            if (searchQuery.isNotBlank()) {
                                                viewModel.commitSearchQuery(searchQuery)
                                            }
                                            onAnimeClick(item.id, safeTitle, item.image)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // Empty Search / Filter Result
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.3f),
                                    modifier = Modifier.size(54.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "No anime found",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Try adjusting your search query or filters",
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.clearFilters() },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Reset Filters", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            } else {
                // Default Discover Mode
                when (val state = uiState) {
                    is DiscoverUiState.Loading -> {
                        DiscoverSkeletonFeed()
                    }
                    is DiscoverUiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(Color(0x22EF4444)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WifiOff,
                                        contentDescription = null,
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(
                                    text = "Unable to connect",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = state.message,
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 18.sp
                                )
                                Spacer(modifier = Modifier.height(20.dp))
                                Button(
                                    onClick = { viewModel.retry() },
                                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = "Retry Connection",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                    is DiscoverUiState.Success -> {
                        DiscoverContent(
                            data = state.data,
                            continueWatchingList = continueWatchingList,
                            onAnimeClick = onAnimeClick,
                            onResumeEpisode = onResumeEpisode
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiscoverContent(
    data: DiscoverResponse,
    continueWatchingList: List<ContinueWatchingItem>,
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onResumeEpisode: ((animeId: String, title: String, episodeNumber: Int, posterUrl: String?, seekMs: Long) -> Unit)?
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Trending Now Hero Carousel
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Text(
                    text = "Trending Now",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.padding(bottom = 12.dp, top = 4.dp)
                )

                val pagerState = rememberPagerState(pageCount = { data.trending.size })
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp)
                ) { page ->
                    val item = data.trending[page]
                    val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                    
                    HeroCard(
                        item = item,
                        pageOffset = pageOffset,
                        onClick = { onAnimeClick(item.id, item.title, item.image) }
                    )
                }
            }
        }

        // 2. Continue Watching Tray (appears if user has watched or in-progress episodes)
        if (continueWatchingList.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ContinueWatchingSection(
                    items = continueWatchingList,
                    onResume = { item ->
                        val seekMs = (item.progressTimeSec * 1000L).toLong().coerceAtLeast(0L)
                        onResumeEpisode?.invoke(
                            item.animeId,
                            item.animeTitle,
                            item.episodeNumber,
                            item.posterUrl,
                            seekMs
                        ) ?: onAnimeClick(item.animeId, item.animeTitle, item.posterUrl ?: "")
                    }
                )
            }
        }

        // 3. Popular This Season Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = "Popular This Season",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
            )
        }

        // 4. Popular Items Grid (3 columns)
        items(data.popular) { item ->
            val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
            AnimeGridItem(
                item = item.copy(title = safeTitle),
                onClick = { onAnimeClick(item.id, safeTitle, item.image) }
            )
        }
    }
}

@Composable
fun ContinueWatchingSection(
    items: List<ContinueWatchingItem>,
    onResume: (ContinueWatchingItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(CinemaAccent)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Continue Watching",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Text(
                text = "${items.size} in progress",
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.5f),
                fontWeight = FontWeight.Medium
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(items, key = { "${it.animeId}-${it.episodeNumber}" }) { item ->
                ContinueWatchingCard(item = item, onClick = { onResume(item) })
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(230.dp)
            .height(132.dp)
            .bounceClick(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF13141F))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
    ) {
        // Thumbnail Image
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.animeTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Gradient Scrim for contrast & readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x77000000),
                            Color(0x33000000),
                            Color(0xEE090A11)
                        )
                    )
                )
        )

        // Top Badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.isUpNext) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CinemaAccent.copy(alpha = 0.25f))
                        .border(0.8.dp, CinemaAccent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "UP NEXT • EP ${item.episodeNumber}",
                        color = CinemaAccent,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB000000))
                        .border(0.5.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "EP ${item.episodeNumber}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                val remSec = (item.durationSec - item.progressTimeSec).coerceAtLeast(0f)
                val remMin = (remSec / 60f).toInt()
                if (remMin > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xAA000000))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${remMin}m left",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Center Frosted Play Badge
        Box(
            modifier = Modifier
                .size(42.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(Color(0x66000000))
                .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                tint = CinemaAccent,
                modifier = Modifier.size(24.dp)
            )
        }

        // Bottom Info & Progress Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Text(
                text = item.animeTitle,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )

            // Progress Bar Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                if (item.progressRatio > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(item.progressRatio)
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(CinemaAccent, Color(0xFF67E8F9))
                                )
                            )
                    )
                }
            }
        }
    }
}

@Composable
fun HeroCard(item: AnimeSearchResult, pageOffset: Float, onClick: () -> Unit) {
    val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp)
            .graphicsLayer {
                rotationY = pageOffset * 15f 
                val scale = 1f - (pageOffset.absoluteValue * 0.1f).coerceIn(0f, 0.2f)
                scaleX = scale
                scaleY = scale
                alpha = 1f - (pageOffset.absoluteValue * 0.4f).coerceIn(0f, 0.8f)
            }
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
            .bounceClick(onClick = onClick)
    ) {
        AsyncImage(
            model = item.image,
            contentDescription = safeTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        
        // Cinematic Gradient Overlay & Crisp Title
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xB3000000),
                            Color(0xF50A0B10)
                        )
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .background(CinemaAccent.copy(alpha = 0.25f), RoundedCornerShape(4.dp))
                        .border(0.5.dp, CinemaAccent.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "TRENDING",
                        color = Color(0xFFC7D2FE),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = safeTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 20.sp
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AnimeGridItem(item: AnimeSearchResult, onClick: () -> Unit) {
    val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, CinemaBorder, RoundedCornerShape(12.dp))
        ) {
            AsyncImage(
                model = item.image,
                contentDescription = safeTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Rating Badge
            if (item.score != null && item.score > 0.0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xCC0B0C14))
                        .border(0.6.dp, Color(0xFFFBBF24).copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = String.format(java.util.Locale.US, "%.1f", item.score),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = safeTitle,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = Color.White.copy(alpha = 0.9f),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

