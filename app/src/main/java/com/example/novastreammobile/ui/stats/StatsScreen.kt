@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.novastreammobile.ui.stats

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.sync.AuthManager
import com.example.novastreammobile.data.sync.LeaderboardEntry
import com.example.novastreammobile.data.sync.LeaderboardSort
import com.example.novastreammobile.data.sync.StatsLeaderboardManager
import com.example.novastreammobile.theme.NovaColorTokens
import com.example.novastreammobile.theme.NovaTheme
import com.example.novastreammobile.ui.components.NovaSegmentedTabs
import com.example.novastreammobile.ui.components.bounceClick
import kotlinx.coroutines.launch
import java.util.Locale

private enum class StatsSubTab(val label: String) {
    INTEL("My Intel"), LEADERBOARD("Leaderboard")
}

private enum class MetricSheetType {
    EPISODES, TIME, COMPLETED, LIBRARY
}

private enum class AchievementFilter(val label: String) {
    ALL("All"), UNLOCKED("Unlocked"), LOCKED("Locked")
}

private fun tierColor(tier: AchievementTier): Color = when (tier) {
    AchievementTier.BRONZE -> Color(0xFFCD7F32)
    AchievementTier.SILVER -> Color(0xFF94A3B8)
    AchievementTier.GOLD -> Color(0xFFFBBF24)
    AchievementTier.MYTHIC -> Color(0xFFC084FC)
}

@Composable
fun StatsScreen(
    onOpenWrapped: () -> Unit = {},
    onAnimeClick: (animeId: String, title: String, posterUrl: String) -> Unit = { _, _, _ -> },
    viewModel: StatsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val colors = NovaTheme.colors
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val authState by AuthManager.userState.collectAsState()

    var activeStatsTab by remember { mutableStateOf(StatsSubTab.INTEL) }
    var dailyGoal by remember { mutableIntStateOf(UserPreferences.getDailyEpisodeGoal(context)) }
    var weeklyGoal by remember { mutableIntStateOf(UserPreferences.getWeeklyEpisodeGoal(context)) }

    var showRankLadderSheet by remember { mutableStateOf(false) }
    var showGoalEditorDialog by remember { mutableStateOf(false) }
    var activeMetricSheet by remember { mutableStateOf<MetricSheetType?>(null) }
    var selectedAchievement by remember { mutableStateOf<AchievementItem?>(null) }
    var achievementFilter by remember { mutableStateOf(AchievementFilter.ALL) }
    var isSharingCard by remember { mutableStateOf(false) }

    // Leaderboard & Compare States
    var leaderboardSort by remember { mutableStateOf(LeaderboardSort.XP) }
    var leaderboardEntries by remember { mutableStateOf<List<LeaderboardEntry>>(emptyList()) }
    var isLoadingLeaderboard by remember { mutableStateOf(false) }
    var leaderboardError by remember { mutableStateOf<String?>(null) }
    var leaderboardSearch by remember { mutableStateOf("") }
    var compareTarget by remember { mutableStateOf<LeaderboardEntry?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }

    fun reloadLeaderboard(sort: LeaderboardSort = leaderboardSort) {
        coroutineScope.launch {
            isLoadingLeaderboard = true
            leaderboardError = null
            StatsLeaderboardManager.syncCurrentUserStatsIfEnabled(context, uiState)
            val res = StatsLeaderboardManager.fetchLeaderboard(sortBy = sort)
            isLoadingLeaderboard = false
            res.onSuccess { leaderboardEntries = it }
                .onFailure { leaderboardError = it.message ?: "Failed loading leaderboard" }
        }
    }

    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        coroutineScope.launch {
            isSigningIn = true
            val res = AuthManager.handleSignInResult(context, result.data)
            isSigningIn = false
            res.onSuccess { user ->
                Toast.makeText(context, "Signed in as ${user.displayName}", Toast.LENGTH_SHORT).show()
                StatsLeaderboardManager.syncCurrentUserStatsIfEnabled(context, uiState, force = true)
                reloadLeaderboard()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Sign-In failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    LaunchedEffect(uiState.xpBreakdown.totalXp, uiState.totalEpisodesWatched, authState.uid, authState.isSignedIn) {
        if (authState.isSignedIn && uiState.totalEpisodesWatched > 0) {
            StatsLeaderboardManager.syncCurrentUserStatsIfEnabled(context, uiState)
        }
    }

    LaunchedEffect(activeStatsTab, leaderboardSort) {
        if (activeStatsTab == StatsSubTab.LEADERBOARD) {
            reloadLeaderboard(leaderboardSort)
        }
    }

    val defaultDayKey = uiState.heatmapDays.lastOrNull()?.dayKey ?: ""
    var selectedHeatmapDayKey by remember(defaultDayKey) { mutableStateOf(defaultDayKey) }
    var heatmapPalette by remember {
        mutableStateOf(com.example.novastreammobile.data.local.UserPreferences.getHeatmapPalette(context))
    }
    val paletteColor = when (heatmapPalette) {
        "cyberpunk" -> Color(0xFF06B6D4)
        "sakura" -> Color(0xFFEC4899)
        "hollow_purple" -> Color(0xFF9333EA)
        "ember_gold" -> Color(0xFFF59E0B)
        else -> colors.primary
    }
    val selectedHeatmapDay = remember(uiState.heatmapDays, selectedHeatmapDayKey) {
        uiState.heatmapDays.find { it.dayKey == selectedHeatmapDayKey } ?: uiState.heatmapDays.lastOrNull()
    }

    val unlockedCount = remember(uiState.achievements) { uiState.achievements.count { it.unlocked } }
    val filteredAchievements = remember(uiState.achievements, achievementFilter) {
        when (achievementFilter) {
            AchievementFilter.ALL -> uiState.achievements
            AchievementFilter.UNLOCKED -> uiState.achievements.filter { it.unlocked }
            AchievementFilter.LOCKED -> uiState.achievements.filter { !it.unlocked }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header + Share Stats Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Stats & Community",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Tap any card to explore details",
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = colors.primaryContainer,
                    modifier = Modifier.bounceClick {
                        if (!isSharingCard) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isSharingCard = true
                            coroutineScope.launch {
                                val ok = StatsShareCardGenerator.generateAndShare(context, uiState)
                                isSharingCard = false
                                if (!ok) {
                                    Toast.makeText(context, "Could not generate stats card", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSharingCard) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = colors.onPrimaryContainer,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share Stats Card",
                                tint = colors.onPrimaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share",
                            color = colors.onPrimaryContainer,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Mode Switcher: My Intel vs Leaderboard
        item {
            NovaSegmentedTabs(
                options = listOf("My Stats", "Leaderboard"),
                selectedIndex = if (activeStatsTab == StatsSubTab.LEADERBOARD) 1 else 0,
                onSelect = { idx ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeStatsTab = if (idx == 1) StatsSubTab.LEADERBOARD else StatsSubTab.INTEL
                }
            )
        }

        if (activeStatsTab == StatsSubTab.INTEL) {
            // Year-End NovaStream Wrapped Story Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.primaryContainer, colors.tertiaryContainer)
                            )
                        )
                        .bounceClick {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenWrapped()
                        }
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = uiState.archetype.emoji, fontSize = 24.sp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NOVASTREAM WRAPPED • ${uiState.yearLabel}",
                                color = colors.onPrimaryContainer,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.1.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Relive Your Anime Year",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${uiState.archetype.title} · Heatmap · Genre Radar",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "Open →",
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 1. Interactive Otaku Rank & XP Card
        item {
            val animXp by animateFloatAsState(
                targetValue = uiState.xpProgressFraction,
                animationSpec = tween(700),
                label = "xpBar"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(colors.surfaceContainerLow, colors.surfaceContainer)
                        )
                    )
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(colors.primary.copy(alpha = 0.7f), colors.tertiary.copy(alpha = 0.45f))),
                        RoundedCornerShape(20.dp)
                    )
                    .bounceClick {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showRankLadderSheet = true
                    }
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.primary.copy(alpha = 0.22f))
                                    .border(1.dp, colors.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(text = uiState.currentRank.emoji, fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "RANK ${uiState.currentRank.level}",
                                    color = colors.tertiary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = uiState.currentRank.title,
                                    color = colors.onSurface,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.primary.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "${uiState.xpBreakdown.totalXp} XP",
                                color = colors.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceContainerHighest)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animXp.coerceIn(0.03f, 1f))
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(listOf(colors.primary, colors.tertiary))
                                )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val next = uiState.nextRank
                        Text(
                            text = if (next != null) {
                                "${(next.minXp - uiState.xpBreakdown.totalXp).coerceAtLeast(0)} XP to ${next.emoji} ${next.title}"
                            } else {
                                "Max Rank Conquered!"
                            },
                            color = colors.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.TouchApp,
                                contentDescription = null,
                                tint = colors.tertiary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Ladder",
                                color = colors.tertiary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // 2. Interactive Streak & Daily/Weekly Goal Ring Card
        item {
            val dailyRatio = (uiState.todayEpisodesCount.toFloat() / dailyGoal.toFloat()).coerceIn(0f, 1f)
            val weeklyRatio = (uiState.last7DaysEpisodesCount.toFloat() / weeklyGoal.toFloat()).coerceIn(0f, 1f)
            val animDaily by animateFloatAsState(targetValue = dailyRatio, animationSpec = tween(600), label = "dailyRing")

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                    .bounceClick {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showGoalEditorDialog = true
                    }
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Daily Circular Ring
                    Box(
                        modifier = Modifier.size(74.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            progress = { animDaily },
                            modifier = Modifier.fillMaxSize(),
                            color = if (dailyRatio >= 1f) Color(0xFF10B981) else colors.primary,
                            trackColor = colors.surfaceContainerHighest,
                            strokeWidth = 7.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${uiState.todayEpisodesCount}/$dailyGoal",
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "TODAY",
                                color = colors.onSurfaceVariant,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = if (uiState.streak > 0) "🔥" else "⏳", fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${uiState.streak} Day Streak",
                                    color = colors.onSurface,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = "Best: ${uiState.bestStreak}d",
                                color = Color(0xFFF59E0B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Weekly Goal (${uiState.last7DaysEpisodesCount}/$weeklyGoal eps)",
                                color = colors.onSurfaceVariant,
                                fontSize = 11.5.sp
                            )
                            Text(
                                text = "Edit",
                                color = colors.primary,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { weeklyRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = if (weeklyRatio >= 1f) Color(0xFF10B981) else colors.primary,
                            trackColor = colors.surfaceContainerHighest
                        )
                    }
                }
            }
        }

        // 3. 2x2 Interactive Metric Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    icon = Icons.Filled.PlayArrow,
                    label = "Episodes Watched",
                    value = "${uiState.totalEpisodesWatched}",
                    subtitle = "Tap for audio split",
                    onClick = { activeMetricSheet = MetricSheetType.EPISODES },
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Filled.History,
                    label = "Time Watched",
                    value = uiState.timeWatchedFormatted,
                    subtitle = "Max ${uiState.maxInSingleDay} eps/day",
                    onClick = { activeMetricSheet = MetricSheetType.TIME },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    icon = Icons.Filled.CheckCircle,
                    label = "Completed",
                    value = "${uiState.completedAnimeCount} Anime",
                    subtitle = "Tap Hall of Fame",
                    onClick = { activeMetricSheet = MetricSheetType.COMPLETED },
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Filled.Favorite,
                    label = "In Library",
                    value = "${uiState.libraryList.size} Titles",
                    subtitle = "${uiState.watchingAnimeCount} watching",
                    onClick = { activeMetricSheet = MetricSheetType.LIBRARY },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 4. Interactive 12-Week Watch Activity Heatmap + Selected Day Log
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "12-Week Activity Heatmap",
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tap any tile to inspect that day",
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Less", color = colors.onSurfaceVariant, fontSize = 9.5.sp)
                        listOf(0, 1, 2, 4, 6).forEach { lvl ->
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(heatmapCellColor(lvl, colors, paletteColor))
                            )
                        }
                        Text("More", color = colors.onSurfaceVariant, fontSize = 9.5.sp)
                    }
                }

                // Heatmap Color Palettes
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "default" to ("Theme" to colors.primary),
                        "cyberpunk" to ("Cyber" to Color(0xFF06B6D4)),
                        "sakura" to ("Sakura" to Color(0xFFEC4899)),
                        "hollow_purple" to ("Hollow" to Color(0xFF9333EA)),
                        "ember_gold" to ("Ember" to Color(0xFFF59E0B))
                    ).forEach { (id, pair) ->
                        val (label, pCol) = pair
                        val active = heatmapPalette == id
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (active) pCol.copy(alpha = 0.22f) else colors.surfaceContainerHigh,
                            border = BorderStroke(1.dp, if (active) pCol else colors.outlineVariant),
                            modifier = Modifier.clickable {
                                heatmapPalette = id
                                com.example.novastreammobile.data.local.UserPreferences.setHeatmapPalette(context, id)
                            }
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else colors.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                // 12 columns of 7 days each
                val weeks = remember(uiState.heatmapDays) { uiState.heatmapDays.chunked(7) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weeks.forEach { week ->
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            week.forEach { day ->
                                val isSelected = day.dayKey == selectedHeatmapDay?.dayKey
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(heatmapCellColor(day.episodeCount, colors, paletteColor))
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(1.5.dp, Color.White, RoundedCornerShape(4.dp))
                                            } else {
                                                Modifier.border(0.5.dp, colors.surfaceContainerHigh, RoundedCornerShape(4.dp))
                                            }
                                        )
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            selectedHeatmapDayKey = day.dayKey
                                        }
                                )
                            }
                        }
                    }
                }

                // Selected Day Log Drawer
                selectedHeatmapDay?.let { day ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = day.dateLabel,
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (day.episodeCount == 1) "1 episode" else "${day.episodeCount} episodes",
                                    color = if (day.episodeCount > 0) colors.tertiary else colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (day.items.isEmpty()) {
                                Text(
                                    text = "No episodes logged on this day.",
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            } else {
                                day.items.take(4).forEach { ep ->
                                    val cleanAnimeId = ep.animeId.ifBlank { ep.videoId.substringBefore("-ep") }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                if (cleanAnimeId.isNotBlank()) {
                                                    onAnimeClick(cleanAnimeId, ep.animeTitle.ifBlank { "Anime" }, ep.posterUrl ?: "")
                                                }
                                            }
                                            .padding(vertical = 3.dp, horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ep.animeTitle.ifBlank { "Anime #$cleanAnimeId" },
                                            color = colors.onSurface,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Ep ${ep.episodeNumber}",
                                            color = colors.primary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact 7-Day Trend Strip
                val max7 = (uiState.last7DaysBars.maxOfOrNull { it.episodeCount } ?: 1).coerceAtLeast(1)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    uiState.last7DaysBars.forEach { bar ->
                        val ratio = (bar.episodeCount.toFloat() / max7.toFloat()).coerceIn(0.08f, 1f)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedHeatmapDayKey = bar.dayKey },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${bar.episodeCount}",
                                color = if (bar.episodeCount > 0) colors.onSurfaceVariant else colors.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(46.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(ratio)
                                        .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                        .background(
                                            if (bar.episodeCount > 0) {
                                                Brush.verticalGradient(listOf(colors.tertiary, colors.primary))
                                            } else {
                                                Brush.verticalGradient(listOf(colors.surfaceContainerHighest, colors.surfaceContainerHigh))
                                            }
                                        )
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bar.shortDayLabel,
                                color = colors.onSurfaceVariant,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        // 5. Top Watched Series Podium
        if (uiState.topWatchedAnime.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Most Watched Series",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(uiState.topWatchedAnime.size) { index ->
                            val top = uiState.topWatchedAnime[index]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceContainerLow,
                                border = BorderStroke(1.dp, colors.outlineVariant),
                                modifier = Modifier
                                    .width(136.dp)
                                    .bounceClick {
                                        onAnimeClick(top.animeId, top.title, top.posterUrl ?: "")
                                    }
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(168.dp)
                                    ) {
                                        AsyncImage(
                                            model = top.posterUrl,
                                            contentDescription = top.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(colors.surfaceContainerHighest)
                                                .border(1.dp, colors.primary.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                color = colors.onSurface,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        if (top.isHindi) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(colors.surfaceContainerHigh)
                                                    .padding(horizontal = 5.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "HINDI",
                                                    color = Color(0xFFF59E0B),
                                                    fontSize = 8.5.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.padding(8.dp)) {
                                        Text(
                                            text = top.title,
                                            color = colors.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${top.episodesWatched} eps watched",
                                            color = colors.tertiary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Genre DNA Card
        if (uiState.topGenres.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Your Genre DNA",
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    uiState.topGenres.forEach { g ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(g.name, color = colors.onSurface, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("${g.percentage}%", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            LinearProgressIndicator(
                                progress = { (g.percentage / 100f).coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = colors.primary,
                                trackColor = colors.surfaceContainerHighest
                            )
                        }
                    }
                }
            }
        }

        // Offline Storage Card
        if (uiState.downloadsCount > 0) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Vault",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = colors.onSurface
                            )
                            Text(
                                text = "${uiState.downloadsCount} episodes saved locally (${uiState.downloadedMb} MB)",
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.15f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "READY",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // 7. Interactive Achievements Section + Filter Chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Achievements ($unlockedCount/${uiState.achievements.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AchievementFilter.entries.forEach { filter ->
                        val isSelected = achievementFilter == filter
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) colors.primary else colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (isSelected) colors.primary else colors.outlineVariant),
                            modifier = Modifier.bounceClick { achievementFilter = filter }
                        ) {
                            Text(
                                text = filter.label,
                                color = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        items(filteredAchievements, key = { it.id }) { badge ->
            AchievementRow(
                item = badge,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedAchievement = badge
                }
            )
        }
        } else {
            if (!authState.isSignedIn) {
                item {
                    val localXp = uiState.xpBreakdown.totalXp
                    val projectedRank = leaderboardEntries.count { it.xp > localXp } + 1
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (localXp > 0) {
                                "You'd rank #$projectedRank with %,d XP!".format(localXp)
                            } else {
                                "Claim Your Spot on Season 2 Leaderboard"
                            },
                            color = colors.onSurface,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (localXp > 0) {
                                "Your ${uiState.currentRank.title} progress is only saved locally. Sign in once with Google to lock your rank, unlock @handle + Rare Drops, and sync PC ↔ Mobile."
                            } else {
                                "Sign in once with Google to enter Season 2 rankings, unlock Rare Drops & Verified Shield, and keep Drive backups synced across PC & Android."
                            },
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        Button(
                            onClick = {
                                isSigningIn = true
                                googleSignInLauncher.launch(AuthManager.buildSignInIntent(context, requestDriveScope = true))
                            },
                            enabled = !isSigningIn,
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(color = colors.onSurface, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (localXp > 0) "Claim My Rank & Sync" else "Sign in with Google",
                                color = colors.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LeaderboardSort.entries.forEach { sort ->
                                val selected = leaderboardSort == sort
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) colors.primary else colors.surfaceContainerLow,
                                    border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant),
                                    modifier = Modifier.bounceClick { leaderboardSort = sort }
                                ) {
                                    Text(
                                        text = sort.label,
                                        color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { reloadLeaderboard() },
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerLow)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Leaderboard", tint = colors.onSurface, modifier = Modifier.size(18.dp))
                        }
                    }

                    OutlinedTextField(
                        value = leaderboardSearch,
                        onValueChange = { leaderboardSearch = it },
                        placeholder = { Text("Search watcher by name...", fontSize = 13.sp, color = colors.onSurfaceVariant) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = colors.onSurfaceVariant) },
                        trailingIcon = {
                            if (leaderboardSearch.isNotEmpty()) {
                                IconButton(onClick = { leaderboardSearch = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = colors.onSurfaceVariant)
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.primary,
                            unfocusedBorderColor = colors.outlineVariant,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (isLoadingLeaderboard) {
                items(5) {
                    com.example.novastreammobile.ui.components.StatsLeaderboardSkeletonRow()
                }
            } else if (leaderboardError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Could not load leaderboard", color = colors.onSurface, fontWeight = FontWeight.Bold)
                            Text(leaderboardError.orEmpty(), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Button(
                                onClick = { reloadLeaderboard() },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Retry", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                val filteredBoard = leaderboardEntries.filter {
                    leaderboardSearch.isBlank() || it.displayName.contains(leaderboardSearch.trim(), ignoreCase = true)
                }
                if (filteredBoard.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (leaderboardEntries.isEmpty()) {
                                    "No players on the leaderboard yet. Sign in to claim #1!"
                                } else {
                                    "No watchers matching \"$leaderboardSearch\""
                                },
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(filteredBoard, key = { _, e -> e.uid }) { idx, entry ->
                        val rankNum = leaderboardEntries.indexOfFirst { it.uid == entry.uid }.let { if (it >= 0) it + 1 else idx + 1 }
                        val isMe = authState.isSignedIn && entry.uid == authState.uid
                        val medalColor = when (rankNum) {
                            1 -> Color(0xFFFBBF24)
                            2 -> colors.onSurfaceVariant
                            3 -> Color(0xFFCD7F32)
                            else -> colors.onSurfaceVariant
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isMe) colors.primary.copy(alpha = 0.16f) else colors.surfaceContainerLow,
                            border = BorderStroke(1.dp, if (isMe) colors.primary else colors.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bounceClick {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    compareTarget = entry
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "#$rankNum",
                                    color = medalColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.width(34.dp)
                                )

                                val ringColor = try {
                                    Color(android.graphics.Color.parseColor(entry.avatarColor))
                                } catch (_: Exception) {
                                    colors.primary
                                }
                                if (!entry.photoUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = entry.photoUrl,
                                        contentDescription = entry.displayName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(ringColor.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(entry.avatarEmoji ?: entry.rankEmoji, fontSize = 18.sp)
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    val nameLabel = if (entry.handle.isNotBlank() && entry.displayName != entry.handle) {
                                        "${entry.displayName} · ${entry.handle}"
                                    } else entry.displayName
                                    val verifiedTag = if (entry.verified) " ✓" else ""
                                    Text(
                                        text = (if (isMe) "$nameLabel (You)" else nameLabel) + verifiedTag,
                                        color = colors.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entry.rankEmoji} ${entry.rankTitle} · ${entry.bio.ifBlank { "${entry.totalEpisodes} eps · ${entry.bestStreak}d streak" }}",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = when (leaderboardSort) {
                                            LeaderboardSort.XP -> "${entry.xp} XP"
                                            LeaderboardSort.EPISODES -> "${entry.totalEpisodes} eps"
                                            LeaderboardSort.STREAK -> "${entry.bestStreak}d"
                                        },
                                        color = colors.tertiary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, tint = colors.primary, modifier = Modifier.size(12.dp))
                                        Text("Compare", color = colors.primary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    compareTarget?.let { opponent ->
        ModalBottomSheet(
            onDismissRequest = { compareTarget = null },
            containerColor = colors.surfaceContainerLow
        ) {
            val myProf = com.example.novastreammobile.data.local.UserPreferences.resolveEffectiveProfile(
                context = context,
                uid = authState.uid,
                googleDisplayName = authState.displayName,
                googleEmail = authState.email,
                googlePhotoUrl = authState.photoUrl
            )
            val myName = myProf.displayName.ifBlank { "You" }
            val myHours = ((uiState.totalSecondsWatched / 3600.0) * 10.0).toInt() / 10.0
            val myTopGenre = uiState.topGenres.firstOrNull()?.name ?: "Anime"

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Head-to-Head Compare",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(myName, color = colors.tertiary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${uiState.currentRank.emoji} ${uiState.currentRank.title}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.primary.copy(alpha = 0.22f)
                    ) {
                        Text("VS", color = colors.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text(opponent.displayName, color = Color(0xFFFBBF24), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${opponent.rankEmoji} ${opponent.rankTitle}", color = colors.onSurfaceVariant, fontSize = 11.5.sp)
                    }
                }

                CompareStatRow("Total XP", uiState.xpBreakdown.totalXp, opponent.xp, "${uiState.xpBreakdown.totalXp}", "${opponent.xp}")
                CompareStatRow("Episodes Watched", uiState.totalEpisodesWatched, opponent.totalEpisodes, "${uiState.totalEpisodesWatched}", "${opponent.totalEpisodes}")
                CompareStatRow("Hours Watched", myHours.toInt(), opponent.hoursWatched.toInt(), String.format(Locale.US, "%.1fh", myHours), String.format(Locale.US, "%.1fh", opponent.hoursWatched))
                CompareStatRow("Best Streak", uiState.bestStreak, opponent.bestStreak, "${uiState.bestStreak}d", "${opponent.bestStreak}d")
                CompareStatRow("Completed Series", uiState.completedAnimeCount, opponent.completedCount, "${uiState.completedAnimeCount}", "${opponent.completedCount}")

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceContainerLow,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Signature Style", color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("You: $myTopGenre · ${uiState.archetype.title}", color = colors.onSurface, fontSize = 12.sp)
                        Text(
                            "${opponent.displayName}: ${opponent.topGenre.ifBlank { "Anime" }}${if (opponent.archetypeTitle.isNotBlank()) " · ${opponent.archetypeTitle}" else ""}",
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    // --- Dialogs & Bottom Sheets ---

    // Rank Ladder Sheet
    if (showRankLadderSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRankLadderSheet = false },
            containerColor = colors.surfaceContainerLow
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Otaku Rank Ladder",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("XP SOURCES", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("Episodes: +${uiState.xpBreakdown.episodesXp} XP  (15 XP/ep)", color = colors.onSurface, fontSize = 12.sp)
                            Text("Completed Series: +${uiState.xpBreakdown.completionsXp} XP  (150 XP/series)", color = colors.onSurface, fontSize = 12.sp)
                            Text("Best Streak: +${uiState.xpBreakdown.streakXp} XP  (50 XP/day)", color = colors.onSurface, fontSize = 12.sp)
                            Text("Offline Vault: +${uiState.xpBreakdown.offlineXp} XP  (10 XP/file)", color = colors.onSurface, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                items(StatsEngine.RANK_TIERS) { tier ->
                    val unlocked = uiState.xpBreakdown.totalXp >= tier.minXp
                    val isCurrent = uiState.currentRank.level == tier.level
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) colors.primary.copy(alpha = 0.22f) else Color(0xFF131520),
                        border = BorderStroke(1.dp, if (isCurrent) colors.primary else colors.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(tier.emoji, fontSize = 22.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Rank ${tier.level} • ${tier.title}",
                                        color = if (unlocked) Color.White else colors.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp
                                    )
                                    Text(
                                        text = "${tier.minXp} XP required",
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    isCurrent -> "CURRENT"
                                    unlocked -> "UNLOCKED"
                                    else -> "LOCKED"
                                },
                                color = when {
                                    isCurrent -> colors.tertiary
                                    unlocked -> Color(0xFF10B981)
                                    else -> colors.onSurfaceVariant
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }

    // Watch Goal Editor Dialog
    if (showGoalEditorDialog) {
        var tempDaily by remember(dailyGoal) { mutableIntStateOf(dailyGoal) }
        var tempWeekly by remember(weeklyGoal) { mutableIntStateOf(weeklyGoal) }
        AlertDialog(
            onDismissRequest = { showGoalEditorDialog = false },
            containerColor = colors.surfaceContainerLow,
            title = { Text("Customize Watch Goals", color = colors.onSurface, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    GoalStepperRow(
                        label = "Daily Target (episodes/day)",
                        value = tempDaily,
                        onMinus = { if (tempDaily > 1) tempDaily-- },
                        onPlus = { if (tempDaily < 20) tempDaily++ }
                    )
                    GoalStepperRow(
                        label = "Weekly Target (episodes/week)",
                        value = tempWeekly,
                        onMinus = { if (tempWeekly > 3) tempWeekly-- },
                        onPlus = { if (tempWeekly < 100) tempWeekly += 2 }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dailyGoal = tempDaily
                        weeklyGoal = tempWeekly
                        UserPreferences.setDailyEpisodeGoal(context, tempDaily)
                        UserPreferences.setWeeklyEpisodeGoal(context, tempWeekly)
                        showGoalEditorDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Text("Save Goals", color = colors.onSurface, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoalEditorDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    // Achievement Detail Dialog
    selectedAchievement?.let { badge ->
        val tc = tierColor(badge.tier)
        AlertDialog(
            onDismissRequest = { selectedAchievement = null },
            containerColor = colors.surfaceContainerLow,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(badge.emoji, fontSize = 28.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = badge.tier.label,
                            color = tc,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = badge.title,
                            color = colors.onSurface,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(badge.description, color = colors.onSurface, fontSize = 13.sp)
                    Text("How to unlock: ${badge.hint}", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    LinearProgressIndicator(
                        progress = { badge.progressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (badge.unlocked) Color(0xFF10B981) else tc,
                        trackColor = colors.surfaceContainerHighest
                    )
                    Text(
                        text = "Progress: ${badge.progressText}",
                        color = if (badge.unlocked) Color(0xFF10B981) else tc,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedAchievement = null }) {
                    Text("Close", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    // Metric Drill-Down Modal Sheet
    activeMetricSheet?.let { sheetType ->
        ModalBottomSheet(
            onDismissRequest = { activeMetricSheet = null },
            containerColor = colors.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (sheetType) {
                    MetricSheetType.EPISODES -> {
                        Text("Episodes & Audio Split", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                        val total = (uiState.mainAudioEpisodesCount + uiState.hindiEpisodesCount).coerceAtLeast(1)
                        val mainPct = ((uiState.mainAudioEpisodesCount * 100f) / total).toInt()
                        val hindiPct = 100 - mainPct
                        Text("Main (Sub / English Dub): ${uiState.mainAudioEpisodesCount} eps ($mainPct%)", color = colors.onSurface, fontSize = 13.sp)
                        LinearProgressIndicator(
                            progress = { mainPct / 100f },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = colors.primary,
                            trackColor = Color(0xFFF59E0B)
                        )
                        Text("Hindi Dub Zone: ${uiState.hindiEpisodesCount} eps ($hindiPct%)", color = Color(0xFFF59E0B), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    MetricSheetType.TIME -> {
                        Text("Watch Pace & Binge Intel", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                        val totalDays = uiState.heatmapDays.count { it.episodeCount > 0 }.coerceAtLeast(1)
                        val avgMin = ((uiState.totalSecondsWatched / 60.0) / totalDays).toInt()
                        Text("Total Time: ${uiState.timeWatchedFormatted}", color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Peak Binge Day: ${uiState.maxInSingleDay} episodes in 24h", color = colors.tertiary, fontSize = 13.sp)
                        Text("Best Streak: ${uiState.bestStreak} consecutive days", color = Color(0xFF10B981), fontSize = 13.sp)
                        Text("Avg Pace: ~$avgMin min per active day", color = colors.onSurfaceVariant, fontSize = 13.sp)
                    }
                    MetricSheetType.COMPLETED -> {
                        Text("Completed Series (${uiState.completedAnimeCount})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                        val completed = uiState.libraryList.filter {
                            it.status.equals("completed", ignoreCase = true) || (it.totalEpisodes > 0 && it.watchedEpisodes >= it.totalEpisodes)
                        }
                        if (completed.isEmpty()) {
                            Text("Finish a full series in your Library to display it in your Hall of Fame!", color = colors.onSurfaceVariant, fontSize = 13.sp)
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(completed, key = { it.id }) { anime ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.surfaceContainerHigh)
                                            .clickable {
                                                activeMetricSheet = null
                                                onAnimeClick(anime.id, anime.title, anime.poster ?: "")
                                            }
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(anime.title, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                        Text("✓ Completed", color = Color(0xFF10B981), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    MetricSheetType.LIBRARY -> {
                        Text("Library Breakdown (${uiState.libraryList.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
                        Text("Watching: ${uiState.watchingAnimeCount} titles", color = colors.primary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("Completed: ${uiState.completedAnimeCount} titles", color = Color(0xFF10B981), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("Plan to Watch: ${uiState.planToWatchCount} titles", color = Color(0xFFF59E0B), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareStatRow(
    label: String,
    myValue: Int,
    theirValue: Int,
    myLabel: String,
    theirLabel: String
) {
    val colors = NovaTheme.colors
    val maxVal = maxOf(myValue, theirValue, 1).toFloat()
    val myFrac = (myValue.toFloat() / maxVal).coerceIn(0.05f, 1f)
    val theirFrac = (theirValue.toFloat() / maxVal).coerceIn(0.05f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (myValue > theirValue) "👑 $myLabel" else myLabel,
                color = colors.tertiary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = colors.onSurfaceVariant,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (theirValue > myValue) "$theirLabel 👑" else theirLabel,
                color = Color(0xFFFBBF24),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surfaceContainerHighest),
                contentAlignment = Alignment.CenterEnd
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(myFrac)
                        .background(colors.tertiary)
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.surfaceContainerHighest),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(theirFrac)
                        .background(Color(0xFFFBBF24))
                )
            }
        }
    }
}

private fun heatmapCellColor(count: Int, colors: NovaColorTokens, accent: Color = colors.primary): Color = when {
    count <= 0 -> colors.surfaceContainerHigh
    count == 1 -> accent.copy(alpha = 0.30f)
    count in 2..3 -> accent.copy(alpha = 0.58f)
    count in 4..5 -> accent
    else -> accent.copy(alpha = 0.95f)
}

@Composable
private fun GoalStepperRow(
    label: String,
    value: Int,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    val colors = NovaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = colors.onSurface, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = onMinus,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHigh)
            ) {
                Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = colors.onSurface, modifier = Modifier.size(16.dp))
            }
            Text("$value", color = colors.onSurface, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            IconButton(
                onClick = onPlus,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.25f))
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Increase", tint = colors.primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String = "",
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = NovaTheme.colors
    Box(
        modifier = modifier
            .bounceClick(onClick = onClick)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = colors.onSurface)
            Text(text = label, fontSize = 12.sp, color = colors.onSurfaceVariant, fontWeight = FontWeight.Medium)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(text = subtitle, fontSize = 10.sp, color = colors.primary.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
fun AchievementRow(
    item: AchievementItem,
    onClick: () -> Unit
) {
    val colors = NovaTheme.colors
    val tc = tierColor(item.tier)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .bounceClick(onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(if (item.unlocked) colors.surfaceContainerLow else colors.surfaceContainerLow.copy(alpha = 0.4f))
            .border(
                1.dp,
                if (item.unlocked) tc.copy(alpha = 0.45f) else colors.outlineVariant.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (item.unlocked) tc.copy(alpha = 0.16f) else colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (!item.unlocked && item.isSecret) {
                Icon(Icons.Filled.Lock, contentDescription = "Secret", tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            } else {
                Text(text = item.emoji, fontSize = 20.sp)
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = item.title,
                    fontWeight = FontWeight.Bold,
                    color = if (item.unlocked) Color.White else colors.onSurfaceVariant,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = tc.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = item.tier.label,
                        color = tc,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.description,
                color = if (item.unlocked) colors.onSurfaceVariant else colors.onSurfaceVariant,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LinearProgressIndicator(
                    progress = { item.progressFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = if (item.unlocked) Color(0xFF10B981) else tc,
                    trackColor = colors.surfaceContainerHighest
                )
                Text(
                    text = item.progressText,
                    color = if (item.unlocked) Color(0xFF10B981) else colors.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
