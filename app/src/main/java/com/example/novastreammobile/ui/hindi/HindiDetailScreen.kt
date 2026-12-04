package com.example.novastreammobile.ui.hindi

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.download.NovaStreamDownloadService
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.EpisodeRowSkeleton
import com.example.novastreammobile.ui.components.bounceClick
import java.io.File

@Composable
fun HindiDetailScreen(
    item: HindiAnimeItem,
    onBackClick: () -> Unit,
    onPlayEpisode: (
        episodes: List<HindiEpisode>,
        episodeIndex: Int,
        title: String,
        posterUrl: String,
        animeId: String,
        localFilePath: String?
    ) -> Unit,
    viewModel: HindiDetailViewModel = viewModel(key = "hindi_${item.id}")
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    val colors = NovaTheme.colors
    val haptic = LocalHapticFeedback.current
    val detail by viewModel.detail.collectAsState()
    val episodes by viewModel.episodes.collectAsState()
    val selectedSeasonIndex by viewModel.selectedSeasonIndex.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSeasonLoading by viewModel.isSeasonLoading.collectAsState()
    val spoilerFreeMode = remember { UserPreferences.getSpoilerFreeMode(context) }

    val effectiveItem = detail?.item ?: item
    val hindiId = remember(effectiveItem.id) { HindiAnimeRepository.toLibraryId(effectiveItem) }
    val libraryEntry by viewModel.observeLibraryEntry(hindiId).collectAsState(initial = null)
    val downloads by viewModel.observeDownloads(hindiId).collectAsState(initial = emptyList())
    val allHistory by viewModel.allHistory.collectAsState(initial = emptyList())
    val isBookmarked = libraryEntry != null

    LaunchedEffect(item.id) {
        viewModel.load(item)
    }

    val listState = rememberLazyListState()
    val showStickyTopBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 220 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.surface)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // 1. Atmospheric Hero + Overlapping Identity Card
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    ) {
                        AsyncImage(
                            model = effectiveItem.posterUrl,
                            contentDescription = effectiveItem.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0x99000000),
                                            Color(0x33000000),
                                            colors.surface
                                        )
                                    )
                                )
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onBackClick,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x88000000))
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color.White
                                )
                            }

                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleWatchlist(
                                        item = effectiveItem,
                                        genres = detail?.genres.orEmpty(),
                                        totalEpisodes = episodes.size,
                                        currentlyBookmarked = isBookmarked
                                    )
                                    Toast.makeText(
                                        context,
                                        if (isBookmarked) "Removed from Library" else "Added Hindi anime to Library",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0x88000000))
                            ) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                                    contentDescription = "Save to Library",
                                    tint = if (isBookmarked) colors.primary else Color.White
                                )
                            }
                        }
                    }

                    // Identity Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 180.dp, start = 16.dp, end = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AsyncImage(
                                    model = effectiveItem.posterUrl,
                                    contentDescription = effectiveItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(82.dp)
                                        .height(118.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = colors.tertiaryContainer
                                    ) {
                                        Text(
                                            text = "Hindi Dub",
                                            color = colors.onTertiaryContainer,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = effectiveItem.title,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 23.sp
                                    )
                                    val langs = detail?.languages.orEmpty()
                                    if (langs.isNotEmpty()) {
                                        Text(
                                            text = langs.joinToString(" · "),
                                            fontSize = 12.sp,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surfaceContainer,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = if (isLoading) "..." else "${episodes.size}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = if (effectiveItem.isMovie) "Movie" else "Episodes",
                                            fontSize = 11.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surfaceContainer,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = effectiveItem.sourceName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text("Audio Host", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Primary Play CTA, Synopsis & Seasons
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (episodes.isNotEmpty()) {
                        val firstEp = episodes.first()
                        val firstDlId = EpisodeDownloadManager.getDownloadId(hindiId, firstEp.number, firstEp.seasonNumber)
                        val firstDl = downloads.find { it.id == firstDlId }
                        val firstOfflinePath = if (firstDl?.status == "COMPLETED" && File(firstDl.filePath).exists()) firstDl.filePath else null

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayEpisode(
                                    episodes,
                                    0,
                                    effectiveItem.title,
                                    effectiveItem.posterUrl,
                                    hindiId,
                                    firstOfflinePath
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            )
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (effectiveItem.isMovie) "Watch Hindi Movie" else "Watch Ep ${firstEp.number} (Hindi)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    val synopsis = detail?.synopsis
                    if (!synopsis.isNullOrBlank()) {
                        var expanded by remember { mutableStateOf(false) }
                        Text(
                            text = "Storyline",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        Text(
                            text = synopsis,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expanded = !expanded }
                        )
                    }

                    val seasons = detail?.seasons.orEmpty()
                    if (seasons.size > 1) {
                        Text(
                            text = "Seasons (${seasons.size})",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(seasons.size) { idx ->
                                val season = seasons[idx]
                                val isSelected = idx == selectedSeasonIndex
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                                    modifier = Modifier.clickable { viewModel.selectSeason(idx) }
                                ) {
                                    Text(
                                        text = season.label,
                                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurface,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        val activeSeason = seasons.getOrNull(selectedSeasonIndex)
                        if (activeSeason?.isSubOnly == true) {
                            Text(
                                text = "Official Hindi dub is not released for this season yet — streaming available audio.",
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = if (effectiveItem.isMovie) "Stream" else "Episodes (${episodes.size})",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }
            }

            if (isLoading || isSeasonLoading) {
                items(5) {
                    EpisodeRowSkeleton()
                }
            } else if (episodes.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No Hindi episodes found for this season.",
                            color = colors.onSurfaceVariant,
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(episodes.size, key = { idx -> episodes[idx].episodeUrl }) { idx ->
                    val ep = episodes[idx]
                    val dlId = EpisodeDownloadManager.getDownloadId(hindiId, ep.number, ep.seasonNumber)
                    val epDownload = downloads.find { it.id == dlId }
                    val isDownloaded = epDownload?.status == "COMPLETED" && File(epDownload.filePath).exists()
                    val isDownloading = epDownload?.status == "DOWNLOADING" || epDownload?.status == "RESOLVING"

                    val videoId = HindiAnimeRepository.toVideoId(hindiId, ep.seasonNumber, ep.number)
                    val historyEntry = allHistory.find {
                        it.videoId == videoId || (ep.seasonNumber == 1 && it.videoId == "$hindiId-ep${ep.number}")
                    }
                    val isWatched = historyEntry?.isWatched == true
                    val progressRatio = historyEntry?.let {
                        val dur = if (it.duration > 30f) it.duration else 1440f
                        if (it.isWatched) 1f else (it.progressTime / dur).coerceIn(0f, 0.98f)
                    } ?: 0f

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (isWatched) colors.tertiary.copy(alpha = 0.6f) else colors.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .bounceClick {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayEpisode(
                                    episodes,
                                    idx,
                                    effectiveItem.title,
                                    effectiveItem.posterUrl,
                                    hindiId,
                                    if (isDownloaded) epDownload?.filePath else null
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val hideThumbnailSpoiler = spoilerFreeMode && !isWatched && progressRatio <= 0f
                            Box(
                                modifier = Modifier
                                    .width(116.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.surfaceContainer)
                            ) {
                                if (hideThumbnailSpoiler) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(colors.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Filled.VisibilityOff,
                                                contentDescription = "Spoiler hidden",
                                                tint = colors.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "EP ${ep.number}",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else {
                                    AsyncImage(
                                        model = ep.thumbnailUrl ?: effectiveItem.posterUrl,
                                        contentDescription = ep.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.Black.copy(alpha = 0.28f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.72f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.PlayArrow,
                                                contentDescription = "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                                if (progressRatio > 0f) {
                                    LinearProgressIndicator(
                                        progress = { progressRatio },
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(3.5.dp),
                                        color = if (isWatched) colors.tertiary else colors.primary,
                                        trackColor = colors.surfaceContainerHighest
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (effectiveItem.isMovie) "Full Movie"
                                    else if (ep.seasonNumber > 1) "S${ep.seasonNumber} · Ep ${ep.number}"
                                    else "Episode ${ep.number}",
                                    color = if (isWatched) colors.tertiary else colors.primary,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ep.title,
                                    color = colors.onSurface,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                val audioHint = if (detail?.seasons?.getOrNull(selectedSeasonIndex)?.isSubOnly == true) {
                                    "Multi-Audio · HD"
                                } else {
                                    "Hindi Dub · HD"
                                }
                                Text(
                                    text = if (isWatched) "$audioHint · Watched" else audioHint,
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp
                                )
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            when {
                                isDownloaded -> {
                                    IconButton(
                                        onClick = {
                                            onPlayEpisode(
                                                episodes,
                                                idx,
                                                effectiveItem.title,
                                                effectiveItem.posterUrl,
                                                hindiId,
                                                epDownload?.filePath
                                            )
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DownloadDone,
                                            contentDescription = "Play Offline",
                                            tint = colors.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                isDownloading -> {
                                    Box(
                                        modifier = Modifier.size(34.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            progress = { epDownload?.progress ?: 0.1f },
                                            modifier = Modifier.size(18.dp),
                                            color = colors.primary,
                                            strokeWidth = 2.dp
                                        )
                                    }
                                }
                                else -> {
                                    IconButton(
                                        onClick = {
                                            NovaStreamDownloadService.startDownload(
                                                context = context,
                                                animeId = hindiId,
                                                animeTitle = effectiveItem.title,
                                                episodeNumber = ep.number,
                                                posterUrl = ep.thumbnailUrl ?: effectiveItem.posterUrl,
                                                audioLanguage = "hi-IN",
                                                episodePageUrl = ep.episodeUrl,
                                                seasonNumber = ep.seasonNumber
                                            )
                                            Toast.makeText(
                                                context,
                                                "Downloading Hindi Ep ${ep.number}...",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = "Download Hindi Episode",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showStickyTopBar,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = colors.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = colors.onSurface
                            )
                        }
                        Text(
                            text = effectiveItem.title,
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleWatchlist(
                                    item = effectiveItem,
                                    genres = detail?.genres.orEmpty(),
                                    totalEpisodes = episodes.size,
                                    currentlyBookmarked = isBookmarked
                                )
                            }
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                                contentDescription = "Save",
                                tint = if (isBookmarked) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}
