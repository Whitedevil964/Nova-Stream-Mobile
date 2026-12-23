package com.example.novastreammobile.ui.discover

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.novastreammobile.data.api.AnimeSearchResult
import com.example.novastreammobile.data.api.DiscoverResponse
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.di.ServiceLocator
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.AnimeContextMenuTarget
import com.example.novastreammobile.ui.components.DiscoverSkeletonFeed
import com.example.novastreammobile.ui.components.NovaAnimeContextMenu
import com.example.novastreammobile.ui.components.NovaPosterCard
import com.example.novastreammobile.ui.components.NovaSectionHeader
import com.example.novastreammobile.ui.components.NovaSegmentedTabs
import com.example.novastreammobile.ui.components.SearchSkeletonGrid
import com.example.novastreammobile.ui.components.bounceClick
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
    val grouped = historyList
        .filterNot { it.animeId.startsWith("hindi_") || it.videoId.startsWith("hindi_") }
        .groupBy { item ->
            item.animeId.ifBlank { item.videoId.substringBefore("-ep") }
        }

    val results = mutableListOf<Pair<Long, ContinueWatchingItem>>()

    for ((animeId, items) in grouped) {
        val latest = items.maxByOrNull { it.updatedAt } ?: continue
        val anime = animeMap[animeId]
        val title = anime?.title?.takeIf { it.isNotBlank() }
            ?: latest.animeTitle.takeIf { it.isNotBlank() }
            ?: animeId.replace("-", " ").replaceFirstChar { it.uppercase() }
        val poster = anime?.poster ?: latest.posterUrl

        val dur = if (latest.duration > 10f) latest.duration else 1440f
        val ratio = (latest.progressTime / dur).coerceIn(0f, 1f)

        if (!latest.isWatched && ratio > 0.02f) {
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
        } else if (latest.isWatched || ratio >= 0.90f) {
            val nextEp = latest.episodeNumber + 1
            val totalEps = anime?.totalEpisodes ?: Int.MAX_VALUE
            if (nextEp <= totalEps || totalEps == 0) {
                val nextHistory = items.find { it.episodeNumber == nextEp }
                if (nextHistory != null && !nextHistory.isWatched && nextHistory.progressTime > 10f) {
                    val nDur = if (nextHistory.duration > 10f) nextHistory.duration else 1440f
                    results.add(
                        latest.updatedAt to ContinueWatchingItem(
                            animeId = animeId,
                            animeTitle = title,
                            episodeNumber = nextEp,
                            posterUrl = poster,
                            progressRatio = (nextHistory.progressTime / nDur).coerceIn(0f, 1f),
                            progressTimeSec = nextHistory.progressTime,
                            durationSec = nDur,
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
    isSearchExpanded: Boolean = false,
    onSearchExpandedChange: (Boolean) -> Unit = {},
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onResumeEpisode: ((animeId: String, title: String, episodeNumber: Int, posterUrl: String?, seekMs: Long) -> Unit)? = null,
    onOpenHindiItem: ((com.example.novastreammobile.data.hindi.HindiAnimeItem) -> Unit)? = null
) {
    val colors = NovaTheme.colors
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val selectedGenre by viewModel.selectedGenre.collectAsState()
    val selectedStatus by viewModel.selectedStatus.collectAsState()
    val selectedSort by viewModel.selectedSort.collectAsState()
    val selectedMediaType by viewModel.selectedMediaType.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()

    val discoverMode by viewModel.discoverMode.collectAsState()
    val selectedScheduleDay by viewModel.selectedScheduleDay.collectAsState()
    val scheduleResults by viewModel.scheduleResults.collectAsState()
    val isScheduleLoading by viewModel.isScheduleLoading.collectAsState()

    val selectedSeasonYear by viewModel.selectedSeasonYear.collectAsState()
    val selectedSeasonName by viewModel.selectedSeasonName.collectAsState()
    val selectedExploreGenre by viewModel.selectedExploreGenre.collectAsState()
    val seasonResults by viewModel.seasonResults.collectAsState()
    val isSeasonLoading by viewModel.isSeasonLoading.collectAsState()

    val historyList by ServiceLocator.watchHistoryRepository.getAllHistory().collectAsState(initial = emptyList())
    val animeList by ServiceLocator.animeRepository.getAllAnime().collectAsState(initial = emptyList())
    val continueWatchingList = remember(historyList, animeList) {
        buildContinueWatchingList(historyList, animeList)
    }

    val focusManager = LocalFocusManager.current
    var showFiltersPanel by remember { mutableStateOf(false) }
    var contextMenuTarget by remember { mutableStateOf<AnimeContextMenuTarget?>(null) }
    var contextFromContinue by remember { mutableStateOf(false) }

    fun openContextForSearchResult(item: AnimeSearchResult) {
        contextFromContinue = false
        val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
        val sub = buildString {
            if (item.score != null && item.score > 0.0) {
                append("★ ${String.format(java.util.Locale.US, "%.1f", item.score)}")
            }
            val kind = item.mediaType?.takeIf { it.isNotBlank() } ?: "Series"
            if (isNotEmpty()) append(" · ")
            append(kind)
            item.episodes?.takeIf { it > 0 }?.let { append(" · $it eps") }
        }
        contextMenuTarget = AnimeContextMenuTarget(
            animeId = item.id,
            title = safeTitle,
            subtitle = sub,
            posterUrl = item.image,
            totalEpisodes = item.episodes ?: 0,
            isHindi = false
        )
    }

    val hasActiveFilter = selectedGenre != "All" ||
        selectedStatus != "All" ||
        selectedMediaType != MediaFormatFilter.ALL ||
        selectedSort != AnimeSortOption.POPULARITY

    val isSearchOrFilterActive = searchQuery.trim().isNotEmpty() ||
        (discoverMode == DiscoverMode.FOR_YOU && (
            selectedGenre != "All" ||
                selectedStatus != "All" ||
                selectedMediaType != MediaFormatFilter.ALL
            ))

    Column(modifier = Modifier.fillMaxSize()) {
        // Collapsible Stitch Search & Recent Searches Card (opened via top Search button or while searching)
        AnimatedVisibility(
            visible = isSearchExpanded || searchQuery.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { viewModel.onSearchQueryChanged(it) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceContainerHigh),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                viewModel.commitSearchQuery(searchQuery)
                                focusManager.clearFocus()
                            }
                        ),
                        placeholder = {
                            Text(
                                text = "Search anime titles...",
                                color = colors.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (searchQuery.isNotEmpty()) {
                                        viewModel.clearSearch()
                                    } else {
                                        onSearchExpandedChange(false)
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close Search",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = colors.onSurface,
                            unfocusedTextColor = colors.onSurface,
                            cursorColor = colors.primary
                        )
                    )

                    if (recentSearches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Recent Searches",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "Clear",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { viewModel.clearRecentSearches() }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(recentSearches, key = { it }) { term ->
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = colors.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, colors.outlineVariant),
                                        modifier = Modifier.bounceClick { viewModel.selectRecentSearch(term) }
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp)
                                        ) {
                                            Text(
                                                text = term,
                                                fontSize = 12.sp,
                                                color = colors.onSurface,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Remove",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clickable { viewModel.removeRecentSearch(term) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Clean Mode Switcher + Compact Filter Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NovaSegmentedTabs(
                options = DiscoverMode.entries.map { it.label },
                selectedIndex = DiscoverMode.entries.indexOf(discoverMode).coerceAtLeast(0),
                onSelect = { idx -> viewModel.setDiscoverMode(DiscoverMode.entries[idx]) },
                modifier = Modifier.weight(1f)
            )

            if (discoverMode == DiscoverMode.FOR_YOU) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (showFiltersPanel || hasActiveFilter) colors.primaryContainer else colors.surfaceContainerHigh,
                    border = BorderStroke(
                        1.dp,
                        if (showFiltersPanel || hasActiveFilter) colors.primary else colors.outlineVariant
                    ),
                    modifier = Modifier
                        .size(42.dp)
                        .bounceClick { showFiltersPanel = !showFiltersPanel }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Filter Anime",
                            tint = if (showFiltersPanel || hasActiveFilter) colors.onPrimaryContainer else colors.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Collapsible Filter Drawer (decluttered by default so posters are front and center)
        AnimatedVisibility(
            visible = discoverMode == DiscoverMode.FOR_YOU && searchQuery.trim().isEmpty() && showFiltersPanel,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(DiscoverViewModel.GENRES) { genre ->
                            val isSelected = selectedGenre == genre
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.setGenre(genre) },
                                label = { Text(genre, fontSize = 11.5.sp) },
                                shape = RoundedCornerShape(99.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MediaFormatFilter.entries.forEach { format ->
                            val isSelected = selectedMediaType == format
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                                modifier = Modifier.bounceClick { viewModel.setMediaType(format) }
                            ) {
                                Text(
                                    text = format.label,
                                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = colors.surfaceContainerHigh,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier.bounceClick {
                                val nextOption = when (selectedSort) {
                                    AnimeSortOption.POPULARITY -> AnimeSortOption.SCORE
                                    AnimeSortOption.SCORE -> AnimeSortOption.TITLE
                                    AnimeSortOption.TITLE -> AnimeSortOption.POPULARITY
                                }
                                viewModel.setSort(nextOption)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    tint = colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = selectedSort.label,
                                    color = colors.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (hasActiveFilter) {
                            IconButton(
                                onClick = { viewModel.clearFilters() },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Reset",
                                    tint = colors.secondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Main Content Area
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isSearchOrFilterActive -> {
                    when {
                        isSearching -> SearchSkeletonGrid()
                        searchResults.isNotEmpty() -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                val headerTitle = when {
                                    searchQuery.isNotBlank() ->
                                        "Results for \"$searchQuery\" (${searchResults.size})"
                                    selectedMediaType == MediaFormatFilter.MOVIES ->
                                        "Anime Movies (${searchResults.size})"
                                    selectedMediaType == MediaFormatFilter.SERIES ->
                                        "Anime Series (${searchResults.size})"
                                    selectedGenre != "All" ->
                                        "$selectedGenre Anime (${searchResults.size})"
                                    else -> "Filtered Results (${searchResults.size})"
                                }
                                Text(
                                    text = headerTitle,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(searchResults) { item ->
                                        val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
                                        AnimeGridItem(
                                            item = item.copy(title = safeTitle),
                                            onClick = {
                                                if (searchQuery.isNotBlank()) viewModel.commitSearchQuery(searchQuery)
                                                onAnimeClick(item.id, safeTitle, item.image)
                                            },
                                            onLongClick = { openContextForSearchResult(item) }
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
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
                                        tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No anime found",
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Try a different title or reset your filters",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { viewModel.clearFilters() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = colors.onPrimary
                                        ),
                                        shape = RoundedCornerShape(99.dp)
                                    ) {
                                        Text("Reset Filters", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                discoverMode == DiscoverMode.HINDI -> {
                    com.example.novastreammobile.ui.hindi.HindiDubScreen(
                        onAnimeClick = { hItem -> onOpenHindiItem?.invoke(hItem) }
                    )
                }
                discoverMode == DiscoverMode.SCHEDULE -> {
                    WeeklyScheduleView(
                        selectedDay = selectedScheduleDay,
                        results = scheduleResults,
                        isLoading = isScheduleLoading,
                        onSelectDay = { viewModel.selectScheduleDay(it) },
                        onRefresh = { viewModel.loadSchedule(selectedScheduleDay) },
                        onAnimeClick = onAnimeClick,
                        onAnimeLongClick = { openContextForSearchResult(it) }
                    )
                }
                discoverMode == DiscoverMode.EXPLORE -> {
                    SeasonGenreExploreView(
                        selectedYear = selectedSeasonYear,
                        selectedSeason = selectedSeasonName,
                        selectedGenre = selectedExploreGenre,
                        results = seasonResults,
                        isLoading = isSeasonLoading,
                        onSelectYear = { viewModel.selectSeasonFilter(year = it) },
                        onSelectSeason = { viewModel.selectSeasonFilter(season = it) },
                        onSelectGenre = { viewModel.selectSeasonFilter(genre = it) },
                        onAnimeClick = onAnimeClick,
                        onAnimeLongClick = { openContextForSearchResult(it) }
                    )
                }
                else -> {
                    when (val state = uiState) {
                        is DiscoverUiState.Loading -> DiscoverSkeletonFeed()
                        is DiscoverUiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(60.dp)
                                            .clip(CircleShape)
                                            .background(colors.error.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WifiOff,
                                            contentDescription = null,
                                            tint = colors.error,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        text = "Unable to connect",
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = state.message,
                                        color = colors.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = { viewModel.retry() },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = colors.onPrimary
                                        ),
                                        shape = RoundedCornerShape(99.dp)
                                    ) {
                                        Text("Retry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                        is DiscoverUiState.Success -> {
                            DiscoverContent(
                                data = state.data,
                                continueWatchingList = continueWatchingList,
                                onAnimeClick = onAnimeClick,
                                onResumeEpisode = onResumeEpisode,
                                onBrowseAllMovies = { viewModel.setMediaType(MediaFormatFilter.MOVIES) },
                                onOpenHindiItem = onOpenHindiItem,
                                onOpenHindiTab = { viewModel.setDiscoverMode(DiscoverMode.HINDI) },
                                onAnimeLongClick = { openContextForSearchResult(it) },
                                onContinueLongClick = { cont ->
                                    contextFromContinue = true
                                    contextMenuTarget = AnimeContextMenuTarget(
                                        animeId = cont.animeId,
                                        title = cont.animeTitle,
                                        subtitle = "Ep ${cont.episodeNumber}",
                                        posterUrl = cont.posterUrl,
                                        isHindi = false
                                    )
                                },
                                onRemoveContinue = { cont ->
                                    viewModel.removeFromContinueWatching(cont.animeId)
                                    Toast.makeText(context, "Removed \"${cont.animeTitle}\" from Continue Watching", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    contextMenuTarget?.let { target ->
        NovaAnimeContextMenu(
            target = target,
            onDismiss = { contextMenuTarget = null },
            onOpenDetails = { onAnimeClick(target.animeId, target.title, target.posterUrl.orEmpty()) },
            onPlayEpisode = { ep, seekMs ->
                onResumeEpisode?.invoke(target.animeId, target.title, ep, target.posterUrl, seekMs)
                    ?: onAnimeClick(target.animeId, target.title, target.posterUrl.orEmpty())
            },
            onRemoveFromContinueWatching = if (contextFromContinue) {
                {
                    viewModel.removeFromContinueWatching(target.animeId)
                    Toast.makeText(context, "Removed \"${target.title}\" from Continue Watching", Toast.LENGTH_SHORT).show()
                }
            } else null
        )
    }
}

@Composable
fun DiscoverContent(
    data: DiscoverResponse,
    continueWatchingList: List<ContinueWatchingItem>,
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onResumeEpisode: ((animeId: String, title: String, episodeNumber: Int, posterUrl: String?, seekMs: Long) -> Unit)?,
    onBrowseAllMovies: () -> Unit = {},
    onOpenHindiItem: ((com.example.novastreammobile.data.hindi.HindiAnimeItem) -> Unit)? = null,
    onOpenHindiTab: (() -> Unit)? = null,
    onAnimeLongClick: ((AnimeSearchResult) -> Unit)? = null,
    onContinueLongClick: ((ContinueWatchingItem) -> Unit)? = null,
    onRemoveContinue: ((ContinueWatchingItem) -> Unit)? = null
) {
    val colors = NovaTheme.colors
    val statsViewModel: com.example.novastreammobile.ui.stats.StatsViewModel = viewModel()
    val quickStats by statsViewModel.uiState.collectAsState()
    val context = LocalContext.current
    var hindiFeed by remember { mutableStateOf<List<com.example.novastreammobile.data.hindi.HindiAnimeItem>>(emptyList()) }
    LaunchedEffect(Unit) {
        hindiFeed = runCatching {
            val raw = com.example.novastreammobile.data.hindi.HindiAnimeRepository.fetchHindiCatalog(1)
            com.example.novastreammobile.data.hindi.HindiAnimeRepository.filterMatureIfNeeded(
                raw,
                com.example.novastreammobile.data.local.UserPreferences.getShowMatureHindi(context)
            )
        }.getOrDefault(emptyList())
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. 16:9 Featured Spotlight Hero Carousel + Dots
        if (data.trending.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val featuredList = remember(data.trending) { data.trending.take(6) }
                    val pagerState = rememberPagerState(pageCount = { featuredList.size })
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) { page ->
                        val item = featuredList[page]
                        val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        HeroCard(
                            item = item,
                            pageOffset = pageOffset,
                            onClick = { onAnimeClick(item.id, item.title, item.image) },
                            onLongClick = { onAnimeLongClick?.invoke(item) }
                        )
                    }
                    // Clean Carousel Dots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(featuredList.size) { index ->
                            val active = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(6.dp)
                                    .width(if (active) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) colors.primary else colors.outlineVariant)
                            )
                        }
                    }
                }
            }
        }

        // 1.5 Near-Miss Rank & Streak Bar
        item(span = { GridItemSpan(maxLineSpan) }) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceContainerHigh,
                border = BorderStroke(
                    width = if (quickStats.isNearMiss) 1.5.dp else 1.dp,
                    color = if (quickStats.isNearMiss) colors.primary else colors.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val flame = when {
                                quickStats.streak >= 30 -> "💜"
                                quickStats.streak >= 7 -> "❤️‍🔥"
                                else -> "🔥"
                            }
                            Text(
                                text = "$flame ${quickStats.streak}d Streak",
                                color = colors.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (quickStats.streakFreezes > 0) {
                                Text(
                                    text = "❄️ ${quickStats.streakFreezes}",
                                    color = Color(0xFF38BDF8),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (quickStats.isWeekend2x) {
                                Text(
                                    text = "⚡ 2X XP",
                                    color = Color(0xFFFBBF24),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        val nextRank = quickStats.nextRank
                        Text(
                            text = if (nextRank != null) {
                                "${quickStats.xpToNextRank} XP to ${nextRank.emoji} ${nextRank.title}"
                            } else {
                                "${quickStats.currentRank.emoji} ${quickStats.currentRank.title} (MAX)"
                            },
                            color = if (quickStats.isNearMiss) colors.primary else colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LinearProgressIndicator(
                        progress = { quickStats.xpProgressFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = colors.primary,
                        trackColor = colors.surfaceContainer
                    )
                }
            }
        }

        // 2. Continue Watching Shelf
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
                    },
                    onLongClick = { item -> onContinueLongClick?.invoke(item) },
                    onRemove = { item -> onRemoveContinue?.invoke(item) }
                )
            }
        }

        // 2.5 Newly Dubbed in Hindi Shelf (Combined Discover + Hindi)
        if (hindiFeed.isNotEmpty() && onOpenHindiItem != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NovaSectionHeader(
                        title = "🇮🇳 Newly Dubbed in Hindi",
                        actionLabel = if (onOpenHindiTab != null) "See all" else null,
                        onActionClick = { onOpenHindiTab?.invoke() }
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(hindiFeed.take(10)) { hItem ->
                            Box(modifier = Modifier.width(112.dp)) {
                                AnimeGridItem(
                                    item = AnimeSearchResult(
                                        id = hItem.id,
                                        title = hItem.title,
                                        image = hItem.posterUrl,
                                        episodes = if (hItem.isMovie) 1 else null,
                                        mediaType = if (hItem.isMovie) "Movie" else "Hindi Dub"
                                    ),
                                    onClick = { onOpenHindiItem(hItem) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Top Anime Movies Shelf
        if (data.movies.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    NovaSectionHeader(
                        title = "Anime Movies",
                        actionLabel = "See all",
                        onActionClick = onBrowseAllMovies
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(data.movies) { movie ->
                            val safeTitle = movie.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Anime Movie"
                            Box(modifier = Modifier.width(112.dp)) {
                                AnimeGridItem(
                                    item = movie.copy(title = safeTitle),
                                    onClick = { onAnimeClick(movie.id, safeTitle, movie.image) },
                                    onLongClick = { onAnimeLongClick?.invoke(movie) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Trending & Popular Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            NovaSectionHeader(
                title = "Trending Now",
                actionLabel = "${data.popular.size} titles"
            )
        }

        // 5. 3-Column Poster Grid (Stitch clean 2-line cards)
        items(data.popular) { item ->
            val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
            AnimeGridItem(
                item = item.copy(title = safeTitle),
                onClick = { onAnimeClick(item.id, safeTitle, item.image) },
                onLongClick = { onAnimeLongClick?.invoke(item) }
            )
        }
    }
}

@Composable
fun ContinueWatchingSection(
    items: List<ContinueWatchingItem>,
    onResume: (ContinueWatchingItem) -> Unit,
    onLongClick: ((ContinueWatchingItem) -> Unit)? = null,
    onRemove: ((ContinueWatchingItem) -> Unit)? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        NovaSectionHeader(
            title = "Continue Watching",
            actionLabel = "${items.size} active"
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { "${it.animeId}-${it.episodeNumber}" }) { item ->
                ContinueWatchingCard(
                    item = item,
                    onClick = { onResume(item) },
                    onLongClick = { onLongClick?.invoke(item) },
                    onRemove = onRemove?.let { handler -> { handler(item) } }
                )
            }
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: ContinueWatchingItem,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null
) {
    val colors = NovaTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .width(256.dp)
            .bounceClick(onLongClick = onLongClick, onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(colors.surfaceContainer)
            ) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = item.animeTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (onRemove != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable(onClick = onRemove),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove from Continue Watching",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                LinearProgressIndicator(
                    progress = { item.progressRatio },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp),
                    color = colors.primary,
                    trackColor = colors.surfaceContainerHighest
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.animeTitle,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val remSec = (item.durationSec - item.progressTimeSec).coerceAtLeast(0f)
                    val remMin = (remSec / 60f).toInt()
                    val subtitle = if (item.isUpNext) {
                        "Up Next · Ep ${item.episodeNumber}"
                    } else if (remMin > 0) {
                        "Ep ${item.episodeNumber} · ${remMin}m left"
                    } else {
                        "Ep ${item.episodeNumber}"
                    }
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.primary,
                        maxLines = 1
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Resume",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun HeroCard(
    item: AnimeSearchResult,
    pageOffset: Float,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val colors = NovaTheme.colors
    val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = 1f - (pageOffset.absoluteValue * 0.04f).coerceIn(0f, 0.08f)
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainer)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            .bounceClick(onLongClick = onLongClick, onClick = onClick)
    ) {
        AsyncImage(
            model = item.image,
            contentDescription = safeTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x55000000),
                            Color(0xE60B0912)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = colors.primaryContainer
            ) {
                Text(
                    text = "Trending Now",
                    color = colors.onPrimaryContainer,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Text(
                text = safeTitle,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                if (!item.mediaType.isNullOrBlank()) append(item.mediaType)
                if (item.score != null && item.score > 0.0) {
                    if (isNotEmpty()) append(" · ")
                    append("★ ${String.format(java.util.Locale.US, "%.1f", item.score)}")
                }
            }
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun AnimeGridItem(
    item: AnimeSearchResult,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val safeTitle = item.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime"
    val metaLine = buildString {
        if (item.score != null && item.score > 0.0) {
            append("★ ${String.format(java.util.Locale.US, "%.1f", item.score)}")
        }
        val kind = item.mediaType?.takeIf { it.isNotBlank() } ?: "Series"
        if (isNotEmpty()) append(" · ")
        append(kind)
    }
    val countdownBadge = remember(item.airingAtEpochSec, item.nextEpisodeNum) {
        val epochSec = item.airingAtEpochSec ?: return@remember null
        val diffMin = (epochSec - System.currentTimeMillis() / 1000L) / 60L
        if (diffMin <= 0L) return@remember null
        val days = diffMin / 1440L
        val hours = (diffMin % 1440L) / 60L
        val mins = diffMin % 60L
        val t = when {
            days > 0L -> "${days}d ${hours}h"
            hours > 0L -> "${hours}h ${mins}m"
            else -> "${mins.coerceAtLeast(1L)}m"
        }
        val epPrefix = item.nextEpisodeNum?.let { "Ep $it · " } ?: ""
        "⏱ $epPrefix$t"
    }
    NovaPosterCard(
        title = safeTitle,
        subtitle = metaLine,
        posterUrl = item.image,
        onClick = onClick,
        onLongClick = onLongClick,
        countdownBadge = countdownBadge
    )
}

@Composable
private fun WeeklyScheduleView(
    selectedDay: String,
    results: List<AnimeSearchResult>,
    isLoading: Boolean,
    onSelectDay: (String) -> Unit,
    onRefresh: () -> Unit,
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onAnimeLongClick: ((AnimeSearchResult) -> Unit)? = null
) {
    val colors = NovaTheme.colors
    val todayKey = remember { DiscoverViewModel.currentDayKey() }
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DiscoverViewModel.DAYS_OF_WEEK) { dayKey ->
                val isSelected = selectedDay == dayKey
                val isToday = dayKey == todayKey
                val shortLabel = dayKey.take(3).replaceFirstChar { it.uppercase() }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isSelected -> colors.primary
                            isToday -> colors.secondary
                            else -> colors.outlineVariant
                        }
                    ),
                    modifier = Modifier.bounceClick { onSelectDay(dayKey) }
                ) {
                    Text(
                        text = if (isToday) "$shortLabel · Today" else shortLabel,
                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                    )
                }
            }
        }

        when {
            isLoading -> SearchSkeletonGrid()
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No episodes scheduled",
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRefresh,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            shape = RoundedCornerShape(99.dp)
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results, key = { "${it.id}_${it.airingAtEpochSec ?: 0L}" }) { item ->
                        val airLabel = remember(item.airingAtEpochSec) {
                            val epochSec = item.airingAtEpochSec ?: return@remember "Scheduled"
                            val nowSec = System.currentTimeMillis() / 1000L
                            val diffMin = (epochSec - nowSec) / 60L
                            val timeStr = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                .format(java.util.Date(epochSec * 1000L))
                            when {
                                diffMin > 1440L -> {
                                    val d = diffMin / 1440L
                                    val h = (diffMin % 1440L) / 60L
                                    "$timeStr · In ${d}d ${h}h"
                                }
                                diffMin in 1..1440 -> {
                                    val h = diffMin / 60
                                    val m = diffMin % 60
                                    if (h > 0) "$timeStr · In ${h}h ${m}m" else "$timeStr · In ${m}m"
                                }
                                diffMin <= 0 -> "$timeStr · Aired"
                                else -> timeStr
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick(
                                    onLongClick = { onAnimeLongClick?.invoke(item) }
                                ) { onAnimeClick(item.id, item.title, item.image) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = item.image,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(52.dp)
                                        .height(74.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (item.nextEpisodeNum != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = colors.primaryContainer
                                            ) {
                                                Text(
                                                    text = "Ep ${item.nextEpisodeNum}",
                                                    color = colors.onPrimaryContainer,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = airLabel,
                                            color = colors.onSurfaceVariant,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                                if (item.score != null && item.score > 0.0) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = colors.secondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f", item.score),
                                            color = colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonGenreExploreView(
    selectedYear: Int,
    selectedSeason: String,
    selectedGenre: String,
    results: List<AnimeSearchResult>,
    isLoading: Boolean,
    onSelectYear: (Int) -> Unit,
    onSelectSeason: (String) -> Unit,
    onSelectGenre: (String) -> Unit,
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onAnimeLongClick: ((AnimeSearchResult) -> Unit)? = null
) {
    val colors = NovaTheme.colors
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DiscoverViewModel.SEASON_YEARS) { year ->
                val isSelected = selectedYear == year
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                    modifier = Modifier.bounceClick { onSelectYear(year) }
                ) {
                    Text(
                        text = year.toString(),
                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DiscoverViewModel.SEASON_NAMES.forEach { season ->
                val isSelected = selectedSeason == season
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick { onSelectSeason(season) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant)
                ) {
                    Text(
                        text = season,
                        textAlign = TextAlign.Center,
                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(vertical = 7.dp)
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(DiscoverViewModel.EXPLORE_GENRES) { genre ->
                val isSelected = selectedGenre == genre
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isSelected) colors.secondaryContainer else colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (isSelected) colors.secondary else colors.outlineVariant),
                    modifier = Modifier.bounceClick { onSelectGenre(genre) }
                ) {
                    Text(
                        text = genre,
                        color = if (isSelected) colors.onSecondaryContainer else colors.onSurface,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        when {
            isLoading -> SearchSkeletonGrid()
            results.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No anime found for $selectedSeason $selectedYear",
                        color = colors.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(results) { item ->
                        AnimeGridItem(
                            item = item,
                            onClick = { onAnimeClick(item.id, item.title, item.image) },
                            onLongClick = { onAnimeLongClick?.invoke(item) }
                        )
                    }
                }
            }
        }
    }
}
