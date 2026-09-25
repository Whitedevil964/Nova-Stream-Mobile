package com.example.novastreammobile.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.theme.CinemaAccent
import com.example.novastreammobile.theme.CinemaBorder
import com.example.novastreammobile.theme.CinemaElevated
import com.example.novastreammobile.ui.components.bounceClick
import java.util.Calendar
import java.util.Locale

data class StreakData(
    val streak: Int,
    val isActiveToday: Boolean
)

private fun getDayKey(timestamp: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
}

private fun calculateStreak(timestamps: List<Long>): StreakData {
    if (timestamps.isEmpty()) return StreakData(streak = 0, isActiveToday = false)

    val activeDays = timestamps.map { getDayKey(it) }.toSet()
    val todayCal = Calendar.getInstance()
    val todayKey = getDayKey(todayCal.timeInMillis)

    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val yesterdayKey = getDayKey(yesterdayCal.timeInMillis)

    val isActiveToday = activeDays.contains(todayKey)
    val isActiveYesterday = activeDays.contains(yesterdayKey)

    if (!isActiveToday && !isActiveYesterday) {
        return StreakData(streak = 0, isActiveToday = false)
    }

    var streak = 0
    val checkCal = Calendar.getInstance()
    if (!isActiveToday) {
        // Active yesterday, counting backwards from yesterday
        checkCal.add(Calendar.DAY_OF_YEAR, -1)
    }

    while (activeDays.contains(getDayKey(checkCal.timeInMillis))) {
        streak++
        checkCal.add(Calendar.DAY_OF_YEAR, -1)
    }

    return StreakData(streak = streak, isActiveToday = isActiveToday)
}

@Composable
fun StatsScreen(
    viewModel: StatsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val historyList = uiState.historyList
    val libraryList = uiState.libraryList
    val downloadsList = uiState.downloadsList

    // 1. Streak Calculation
    val timestamps = remember(historyList) { historyList.map { it.updatedAt } }
    val streakData = remember(timestamps) { calculateStreak(timestamps) }

    // 2. Episodes Watched
    val totalEpisodes = remember(historyList) { historyList.distinctBy { it.videoId }.size }

    // 3. Time Watched
    val totalSeconds = remember(historyList) {
        historyList.sumOf { item ->
            if (item.progressTime > 30f) {
                item.progressTime.toDouble()
            } else if (item.isWatched) {
                if (item.duration > 60f) item.duration.toDouble() else 1440.0
            } else {
                item.progressTime.toDouble()
            }
        }
    }
    val timeWatchedStr = remember(totalSeconds) {
        val hours = totalSeconds / 3600.0
        if (hours >= 1.0) {
            String.format(Locale.US, "%.1fh", hours)
        } else {
            val mins = (totalSeconds / 60.0).toInt()
            "${mins}m"
        }
    }

    // 4. Completed Anime
    val completedCount = remember(libraryList) {
        libraryList.count {
            it.status.equals("completed", ignoreCase = true) ||
                (it.totalEpisodes > 0 && it.watchedEpisodes >= it.totalEpisodes)
        }
    }

    // 5. In Library
    val libraryCount = libraryList.size

    // 6. Downloads info
    val completedDownloads = remember(downloadsList) { downloadsList.filter { it.status == "COMPLETED" } }
    val totalDownloadedBytes = remember(completedDownloads) { completedDownloads.sumOf { it.downloadedBytes } }
    val downloadedMb = totalDownloadedBytes / (1024 * 1024)

    // 7. Dynamic Achievements calculations
    val maxInSingleDay = remember(timestamps) {
        if (timestamps.isEmpty()) 0
        else timestamps.groupingBy { getDayKey(it) }.eachCount().values.maxOrNull() ?: 0
    }
    val isNightOwl = remember(timestamps) {
        timestamps.any { ts ->
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hour in 1..4 // Between 1:00 AM and 4:59 AM
        }
    }

    val isFirstStepUnlocked = totalEpisodes >= 1
    val isBingerUnlocked = maxInSingleDay >= 3
    val isNightOwlUnlocked = isNightOwl
    val isOtakuMasterUnlocked = totalEpisodes >= 25
    val isOfflineUnlocked = completedDownloads.isNotEmpty()
    val isCompletionistUnlocked = completedCount >= 1

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 24.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "My Intel & Stats",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Streak Banner Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CinemaElevated)
                    .border(1.dp, CinemaBorder, RoundedCornerShape(20.dp))
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(text = if (streakData.streak > 0) "🔥" else "⏳", fontSize = 24.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (streakData.streak) {
                                    0 -> "0 Days Streak"
                                    1 -> "1 Day Streak"
                                    else -> "${streakData.streak} Days Streak"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = Color.White
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = when {
                                streakData.streak == 0 -> "Watch an episode today to ignite your streak!"
                                streakData.isActiveToday -> "You're on fire! Keep watching daily."
                                else -> "Watch today to keep your ${streakData.streak}-day streak alive!"
                            },
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 13.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    val (badgeText, badgeColor) = when {
                        streakData.isActiveToday -> Pair("ACTIVE", Color(0xFF10B981))
                        streakData.streak > 0 -> Pair("KEEP ALIVE", CinemaAccent)
                        else -> Pair("START TODAY", Color.White.copy(alpha = 0.4f))
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = badgeColor.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // 2x2 Metric Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricCard(
                    icon = Icons.Filled.PlayArrow,
                    label = "Episodes Watched",
                    value = "$totalEpisodes",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Filled.History,
                    label = "Time Watched",
                    value = timeWatchedStr,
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
                    value = "$completedCount Anime",
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    icon = Icons.Filled.Favorite,
                    label = "In Library",
                    value = "$libraryCount Titles",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Optional Offline Storage Summary Card
        if (completedDownloads.isNotEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CinemaElevated)
                        .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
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
                                .background(CinemaAccent.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                tint = CinemaAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Offline Storage",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = Color.White
                            )
                            Text(
                                text = "${completedDownloads.size} episodes saved locally ($downloadedMb MB)",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.5f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f))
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

        // Achievements Section
        item {
            Text(
                text = "Achievements",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AchievementRow(
                    emoji = "⚡",
                    title = "First Step",
                    desc = "Began your anime journey (watched first episode)",
                    progressText = "${minOf(totalEpisodes, 1)} / 1",
                    unlocked = isFirstStepUnlocked
                )
                AchievementRow(
                    emoji = "🏆",
                    title = "The Binger",
                    desc = "Watched 3+ episodes in a single day",
                    progressText = "${minOf(maxInSingleDay, 3)} / 3 in a day",
                    unlocked = isBingerUnlocked
                )
                AchievementRow(
                    emoji = "🌙",
                    title = "Night Owl",
                    desc = "Streamed anime during midnight hours (1 AM - 5 AM)",
                    progressText = if (isNightOwlUnlocked) "Completed" else "Watch past 1 AM",
                    unlocked = isNightOwlUnlocked
                )
                AchievementRow(
                    emoji = "👑",
                    title = "Otaku Master",
                    desc = "Watched 25+ total anime episodes",
                    progressText = "${minOf(totalEpisodes, 25)} / 25",
                    unlocked = isOtakuMasterUnlocked
                )
                AchievementRow(
                    emoji = "💾",
                    title = "Offline Collector",
                    desc = "Downloaded an episode for offline watching",
                    progressText = if (isOfflineUnlocked) "${completedDownloads.size} downloaded" else "0 / 1 downloaded",
                    unlocked = isOfflineUnlocked
                )
                AchievementRow(
                    emoji = "🌟",
                    title = "Completionist",
                    desc = "Finished an entire anime series",
                    progressText = "${minOf(completedCount, 1)} / 1",
                    unlocked = isCompletionistUnlocked
                )
            }
        }
    }
}

@Composable
fun MetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .bounceClick { }
            .clip(RoundedCornerShape(16.dp))
            .background(CinemaElevated)
            .border(1.dp, CinemaBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Icon(icon, contentDescription = null, tint = CinemaAccent, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Text(text = label, fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f))
        }
    }
}

@Composable
fun AchievementRow(
    emoji: String,
    title: String,
    desc: String,
    progressText: String,
    unlocked: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (unlocked) CinemaElevated else CinemaElevated.copy(alpha = 0.35f))
            .border(
                1.dp,
                if (unlocked) Color(0xFF10B981).copy(alpha = 0.35f) else CinemaBorder.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp)
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (unlocked) Color(0xFF10B981).copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center
        ) {
            Text(text = emoji, fontSize = 20.sp)
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = if (unlocked) Color.White else Color.White.copy(alpha = 0.5f),
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "• $progressText",
                    color = if (unlocked) Color(0xFF10B981).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.35f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = desc,
                color = if (unlocked) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.3f),
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (unlocked) Color(0xFF10B981).copy(alpha = 0.15f) else Color.White.copy(alpha = 0.06f),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (unlocked) Color(0xFF10B981).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.1f)
            )
        ) {
            Text(
                text = if (unlocked) "UNLOCKED" else "LOCKED",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) Color(0xFF10B981) else Color.White.copy(alpha = 0.3f),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
