package com.example.novastreammobile.ui.hindi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiEpisode
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.ui.components.bounceClick

private val HindiAmber = Color(0xFFF59E0B)

@Composable
fun HindiDetailScreen(
    item: HindiAnimeItem,
    onBackClick: () -> Unit,
    onPlayEpisode: (episodes: List<HindiEpisode>, episodeIndex: Int, title: String, posterUrl: String) -> Unit,
    viewModel: HindiDetailViewModel = viewModel(key = "hindi_${item.id}")
) {
    BackHandler { onBackClick() }

    val haptic = LocalHapticFeedback.current
    val detail by viewModel.detail.collectAsState()
    val episodes by viewModel.episodes.collectAsState()
    val selectedSeasonIndex by viewModel.selectedSeasonIndex.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isSeasonLoading by viewModel.isSeasonLoading.collectAsState()

    LaunchedEffect(item.id) {
        viewModel.load(item)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF020203))
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 36.dp)
        ) {
            // Hero Poster Header
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp)
                ) {
                    AsyncImage(
                        model = item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x88000000),
                                        Color.Transparent,
                                        Color(0xFF020203)
                                    )
                                )
                            )
                    )

                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier
                            .statusBarsPadding()
                            .padding(16.dp)
                            .clip(CircleShape)
                            .background(Color(0x88000000))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }

                    if (episodes.isNotEmpty()) {
                        FloatingActionButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayEpisode(episodes, 0, item.title, item.posterUrl)
                            },
                            containerColor = HindiAmber,
                            contentColor = Color.Black,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 20.dp, bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play Hindi")
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.isMovie) "Play Movie" else "Play Ep ${episodes.first().number}",
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }

            // Title, Badges & Synopsis
            item {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = HindiAmber.copy(alpha = 0.2f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, HindiAmber.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Translate,
                                    contentDescription = null,
                                    tint = HindiAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Hindi Dub",
                                    color = HindiAmber,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CinemaElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                        ) {
                            Text(
                                text = if (isLoading) "Loading..." else "${episodes.size} ${if (item.isMovie) "Movie" else "Episodes"}",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CinemaElevated,
                            border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder)
                        ) {
                            Text(
                                text = item.sourceName,
                                color = CinemaAccent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    val langs = detail?.languages.orEmpty()
                    if (langs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Audio: ${langs.joinToString(" • ")}",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }

                    val synopsis = detail?.synopsis
                    if (!synopsis.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        var expanded by remember { mutableStateOf(false) }
                        Text(
                            text = synopsis,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = if (expanded) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expanded = !expanded }
                        )
                    }

                    // Season Selector
                    val seasons = detail?.seasons.orEmpty()
                    if (seasons.size > 1) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = "Seasons (${seasons.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(seasons.size) { idx ->
                                val season = seasons[idx]
                                val isSelected = idx == selectedSeasonIndex
                                val chipBg = when {
                                    isSelected && !season.isSubOnly -> HindiAmber
                                    isSelected && season.isSubOnly -> CinemaAccent
                                    else -> CinemaElevated
                                }
                                val chipBorder = when {
                                    isSelected && !season.isSubOnly -> HindiAmber
                                    isSelected && season.isSubOnly -> CinemaAccent
                                    !season.isSubOnly -> HindiAmber.copy(alpha = 0.45f)
                                    else -> CinemaBorder
                                }
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = chipBg,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, chipBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { viewModel.selectSeason(idx) }
                                ) {
                                    Text(
                                        text = season.label,
                                        color = when {
                                            isSelected && !season.isSubOnly -> Color.Black
                                            isSelected -> Color.White
                                            !season.isSubOnly -> HindiAmber
                                            else -> Color.White.copy(alpha = 0.65f)
                                        },
                                        fontWeight = if (isSelected || !season.isSubOnly) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        val activeSeason = seasons.getOrNull(selectedSeasonIndex)
                        if (activeSeason?.isSubOnly == true) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Official Hindi dub is not released for this season yet — streaming available audio/sub.",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.55f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = if (item.isMovie) "Stream" else "Episodes (${episodes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            if (isLoading || isSeasonLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = HindiAmber)
                    }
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
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    }
                }
            } else {
                items(episodes.size, key = { idx -> episodes[idx].episodeUrl }) { idx ->
                    val ep = episodes[idx]
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF0E0F17),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CinemaBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                            .bounceClick {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPlayEpisode(episodes, idx, item.title, item.posterUrl)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(122.dp)
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaElevated)
                            ) {
                                AsyncImage(
                                    model = ep.thumbnailUrl ?: item.posterUrl,
                                    contentDescription = ep.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0x44000000)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xBB000000))
                                            .border(1.dp, HindiAmber.copy(alpha = 0.8f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = "Play",
                                            tint = HindiAmber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (item.isMovie) "Full Movie" else "Episode ${ep.number}",
                                    color = HindiAmber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = ep.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (detail?.seasons?.getOrNull(selectedSeasonIndex)?.isSubOnly == true) "Sub / Multi-Audio • HD" else "Hindi Dub • HD",
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
