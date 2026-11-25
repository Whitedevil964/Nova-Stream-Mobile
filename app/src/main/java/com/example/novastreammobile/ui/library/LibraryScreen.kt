package com.example.novastreammobile.ui.library

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.novastreammobile.ui.components.bounceClick
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.download.NovaStreamDownloadService
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LibraryScreen(
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onPlayOffline: (animeId: String, title: String, episodeNumber: Int, filePath: String) -> Unit = { _: String, _: String, _: Int, _: String -> },
    onPlayEpisode: (animeId: String, title: String, episodeNumber: Int, posterUrl: String?, startPositionMs: Long) -> Unit = { _: String, _: String, _: Int, _: String?, _: Long -> },
    viewModel: LibraryViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    val libraryAnimeList by viewModel.libraryAnimeList.collectAsState(initial = emptyList())
    val downloadsList by viewModel.downloadsList.collectAsState(initial = emptyList())
    val historyList by viewModel.historyList.collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var watchlistFilter by remember { mutableStateOf("all") } // "all", "watching", "plan_to_watch", "completed"
    var sortBy by remember { mutableStateOf("recent") } // "recent", "title", "progress"
    var showSortMenu by remember { mutableStateOf(false) }

    // Dialog states
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteAllDownloadsDialog by remember { mutableStateOf(false) }
    var statusMenuAnime by remember { mutableStateOf<AnimeEntity?>(null) }

    // Filter & Sort Watchlist
    val filteredWatchlist = remember(libraryAnimeList, watchlistFilter, searchQuery, sortBy) {
        libraryAnimeList
            .filter { anime ->
                val matchesFilter = when (watchlistFilter) {
                    "watching" -> anime.status.equals("watching", ignoreCase = true)
                    "plan_to_watch" -> anime.status.equals("plan_to_watch", ignoreCase = true)
                    "completed" -> anime.status.equals("completed", ignoreCase = true)
                    else -> true
                }
                val matchesSearch = searchQuery.isBlank() || anime.title.contains(searchQuery, ignoreCase = true)
                matchesFilter && matchesSearch
            }
            .let { list ->
                when (sortBy) {
                    "title" -> list.sortedBy { it.title.lowercase() }
                    "progress" -> list.sortedByDescending {
                        if (it.totalEpisodes > 0) it.watchedEpisodes.toFloat() / it.totalEpisodes else 0f
                    }
                    else -> list.sortedByDescending { it.updatedAt }
                }
            }
    }

    // Filter Downloads
    val filteredDownloads = remember(downloadsList, searchQuery) {
        if (searchQuery.isBlank()) {
            downloadsList
        } else {
            downloadsList.filter { it.animeTitle.contains(searchQuery, ignoreCase = true) }
        }
    }

    // Filter History
    val filteredHistory = remember(historyList, searchQuery, libraryAnimeList, downloadsList) {
        if (searchQuery.isBlank()) {
            historyList
        } else {
            historyList.filter { item ->
                val resolvedAnimeId = item.animeId.ifBlank { item.videoId.substringBefore("-ep") }
                val matchingAnime = libraryAnimeList.find { it.id == resolvedAnimeId }
                val matchingDownload = downloadsList.find { it.animeId == resolvedAnimeId }
                val title = item.animeTitle.ifBlank {
                    matchingAnime?.title ?: matchingDownload?.animeTitle ?: "Episode ${item.videoId}"
                }
                title.contains(searchQuery, ignoreCase = true) || item.videoId.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    // Download storage stats
    val completedDownloads = remember(downloadsList) { downloadsList.filter { it.status == "COMPLETED" } }
    val totalDownloadBytes = remember(completedDownloads) { completedDownloads.sumOf { it.downloadedBytes } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        // Header Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Library",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            // Dynamic count badge
            val activeTabCount = when (selectedTab) {
                0 -> filteredWatchlist.size
                1 -> filteredDownloads.size
                else -> filteredHistory.size
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CinemaElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
            ) {
                Text(
                    text = when (selectedTab) {
                        0 -> "$activeTabCount anime"
                        1 -> "$activeTabCount files"
                        else -> "$activeTabCount watched"
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CinemaAccent
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // In-Library Real-Time Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp)),
            placeholder = {
                Text(
                    text = when (selectedTab) {
                        0 -> "Search watchlist..."
                        1 -> "Search downloads..."
                        else -> "Search watch history..."
                    },
                    color = Color.White.copy(alpha = 0.4f),
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = CinemaAccent,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CinemaElevated,
                unfocusedContainerColor = CinemaElevated,
                focusedBorderColor = CinemaAccent.copy(alpha = 0.8f),
                unfocusedBorderColor = CinemaBorder,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            )
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Modern 3-Tab Selector
        val tabTitles = listOf(
            "Watchlist (${libraryAnimeList.size})",
            "Downloads (${downloadsList.size})",
            "History (${historyList.size})"
        )

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            contentColor = CinemaAccent,
            indicator = { tabPositions ->
                if (selectedTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        height = 3.dp,
                        color = CinemaAccent
                    )
                }
            },
            divider = { HorizontalDivider(color = CinemaBorder) }
        ) {
            tabTitles.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = {
                        if (selectedTab != index) {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            selectedTab = index
                        }
                    },
                    text = {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == index) Color.White else Color.White.copy(alpha = 0.5f)
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Content Based on Selected Tab
        when (selectedTab) {
            // TAB 0: WATCHLIST
            0 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Status Filter Chips Row & Sort Button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Filter Chips
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusFilterChip("All", watchlistFilter == "all") { watchlistFilter = "all" }
                            StatusFilterChip("Watching", watchlistFilter == "watching") { watchlistFilter = "watching" }
                            StatusFilterChip("Plan to Watch", watchlistFilter == "plan_to_watch") { watchlistFilter = "plan_to_watch" }
                            StatusFilterChip("Completed", watchlistFilter == "completed") { watchlistFilter = "completed" }
                        }

                        // Sort Button
                        Box {
                            IconButton(
                                onClick = { showSortMenu = !showSortMenu },
                                modifier = Modifier.bounceClick { showSortMenu = !showSortMenu }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    tint = if (sortBy != "recent") CinemaAccent else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                modifier = Modifier.background(CinemaElevated)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Recently Updated", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "recent") Icon(Icons.Filled.Check, null, tint = CinemaAccent) },
                                    onClick = { sortBy = "recent"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Anime Title (A-Z)", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "title") Icon(Icons.Filled.Check, null, tint = CinemaAccent) },
                                    onClick = { sortBy = "title"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Watch Progress", color = Color.White, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "progress") Icon(Icons.Filled.Check, null, tint = CinemaAccent) },
                                    onClick = { sortBy = "progress"; showSortMenu = false }
                                )
                            }
                        }
                    }

                    if (filteredWatchlist.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.Movie,
                            title = if (searchQuery.isNotBlank()) "No anime match: $searchQuery" else "Your Watchlist is empty",
                            subtitle = if (searchQuery.isNotBlank()) "Try another keyword or change your status filter." else "Browse anime and tap 'Add to Library' to save them here."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 90.dp)
                        ) {
                            items(filteredWatchlist, key = { it.id }) { anime ->
                                EnhancedLibraryCard(
                                    anime = anime,
                                    onClick = { onAnimeClick(anime.id, anime.title, anime.poster ?: "") },
                                    onStatusClick = { statusMenuAnime = anime },
                                    onDelete = {
                                        viewModel.deleteAnime(anime.id)
                                        Toast.makeText(context, "Removed from library", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // TAB 1: DOWNLOADS
            1 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (downloadsList.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.Download,
                            title = "No offline downloads yet",
                            subtitle = "Download episodes from Anime Details to watch anytime without internet."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 90.dp)
                        ) {
                            // Storage Summary Header Card
                            item {
                                StorageSummaryCard(
                                    episodeCount = completedDownloads.size,
                                    totalBytes = totalDownloadBytes,
                                    onDeleteAll = { showDeleteAllDownloadsDialog = true }
                                )
                            }

                            if (filteredDownloads.isEmpty()) {
                                item {
                                    EmptyState(
                                        icon = Icons.Filled.SearchOff,
                                        title = "No downloads match: $searchQuery",
                                        subtitle = "Clear your search query to see all downloaded episodes."
                                    )
                                }
                            } else {
                                items(filteredDownloads, key = { it.id }) { download ->
                                    DownloadCard(
                                        download = download,
                                        onPlay = {
                                            onPlayOffline(
                                                download.animeId,
                                                download.animeTitle,
                                                download.episodeNumber,
                                                download.filePath
                                            )
                                        },
                                        onPause = {
                                            EpisodeDownloadManager.pauseDownload(context, download.id)
                                        },
                                        onResume = {
                                            EpisodeDownloadManager.resumeDownload(context, download.id)
                                        },
                                        onCancel = {
                                            EpisodeDownloadManager.cancelDownload(context, download.id)
                                        },
                                        onDelete = {
                                            EpisodeDownloadManager.deleteDownload(context, download.id)
                                        },
                                        onRetry = {
                                            NovaStreamDownloadService.startDownload(
                                                context = context,
                                                animeId = download.animeId,
                                                animeTitle = download.animeTitle,
                                                episodeNumber = download.episodeNumber,
                                                posterUrl = download.posterUrl
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // TAB 2: WATCH HISTORY
            2 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (historyList.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.Schedule,
                            title = "No watch history",
                            subtitle = "Anime episodes you watch will automatically appear here with saved progress."
                        )
                    } else {
                        // Clear History Header Action
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filteredHistory.size} recorded sessions",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.5f),
                                fontWeight = FontWeight.Medium
                            )
                            TextButton(
                                onClick = { showClearHistoryDialog = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear All",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Clear History", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (filteredHistory.isEmpty()) {
                            EmptyState(
                                icon = Icons.Filled.SearchOff,
                                title = "No history matches: $searchQuery",
                                subtitle = "Clear your search query to see full watch history."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 90.dp)
                            ) {
                                items(filteredHistory, key = { it.videoId }) { item ->
                                    val resolvedAnimeId = item.animeId.ifBlank { item.videoId.substringBefore("-ep") }
                                    val matchingAnime = libraryAnimeList.find { it.id == resolvedAnimeId }
                                    val matchingDownload = downloadsList.find { it.animeId == resolvedAnimeId }
                                    val resolvedTitle = item.animeTitle.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                        ?: matchingAnime?.title?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                        ?: matchingDownload?.animeTitle?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                        ?: "Anime #$resolvedAnimeId"
                                    val resolvedPoster = item.posterUrl ?: matchingAnime?.poster ?: matchingDownload?.posterUrl
                                    val resolvedEp = if (item.episodeNumber > 0) {
                                        item.episodeNumber
                                    } else {
                                        item.videoId.substringAfter("-ep").toIntOrNull() ?: 1
                                    }

                                    EnhancedHistoryCard(
                                        item = item,
                                        resolvedTitle = resolvedTitle,
                                        resolvedPoster = resolvedPoster,
                                        resolvedEpisode = resolvedEp,
                                        onResume = {
                                            val seekMs = (item.progressTime * 1000L).toLong().coerceAtLeast(0L)
                                            onPlayEpisode(resolvedAnimeId, resolvedTitle, resolvedEp, resolvedPoster, seekMs)
                                        },
                                        onDelete = {
                                            viewModel.deleteHistoryItem(item.videoId)
                                            Toast.makeText(context, "Removed from history", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Status Change Dialog for Watchlist Item
    statusMenuAnime?.let { anime ->
        AlertDialog(
            onDismissRequest = { statusMenuAnime = null },
            containerColor = Color(0xFF0E0F17),
            title = {
                Text(
                    text = "Manage: ${anime.title}",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Change watch status:", color = Color.White.copy(alpha = 0.6f), fontSize = 13.sp)

                    listOf(
                        "watching" to "Watching",
                        "plan_to_watch" to "Plan to Watch",
                        "completed" to "Completed"
                    ).forEach { (statusKey, label) ->
                        val isSelected = anime.status.equals(statusKey, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) CinemaAccent.copy(alpha = 0.2f) else Color(0x22141522),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) CinemaAccent else CinemaBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.updateStatus(anime.id, statusKey)
                                    statusMenuAnime = null
                                    Toast.makeText(context, "Updated to $label", Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    color = if (isSelected) CinemaAccent else Color.White,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = CinemaAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Remove from Library Option
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x15EF4444),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x33EF4444)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.deleteAnime(anime.id)
                                statusMenuAnime = null
                                Toast.makeText(context, "Removed from library", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Remove from Library",
                                color = Color(0xFFEF4444),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { statusMenuAnime = null }) {
                    Text("Close", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Clear All History Confirmation Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = Color(0xFF0E0F17),
            title = {
                Text("Clear Watch History?", fontWeight = FontWeight.Bold, color = Color.White)
            },
            text = {
                Text(
                    "This will erase your watch positions and recently played episode log. Anime in your Watchlist will not be affected.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "Watch history cleared", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Clear All", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }

    // Delete All Downloads Confirmation Dialog
    if (showDeleteAllDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDownloadsDialog = false },
            containerColor = Color(0xFF0E0F17),
            title = {
                Text("Delete All Downloads?", fontWeight = FontWeight.Bold, color = Color.White)
            },
            text = {
                Text(
                    "This will permanently delete all ${completedDownloads.size} downloaded offline episodes (${formatStorageSize(totalDownloadBytes)}) and free up disk space.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        EpisodeDownloadManager.deleteAllDownloads(context)
                        showDeleteAllDownloadsDialog = false
                        Toast.makeText(context, "All downloaded episodes deleted", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Delete All", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDownloadsDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

// -------------------------------------------------------------------------
// Helper Composables
// -------------------------------------------------------------------------

@Composable
fun StatusFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (selected) CinemaAccent else CinemaElevated,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (selected) CinemaAccent else CinemaBorder
        ),
        modifier = Modifier.bounceClick(onClick = onClick)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
fun EnhancedLibraryCard(
    anime: AnimeEntity,
    onClick: () -> Unit,
    onStatusClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CinemaElevated),
        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Poster
            AsyncImage(
                model = anime.poster,
                contentDescription = anime.title,
                modifier = Modifier
                    .width(68.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Details
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                Text(
                    text = anime.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Status pill badge
                val (statusLabel, statusColor) = when (anime.status.lowercase()) {
                    "watching" -> "Watching" to CinemaAccent
                    "completed" -> "Completed" to Color(0xFF10B981)
                    else -> "Plan to Watch" to Color(0xFFF59E0B)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
                        modifier = Modifier.clickable(onClick = onStatusClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = statusLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                    }

                    anime.provider?.let { prov ->
                        Text(
                            text = "•  $prov",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.4f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Progress Info & Bar
                val progressFraction = if (anime.totalEpisodes > 0) {
                    (anime.watchedEpisodes.toFloat() / anime.totalEpisodes).coerceIn(0f, 1f)
                } else {
                    0f
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (anime.totalEpisodes > 0) {
                            "Episode ${anime.watchedEpisodes} / ${anime.totalEpisodes}"
                        } else {
                            "Episode ${anime.watchedEpisodes}"
                        },
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    if (anime.totalEpisodes > 0) {
                        Text(
                            text = "${(progressFraction * 100).toInt()}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CinemaAccent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = CinemaAccent,
                    trackColor = Color(0x335E6AD2)
                )
            }

            // Quick Actions: Status menu & Delete
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onStatusClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Manage",
                        tint = Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove",
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StorageSummaryCard(
    episodeCount: Int,
    totalBytes: Long,
    onDeleteAll: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CinemaElevated),
        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaAccent.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SdStorage,
                            contentDescription = null,
                            tint = CinemaAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Offline Storage",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "$episodeCount saved episodes",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.5f)
                        )
                    }
                }

                Text(
                    text = formatStorageSize(totalBytes),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CinemaAccent
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = CinemaBorder)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "High-speed encrypted local storage",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.4f)
                )

                if (episodeCount > 0) {
                    TextButton(
                        onClick = onDeleteAll,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFEF4444)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DownloadCard(
    download: DownloadEntity,
    onPlay: () -> Unit,
    onPause: () -> Unit = {},
    onResume: () -> Unit = {},
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CinemaElevated),
        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Poster thumbnail
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF141522))
            ) {
                if (download.posterUrl != null) {
                    AsyncImage(
                        model = download.posterUrl,
                        contentDescription = download.animeTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                Text(
                    text = download.animeTitle.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Episode ${download.episodeNumber}",
                    fontWeight = FontWeight.Medium,
                    color = CinemaAccent,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Progress or Status
                when (download.status) {
                    "COMPLETED" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Completed",
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Ready • ${formatStorageSize(download.downloadedBytes)}",
                                fontSize = 11.sp,
                                color = Color(0xFF10B981),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    "DOWNLOADING" -> {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Downloading...",
                                    fontSize = 11.sp,
                                    color = CinemaAccent
                                )
                                Text(
                                    text = "${(download.progress * 100).toInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CinemaAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { download.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = CinemaAccent,
                                trackColor = Color(0x335E6AD2)
                            )
                        }
                    }
                    "PAUSED" -> {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Paused",
                                    fontSize = 11.sp,
                                    color = Color(0xFFFBBF24),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${(download.progress * 100).toInt()}%",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFFBBF24)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { download.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color(0xFFFBBF24),
                                trackColor = Color(0x33FBBF24)
                            )
                        }
                    }
                    "RESOLVING" -> {
                        Text(
                            text = "Resolving stream...",
                            fontSize = 11.sp,
                            color = Color(0xFFF59E0B)
                        )
                    }
                    else -> {
                        Text(
                            text = "Download Failed",
                            fontSize = 11.sp,
                            color = Color(0xFFEF4444),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Actions
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (download.status == "COMPLETED") {
                    IconButton(onClick = onPlay) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CinemaAccent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play Offline",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete",
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (download.status == "DOWNLOADING") {
                    IconButton(onClick = onPause) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Pause",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cancel",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else if (download.status == "PAUSED") {
                    IconButton(onClick = onResume) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Resume",
                            tint = CinemaAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete",
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (download.status == "RESOLVING") {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Cancel",
                            tint = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    // Failed
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Retry",
                            tint = CinemaAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete",
                            tint = Color.White.copy(alpha = 0.4f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EnhancedHistoryCard(
    item: WatchHistoryEntity,
    resolvedTitle: String,
    resolvedPoster: String?,
    resolvedEpisode: Int,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onResume),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CinemaElevated),
        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Episode Poster with Duration Badge
            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(96.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF141522))
            ) {
                if (resolvedPoster != null) {
                    AsyncImage(
                        model = resolvedPoster,
                        contentDescription = resolvedTitle,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Play icon overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Details
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                Text(
                    text = resolvedTitle,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Episode $resolvedEpisode",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CinemaAccent
                    )
                    Text(
                        text = "•",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.3f)
                    )
                    Text(
                        text = formatRelativeTime(item.updatedAt),
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.45f)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Progress times
                val progressFraction = if (item.duration > 0) {
                    (item.progressTime / item.duration).coerceIn(0f, 1f)
                } else {
                    0f
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatDuration(item.progressTime)} / ${formatDuration(item.duration)}",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.6f)
                    )
                    if (item.isWatched) {
                        Text(
                            text = "Watched",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                    } else {
                        Text(
                            text = "${(progressFraction * 100).toInt()}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CinemaAccent
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (item.isWatched) Color(0xFF10B981) else CinemaAccent,
                    trackColor = Color(0x335E6AD2)
                )
            }

            // Quick Actions: 1-Tap Resume & Delete
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CinemaAccent.copy(alpha = 0.2f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, CinemaAccent.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable(onClick = onResume)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Resume",
                            tint = CinemaAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Resume",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove",
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(0x22141522)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.5f),
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

// -------------------------------------------------------------------------
// Formatting Helpers
// -------------------------------------------------------------------------

private fun formatDuration(seconds: Float): String {
    val totalSec = seconds.toInt().coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return if (mins >= 60) {
        val hrs = mins / 60
        val remMins = mins % 60
        "%d:%02d:%02d".format(hrs, remMins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    if (timestampMs <= 0) return "Recently"
    val diffMs = System.currentTimeMillis() - timestampMs
    val seconds = diffMs / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24

    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "Yesterday"
        days < 7 -> "${days}d ago"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes.toDouble() / (1024 * 1024)
    return if (mb >= 1024) {
        "%.2f GB".format(mb / 1024.0)
    } else {
        "%.1f MB".format(mb)
    }
}
