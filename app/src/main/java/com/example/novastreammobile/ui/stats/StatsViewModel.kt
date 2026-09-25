package com.example.novastreammobile.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.repository.AnimeRepository
import com.example.novastreammobile.data.repository.DownloadRepository
import com.example.novastreammobile.data.repository.WatchHistoryRepository
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.Calendar
import java.util.Locale

data class UserStatsState(
    val streak: Int = 0,
    val isStreakActiveToday: Boolean = false,
    val totalEpisodesWatched: Int = 0,
    val timeWatchedFormatted: String = "0m",
    val completedAnimeCount: Int = 0,
    val watchingAnimeCount: Int = 0,
    val downloadsCount: Int = 0,
    val historyList: List<WatchHistoryEntity> = emptyList(),
    val libraryList: List<AnimeEntity> = emptyList(),
    val downloadsList: List<DownloadEntity> = emptyList()
)

/**
 * ViewModel for StatsScreen.
 * Aggregates watch history, bookmarks, and downloads into clean UI stats.
 */
class StatsViewModel(
    animeRepository: AnimeRepository = ServiceLocator.animeRepository,
    watchHistoryRepository: WatchHistoryRepository = ServiceLocator.watchHistoryRepository,
    downloadRepository: DownloadRepository = ServiceLocator.downloadRepository
) : ViewModel() {

    val uiState: StateFlow<UserStatsState> = combine(
        watchHistoryRepository.getAllHistory(),
        animeRepository.getAllAnime(),
        downloadRepository.getAllDownloads()
    ) { history, library, downloads ->
        // Streak calculation
        val timestamps = history.map { it.updatedAt }
        val streakData = calculateStreak(timestamps)

        // Episodes Watched
        val episodesWatched = history.distinctBy { it.videoId }.size

        // Time Watched
        val totalSeconds = history.sumOf { item ->
            if (item.progressTime > 30f) {
                item.progressTime.toDouble()
            } else if (item.isWatched) {
                if (item.duration > 60f) item.duration.toDouble() else 1440.0
            } else {
                item.progressTime.toDouble()
            }
        }
        val hours = totalSeconds / 3600.0
        val timeStr = if (hours >= 1.0) {
            String.format(Locale.US, "%.1fh", hours)
        } else {
            val mins = (totalSeconds / 60.0).toInt()
            "${mins}m"
        }

        val completedCount = library.count { it.status.equals("completed", ignoreCase = true) }
        val watchingCount = library.count { it.status.equals("watching", ignoreCase = true) }

        UserStatsState(
            streak = streakData.streak,
            isStreakActiveToday = streakData.isActiveToday,
            totalEpisodesWatched = episodesWatched,
            timeWatchedFormatted = timeStr,
            completedAnimeCount = completedCount,
            watchingAnimeCount = watchingCount,
            downloadsCount = downloads.size,
            historyList = history,
            libraryList = library,
            downloadsList = downloads
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserStatsState()
    )

    private fun calculateStreak(timestamps: List<Long>): StreakData {
        if (timestamps.isEmpty()) return StreakData(0, false)

        val cal = Calendar.getInstance()
        val todayKey = getDayKey(cal.timeInMillis)

        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayKey = getDayKey(cal.timeInMillis)

        val activeDays = timestamps.map { getDayKey(it) }.toSet()
        val isActiveToday = activeDays.contains(todayKey)

        if (!isActiveToday && !activeDays.contains(yesterdayKey)) {
            return StreakData(0, false)
        }

        var streak = 0
        val checkCal = Calendar.getInstance()
        if (!isActiveToday) {
            checkCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        while (activeDays.contains(getDayKey(checkCal.timeInMillis))) {
            streak++
            checkCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        return StreakData(streak = streak, isActiveToday = isActiveToday)
    }

    private fun getDayKey(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    }
}
