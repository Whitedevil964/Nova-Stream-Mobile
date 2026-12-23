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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RankTier(
    val level: Int,
    val title: String,
    val emoji: String,
    val minXp: Int
)

enum class AchievementTier(val label: String) {
    BRONZE("BRONZE"),
    SILVER("SILVER"),
    GOLD("GOLD"),
    MYTHIC("MYTHIC")
}

data class AchievementItem(
    val id: String,
    val emoji: String,
    val title: String,
    val description: String,
    val hint: String,
    val progressText: String,
    val progressFraction: Float,
    val unlocked: Boolean,
    val tier: AchievementTier,
    val isSecret: Boolean = false
)

data class HeatmapDay(
    val dayKey: String,
    val dateLabel: String,
    val shortDayLabel: String,
    val episodeCount: Int,
    val items: List<WatchHistoryEntity>
)

data class GenreStat(
    val name: String,
    val weight: Int,
    val percentage: Int
)

data class TopAnimeStat(
    val animeId: String,
    val title: String,
    val posterUrl: String?,
    val episodesWatched: Int,
    val isHindi: Boolean
)

data class XpBreakdown(
    val totalXp: Int = 0,
    val episodesXp: Int = 0,
    val completionsXp: Int = 0,
    val streakXp: Int = 0,
    val offlineXp: Int = 0
)

data class WatchArchetype(
    val id: String = "balanced_explorer",
    val emoji: String = "🧭",
    val title: String = "Season Explorer",
    val tagline: String = "A steady, balanced anime adventurer discovering new worlds."
)

data class UserStatsState(
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val streakFreezes: Int = 0,
    val isStreakActiveToday: Boolean = false,
    val isWeekend2x: Boolean = false,
    val isVerified: Boolean = false,
    val xpToNextRank: Int = 0,
    val isNearMiss: Boolean = false,
    val totalEpisodesWatched: Int = 0,
    val totalSecondsWatched: Double = 0.0,
    val timeWatchedFormatted: String = "0m",
    val completedAnimeCount: Int = 0,
    val watchingAnimeCount: Int = 0,
    val planToWatchCount: Int = 0,
    val downloadsCount: Int = 0,
    val downloadedMb: Long = 0L,
    val todayEpisodesCount: Int = 0,
    val last7DaysEpisodesCount: Int = 0,
    val maxInSingleDay: Int = 0,
    val mainAudioEpisodesCount: Int = 0,
    val hindiEpisodesCount: Int = 0,
    val currentRank: RankTier = StatsEngine.RANK_TIERS.first(),
    val nextRank: RankTier? = StatsEngine.RANK_TIERS[1],
    val xpProgressFraction: Float = 0f,
    val xpBreakdown: XpBreakdown = XpBreakdown(),
    val heatmapDays: List<HeatmapDay> = emptyList(),
    val last7DaysBars: List<HeatmapDay> = emptyList(),
    val topGenres: List<GenreStat> = emptyList(),
    val radarGenres: List<GenreStat> = emptyList(),
    val topWatchedAnime: List<TopAnimeStat> = emptyList(),
    val heatmap365Days: List<HeatmapDay> = emptyList(),
    val activeDaysCount: Int = 0,
    val maxBingeDateLabel: String = "—",
    val yearLabel: Int = 2026,
    val nightEpisodesCount: Int = 0,
    val weekendEpisodesCount: Int = 0,
    val archetype: WatchArchetype = WatchArchetype(),
    val achievements: List<AchievementItem> = emptyList(),
    val historyList: List<WatchHistoryEntity> = emptyList(),
    val libraryList: List<AnimeEntity> = emptyList(),
    val downloadsList: List<DownloadEntity> = emptyList()
)

object StatsEngine {
    val RANK_TIERS = listOf(
        RankTier(1, "Academy Student", "🎒", 0),
        RankTier(2, "Genin", "🌀", 500),
        RankTier(3, "Chunin", "⚔️", 1500),
        RankTier(4, "Jonin", "⚡", 4000),
        RankTier(5, "Hashira", "🔥", 8500),
        RankTier(6, "Phantom Captain", "🗡️", 15000),
        RankTier(7, "Hokage / Yonko", "👑", 25000),
        RankTier(8, "Pirate King", "🏴‍☠️", 40000),
        RankTier(9, "Shadow Monarch", "🌑", 55000),
        RankTier(10, "Soul King", "✨", 70000),
        RankTier(11, "Celestial Sage", "🌌", 85000),
        RankTier(12, "Eternal Otaku God", "🏆", 100000)
    )

    fun dayKeyOf(timestamp: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
    }

    fun calculateStreaks(timestamps: List<Long>, nowMillis: Long = System.currentTimeMillis()): Triple<Int, Boolean, Int> {
        if (timestamps.isEmpty()) return Triple(0, false, 0)

        val activeDayMillis = timestamps.map { ts ->
            Calendar.getInstance().apply {
                timeInMillis = ts
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }.distinct().sorted()

        val activeKeys = timestamps.map { dayKeyOf(it) }.toSet()
        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = dayKeyOf(todayCal.timeInMillis)
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val yesterdayKey = dayKeyOf(yesterdayCal.timeInMillis)

        var bestStreak = 1
        var running = 1
        var freezesEarned = 0
        for (i in 1 until activeDayMillis.size) {
            val diffDays = ((activeDayMillis[i] - activeDayMillis[i - 1]) / 86_400_000L).toInt()
            if (diffDays == 1) {
                running++
                if (running % 7 == 0 && freezesEarned < 2) freezesEarned++
                if (running > bestStreak) bestStreak = running
            } else if (diffDays == 2 && freezesEarned > 0) {
                freezesEarned--
                running++
                if (running > bestStreak) bestStreak = running
            } else if (diffDays > 1) {
                running = 1
            }
        }

        val isActiveToday = activeKeys.contains(todayKey)
        val twoDaysCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -2)
        }
        val twoDaysKey = dayKeyOf(twoDaysCal.timeInMillis)
        val checkCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        if (!isActiveToday && !activeKeys.contains(yesterdayKey)) {
            if (activeKeys.contains(twoDaysKey) && freezesEarned > 0) {
                freezesEarned--
                checkCal.add(Calendar.DAY_OF_YEAR, -2)
            } else {
                return Triple(0, false, bestStreak)
            }
        } else if (!isActiveToday) {
            checkCal.add(Calendar.DAY_OF_YEAR, -1)
        }

        var currentStreak = 0
        var freezesLeft = freezesEarned
        while (true) {
            if (activeKeys.contains(dayKeyOf(checkCal.timeInMillis))) {
                currentStreak++
                checkCal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                val prevCal = (checkCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
                if (activeKeys.contains(dayKeyOf(prevCal.timeInMillis)) && freezesLeft > 0) {
                    freezesLeft--
                    checkCal.add(Calendar.DAY_OF_YEAR, -1)
                } else {
                    break
                }
            }
        }

        return Triple(currentStreak, isActiveToday, maxOf(bestStreak, currentStreak))
    }

    fun computeStats(
        history: List<WatchHistoryEntity>,
        library: List<AnimeEntity>,
        downloads: List<DownloadEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): UserStatsState {
        val rawUnique = history.distinctBy { it.videoId }

        // Anti-cheat v2.6.3: detect bulk "Mark All Watched" bursts (3+ eps of same anime with fake 1440s within 10s)
        val bulkFakeVids = rawUnique
            .filter { kotlin.math.abs(it.progressTime - 1440f) < 1f && kotlin.math.abs(it.duration - 1440f) < 1f }
            .groupBy { it.animeId to (it.updatedAt / 10000L) }
            .values
            .filter { it.size >= 3 }
            .flatten()
            .map { it.videoId }
            .toSet()

        // Only count episodes with real playback progress (>= 60s) and not bulk-marked
        val uniqueHistory = rawUnique.filter { it.videoId !in bulkFakeVids && it.progressTime >= 60f }

        val timestamps = uniqueHistory.map { it.updatedAt }
        val (streak, isActiveToday, bestStreak) = calculateStreaks(timestamps, nowMillis)
        val streakFreezes = (bestStreak / 7).coerceAtMost(2)

        val fullyWatchedCount = uniqueHistory.count { it.isWatched }
        val inProgressCount = uniqueHistory.size - fullyWatchedCount
        val totalEpisodes = uniqueHistory.size

        val totalSeconds = uniqueHistory.sumOf { minOf(it.progressTime.toDouble(), 3600.0) }
        val verifiedWatchedAnimeIds = uniqueHistory.filter { it.isWatched }.map { it.animeId }.toSet()
        val dayXpCounts = HashMap<String, Int>()
        var episodesXp = 0
        for (item in uniqueHistory.sortedBy { it.updatedAt }) {
            val dk = dayKeyOf(item.updatedAt)
            val cnt = (dayXpCounts[dk] ?: 0) + 1
            dayXpCounts[dk] = cnt
            if (cnt <= 24) {
                val cal = Calendar.getInstance().apply { timeInMillis = item.updatedAt }
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                val mult = if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) 2 else 1
                episodesXp += (if (item.isWatched) 10 else 2) * mult
            }
        }
        val hours = totalSeconds / 3600.0
        val timeStr = if (hours >= 1.0) {
            String.format(Locale.US, "%.1fh", hours)
        } else {
            "${(totalSeconds / 60.0).toInt()}m"
        }

        val completedCount = library.count {
            it.status.equals("completed", ignoreCase = true) ||
                (it.totalEpisodes > 0 && it.watchedEpisodes >= it.totalEpisodes)
        }
        val verifiedCompletedCount = library.count {
            (it.status.equals("completed", ignoreCase = true) ||
                (it.totalEpisodes > 0 && it.watchedEpisodes >= it.totalEpisodes)) &&
                it.id in verifiedWatchedAnimeIds
        }
        val watchingCount = library.count { it.status.equals("watching", ignoreCase = true) }
        val planCount = library.count { it.status.equals("plan_to_watch", ignoreCase = true) }

        val completedDownloads = downloads.filter { it.status == "COMPLETED" }
        val downloadedMb = completedDownloads.sumOf { it.downloadedBytes } / (1024L * 1024L)

        // XP System (Mid-Hard Progression — verified playback + Weekend 2x XP)
        val completionsXp = verifiedCompletedCount * 75
        val streakXp = bestStreak * 35
        val offlineXp = minOf(completedDownloads.size, 30) * 5
        val totalXp = episodesXp + completionsXp + streakXp + offlineXp

        val rankIdx = RANK_TIERS.indexOfLast { totalXp >= it.minXp }.coerceAtLeast(0)
        val currentRank = RANK_TIERS[rankIdx]
        val nextRank = RANK_TIERS.getOrNull(rankIdx + 1)
        val xpProgressFraction = if (nextRank != null) {
            val span = (nextRank.minXp - currentRank.minXp).coerceAtLeast(1)
            ((totalXp - currentRank.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }

        // Day aggregations & 52-week (364-day) + 12-week (84-day) Heatmaps
        val byDayKey = uniqueHistory.groupBy { dayKeyOf(it.updatedAt) }
        val todayKey = dayKeyOf(nowMillis)
        val todayCount = byDayKey[todayKey]?.size ?: 0
        val maxDayEntry = byDayKey.maxByOrNull { it.value.size }
        val maxInDay = maxDayEntry?.value?.size ?: 0
        val dateFmt = SimpleDateFormat("MMM d", Locale.US)
        val dowFmt = SimpleDateFormat("EEE", Locale.US)
        val maxBingeDateLabel = maxDayEntry?.value?.firstOrNull()?.updatedAt?.let {
            if (dayKeyOf(it) == todayKey) "Today" else dateFmt.format(Date(it))
        } ?: "—"

        val heatmap364Days = (363 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -daysAgo)
            }
            val key = dayKeyOf(cal.timeInMillis)
            val dayItems = byDayKey[key].orEmpty().sortedByDescending { it.updatedAt }
            HeatmapDay(
                dayKey = key,
                dateLabel = if (daysAgo == 0) "Today" else dateFmt.format(Date(cal.timeInMillis)),
                shortDayLabel = dowFmt.format(Date(cal.timeInMillis)).take(1),
                episodeCount = dayItems.size,
                items = dayItems
            )
        }
        val heatmapDays = heatmap364Days.takeLast(84)
        val last7DaysBars = heatmapDays.takeLast(7)
        val last7Count = last7DaysBars.sumOf { it.episodeCount }
        val activeDaysCount = byDayKey.size
        val yearLabel = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.YEAR)

        // Audio split (Main Sub/Eng vs Hindi Dub)
        val hindiEps = uniqueHistory.count { it.animeId.startsWith("hindi_") || it.videoId.startsWith("hindi_") }
        val mainEps = totalEpisodes - hindiEps

        // Genre DNA
        val genreWeights = mutableMapOf<String, Int>()
        library.forEach { anime ->
            val weight = maxOf(1, anime.watchedEpisodes)
            anime.genres?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.forEach { genre ->
                genreWeights[genre] = (genreWeights[genre] ?: 0) + weight
            }
        }
        val totalGenreWeight = genreWeights.values.sum().coerceAtLeast(1)
        val topGenres = genreWeights.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (name, w) ->
                GenreStat(
                    name = name,
                    weight = w,
                    percentage = ((w * 100f) / totalGenreWeight).toInt().coerceIn(1, 100)
                )
            }
        val maxGenreWeight = (genreWeights.values.maxOrNull() ?: 1).coerceAtLeast(1)
        val radarGenres = genreWeights.entries
            .sortedByDescending { it.value }
            .take(6)
            .map { (name, w) ->
                GenreStat(
                    name = name,
                    weight = w,
                    percentage = ((w * 100f) / maxGenreWeight).toInt().coerceIn(12, 100)
                )
            }

        // Top Watched Anime
        val libraryMap = library.associateBy { it.id }
        val topWatched = uniqueHistory
            .groupBy { it.animeId.ifBlank { it.videoId.substringBefore("-ep") } }
            .mapNotNull { (aid, list) ->
                if (aid.isBlank()) return@mapNotNull null
                val lib = libraryMap[aid]
                val latest = list.maxByOrNull { it.updatedAt }
                val title = latest?.animeTitle?.takeIf { it.isNotBlank() && it != "null" }
                    ?: lib?.title?.takeIf { it.isNotBlank() }
                    ?: return@mapNotNull null
                TopAnimeStat(
                    animeId = aid,
                    title = title,
                    posterUrl = latest?.posterUrl ?: lib?.poster,
                    episodesWatched = maxOf(list.size, lib?.watchedEpisodes ?: 0),
                    isHindi = aid.startsWith("hindi_")
                )
            }
            .sortedByDescending { it.episodesWatched }
            .take(5)

        // Late-night (1 AM - 4:59 AM), dawn (5 AM - 7:59 AM), & weekend episodes
        val nightOwlCount = uniqueHistory.count { item ->
            val h = Calendar.getInstance().apply { timeInMillis = item.updatedAt }.get(Calendar.HOUR_OF_DAY)
            h in 1..4
        }
        val lateEveningNightCount = uniqueHistory.count { item ->
            val h = Calendar.getInstance().apply { timeInMillis = item.updatedAt }.get(Calendar.HOUR_OF_DAY)
            h >= 22 || h <= 4
        }
        val dawnPatrolCount = uniqueHistory.count { item ->
            val h = Calendar.getInstance().apply { timeInMillis = item.updatedAt }.get(Calendar.HOUR_OF_DAY)
            h in 5..7
        }
        val weekendEpisodesCount = uniqueHistory.count { item ->
            val dow = Calendar.getInstance().apply { timeInMillis = item.updatedAt }.get(Calendar.DAY_OF_WEEK)
            dow == Calendar.SATURDAY || dow == Calendar.SUNDAY
        }
        val totalHoursInt = hours.toInt()
        val distinctGenresCount = genreWeights.size
        val maxEpsSingleAnime = topWatched.maxOfOrNull { it.episodesWatched } ?: 0

        val archetype = determineArchetype(
            totalEpisodes = totalEpisodes,
            maxInDay = maxInDay,
            lateNightCount = lateEveningNightCount,
            weekendCount = weekendEpisodesCount,
            hindiCount = hindiEps,
            distinctGenresCount = distinctGenresCount
        )

        // Tri-Audio Secret Criteria: Watched Main + Watched Hindi + 1+ Completed Download
        val triStages = listOf(mainEps > 0, hindiEps > 0, completedDownloads.isNotEmpty()).count { it }

        val achievements = listOf(
            AchievementItem(
                id = "first_ignition",
                emoji = "⚡",
                title = "First Ignition",
                description = "Finish your very first anime episode",
                hint = "Watch 1 episode to completion",
                progressText = "${minOf(fullyWatchedCount, 1)} / 1 ep",
                progressFraction = (fullyWatchedCount / 1f).coerceIn(0f, 1f),
                unlocked = fullyWatchedCount >= 1,
                tier = AchievementTier.BRONZE
            ),
            AchievementItem(
                id = "library_curator",
                emoji = "📚",
                title = "Library Curator",
                description = "Build a personal vault with 15+ anime titles",
                hint = "Bookmark 15 series in your Library",
                progressText = "${minOf(library.size, 15)} / 15 titles",
                progressFraction = (library.size / 15f).coerceIn(0f, 1f),
                unlocked = library.size >= 15,
                tier = AchievementTier.BRONZE
            ),
            AchievementItem(
                id = "desi_otaku",
                emoji = "🇮🇳",
                title = "Desi Otaku",
                description = "Stream 10+ episodes inside the Hindi Dub Zone",
                hint = "Watch 10 episodes from the dedicated Hindi section",
                progressText = "${minOf(hindiEps, 10)} / 10 Hindi eps",
                progressFraction = (hindiEps / 10f).coerceIn(0f, 1f),
                unlocked = hindiEps >= 10,
                tier = AchievementTier.BRONZE
            ),
            AchievementItem(
                id = "arc_crusher",
                emoji = "🍿",
                title = "Arc Crusher",
                description = "Devour 6 or more episodes in a single day",
                hint = "Watch 6 episodes within one calendar day",
                progressText = "${minOf(maxInDay, 6)} / 6 in a day",
                progressFraction = (maxInDay / 6f).coerceIn(0f, 1f),
                unlocked = maxInDay >= 6,
                tier = AchievementTier.BRONZE
            ),
            AchievementItem(
                id = "week_of_fire",
                emoji = "🔥",
                title = "Week of Fire",
                description = "Maintain an unbroken 7-day anime watch streak",
                hint = "Watch at least 1 episode every day for 7 days straight",
                progressText = "${minOf(bestStreak, 7)} / 7 days",
                progressFraction = (bestStreak / 7f).coerceIn(0f, 1f),
                unlocked = bestStreak >= 7,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "weekend_warrior",
                emoji = "🗓️",
                title = "Weekend Warrior",
                description = "Watch 10+ episodes across Saturdays & Sundays",
                hint = "Log 10 weekend episodes",
                progressText = "${minOf(weekendEpisodesCount, 10)} / 10 weekend eps",
                progressFraction = (weekendEpisodesCount / 10f).coerceIn(0f, 1f),
                unlocked = weekendEpisodesCount >= 10,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "day_one_hours",
                emoji = "⏱️",
                title = "24-Hour Club",
                description = "Spend a full 24 hours watching anime on NovaStream",
                hint = "Accumulate 24 hours of total watch time",
                progressText = "${minOf(totalHoursInt, 24)} / 24 hrs",
                progressFraction = (totalHoursInt / 24f).coerceIn(0f, 1f),
                unlocked = totalHoursInt >= 24,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "genre_nomad",
                emoji = "🌈",
                title = "Genre Nomad",
                description = "Explore 8+ distinct anime genres in your Library",
                hint = "Save/watch titles spanning 8 unique genres",
                progressText = "${minOf(distinctGenresCount, 8)} / 8 genres",
                progressFraction = (distinctGenresCount / 8f).coerceIn(0f, 1f),
                unlocked = distinctGenresCount >= 8,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "midnight_shinobi",
                emoji = "🦉",
                title = "Midnight Shinobi",
                description = "Watch 5 episodes during late-night hours (1 AM – 5 AM)",
                hint = "Stream 5 separate episodes between 01:00 and 04:59",
                progressText = "${minOf(nightOwlCount, 5)} / 5 late eps",
                progressFraction = (nightOwlCount / 5f).coerceIn(0f, 1f),
                unlocked = nightOwlCount >= 5,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "dawn_patrol",
                emoji = "🌅",
                title = if (dawnPatrolCount >= 3) "Dawn Patrol" else "??? (Secret Badge)",
                description = if (dawnPatrolCount >= 3) {
                    "Caught 3+ sunrise episodes between 5 AM and 8 AM"
                } else {
                    "Hidden time-of-day milestone for early risers"
                },
                hint = if (dawnPatrolCount >= 3) {
                    "Unlocked by watching 3 episodes between 05:00 and 07:59"
                } else {
                    "Hint: Start watching early in the morning before 8 AM"
                },
                progressText = "${minOf(dawnPatrolCount, 3)} / 3 dawn eps",
                progressFraction = (dawnPatrolCount / 3f).coerceIn(0f, 1f),
                unlocked = dawnPatrolCount >= 3,
                tier = AchievementTier.SILVER,
                isSecret = true
            ),
            AchievementItem(
                id = "offline_archivist",
                emoji = "💾",
                title = "Offline Archivist",
                description = "Build a local vault with 10+ downloaded episodes",
                hint = "Complete 10 offline episode downloads",
                progressText = "${minOf(completedDownloads.size, 10)} / 10 files",
                progressFraction = (completedDownloads.size / 10f).coerceIn(0f, 1f),
                unlocked = completedDownloads.size >= 10,
                tier = AchievementTier.SILVER
            ),
            AchievementItem(
                id = "tri_audio_explorer",
                emoji = "🎧",
                title = if (triStages >= 3) "Tri-Audio Explorer" else "??? (Secret Badge)",
                description = if (triStages >= 3) {
                    "Mastered Main Sub/Dub, Hindi Dub Zone, and Offline Vault"
                } else {
                    "Mystery milestone hidden across NovaStream's modes"
                },
                hint = if (triStages >= 3) {
                    "Unlocked across Main, Hindi Dub, and Offline Downloads"
                } else {
                    "Hint: Try watching in both Main & Hindi sections plus saving an offline episode"
                },
                progressText = "$triStages / 3 modes",
                progressFraction = (triStages / 3f).coerceIn(0f, 1f),
                unlocked = triStages >= 3,
                tier = AchievementTier.SILVER,
                isSecret = true
            ),
            AchievementItem(
                id = "blitz_marathon",
                emoji = "⚔️",
                title = "Blitz Marathon",
                description = "Watch 12+ episodes in one relentless 24-hour binge",
                hint = "Hit 12 episodes in a single calendar day",
                progressText = "${minOf(maxInDay, 12)} / 12 in a day",
                progressFraction = (maxInDay / 12f).coerceIn(0f, 1f),
                unlocked = maxInDay >= 12,
                tier = AchievementTier.GOLD
            ),
            AchievementItem(
                id = "archive_fortress",
                emoji = "🏯",
                title = "Archive Fortress",
                description = "Stockpile 25+ downloaded episodes for zero-signal trips",
                hint = "Complete 25 offline episode downloads",
                progressText = "${minOf(completedDownloads.size, 25)} / 25 files",
                progressFraction = (completedDownloads.size / 25f).coerceIn(0f, 1f),
                unlocked = completedDownloads.size >= 25,
                tier = AchievementTier.GOLD
            ),
            AchievementItem(
                id = "century_club",
                emoji = "🎌",
                title = "Century Club",
                description = "Cross the 100 total episodes watched milestone",
                hint = "Watch 100 unique episodes",
                progressText = "${minOf(totalEpisodes, 100)} / 100 eps",
                progressFraction = (totalEpisodes / 100f).coerceIn(0f, 1f),
                unlocked = totalEpisodes >= 100,
                tier = AchievementTier.GOLD
            ),
            AchievementItem(
                id = "hundred_hour_legend",
                emoji = "⚡",
                title = "100-Hour Legend",
                description = "Log 100+ hours of pure anime watch time",
                hint = "Reach 100 hours watched",
                progressText = "${minOf(totalHoursInt, 100)} / 100 hrs",
                progressFraction = (totalHoursInt / 100f).coerceIn(0f, 1f),
                unlocked = totalHoursInt >= 100,
                tier = AchievementTier.GOLD
            ),
            AchievementItem(
                id = "long_runner_conqueror",
                emoji = "♾️",
                title = if (maxEpsSingleAnime >= 50) "Long-Runner Conqueror" else "??? (Secret Badge)",
                description = if (maxEpsSingleAnime >= 50) {
                    "Conquered 50+ episodes inside a single anime series"
                } else {
                    "Hidden dedication badge for long-running epics"
                },
                hint = if (maxEpsSingleAnime >= 50) {
                    "Watched 50+ episodes of one title"
                } else {
                    "Hint: Commit deep into a single multi-season epic (50+ eps)"
                },
                progressText = "${minOf(maxEpsSingleAnime, 50)} / 50 eps in 1 title",
                progressFraction = (maxEpsSingleAnime / 50f).coerceIn(0f, 1f),
                unlocked = maxEpsSingleAnime >= 50,
                tier = AchievementTier.GOLD,
                isSecret = true
            ),
            AchievementItem(
                id = "season_finisher",
                emoji = "🌟",
                title = "Season Finisher",
                description = "Complete 5 entire anime series from start to finish",
                hint = "Mark or finish 5 series as Completed in your Library",
                progressText = "${minOf(completedCount, 5)} / 5 series",
                progressFraction = (completedCount / 5f).coerceIn(0f, 1f),
                unlocked = completedCount >= 5,
                tier = AchievementTier.GOLD
            ),
            AchievementItem(
                id = "unbreakable_flame",
                emoji = "☄️",
                title = "Unbreakable Flame",
                description = "Keep a 30-day unbroken watch streak alive",
                hint = "30 consecutive days of anime",
                progressText = "${minOf(bestStreak, 30)} / 30 days",
                progressFraction = (bestStreak / 30f).coerceIn(0f, 1f),
                unlocked = bestStreak >= 30,
                tier = AchievementTier.MYTHIC
            ),
            AchievementItem(
                id = "true_completionist",
                emoji = "🏆",
                title = "True Completionist",
                description = "Complete 15 full anime series in your vault",
                hint = "Complete 15 anime titles",
                progressText = "${minOf(completedCount, 15)} / 15 series",
                progressFraction = (completedCount / 15f).coerceIn(0f, 1f),
                unlocked = completedCount >= 15,
                tier = AchievementTier.MYTHIC
            ),
            AchievementItem(
                id = "grand_line_veteran",
                emoji = "👑",
                title = "Grand Line Veteran",
                description = "Conquer 500+ anime episodes on NovaStream",
                hint = "Reach 500 watched episodes",
                progressText = "${minOf(totalEpisodes, 500)} / 500 eps",
                progressFraction = (totalEpisodes / 500f).coerceIn(0f, 1f),
                unlocked = totalEpisodes >= 500,
                tier = AchievementTier.MYTHIC
            ),
            AchievementItem(
                id = "celestial_immortal",
                emoji = "🌌",
                title = if (totalEpisodes >= 1000 && currentRank.level >= 7) "Celestial Immortal" else "??? (Secret Badge)",
                description = if (totalEpisodes >= 1000 && currentRank.level >= 7) {
                    "Ascended past 1,000 episodes and Rank VII"
                } else {
                    "Ultimate endgame myth whispered among Grand Line legends"
                },
                hint = if (totalEpisodes >= 1000 && currentRank.level >= 7) {
                    "1,000+ episodes and Hokage/Yonko rank achieved"
                } else {
                    "Hint: Reach Rank VII and 1,000 watched episodes"
                },
                progressText = "${minOf(totalEpisodes, 1000)} / 1000 eps",
                progressFraction = (totalEpisodes / 1000f).coerceIn(0f, 1f),
                unlocked = totalEpisodes >= 1000 && currentRank.level >= 7,
                tier = AchievementTier.MYTHIC,
                isSecret = true
            )
        )

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowDow = nowCal.get(Calendar.DAY_OF_WEEK)
        val isWeekend2x = nowDow == Calendar.SATURDAY || nowDow == Calendar.SUNDAY
        val isVerified = bulkFakeVids.isEmpty() && totalEpisodes > 0
        val xpToNextRank = if (nextRank != null) (nextRank.minXp - totalXp).coerceAtLeast(0) else 0
        val isNearMiss = nextRank != null && xpProgressFraction >= 0.90f

        return UserStatsState(
            streak = streak,
            bestStreak = bestStreak,
            streakFreezes = streakFreezes,
            isStreakActiveToday = isActiveToday,
            isWeekend2x = isWeekend2x,
            isVerified = isVerified,
            xpToNextRank = xpToNextRank,
            isNearMiss = isNearMiss,
            totalEpisodesWatched = totalEpisodes,
            totalSecondsWatched = totalSeconds,
            timeWatchedFormatted = timeStr,
            completedAnimeCount = completedCount,
            watchingAnimeCount = watchingCount,
            planToWatchCount = planCount,
            downloadsCount = completedDownloads.size,
            downloadedMb = downloadedMb,
            todayEpisodesCount = todayCount,
            last7DaysEpisodesCount = last7Count,
            maxInSingleDay = maxInDay,
            mainAudioEpisodesCount = mainEps,
            hindiEpisodesCount = hindiEps,
            currentRank = currentRank,
            nextRank = nextRank,
            xpProgressFraction = xpProgressFraction,
            xpBreakdown = XpBreakdown(
                totalXp = totalXp,
                episodesXp = episodesXp,
                completionsXp = completionsXp,
                streakXp = streakXp,
                offlineXp = offlineXp
            ),
            heatmapDays = heatmapDays,
            last7DaysBars = last7DaysBars,
            topGenres = topGenres,
            radarGenres = radarGenres,
            topWatchedAnime = topWatched,
            heatmap365Days = heatmap364Days,
            activeDaysCount = activeDaysCount,
            maxBingeDateLabel = maxBingeDateLabel,
            yearLabel = yearLabel,
            nightEpisodesCount = lateEveningNightCount,
            weekendEpisodesCount = weekendEpisodesCount,
            archetype = archetype,
            achievements = achievements,
            historyList = uniqueHistory,
            libraryList = library,
            downloadsList = downloads
        )
    }

    private fun determineArchetype(
        totalEpisodes: Int,
        maxInDay: Int,
        lateNightCount: Int,
        weekendCount: Int,
        hindiCount: Int,
        distinctGenresCount: Int
    ): WatchArchetype {
        if (totalEpisodes == 0) {
            return WatchArchetype(
                id = "new_voyager",
                emoji = "✨",
                title = "Fresh Navigator",
                tagline = "Ready to embark on your first anime marathon on NovaStream."
            )
        }
        val nightRatio = lateNightCount.toFloat() / totalEpisodes.toFloat()
        val weekendRatio = weekendCount.toFloat() / totalEpisodes.toFloat()
        val hindiRatio = hindiCount.toFloat() / totalEpisodes.toFloat()
        return when {
            maxInDay >= 10 -> WatchArchetype(
                id = "marathon_titan",
                emoji = "🔥",
                title = "Marathon Titan",
                tagline = "Unstoppable arc-crusher who clears $maxInDay+ episodes in a single sitting."
            )
            nightRatio >= 0.38f -> WatchArchetype(
                id = "night_owl",
                emoji = "🌙",
                title = "Midnight Otaku",
                tagline = "Thrives after dark when the city sleeps and Sub/Dub queues ignite."
            )
            hindiRatio >= 0.35f -> WatchArchetype(
                id = "hindi_enthusiast",
                emoji = "🇮🇳",
                title = "Desi Dub Champion",
                tagline = "Masters Hindi Dub arcs alongside classic seasonal releases."
            )
            weekendRatio >= 0.45f -> WatchArchetype(
                id = "weekend_binger",
                emoji = "⚡",
                title = "Weekend Binger",
                tagline = "Saves up energy all week to dominate Saturday & Sunday marathons."
            )
            distinctGenresCount >= 7 -> WatchArchetype(
                id = "genre_chameleon",
                emoji = "🎭",
                title = "Genre Connoisseur",
                tagline = "Flies across $distinctGenresCount+ anime genres without locking into a single lane."
            )
            else -> WatchArchetype(
                id = "balanced_explorer",
                emoji = "🧭",
                title = "Grand Line Explorer",
                tagline = "Steady daily momentum building a rich anime vault episode by episode."
            )
        }
    }
}

/**
 * ViewModel for StatsScreen.
 * Aggregates watch history, bookmarks, XP ranks, heatmap activity, and achievements.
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
        StatsEngine.computeStats(history, library, downloads)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserStatsState()
    )
}
