package com.example.novastreammobile.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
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
import coil.compose.AsyncImage
import com.example.novastreammobile.data.download.NovaStreamDownloadService
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.NovaPosterCard
import com.example.novastreammobile.ui.components.NovaSectionHeader
import com.example.novastreammobile.ui.components.NovaSegmentedTabs
import com.example.novastreammobile.ui.components.EpisodeRowSkeleton
import com.example.novastreammobile.ui.components.bounceClick
import com.example.novastreammobile.ui.components.bounceScale
import java.io.File

@Composable
fun AnimeDetailScreen(
    animeId: String,
    initialTitle: String,
    initialPoster: String,
    onBackClick: () -> Unit,
    onPlayEpisode: (episodeNumber: Int, title: String, alternativeTitle: String?, localFilePath: String?) -> Unit,
    onOpenAnime: ((id: String, title: String, poster: String) -> Unit)? = null,
    onSwitchToHindi: ((com.example.novastreammobile.data.hindi.HindiAnimeItem) -> Unit)? = null,
    viewModel: DetailViewModel = androidx.lifecycle.viewmodel.compose.viewModel(key = "detail_$animeId")
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    val colors = NovaTheme.colors
    val haptic = LocalHapticFeedback.current

    val animeDetails by viewModel.animeDetails.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val resolvedEpisodeCount by viewModel.resolvedEpisodeCount.collectAsState()
    val recommendations by viewModel.recommendations.collectAsState()
    val watchOrder by viewModel.watchOrder.collectAsState()
    val watchOrderLoading by viewModel.watchOrderLoading.collectAsState()
    var watchOrderFilter by remember(animeId) { mutableStateOf("all") }

    var preferredAudio by remember { mutableStateOf(UserPreferences.getPreferredAudioLanguage(context)) }
    val spoilerFreeMode = remember { UserPreferences.getSpoilerFreeMode(context) }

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
        else -> maxHistoryOrDownloadEp
    }

    LaunchedEffect(currentResolvedCount, totalEpisodes, currentSaved) {
        if (currentSaved != null && currentResolvedCount != null && currentResolvedCount > 0 && currentSaved.totalEpisodes != totalEpisodes) {
            viewModel.updateAnimeTotalEpisodes(currentSaved, totalEpisodes)
        }
    }

    // Smart target episode to Resume or Start
    val resumeEp = remember(historyList, animeId, totalEpisodes) {
        val watchedForAnime = historyList.filter { it.animeId == animeId }
        val inProgress = watchedForAnime.filter { !it.isWatched && it.progressTime > 10f }.maxByOrNull { it.updatedAt }
        if (inProgress != null) {
            inProgress.episodeNumber
        } else {
            val maxWatched = watchedForAnime.filter { it.isWatched }.maxOfOrNull { it.episodeNumber } ?: 0
            if (maxWatched > 0 && maxWatched < totalEpisodes.coerceAtLeast(maxWatched)) maxWatched + 1 else 1
        }
    }

    val arcGuide = remember(animeId, displayTitle, totalEpisodes) {
        val raw = com.example.novastreammobile.data.api.ArcFillerGuide.getGuide(animeId.toIntOrNull(), displayTitle)
        if (totalEpisodes > 0) {
            raw.copy(arcs = raw.arcs.filter { it.startEp <= totalEpisodes }.map { it.copy(endEp = minOf(it.endEp, totalEpisodes)) })
        } else raw
    }
    var selectedArcIndex by remember(animeId) { mutableStateOf<Int?>(null) }
    var skipFiller by remember(animeId) { mutableStateOf(false) }

    val arcScopedRange = remember(selectedArcIndex, arcGuide, totalEpisodes) {
        val arc = selectedArcIndex?.let { arcGuide.arcs.getOrNull(it) }
        if (arc != null) arc.startEp..minOf(arc.endEp, totalEpisodes) else 1..totalEpisodes
    }
    val arcEpisodeCount = (arcScopedRange.last - arcScopedRange.first + 1).coerceAtLeast(0)

    val episodeRanges = remember(arcScopedRange, arcEpisodeCount) {
        if (arcEpisodeCount <= 36) {
            emptyList()
        } else {
            val chunkSize = if (arcEpisodeCount <= 100) 50 else 100
            val list = mutableListOf<EpisodeRange>()
            var start = arcScopedRange.first
            while (start <= arcScopedRange.last) {
                val end = minOf(start + chunkSize - 1, arcScopedRange.last)
                list.add(EpisodeRange(label = "$start - $end", startEp = start, endEp = end))
                start += chunkSize
            }
            list.add(EpisodeRange(label = "All ($arcEpisodeCount)", startEp = arcScopedRange.first, endEp = arcScopedRange.last, isAll = true))
            list
        }
    }

    var selectedRangeIndex by remember(episodeRanges.size, selectedArcIndex) {
        val targetEp = maxHistoryOrDownloadEp.coerceAtLeast(1)
        val defaultIdx = episodeRanges.indexOfFirst { !it.isAll && targetEp in it.startEp..it.endEp }
        mutableIntStateOf(if (defaultIdx >= 0) defaultIdx else 0)
    }

    val activeRange = episodeRanges.getOrNull(selectedRangeIndex)
    val displayedEpisodes = remember(activeRange, arcScopedRange, skipFiller, arcGuide) {
        val rawRange = if (activeRange == null || activeRange.isAll) {
            arcScopedRange.toList()
        } else {
            (activeRange.startEp..minOf(activeRange.endEp, arcScopedRange.last)).toList()
        }
        if (skipFiller && arcGuide.fillerEpisodes.isNotEmpty()) {
            rawRange.filterNot { it in arcGuide.fillerEpisodes }
        } else {
            rawRange
        }
    }

    val ratingScore = animeDetails?.score ?: 8.5
    val synopsis = animeDetails?.synopsis ?: "No synopsis available for this title."
    val listState = rememberLazyListState()
    val showStickyTopBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 220 }
    }
    var showMarkAllDialog by remember { mutableStateOf(false) }

    val shareAnime: () -> Unit = {
        val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                android.content.Intent.EXTRA_TEXT,
                "Watch $displayTitle on NovaStream Mobile!\nnovastream://anime/$animeId"
            )
        }
        context.startActivity(android.content.Intent.createChooser(shareIntent, "Share Anime"))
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
            // 1. Atmospheric Backdrop + Overlapping Cinema Identity Card
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Backdrop image
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                    ) {
                        AsyncImage(
                            model = displayPoster,
                            contentDescription = displayTitle,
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

                        // Back & Top Action Bar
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
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.toggleBookmark(
                                            animeId = animeId,
                                            displayTitle = displayTitle,
                                            displayPoster = displayPoster,
                                            isCurrentlyBookmarked = isBookmarked,
                                            totalEpisodes = totalEpisodes
                                        )
                                        android.widget.Toast.makeText(
                                            context,
                                            if (isBookmarked) "Removed from Library" else "Saved to Watchlist",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0x88000000))
                                ) {
                                    Icon(
                                        imageVector = if (isBookmarked) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                                        contentDescription = "Save to Watchlist",
                                        tint = if (isBookmarked) colors.primary else Color.White
                                    )
                                }
                                IconButton(
                                    onClick = shareAnime,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0x88000000))
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = "Share",
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Floating Stitch Cinema Identity Card overlapping backdrop
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 186.dp, start = 16.dp, end = 16.dp)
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
                                    model = displayPoster,
                                    contentDescription = displayTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(84.dp)
                                        .height(122.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = colors.tertiaryContainer
                                        ) {
                                            Text(
                                                text = animeDetails?.status ?: "Anime",
                                                color = colors.onTertiaryContainer,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                            )
                                        }
                                        val nextAtSec = animeDetails?.nextAiringAtSec
                                        val nextEpNo = animeDetails?.nextAiringEpisode
                                        val countdownText = remember(nextAtSec, nextEpNo) {
                                            val epoch = nextAtSec ?: return@remember null
                                            val diffMin = (epoch - System.currentTimeMillis() / 1000L) / 60L
                                            if (diffMin <= 0L) return@remember null
                                            val d = diffMin / 1440L
                                            val h = (diffMin % 1440L) / 60L
                                            val m = diffMin % 60L
                                            val dur = when {
                                                d > 0L -> "${d}d ${h}h"
                                                h > 0L -> "${h}h ${m}m"
                                                else -> "${m.coerceAtLeast(1L)}m"
                                            }
                                            if (nextEpNo != null) "⏱ Ep $nextEpNo in $dur" else "⏱ Airs in $dur"
                                        }
                                        if (!countdownText.isNullOrBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = Color(0x2910B981),
                                                border = BorderStroke(1.dp, Color(0x6610B981))
                                            ) {
                                                Text(
                                                    text = countdownText,
                                                    color = Color(0xFF34D399),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = displayTitle,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = colors.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 23.sp
                                    )
                                    val subtitleMeta = romajiTitle ?: animeDetails?.type.orEmpty()
                                    if (subtitleMeta.isNotEmpty()) {
                                        Text(
                                            text = subtitleMeta,
                                            fontSize = 12.sp,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            // 3-Metric Bento Strip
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
                                            text = "★ ${String.format(java.util.Locale.US, "%.1f", ratingScore)}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.secondary
                                        )
                                        Text("Rating", fontSize = 11.sp, color = colors.onSurfaceVariant)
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
                                            text = if (totalEpisodes > 0) "$totalEpisodes" else "...",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.onSurface
                                        )
                                        Text("Episodes", fontSize = 11.sp, color = colors.onSurfaceVariant)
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
                                            text = "1080p",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = colors.primary
                                        )
                                        Text("Quality", fontSize = 11.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Audio Track Switcher + Primary Play / Save Action Row
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NovaSegmentedTabs(
                        options = listOf("Japanese (Sub)", "English (Dub)"),
                        selectedIndex = if (preferredAudio == UserPreferences.AUDIO_DUB) 1 else 0,
                        onSelect = { idx ->
                            val nextLang = if (idx == 1) UserPreferences.AUDIO_DUB else UserPreferences.AUDIO_SUB
                            preferredAudio = nextLang
                            UserPreferences.setPreferredAudioLanguage(context, nextLang)
                        }
                    )

                    var hindiMatch by remember(displayTitle) {
                        mutableStateOf<com.example.novastreammobile.data.hindi.HindiAnimeItem?>(null)
                    }
                    LaunchedEffect(displayTitle) {
                        if (displayTitle.isNotBlank()) {
                            hindiMatch = runCatching {
                                com.example.novastreammobile.data.hindi.HindiAnimeRepository.searchHindiAnime(displayTitle).firstOrNull()
                            }.getOrNull()
                        }
                    }
                    if (hindiMatch != null && onSwitchToHindi != null) {
                        OutlinedButton(
                            onClick = { hindiMatch?.let { onSwitchToHindi(it) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "🇮🇳 Also Available in Hindi Dub →",
                                color = Color(0xFFFBBF24),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    val resumeDl = downloads.find { it.episodeNumber == resumeEp }
                    val isResumeDownloaded = resumeDl?.status == "COMPLETED" && resumeDl.filePath != null && File(resumeDl.filePath).exists()
                    val isResumeDownloading = resumeDl?.status == "DOWNLOADING" || resumeDl?.status == "RESOLVING"

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val path = if (isResumeDownloaded) resumeDl?.filePath else null
                                onPlayEpisode(resumeEp, displayTitle, romajiTitle, path)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(99.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            )
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (resumeEp > 1) "Resume Ep $resumeEp" else "Watch Episode 1",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isResumeDownloaded) {
                                    onPlayEpisode(resumeEp, displayTitle, romajiTitle, resumeDl?.filePath)
                                } else if (!isResumeDownloading) {
                                    NovaStreamDownloadService.startDownload(
                                        context = context,
                                        animeId = animeId,
                                        animeTitle = displayTitle,
                                        episodeNumber = resumeEp,
                                        posterUrl = displayPoster,
                                        audioLanguage = preferredAudio
                                    )
                                    android.widget.Toast.makeText(
                                        context,
                                        "Downloading Ep $resumeEp in background...",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier.height(48.dp),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            if (isResumeDownloading) {
                                CircularProgressIndicator(
                                    progress = { resumeDl?.progress ?: 0.1f },
                                    modifier = Modifier.size(18.dp),
                                    color = colors.primary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = if (isResumeDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                    contentDescription = "Download",
                                    tint = if (isResumeDownloaded) colors.tertiary else colors.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isResumeDownloaded) "Offline" else "Save",
                                color = colors.onSurface,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                        }
                    }

                    // Storyline
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Storyline",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        var isExpanded by remember { mutableStateOf(false) }
                        Text(
                            text = synopsis,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = colors.onSurfaceVariant,
                            maxLines = if (isExpanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { isExpanded = !isExpanded }
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Chronological Watch Order Roadmap (above Episodes, collapsed by default)
                    if (watchOrderLoading || (watchOrder?.items?.isNotEmpty() == true)) {
                        var watchOrderExpanded by remember(animeId) { mutableStateOf(false) }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surfaceContainer,
                                border = BorderStroke(1.dp, colors.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { watchOrderExpanded = !watchOrderExpanded }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Chronological Watch Order",
                                            fontSize = 15.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurface
                                        )
                                        Text(
                                            text = watchOrder?.let { wo ->
                                                "${wo.total} entries · ${wo.canonCount} Canon · ${wo.movieCount} Movies · Tap to ${if (watchOrderExpanded) "hide" else "view"}"
                                            } ?: "Loading franchise timeline...",
                                            fontSize = 11.5.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (watchOrderExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                        contentDescription = if (watchOrderExpanded) "Collapse Watch Order" else "Expand Watch Order",
                                        tint = colors.onSurfaceVariant
                                    )
                                }
                            }

                            if (watchOrderExpanded) {
                                val filterOptions = listOf(
                                    "all" to "All",
                                    "canon" to "Canon Only",
                                    "main" to "Main Story",
                                    "movies" to "Movies"
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(filterOptions) { (fid, flabel) ->
                                        val active = watchOrderFilter == fid
                                        FilterChip(
                                            selected = active,
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                watchOrderFilter = fid
                                            },
                                            label = {
                                                Text(
                                                    text = flabel,
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.primary,
                                                selectedLabelColor = colors.onPrimary,
                                                containerColor = colors.surfaceContainer,
                                                labelColor = colors.onSurfaceVariant
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = active,
                                                borderColor = colors.outlineVariant,
                                                selectedBorderColor = colors.primary
                                            )
                                        )
                                    }
                                }

                                if (watchOrderLoading && watchOrder == null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primary
                                        )
                                        Text(
                                            text = "Building chronological franchise roadmap...",
                                            fontSize = 12.sp,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    val filteredItems = (watchOrder?.items ?: emptyList()).filter { item ->
                                        when (watchOrderFilter) {
                                            "canon" -> item.isCanon
                                            "main" -> item.category == "main_story"
                                            "movies" -> item.format == "MOVIE"
                                            else -> true
                                        }
                                    }
                                    if (filteredItems.isEmpty()) {
                                        Text(
                                            text = "No entries match this filter.",
                                            fontSize = 12.sp,
                                            color = colors.onSurfaceVariant,
                                            modifier = Modifier.padding(vertical = 6.dp)
                                        )
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            filteredItems.forEach { item ->
                                                val badgeColor = when (item.category) {
                                                    "main_story" -> Color(0xFF10B981)
                                                    "canon_movie" -> Color(0xFFF59E0B)
                                                    "side_movie" -> Color(0xFF6366F1)
                                                    else -> Color(0xFF64748B)
                                                }
                                                val badgeLabel = when (item.category) {
                                                    "main_story" -> "CANON"
                                                    "canon_movie" -> "CANON MOVIE"
                                                    "side_movie" -> "OPTIONAL MOVIE"
                                                    else -> "SIDE STORY"
                                                }
                                                val stepCircleColor = if (item.isCurrent) colors.primary else badgeColor

                                                Surface(
                                                    shape = RoundedCornerShape(14.dp),
                                                    color = if (item.isCurrent) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainer,
                                                    border = BorderStroke(
                                                        width = if (item.isCurrent) 1.5.dp else 1.dp,
                                                        color = if (item.isCurrent) colors.primary else colors.outlineVariant
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .clickable(enabled = !item.isCurrent) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onOpenAnime?.invoke(
                                                                item.malId.toString(),
                                                                item.title,
                                                                item.poster
                                                            )
                                                        }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(10.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(26.dp)
                                                                .clip(CircleShape)
                                                                .background(stepCircleColor.copy(alpha = 0.18f))
                                                                .border(1.dp, stepCircleColor, CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "${item.step}",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = stepCircleColor
                                                            )
                                                        }

                                                        AsyncImage(
                                                            model = item.poster,
                                                            contentDescription = item.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .width(44.dp)
                                                                .height(62.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(colors.surfaceContainerHigh)
                                                        )

                                                        Column(
                                                            modifier = Modifier.weight(1f),
                                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                                        ) {
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Surface(
                                                                    shape = RoundedCornerShape(4.dp),
                                                                    color = badgeColor.copy(alpha = 0.16f)
                                                                ) {
                                                                    Text(
                                                                        text = badgeLabel,
                                                                        fontSize = 9.sp,
                                                                        fontWeight = FontWeight.ExtraBold,
                                                                        color = badgeColor,
                                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                                    )
                                                                }
                                                                if (item.isCurrent) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(4.dp),
                                                                        color = colors.primary
                                                                    ) {
                                                                        Text(
                                                                            text = "CURRENT",
                                                                            fontSize = 9.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = colors.onPrimary,
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                                        )
                                                                    }
                                                                }
                                                                if (item.isUpcoming) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(4.dp),
                                                                        color = Color(0xFF8B5CF6).copy(alpha = 0.2f)
                                                                    ) {
                                                                        Text(
                                                                            text = "COMING SOON",
                                                                            fontSize = 9.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = Color(0xFFA78BFA),
                                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }

                                                            Text(
                                                                text = item.title,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.onSurface,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )

                                                            val metaParts = buildList {
                                                                add(item.format)
                                                                item.episodes?.let { add("$it eps") }
                                                                item.year?.let { add("$it") }
                                                                item.score?.let { add("★ $it") }
                                                            }.joinToString(" · ")

                                                            if (metaParts.isNotEmpty()) {
                                                                Text(
                                                                    text = metaParts,
                                                                    fontSize = 10.5.sp,
                                                                    color = colors.onSurfaceVariant
                                                                )
                                                            }

                                                            Text(
                                                                text = "⏱ ${item.watchAfter}",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                color = colors.primary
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

                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    // Episodes Header + Mark All Watched
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (totalEpisodes > 0) "Episodes ($totalEpisodes)" else "Episodes",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface
                        )
                        if (totalEpisodes > 0) {
                            TextButton(
                                onClick = { showMarkAllDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Mark All Watched",
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (arcGuide.fillerEpisodes.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (skipFiller) Color(0x2E10B981) else colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (skipFiller) Color(0xFF10B981) else colors.outlineVariant),
                            modifier = Modifier.bounceClick { skipFiller = !skipFiller }
                        ) {
                            Text(
                                text = if (skipFiller) "✓ Skipping ${arcGuide.fillerEpisodes.size} Fillers" else "Skip ${arcGuide.fillerEpisodes.size} Fillers",
                                color = if (skipFiller) Color(0xFF34D399) else colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (arcGuide.arcs.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                val allActive = selectedArcIndex == null
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (allActive) colors.primaryContainer else colors.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (allActive) colors.primary else colors.outlineVariant),
                                    modifier = Modifier.bounceClick {
                                        selectedArcIndex = null
                                        selectedRangeIndex = 0
                                    }
                                ) {
                                    Text(
                                        text = "All Arcs",
                                        color = if (allActive) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        fontWeight = if (allActive) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            items(arcGuide.arcs.size) { aIdx ->
                                val arc = arcGuide.arcs[aIdx]
                                val isSelected = selectedArcIndex == aIdx
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                                    modifier = Modifier.bounceClick {
                                        selectedArcIndex = if (selectedArcIndex == aIdx) null else aIdx
                                        selectedRangeIndex = 0
                                    }
                                ) {
                                    Text(
                                        text = "${arc.name} · ${arc.startEp}–${arc.endEp}",
                                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (episodeRanges.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(episodeRanges.size) { idx ->
                                val range = episodeRanges[idx]
                                val isSelected = idx == selectedRangeIndex
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                                    modifier = Modifier.bounceClick { selectedRangeIndex = idx }
                                ) {
                                    Text(
                                        text = range.label,
                                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Episode List
            if (isLoading && displayedEpisodes.isEmpty()) {
                items(4) {
                    EpisodeRowSkeleton()
                }
            }
            items(displayedEpisodes.size) { index ->
                val epNum = displayedEpisodes[index]
                val downloadForEp = downloads.find { it.episodeNumber == epNum }
                val isDownloaded = downloadForEp?.status == "COMPLETED" && downloadForEp.filePath != null && File(downloadForEp.filePath).exists()
                val isDownloading = downloadForEp?.status == "DOWNLOADING" || downloadForEp?.status == "RESOLVING"
                val epHistory = historyList.find { it.animeId == animeId && it.episodeNumber == epNum }
                val hasProgress = epHistory != null && epHistory.progressTime > 0 && epHistory.duration > 0
                val progressFrac = if (hasProgress) (epHistory!!.progressTime / epHistory.duration).coerceIn(0f, 1f) else 0f
                val isCompleted = epHistory?.isWatched == true || progressFrac >= 0.85f

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        when {
                            isCompleted -> colors.tertiary.copy(alpha = 0.6f)
                            isDownloaded -> colors.primary.copy(alpha = 0.45f)
                            else -> colors.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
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
                        val hideThumbnailSpoiler = spoilerFreeMode && !isCompleted && !hasProgress
                        Box(
                            modifier = Modifier
                                .width(98.dp)
                                .height(58.dp)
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
                                            text = "EP $epNum",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                            } else {
                                AsyncImage(
                                    model = displayPoster,
                                    contentDescription = "Episode $epNum",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.3f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.72f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            if (isCompleted || hasProgress) {
                                LinearProgressIndicator(
                                    progress = { if (isCompleted) 1f else progressFrac },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(3.5.dp),
                                    color = if (isCompleted) colors.tertiary else colors.primary,
                                    trackColor = colors.surfaceContainerHighest
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            val isFiller = epNum in arcGuide.fillerEpisodes
                            val isMixed = !isFiller && epNum in arcGuide.mixedEpisodes
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Episode $epNum",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCompleted) colors.tertiary else colors.onSurface
                                )
                                if (isFiller) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0x33F59E0B)) {
                                        Text("FILLER", color = Color(0xFFFBBF24), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                } else if (isMixed) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0x33A855F7)) {
                                        Text("MIXED", color = Color(0xFFC084FC), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                } else if (arcGuide.hasFillerData) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = Color(0x2610B981)) {
                                        Text("CANON", color = Color(0xFF34D399), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            val metaLabel = buildString {
                                append(if (preferredAudio == UserPreferences.AUDIO_DUB) "English Dub" else "Japanese Sub")
                                if (isCompleted) append(" · Watched")
                                if (isDownloaded) append(" · Offline")
                            }
                            Text(
                                text = metaLabel,
                                fontSize = 11.5.sp,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                                        if (newWatched) "Episode $epNum marked watched" else "Episode $epNum marked unwatched",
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
                                    contentDescription = if (isCompleted) "Mark unwatched" else "Mark watched",
                                    tint = if (isCompleted) colors.tertiary else colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            when {
                                isDownloaded -> {
                                    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.DownloadDone,
                                            contentDescription = "Downloaded",
                                            tint = colors.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                isDownloading -> {
                                    Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            progress = { downloadForEp?.progress ?: 0.1f },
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
                                                animeId = animeId,
                                                animeTitle = displayTitle,
                                                episodeNumber = epNum,
                                                posterUrl = displayPoster,
                                                audioLanguage = preferredAudio
                                            )
                                            android.widget.Toast.makeText(
                                                context,
                                                "Downloading Episode $epNum...",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Download,
                                            contentDescription = "Download Episode $epNum",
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

            // 4. More Like This Recommendations
            if (recommendations.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(22.dp))
                    NovaSectionHeader(
                        title = "More Like This",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(recommendations) { rec ->
                            val recPoster = rec.entry.images?.jpg?.large_image_url
                                ?: rec.entry.images?.jpg?.image_url
                                ?: ""
                            Box(modifier = Modifier.width(114.dp)) {
                                NovaPosterCard(
                                    title = rec.entry.title,
                                    subtitle = "Recommended",
                                    posterUrl = recPoster,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onOpenAnime?.invoke(
                                            rec.entry.mal_id.toString(),
                                            rec.entry.title,
                                            recPoster
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky Header on Scroll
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
                            text = displayTitle,
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = shareAnime) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share",
                                tint = colors.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleBookmark(
                                    animeId = animeId,
                                    displayTitle = displayTitle,
                                    displayPoster = displayPoster,
                                    isCurrentlyBookmarked = isBookmarked,
                                    totalEpisodes = totalEpisodes
                                )
                            }
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.BookmarkAdded else Icons.Filled.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }

        if (showMarkAllDialog) {
            AlertDialog(
                onDismissRequest = { showMarkAllDialog = false },
                containerColor = colors.surfaceContainerLow,
                title = { Text("Mark All Watched?", fontWeight = FontWeight.Bold, color = colors.onSurface) },
                text = {
                    Text(
                        "Mark all $totalEpisodes episodes of \"$displayTitle\" as watched?",
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showMarkAllDialog = false
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.markAllEpisodesWatched(animeId, displayTitle, displayPoster, totalEpisodes)
                            android.widget.Toast.makeText(context, "Marked $totalEpisodes episodes watched", android.widget.Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text("Mark Watched", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showMarkAllDialog = false }) {
                        Text("Cancel", color = colors.onSurface)
                    }
                }
            )
        }
    }
}

data class EpisodeRange(
    val label: String,
    val startEp: Int,
    val endEp: Int,
    val isAll: Boolean = false
)
