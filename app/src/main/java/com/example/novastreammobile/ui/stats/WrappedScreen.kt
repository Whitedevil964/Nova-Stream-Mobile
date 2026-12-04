@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.novastreammobile.ui.stats

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastreammobile.data.sync.AuthManager
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.ui.components.bounceClick
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WrappedScreen(
    onClose: () -> Unit,
    viewModel: StatsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsState()
    val authUser by AuthManager.userState.collectAsState()

    val slideCount = 6
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { slideCount })

    BackHandler { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF070812), Color(0xFF020203), Color(0xFF050A14))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Story Segment Bars + Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(slideCount) { idx ->
                        val target = when {
                            idx < pagerState.currentPage -> 1f
                            idx == pagerState.currentPage -> 1f
                            else -> 0.22f
                        }
                        val fill by animateFloatAsState(
                            targetValue = target,
                            animationSpec = tween(350),
                            label = "storySeg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.5.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fill)
                                    .background(
                                        if (idx <= pagerState.currentPage) {
                                            Brush.horizontalGradient(listOf(CinemaAccent, Color(0xFF22D3EE)))
                                        } else {
                                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                        }
                                    )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF22D3EE),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "NOVASTREAM WRAPPED • ${state.yearLabel}",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.1.sp
                        )
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Wrapped",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Slides Pager
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                when (page) {
                    0 -> WrappedYearInReviewSlide(state = state, active = pagerState.currentPage == 0)
                    1 -> WrappedArchetypeSlide(state = state)
                    2 -> Wrapped365HeatmapSlide(state = state)
                    3 -> WrappedGenreRadarSlide(state = state)
                    4 -> WrappedTopPodiumSlide(state = state)
                    else -> WrappedFinalShareSlide(
                        state = state,
                        displayName = authUser.displayName
                    )
                }
            }

            // Bottom Navigation Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (pagerState.currentPage > 0) {
                            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        } else {
                            onClose()
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, CinemaBorder)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (pagerState.currentPage == 0) "Exit" else "Back",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "${pagerState.currentPage + 1} / $slideCount",
                    color = Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (pagerState.currentPage + 1 < slideCount) {
                            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onClose()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (pagerState.currentPage + 1 < slideCount) "Next" else "Done",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (pagerState.currentPage + 1 < slideCount) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedYearInReviewSlide(state: UserStatsState, active: Boolean) {
    val animEps by animateIntAsState(
        targetValue = if (active) state.totalEpisodesWatched else 0,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "wrappedEps"
    )
    val animDays by animateIntAsState(
        targetValue = if (active) state.activeDaysCount else 0,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "wrappedDays"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CHAPTER 01",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your ${state.yearLabel} In Motion",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Every late-night arc and weekend marathon tallied up.",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(26.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        listOf(CinemaAccent.copy(alpha = 0.24f), Color(0xFF0D1120))
                    )
                )
                .border(1.2.dp, CinemaAccent.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.timeWatchedFormatted,
                    color = Color.White,
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "TOTAL TIME IMMERSED IN ANIME",
                    color = Color(0xFF22D3EE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WrappedStatTile(
                modifier = Modifier.weight(1f),
                title = "EPISODES",
                value = "$animEps",
                sub = "${state.completedAnimeCount} completed"
            )
            WrappedStatTile(
                modifier = Modifier.weight(1f),
                title = "ACTIVE DAYS",
                value = "$animDays",
                sub = "Best streak ${state.bestStreak}d"
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CinemaElevated,
            border = BorderStroke(1.dp, CinemaBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "BIGGEST SINGLE-DAY BINGE",
                        color = Color(0xFFF59E0B),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${state.maxInSingleDay} Episodes in 1 Day",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF59E0B).copy(alpha = 0.16f)
                ) {
                    Text(
                        text = state.maxBingeDateLabel,
                        color = Color(0xFFFBBF24),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WrappedArchetypeSlide(state: UserStatsState) {
    val pulse = rememberInfiniteTransition(label = "archPulse")
    val scale by pulse.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CHAPTER 02",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Your Watch Persona",
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .size(132.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(CinemaAccent.copy(alpha = 0.45f), Color(0xFF0A0C18))
                    )
                )
                .border(2.dp, Color(0xFF22D3EE).copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = state.archetype.emoji, fontSize = 56.sp)
        }

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = state.archetype.title,
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = state.archetype.tagline,
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WrappedStatTile(
                modifier = Modifier.weight(1f),
                title = "NIGHT WATCHES",
                value = "${state.nightEpisodesCount}",
                sub = "10 PM – 4 AM"
            )
            WrappedStatTile(
                modifier = Modifier.weight(1f),
                title = "WEEKEND EPS",
                value = "${state.weekendEpisodesCount}",
                sub = "Sat & Sun"
            )
            WrappedStatTile(
                modifier = Modifier.weight(1f),
                title = "HINDI / MAIN",
                value = "${state.hindiEpisodesCount}/${state.mainAudioEpisodesCount}",
                sub = "Audio Split"
            )
        }
    }
}

@Composable
private fun Wrapped365HeatmapSlide(state: UserStatsState) {
    val weeks = remember(state.heatmap365Days) { state.heatmap365Days.chunked(7) }
    val defaultKey = state.heatmap365Days.lastOrNull { it.episodeCount > 0 }?.dayKey
        ?: state.heatmap365Days.lastOrNull()?.dayKey.orEmpty()
    var selectedKey by remember(defaultKey) { mutableStateOf(defaultKey) }
    val selectedDay = remember(state.heatmap365Days, selectedKey) {
        state.heatmap365Days.find { it.dayKey == selectedKey } ?: state.heatmap365Days.lastOrNull()
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(weeks.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "CHAPTER 03",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "365-Day Streak Heatmap",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${state.activeDaysCount} active days · Swipe grid & tap any tile",
            color = Color.White.copy(alpha = 0.58f),
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(CinemaElevated)
                .border(1.dp, CinemaBorder, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weeks.forEach { week ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { day ->
                            val isSelected = day.dayKey == selectedDay?.dayKey
                            val color = when {
                                day.episodeCount <= 0 -> Color(0xFF141622)
                                day.episodeCount == 1 -> Color(0xFF313972)
                                day.episodeCount in 2..3 -> CinemaAccent
                                day.episodeCount in 4..5 -> Color(0xFF38BDF8)
                                else -> Color(0xFF22D3EE)
                            }
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(color)
                                    .then(
                                        if (isSelected) Modifier.border(1.5.dp, Color.White, RoundedCornerShape(3.dp))
                                        else Modifier.border(0.5.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(3.dp))
                                    )
                                    .clickable { selectedKey = day.dayKey }
                            )
                        }
                    }
                }
            }

            selectedDay?.let { day ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0A0B12),
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = day.dateLabel,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${day.episodeCount} eps watched",
                                color = if (day.episodeCount > 0) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.45f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (day.items.isNotEmpty()) {
                            Text(
                                text = day.items.take(3).joinToString(" · ") {
                                    "${it.animeTitle.ifBlank { "Anime" }} Ep ${it.episodeNumber}"
                                },
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 11.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "Rest day — no episodes logged.",
                                color = Color.White.copy(alpha = 0.4f),
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WrappedGenreRadarSlide(state: UserStatsState) {
    val genres = remember(state.radarGenres) {
        val raw = state.radarGenres.take(6)
        if (raw.size >= 3) {
            raw
        } else {
            // Pad cleanly with base axes so the spider polygon always forms a 6-point radar
            val defaults = listOf("Action", "Adventure", "Fantasy", "Comedy", "Drama", "Sci-Fi")
            val combined = raw.toMutableList()
            for (d in defaults) {
                if (combined.size >= 6) break
                if (combined.none { it.name.equals(d, ignoreCase = true) }) {
                    combined.add(GenreStat(d, 0, 12))
                }
            }
            combined
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "CHAPTER 04",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Genre Mastery Radar",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(modifier = Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .size(260.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CinemaElevated)
                .border(1.dp, CinemaBorder, RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(210.dp)) {
                val n = genres.size
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f * 0.85f
                val stepAngle = (2.0 * PI) / n

                // Concentric web rings
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val ringPath = Path()
                    for (i in 0 until n) {
                        val angle = -PI / 2.0 + i * stepAngle
                        val pt = Offset(
                            center.x + (radius * frac * cos(angle)).toFloat(),
                            center.y + (radius * frac * sin(angle)).toFloat()
                        )
                        if (i == 0) ringPath.moveTo(pt.x, pt.y) else ringPath.lineTo(pt.x, pt.y)
                    }
                    ringPath.close()
                    drawPath(
                        path = ringPath,
                        color = Color.White.copy(alpha = 0.12f),
                        style = Stroke(width = 1.5f)
                    )
                }

                // Spokes
                for (i in 0 until n) {
                    val angle = -PI / 2.0 + i * stepAngle
                    val edge = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat()
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.14f),
                        start = center,
                        end = edge,
                        strokeWidth = 1.5f
                    )
                }

                // Data Polygon
                val polyPath = Path()
                val vertices = mutableListOf<Offset>()
                genres.forEachIndexed { i, g ->
                    val frac = (g.percentage / 100f).coerceIn(0.15f, 1f)
                    val angle = -PI / 2.0 + i * stepAngle
                    val pt = Offset(
                        center.x + (radius * frac * cos(angle)).toFloat(),
                        center.y + (radius * frac * sin(angle)).toFloat()
                    )
                    vertices.add(pt)
                    if (i == 0) polyPath.moveTo(pt.x, pt.y) else polyPath.lineTo(pt.x, pt.y)
                }
                polyPath.close()

                drawPath(
                    path = polyPath,
                    brush = Brush.linearGradient(
                        listOf(CinemaAccent.copy(alpha = 0.45f), Color(0xFF22D3EE).copy(alpha = 0.35f))
                    )
                )
                drawPath(
                    path = polyPath,
                    brush = Brush.linearGradient(listOf(CinemaAccent, Color(0xFF22D3EE))),
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
                vertices.forEach { pt ->
                    drawCircle(color = Color(0xFF22D3EE), radius = 7f, center = pt)
                    drawCircle(color = Color.White, radius = 3.5f, center = pt)
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            genres.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { g ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CinemaElevated,
                            border = BorderStroke(1.dp, CinemaBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = g.name,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${g.percentage}%",
                                    color = Color(0xFF22D3EE),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WrappedTopPodiumSlide(state: UserStatsState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "CHAPTER 05",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Top 5 Most-Watched",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(modifier = Modifier.height(18.dp))

        if (state.topWatchedAnime.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = CinemaElevated,
                border = BorderStroke(1.dp, CinemaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Watch episodes to crown your Top 5 series!",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp)
                )
            }
        } else {
            val numberOne = state.topWatchedAnime.first()
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CinemaAccent.copy(alpha = 0.16f),
                border = BorderStroke(1.2.dp, Color(0xFFFBBF24).copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AsyncImage(
                        model = numberOne.posterUrl,
                        contentDescription = numberOne.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(64.dp)
                            .height(88.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "👑 #1 FAVORITE SERIES",
                            color = Color(0xFFFBBF24),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = numberOne.title,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${numberOne.episodesWatched} episodes watched",
                            color = Color(0xFF22D3EE),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            state.topWatchedAnime.drop(1).forEachIndexed { idx, anime ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = CinemaElevated,
                    border = BorderStroke(1.dp, CinemaBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "#${idx + 2}",
                            color = CinemaAccent,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = anime.title,
                            color = Color.White,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${anime.episodesWatched} eps",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0E101A),
            border = BorderStroke(1.dp, CinemaAccent.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(state.currentRank.emoji, fontSize = 24.sp)
                    Column {
                        Text(
                            text = "CURRENT RANK TIER",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = state.currentRank.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                Text(
                    text = "${state.xpBreakdown.totalXp} XP",
                    color = Color(0xFF22D3EE),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun WrappedFinalShareSlide(
    state: UserStatsState,
    displayName: String
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "FINALE  ·  SHARE STORY",
            color = Color(0xFF22D3EE),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Flex Your ${state.yearLabel} Wrapped",
            color = Color.White,
            fontSize = 25.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Vertical Story Card Poster Preview
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF14172E), Color(0xFF0A0B12), Color(0xFF08141E))
                    )
                )
                .border(
                    1.5.dp,
                    Brush.linearGradient(listOf(CinemaAccent, Color(0xFF22D3EE))),
                    RoundedCornerShape(24.dp)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NOVASTREAM ${state.yearLabel}",
                    color = Color(0xFF22D3EE),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = "${state.currentRank.emoji} LVL ${state.currentRank.level}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "${state.archetype.emoji} ${state.archetype.title}",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WrappedMiniStat(Modifier.weight(1f), state.timeWatchedFormatted, "WATCHED")
                WrappedMiniStat(Modifier.weight(1f), "${state.totalEpisodesWatched}", "EPISODES")
                WrappedMiniStat(Modifier.weight(1f), "${state.bestStreak}d", "BEST STREAK")
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

            Text(
                text = "Top Anime: ${state.topWatchedAnime.firstOrNull()?.title ?: "Ready to Watch"}",
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Top Genre: ${state.topGenres.take(2).joinToString(" · ") { it.name }.ifBlank { "Multi-Genre" }}",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = {
                if (!isExporting) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    isExporting = true
                    scope.launch {
                        val ok = StatsShareCardGenerator.generateAndShareWrapped(
                            context = context,
                            state = state,
                            userName = displayName
                        )
                        isExporting = false
                        if (!ok) {
                            Toast.makeText(context, "Could not export Wrapped image", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAccent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .bounceClick { }
        ) {
            if (isExporting) {
                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text("Rendering 1080×1920 Poster...", color = Color.White, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Filled.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share 1080×1920 Wrapped Story Card", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun WrappedStatTile(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    sub: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CinemaElevated,
        border = BorderStroke(1.dp, CinemaBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                color = CinemaAccent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = sub,
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WrappedMiniStat(modifier: Modifier = Modifier, value: String, label: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(label, color = Color.White.copy(alpha = 0.55f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}
