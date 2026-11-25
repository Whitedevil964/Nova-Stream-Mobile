package com.example.novastreammobile.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.novastreammobile.ui.components.bounceClick
import com.example.novastreammobile.ui.components.bounceScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastreammobile.data.api.ApiClient
import com.example.novastreammobile.data.api.EpisodeCountResolver
import com.example.novastreammobile.data.api.JikanAnime
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.download.NovaStreamDownloadService
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

import androidx.activity.compose.BackHandler

@Composable
fun AnimeDetailScreen(
    animeId: String,
    initialTitle: String,
    initialPoster: String,
    onBackClick: () -> Unit,
    onPlayEpisode: (episodeNumber: Int, title: String, alternativeTitle: String?, localFilePath: String?) -> Unit,
    onOpenAnime: ((id: String, title: String, poster: String) -> Unit)? = null,
    viewModel: DetailViewModel = androidx.lifecycle.viewmodel.compose.viewModel(key = "detail_$animeId")
) {
    BackHandler {
        onBackClick()
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    val animeDetails by viewModel.animeDetails.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val resolvedEpisodeCount by viewModel.resolvedEpisodeCount.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()

    LaunchedEffect(animeId) {
        viewModel.loadDetails(animeId, initialTitle)
    }

    val displayTitle = animeDetails?.title_english?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } 
        ?: animeDetails?.title?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) } 
        ?: initialTitle.trim().takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        ?: "Anime Details"

    val romajiTitle = animeDetails?.title?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) && it != displayTitle }

    val displayPoster = animeDetails?.images?.jpg?.large_image_url 
        ?: animeDetails?.images?.jpg?.image_url 
        ?: initialPoster

    val savedAnime by viewModel.getSavedAnimeFlow(animeId).collectAsState(initial = null)
    val isBookmarked = savedAnime != null
    val downloads by viewModel.getDownloadsFlow(animeId, displayTitle).collectAsState(initial = emptyList())
    val historyList by viewModel.getHistoryFlow().collectAsState(initial = emptyList())

    val maxHistoryOrDownloadEp = remember(historyList, downloads, animeId) {
        val maxH = historyList.filter { it.animeId == animeId }.maxOfOrNull { it.episodeNumber } ?: 0
        val maxD = downloads.maxOfOrNull { it.episodeNumber } ?: 0
        maxOf(maxH, maxD)
    }

    val currentSaved = savedAnime
    val currentResolvedCount = resolvedEpisodeCount
    val rawResolvedCount = currentResolvedCount ?: animeDetails?.episodes
    val totalEpisodes = when {
        rawResolvedCount != null && rawResolvedCount > 0 -> maxOf(rawResolvedCount, maxHistoryOrDownloadEp)
        currentSaved != null && currentSaved.totalEpisodes > 0 -> maxOf(currentSaved.totalEpisodes, maxHistoryOrDownloadEp)
        !isLoading -> maxOf(12, maxHistoryOrDownloadEp)
        else -> maxHistoryOrDownloadEp // 0 while still resolving so we don't flash a fake 12
    }

    // Sync database if bookmarked anime has outdated episode count (e.g. previously saved as 12)
    LaunchedEffect(currentResolvedCount, totalEpisodes, currentSaved) {
        if (currentSaved != null && currentResolvedCount != null && currentResolvedCount > 0 && currentSaved.totalEpisodes != totalEpisodes) {
            viewModel.updateAnimeTotalEpisodes(currentSaved, totalEpisodes)
        }
    }

    // Dynamic episode ranges for long series (> 36 episodes)
    val episodeRanges = remember(totalEpisodes) {
        if (totalEpisodes <= 36) {
            emptyList()
        } else {
            val chunkSize = if (totalEpisodes <= 100) 50 else 100
            val list = mutableListOf<EpisodeRange>()
            var start = 1
            while (start <= totalEpisodes) {
                val end = minOf(start + chunkSize - 1, totalEpisodes)
                list.add(EpisodeRange(label = "$start - $end", startEp = start, endEp = end))
                start += chunkSize
            }
            list.add(EpisodeRange(label = "All ($totalEpisodes)", startEp = 1, endEp = totalEpisodes, isAll = true))
            list
        }
    }

    // Default to the range containing user's latest watched or downloaded episode
    var selectedRangeIndex by remember(episodeRanges.size) {
        val targetEp = maxHistoryOrDownloadEp.coerceAtLeast(1)
        val defaultIdx = episodeRanges.indexOfFirst { !it.isAll && targetEp in it.startEp..it.endEp }
        mutableIntStateOf(if (defaultIdx >= 0) defaultIdx else 0)
    }

    val activeRange = episodeRanges.getOrNull(selectedRangeIndex)
    val displayedEpisodes = remember(activeRange, totalEpisodes) {
        if (activeRange == null || activeRange.isAll) {
            (1..totalEpisodes).toList()
        } else {
            (activeRange.startEp..minOf(activeRange.endEp, totalEpisodes)).toList()
        }
    }

    val ratingScore = animeDetails?.score ?: 8.5
    val synopsis = animeDetails?.synopsis ?: "No synopsis available for this title."

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020203))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Hero Header with Gradient Bleed
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp)
                ) {
                    AsyncImage(
                        model = displayPoster,
                        contentDescription = displayTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gradient Scrim
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x80000000),
                                        Color.Transparent,
                                        Color(0xFF020203)
                                    )
                                )
                            )
                    )

                    // Back Button
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(16.dp)
                            .clip(CircleShape)
                            .background(Color(0x80000000))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    // Floating Action Row (Bookmark + Play)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val bookmarkInteraction = remember { MutableInteractionSource() }
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleBookmark(
                                    animeId = animeId,
                                    displayTitle = displayTitle,
                                    displayPoster = displayPoster,
                                    isCurrentlyBookmarked = isBookmarked,
                                    totalEpisodes = totalEpisodes
                                )
                                val msg = if (isBookmarked) "Removed from Library" else "Added to Library!"
                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                            },
                            interactionSource = bookmarkInteraction,
                            modifier = Modifier.bounceScale(bookmarkInteraction),
                            containerColor = CinemaElevated,
                            contentColor = if (isBookmarked) CinemaAccent else Color.White
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) CinemaAccent else Color.White.copy(alpha = 0.6f)
                            )
                        }

                        // Download Ep 1 Button
                        val ep1Download = downloads.find { it.episodeNumber == 1 }
                        val isEp1Downloaded = ep1Download?.status == "COMPLETED" && (ep1Download?.filePath != null && java.io.File(ep1Download.filePath).exists())
                        val isEp1Downloading = ep1Download?.status == "DOWNLOADING" || ep1Download?.status == "RESOLVING"

                        val downloadInteraction = remember { MutableInteractionSource() }
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isEp1Downloaded) {
                                    onPlayEpisode(1, displayTitle, romajiTitle, ep1Download?.filePath)
                                } else if (!isEp1Downloading) {
                                    NovaStreamDownloadService.startDownload(
                                        context = context,
                                        animeId = animeId,
                                        animeTitle = displayTitle,
                                        episodeNumber = 1,
                                        posterUrl = displayPoster,
                                        audioLanguage = com.example.novastreammobile.data.local.UserPreferences.getPreferredAudioLanguage(context)
                                    )
                                    android.widget.Toast.makeText(context, "Downloading Ep 1 in background...", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            interactionSource = downloadInteraction,
                            modifier = Modifier.bounceScale(downloadInteraction),
                            containerColor = if (isEp1Downloaded) Color(0xFF10B981) else CinemaElevated,
                            contentColor = Color.White
                        ) {
                            if (isEp1Downloading) {
                                CircularProgressIndicator(
                                    progress = { ep1Download?.progress ?: 0.1f },
                                    modifier = Modifier.size(22.dp),
                                    color = CinemaAccent,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (isEp1Downloaded) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                    contentDescription = "Download Ep 1"
                                )
                            }
                        }

                        // Play Ep 1 Button
                        val playEp1Interaction = remember { MutableInteractionSource() }
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val path = if (isEp1Downloaded) ep1Download?.filePath else null
                                onPlayEpisode(1, displayTitle, romajiTitle, path)
                            },
                            interactionSource = playEp1Interaction,
                            modifier = Modifier.bounceScale(playEp1Interaction),
                            containerColor = CinemaAccent,
                            contentColor = Color.White
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play Ep 1", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Anime Info Section
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Rating Badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFF59E0B),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = String.format("%.1f", ratingScore),
                                    color = Color(0xFFF59E0B),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }

                        // Episodes count badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CinemaElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                        ) {
                            Text(
                                text = if (totalEpisodes > 0) "$totalEpisodes Episodes" else "Loading...",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        // Status badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CinemaElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                        ) {
                            Text(
                                text = animeDetails?.status ?: "Airing",
                                color = CinemaAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Synopsis",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    var isExpanded by remember { mutableStateOf(false) }
                    Text(
                        text = synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f),
                        maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { isExpanded = !isExpanded }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Text(
                        text = if (totalEpisodes > 0) "Episodes ($totalEpisodes)" else "Episodes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    if (episodeRanges.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(episodeRanges.size) { idx ->
                                val range = episodeRanges[idx]
                                val isSelected = idx == selectedRangeIndex
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (isSelected) CinemaAccent else CinemaElevated,
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isSelected) CinemaAccent else CinemaBorder
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .clickable { selectedRangeIndex = idx }
                                        .bounceClick { selectedRangeIndex = idx }
                                ) {
                                    Text(
                                        text = range.label,
                                        color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Episodes List (Single Line Downward Direction showing anime name & completion status)
            items(displayedEpisodes.size) { index ->
                val epNum = displayedEpisodes[index]
                val downloadForEp = downloads.find { it.episodeNumber == epNum }
                val isDownloaded = downloadForEp?.status == "COMPLETED" && (downloadForEp?.filePath != null && java.io.File(downloadForEp.filePath).exists())
                val isDownloading = downloadForEp?.status == "DOWNLOADING" || downloadForEp?.status == "RESOLVING"
                val epHistory = historyList.find { it.animeId == animeId && it.episodeNumber == epNum }
                val hasProgress = epHistory != null && epHistory.progressTime > 0 && epHistory.duration > 0
                val progressFrac = if (hasProgress) (epHistory!!.progressTime.toFloat() / epHistory.duration.toFloat()).coerceIn(0f, 1f) else 0f
                val isCompleted = epHistory?.isWatched == true || progressFrac >= 0.85f

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        isCompleted -> Color(0x1F10B981)
                        isDownloaded -> Color(0x1810B981)
                        else -> CinemaElevated
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when {
                            isCompleted -> Color(0xFF10B981).copy(alpha = 0.55f)
                            isDownloaded -> Color(0xFF10B981).copy(alpha = 0.35f)
                            else -> CinemaBorder
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 5.dp)
                        .bounceClick {
                            val path = if (isDownloaded) downloadForEp?.filePath else null
                            onPlayEpisode(epNum, displayTitle, romajiTitle, path)
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Thumbnail with Play Icon, Completed Badge & Progress Bar
                        Box(
                            modifier = Modifier
                                .width(96.dp)
                                .height(60.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF14141E))
                        ) {
                            AsyncImage(
                                model = displayPoster,
                                contentDescription = "Episode $epNum",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            // Dark gradient overlay
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color(0xCC020203))
                                        )
                                    )
                            )

                            // Play icon badge in center
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = if (isCompleted) Color(0xFF10B981) else Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            // Top-left COMPLETED banner badge
                            if (isCompleted) {
                                Surface(
                                    shape = RoundedCornerShape(bottomEnd = 7.dp),
                                    color = Color(0xFF10B981),
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Completed",
                                            tint = Color.Black,
                                            modifier = Modifier.size(9.dp)
                                        )
                                        Text(
                                            text = "COMPLETED",
                                            color = Color.Black,
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }
                            }

                            // Progress bar at bottom of thumbnail
                            if (isCompleted) {
                                LinearProgressIndicator(
                                    progress = { 1f },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(3.5.dp),
                                    color = Color(0xFF10B981),
                                    trackColor = Color.Transparent
                                )
                            } else if (hasProgress) {
                                LinearProgressIndicator(
                                    progress = { progressFrac },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(3.dp),
                                    color = CinemaAccent,
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // Anime name and Episode number details
                        Column(
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Episode $epNum",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCompleted) Color(0xFF10B981) else CinemaAccent
                                )

                                if (isCompleted) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF10B981).copy(alpha = 0.2f),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = Color(0xFF10B981),
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Text(
                                                text = "Watched",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF10B981)
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "•",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.4f)
                                    )

                                    Text(
                                        text = if (isDownloaded) "Offline Ready" else "Sub | Dub",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isDownloaded) FontWeight.Medium else FontWeight.Normal,
                                        color = if (isDownloaded) Color(0xFF10B981) else Color.White.copy(alpha = 0.6f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isCompleted && isDownloaded) {
                                    Text(
                                        text = "•",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.4f)
                                    )
                                    Text(
                                        text = "Offline",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFF10B981),
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Actions Row: 1-Tap Watch Toggle + Download Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            // 1. Manual Mark as Watched / Unwatched Toggle
                            val markWatchedInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val newWatched = !isCompleted
                                    viewModel.toggleEpisodeWatched(
                                        animeId = animeId,
                                        displayTitle = displayTitle,
                                        displayPoster = displayPoster,
                                        episodeNumber = epNum,
                                        isCurrentlyCompleted = isCompleted,
                                        currentDuration = epHistory?.duration ?: 1440f
                                    )
                                    android.widget.Toast.makeText(
                                        context,
                                        if (newWatched) "Episode $epNum marked as completed ✓" else "Episode $epNum marked as unwatched",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                },
                                interactionSource = markWatchedInteraction,
                                modifier = Modifier
                                    .size(34.dp)
                                    .bounceScale(markWatchedInteraction)
                            ) {
                                Icon(
                                    imageVector = if (isCompleted) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = if (isCompleted) "Mark as unwatched" else "Mark as completed",
                                    tint = if (isCompleted) Color(0xFF10B981) else Color.White.copy(alpha = 0.35f),
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            // 2. Download / Status Action
                            if (isDownloaded) {
                                Box(
                                    modifier = Modifier.size(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DownloadDone,
                                        contentDescription = "Downloaded",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else if (isDownloading) {
                                Box(
                                    modifier = Modifier.size(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        progress = { downloadForEp?.progress ?: 0.1f },
                                        modifier = Modifier.size(19.dp),
                                        color = CinemaAccent,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        NovaStreamDownloadService.startDownload(
                                            context = context,
                                            animeId = animeId,
                                            animeTitle = displayTitle,
                                            episodeNumber = epNum,
                                            posterUrl = displayPoster,
                                            audioLanguage = com.example.novastreammobile.data.local.UserPreferences.getPreferredAudioLanguage(context)
                                        )
                                        android.widget.Toast.makeText(
                                            context,
                                            "Downloading Episode $epNum in background...",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = "Download Episode $epNum",
                                        tint = Color.White.copy(alpha = 0.55f),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (recommendations.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(28.dp))
                        Text(
                            text = "More Like This",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(recommendations) { rec ->
                                val recPoster = rec.entry.images?.jpg?.large_image_url
                                    ?: rec.entry.images?.jpg?.image_url
                                    ?: ""
                                Column(
                                    modifier = Modifier
                                        .width(115.dp)
                                        .bounceClick {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onOpenAnime?.invoke(
                                                rec.entry.mal_id.toString(),
                                                rec.entry.title,
                                                recPoster
                                            )
                                        }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                                        color = CinemaElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp)
                                    ) {
                                        AsyncImage(
                                            model = recPoster,
                                            contentDescription = rec.entry.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = rec.entry.title,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(36.dp))
                    }
                }
            }
        }
    }

data class EpisodeRange(
    val label: String,
    val startEp: Int,
    val endEp: Int,
    val isAll: Boolean = false
)
