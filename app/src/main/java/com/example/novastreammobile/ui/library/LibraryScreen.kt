package com.example.novastreammobile.ui.library

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.AnimeContextMenuTarget
import com.example.novastreammobile.ui.components.NovaAnimeContextMenu
import com.example.novastreammobile.ui.components.NovaSegmentedTabs
import com.example.novastreammobile.ui.components.bounceClick
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun LibraryScreen(
    onAnimeClick: (id: String, title: String, image: String) -> Unit,
    onPlayOffline: (animeId: String, title: String, episodeNumber: Int, filePath: String) -> Unit = { _: String, _: String, _: Int, _: String -> },
    onPlayLocalVideo: (title: String, videoUri: String, subUri: String?) -> Unit = { _: String, _: String, _: String? -> },
    onPlayEpisode: (animeId: String, title: String, episodeNumber: Int, posterUrl: String?, startPositionMs: Long) -> Unit = { _: String, _: String, _: Int, _: String?, _: Long -> },
    viewModel: LibraryViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val colors = NovaTheme.colors
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val libraryAnimeList by viewModel.libraryAnimeList.collectAsState(initial = emptyList())
    val downloadsList by viewModel.downloadsList.collectAsState(initial = emptyList())
    val historyList by viewModel.historyList.collectAsState(initial = emptyList())

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var watchlistFilter by remember { mutableStateOf("all") }
    var downloadFilter by remember { mutableStateOf("all") }
    var historyFilter by remember { mutableStateOf("all") }
    var sortBy by remember { mutableStateOf("recent") }
    var showSortMenu by remember { mutableStateOf(false) }

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteAllDownloadsDialog by remember { mutableStateOf(false) }
    var showLocalMediaDialog by remember { mutableStateOf(false) }
    var pickedLocalVideoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pickedLocalSubUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val videoPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            pickedLocalVideoUri = uri
        }
    }

    val subPickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            pickedLocalSubUri = uri
        }
    }
    var statusMenuAnime by remember { mutableStateOf<AnimeEntity?>(null) }
    var contextMenuTarget by remember { mutableStateOf<AnimeContextMenuTarget?>(null) }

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

    val filteredDownloads = remember(downloadsList, searchQuery, downloadFilter) {
        downloadsList.filter { dl ->
            val matchesQuery = searchQuery.isBlank() || dl.animeTitle.contains(searchQuery, ignoreCase = true)
            val matchesStatus = when (downloadFilter) {
                "completed" -> dl.status == "COMPLETED"
                "active" -> dl.status != "COMPLETED"
                else -> true
            }
            matchesQuery && matchesStatus
        }
    }

    val filteredHistory = remember(historyList, searchQuery, historyFilter, libraryAnimeList, downloadsList) {
        historyList.filter { item ->
            val resolvedAnimeId = item.animeId.ifBlank { item.videoId.substringBefore("-ep") }
            val matchingAnime = libraryAnimeList.find { it.id == resolvedAnimeId }
            val matchingDownload = downloadsList.find { it.animeId == resolvedAnimeId }
            val title = item.animeTitle.ifBlank {
                matchingAnime?.title ?: matchingDownload?.animeTitle ?: "Episode ${item.videoId}"
            }
            val matchesQuery = searchQuery.isBlank() ||
                title.contains(searchQuery, ignoreCase = true) ||
                item.videoId.contains(searchQuery, ignoreCase = true)
            val isHindi = resolvedAnimeId.startsWith("hindi_") || item.videoId.startsWith("hindi_")
            val progressFrac = if (item.duration > 0f) (item.progressTime / item.duration).coerceIn(0f, 1f) else 0f
            val isCompleted = item.isWatched || progressFrac >= 0.85f
            val matchesFilter = when (historyFilter) {
                "hindi" -> isHindi
                "completed" -> isCompleted
                "in_progress" -> !isCompleted
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val completedDownloads = remember(downloadsList) { downloadsList.filter { it.status == "COMPLETED" } }
    val totalDownloadBytes = remember(completedDownloads) { completedDownloads.sumOf { it.downloadedBytes } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = colors.onSurface
            )

            val activeTabCount = when (selectedTab) {
                0 -> filteredWatchlist.size
                1 -> filteredDownloads.size
                else -> filteredHistory.size
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = colors.surfaceContainerHigh,
                    modifier = Modifier.clickable { showLocalMediaDialog = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = "Open Local Video",
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Local",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = colors.primaryContainer
                ) {
                    Text(
                        text = when (selectedTab) {
                            0 -> "$activeTabCount saved"
                            1 -> "$activeTabCount files"
                            else -> "$activeTabCount sessions"
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onPrimaryContainer
                    )
                }
            }
        }

        if (showLocalMediaDialog) {
            AlertDialog(
                onDismissRequest = { showLocalMediaDialog = false },
                title = { Text("Open Local Video + Subtitles") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Pick any .mp4 / .mkv video from your phone and optionally attach external .srt or .ass subtitles.",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { videoPickerLauncher.launch(arrayOf("video/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pickedLocalVideoUri?.lastPathSegment?.substringAfterLast('/')
                                    ?: "Choose Video (.mp4 / .mkv)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { subPickerLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pickedLocalSubUri?.lastPathSegment?.substringAfterLast('/')
                                    ?: "Optional Subtitle (.srt / .ass)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = pickedLocalVideoUri != null,
                        onClick = {
                            val vUri = pickedLocalVideoUri ?: return@Button
                            val title = vUri.lastPathSegment?.substringAfterLast('/')
                                ?.substringBeforeLast('.') ?: "Local Video"
                            showLocalMediaDialog = false
                            onPlayLocalVideo(title, vUri.toString(), pickedLocalSubUri?.toString())
                        }
                    ) {
                        Text("Play")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLocalMediaDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stitch Segmented Pill Switcher
        NovaSegmentedTabs(
            options = listOf(
                "Watchlist (${libraryAnimeList.size})",
                "Downloads (${downloadsList.size})",
                "History (${historyList.size})"
            ),
            selectedIndex = selectedTab,
            onSelect = { index ->
                if (selectedTab != index) {
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                    selectedTab = index
                }
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Compact Search Bar
        TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp)),
            placeholder = {
                Text(
                    text = when (selectedTab) {
                        0 -> "Filter watchlist..."
                        1 -> "Filter downloads..."
                        else -> "Filter history..."
                    },
                    color = colors.onSurfaceVariant,
                    fontSize = 13.5.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotBlank()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear",
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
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

        Spacer(modifier = Modifier.height(12.dp))

        when (selectedTab) {
            // TAB 0: WATCHLIST
            0 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusFilterChip("All", watchlistFilter == "all") { watchlistFilter = "all" }
                            StatusFilterChip("Watching", watchlistFilter == "watching") { watchlistFilter = "watching" }
                            StatusFilterChip("Plan", watchlistFilter == "plan_to_watch") { watchlistFilter = "plan_to_watch" }
                            StatusFilterChip("Completed", watchlistFilter == "completed") { watchlistFilter = "completed" }
                        }

                        Box {
                            IconButton(
                                onClick = { showSortMenu = !showSortMenu },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Sort,
                                    contentDescription = "Sort",
                                    tint = if (sortBy != "recent") colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                modifier = Modifier.background(colors.surfaceContainerHigh)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Recently Updated", color = colors.onSurface, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "recent") Icon(Icons.Filled.Check, null, tint = colors.primary) },
                                    onClick = { sortBy = "recent"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Title (A-Z)", color = colors.onSurface, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "title") Icon(Icons.Filled.Check, null, tint = colors.primary) },
                                    onClick = { sortBy = "title"; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Progress", color = colors.onSurface, fontSize = 13.sp) },
                                    leadingIcon = { if (sortBy == "progress") Icon(Icons.Filled.Check, null, tint = colors.primary) },
                                    onClick = { sortBy = "progress"; showSortMenu = false }
                                )
                            }
                        }
                    }

                    if (filteredWatchlist.isEmpty()) {
                        EmptyState(
                            icon = Icons.Filled.Movie,
                            title = if (searchQuery.isNotBlank()) "No matches for \"$searchQuery\"" else "Your watchlist is empty",
                            subtitle = if (searchQuery.isNotBlank()) "Try another search or status filter." else "Open any anime and tap Save to add it here."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(filteredWatchlist, key = { it.id }) { anime ->
                                val isHindi = anime.id.startsWith("hindi_") || anime.provider?.startsWith("hindi_meta:") == true
                                EnhancedLibraryCard(
                                    anime = anime,
                                    onClick = { onAnimeClick(anime.id, anime.title, anime.poster ?: "") },
                                    onLongClick = {
                                        val decodedHindi = if (isHindi) {
                                            com.example.novastreammobile.data.hindi.HindiAnimeRepository.decodeProviderMeta(anime.provider)
                                                ?: com.example.novastreammobile.data.local.UserPreferences.getHindiItemMeta(context, anime.id)
                                        } else null
                                        contextMenuTarget = AnimeContextMenuTarget(
                                            animeId = anime.id,
                                            title = anime.title,
                                            subtitle = if (anime.totalEpisodes > 0) "Ep ${anime.watchedEpisodes}/${anime.totalEpisodes}" else "In Watchlist",
                                            posterUrl = anime.poster,
                                            totalEpisodes = anime.totalEpisodes,
                                            isHindi = isHindi,
                                            hindiItem = decodedHindi
                                        )
                                    },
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
                            subtitle = "Save episodes from an anime detail page to watch offline."
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            item {
                                StorageSummaryCard(
                                    episodeCount = completedDownloads.size,
                                    totalBytes = totalDownloadBytes,
                                    onDeleteAll = { showDeleteAllDownloadsDialog = true }
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusFilterChip("All", downloadFilter == "all") { downloadFilter = "all" }
                                    StatusFilterChip("Ready", downloadFilter == "completed") { downloadFilter = "completed" }
                                    StatusFilterChip("Active / Failed", downloadFilter == "active") { downloadFilter = "active" }
                                }
                            }
                            if (filteredDownloads.isEmpty()) {
                                item {
                                    EmptyState(
                                        icon = Icons.Filled.SearchOff,
                                        title = "No matching downloads",
                                        subtitle = "Clear your filter to see all saved episodes."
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
                                        onPause = { EpisodeDownloadManager.pauseDownload(context, download.id) },
                                        onResume = { EpisodeDownloadManager.resumeDownload(context, download.id) },
                                        onCancel = { EpisodeDownloadManager.cancelDownload(context, download.id) },
                                        onDelete = { EpisodeDownloadManager.deleteDownload(context, download.id) },
                                        onRetry = {
                                            val seasonNum = EpisodeDownloadManager.parseSeasonFromDownloadId(download.id)
                                            val pageHint = com.example.novastreammobile.data.local.UserPreferences.getDownloadPageHint(context, download.id)
                                            NovaStreamDownloadService.startDownload(
                                                context = context,
                                                animeId = download.animeId,
                                                animeTitle = download.animeTitle,
                                                episodeNumber = download.episodeNumber,
                                                posterUrl = download.posterUrl,
                                                audioLanguage = if (download.animeId.startsWith("hindi_")) "hi-IN" else com.example.novastreammobile.data.local.UserPreferences.getPreferredAudioLanguage(context),
                                                episodePageUrl = pageHint,
                                                seasonNumber = seasonNum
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
                            subtitle = "Episodes you watch automatically save your progress here."
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusFilterChip("All", historyFilter == "all") { historyFilter = "all" }
                            StatusFilterChip("Completed", historyFilter == "completed") { historyFilter = "completed" }
                            StatusFilterChip("In Progress", historyFilter == "in_progress") { historyFilter = "in_progress" }
                            StatusFilterChip("Hindi", historyFilter == "hindi") { historyFilter = "hindi" }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filteredHistory.size} watched",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                            TextButton(
                                onClick = { showClearHistoryDialog = true },
                                colors = ButtonDefaults.textButtonColors(contentColor = colors.error)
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
                                title = "No history matches",
                                subtitle = "Try clearing your search or status filter."
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 28.dp)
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

    // Status Change Dialog
    statusMenuAnime?.let { anime ->
        AlertDialog(
            onDismissRequest = { statusMenuAnime = null },
            containerColor = colors.surfaceContainerLow,
            title = {
                Text(
                    text = anime.title,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Watch status:", color = colors.onSurfaceVariant, fontSize = 13.sp)

                    listOf(
                        "watching" to "Watching",
                        "plan_to_watch" to "Plan to Watch",
                        "completed" to "Completed"
                    ).forEach { (statusKey, label) ->
                        val isSelected = anime.status.equals(statusKey, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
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
                                    color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.Check,
                                        contentDescription = "Selected",
                                        tint = colors.onPrimaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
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
                                tint = colors.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Remove from Library",
                                color = colors.error,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { statusMenuAnime = null }) {
                    Text("Close", color = colors.onSurface)
                }
            }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Clear Watch History?", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Text(
                    "This erases your watch positions and recently played log. Your Watchlist is kept safe.",
                    color = colors.onSurfaceVariant,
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
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = Color.White),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text("Clear All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = colors.onSurface)
                }
            }
        )
    }

    if (showDeleteAllDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDownloadsDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Delete All Downloads?", fontWeight = FontWeight.Bold, color = colors.onSurface) },
            text = {
                Text(
                    "This deletes all ${completedDownloads.size} saved episodes (${formatStorageSize(totalDownloadBytes)}) from your device.",
                    color = colors.onSurfaceVariant,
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
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = Color.White),
                    shape = RoundedCornerShape(99.dp)
                ) {
                    Text("Delete All", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDownloadsDialog = false }) {
                    Text("Cancel", color = colors.onSurface)
                }
            }
        )
    }

    contextMenuTarget?.let { target ->
        NovaAnimeContextMenu(
            target = target,
            onDismiss = { contextMenuTarget = null },
            onOpenDetails = { onAnimeClick(target.animeId, target.title, target.posterUrl.orEmpty()) },
            onPlayEpisode = { ep, seekMs ->
                onPlayEpisode(target.animeId, target.title, ep, target.posterUrl, seekMs)
            }
        )
    }
}

@Composable
fun StatusFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = NovaTheme.colors
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
        modifier = Modifier.bounceClick(onClick = onClick)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface
        )
    }
}

@Composable
fun EnhancedLibraryCard(
    anime: AnimeEntity,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onStatusClick: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = NovaTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(onLongClick = onLongClick, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = anime.poster,
                contentDescription = anime.title,
                modifier = Modifier
                    .width(64.dp)
                    .height(92.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = anime.title.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime",
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 14.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                val (statusLabel, badgeBg, badgeFg) = when (anime.status.lowercase()) {
                    "watching" -> Triple("Watching", colors.primaryContainer, colors.onPrimaryContainer)
                    "completed" -> Triple("Completed", colors.tertiaryContainer, colors.onTertiaryContainer)
                    else -> Triple("Plan to Watch", colors.surfaceContainerHigh, colors.onSurfaceVariant)
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = badgeBg,
                        modifier = Modifier.clickable(onClick = onStatusClick)
                    ) {
                        Text(
                            text = statusLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    val isHindiItem = anime.id.startsWith("hindi_") || anime.provider?.startsWith("hindi_meta:") == true
                    if (isHindiItem) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = colors.secondaryContainer
                        ) {
                            Text(
                                text = "Hindi",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                val progressFraction = if (anime.totalEpisodes > 0) {
                    (anime.watchedEpisodes.toFloat() / anime.totalEpisodes).coerceIn(0f, 1f)
                } else 0f
                val remainingEps = if (anime.totalEpisodes > 0) (anime.totalEpisodes - anime.watchedEpisodes).coerceAtLeast(0) else 0
                val remainingLabel = if (anime.totalEpisodes > 0 && remainingEps > 0) {
                    formatRemainingWatchTime(remainingEps)
                } else null

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (anime.totalEpisodes > 0) "Ep ${anime.watchedEpisodes} / ${anime.totalEpisodes}" else "Ep ${anime.watchedEpisodes}",
                        fontSize = 11.5.sp,
                        color = colors.onSurfaceVariant
                    )
                    if (anime.totalEpisodes > 0) {
                        Text(
                            text = "${(progressFraction * 100).toInt()}%",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.primary
                        )
                    }
                }

                if (remainingLabel != null) {
                    Text(
                        text = remainingLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = colors.onSurfaceVariant.copy(alpha = 0.85f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = colors.primary,
                    trackColor = colors.surfaceContainerHighest
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onStatusClick, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Manage",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Remove",
                        tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * #271: Computes formatted remaining watch time pill (e.g. "7 eps left · ~2h 48m").
 */
internal fun formatRemainingWatchTime(remainingEpisodes: Int, minutesPerEpisode: Int = 24): String {
    if (remainingEpisodes <= 0) return "Completed"
    val totalMins = remainingEpisodes * minutesPerEpisode
    val hours = totalMins / 60
    val mins = totalMins % 60
    val epWord = if (remainingEpisodes == 1) "1 ep left" else "$remainingEpisodes eps left"
    val timeText = when {
        hours > 0 && mins > 0 -> "~${hours}h ${mins}m"
        hours > 0 -> "~${hours}h"
        else -> "~${mins}m"
    }
    return "$epWord · $timeText"
}

@Composable
fun StorageSummaryCard(
    episodeCount: Int,
    totalBytes: Long,
    onDeleteAll: () -> Unit
) {
    val colors = NovaTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SdStorage,
                            contentDescription = null,
                            tint = colors.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Offline Storage",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "$episodeCount saved episodes",
                            fontSize = 12.sp,
                            color = colors.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = formatStorageSize(totalBytes),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.primary
                )
            }

            if (episodeCount > 0) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDeleteAll,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.error),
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
    val colors = NovaTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(60.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceContainer)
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
                            tint = colors.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = download.animeTitle.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } ?: "Unknown Anime",
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val isHindiDownload = download.animeId.startsWith("hindi_")
                val dlSeason = EpisodeDownloadManager.parseSeasonFromDownloadId(download.id)
                val audioBadge = if (isHindiDownload) "HINDI" else download.audioDisplayBadge()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isHindiDownload && dlSeason > 1) "S$dlSeason · Ep ${download.episodeNumber}" else "Ep ${download.episodeNumber}",
                        fontWeight = FontWeight.Medium,
                        color = if (isHindiDownload) colors.tertiary else colors.primary,
                        fontSize = 12.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when (audioBadge) {
                            "HINDI" -> colors.tertiaryContainer
                            "DUB" -> colors.secondaryContainer
                            else -> colors.primaryContainer
                        }
                    ) {
                        Text(
                            text = audioBadge,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = when (audioBadge) {
                                "HINDI" -> colors.onTertiaryContainer
                                "DUB" -> colors.onSecondaryContainer
                                else -> colors.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                when (download.status) {
                    "COMPLETED" -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Ready",
                                tint = colors.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Ready · ${formatStorageSize(download.downloadedBytes)}",
                                fontSize = 11.5.sp,
                                color = colors.tertiary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    "DOWNLOADING" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Downloading · ${(download.progress * 100).toInt()}%",
                                fontSize = 11.sp,
                                color = colors.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { download.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = colors.primary,
                                trackColor = colors.surfaceContainerHighest
                            )
                        }
                    }
                    "PAUSED" -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Paused · ${(download.progress * 100).toInt()}%",
                                fontSize = 11.sp,
                                color = colors.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { download.progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = colors.secondary,
                                trackColor = colors.surfaceContainerHighest
                            )
                        }
                    }
                    "RESOLVING" -> {
                        Text("Preparing stream...", fontSize = 11.sp, color = colors.secondary)
                    }
                    else -> {
                        Text("Download failed", fontSize = 11.sp, color = colors.error, fontWeight = FontWeight.Medium)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                when (download.status) {
                    "COMPLETED" -> {
                        IconButton(onClick = onPlay) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play Offline",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    "DOWNLOADING" -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Filled.Pause, contentDescription = "Pause", tint = colors.secondary)
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = colors.onSurfaceVariant)
                        }
                    }
                    "PAUSED" -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = colors.primary)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = colors.onSurfaceVariant)
                        }
                    }
                    "RESOLVING" -> {
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel", tint = colors.onSurfaceVariant)
                        }
                    }
                    else -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Retry", tint = colors.primary)
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = colors.onSurfaceVariant)
                        }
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
    val colors = NovaTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onResume),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(86.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceContainer)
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
                            tint = colors.onSurfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolvedTitle,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(3.dp))

                val isHindiHistory = item.animeId.startsWith("hindi_") || item.videoId.startsWith("hindi_")
                val histSeason = Regex("""-s(\d+)-ep\d+$""").find(item.videoId)?.groupValues?.get(1)?.toIntOrNull() ?: 1
                val epLabel = if (isHindiHistory && histSeason > 1) "S$histSeason · Ep $resolvedEpisode · Hindi" else if (isHindiHistory) "Ep $resolvedEpisode · Hindi" else "Ep $resolvedEpisode"

                Text(
                    text = "$epLabel · ${formatRelativeTime(item.updatedAt)}",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isHindiHistory) colors.tertiary else colors.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                val progressFraction = if (item.duration > 0) (item.progressTime / item.duration).coerceIn(0f, 1f) else 0f

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${formatDuration(item.progressTime)} / ${formatDuration(item.duration)}",
                        fontSize = 11.sp,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = if (item.isWatched) "Watched" else "${(progressFraction * 100).toInt()}%",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isWatched) colors.tertiary else colors.primary
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = if (item.isWatched) colors.tertiary else colors.primary,
                    trackColor = colors.surfaceContainerHighest
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable(onClick = onResume),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "Resume",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Remove",
                        tint = colors.onSurfaceVariant,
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
    val colors = NovaTheme.colors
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
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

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
