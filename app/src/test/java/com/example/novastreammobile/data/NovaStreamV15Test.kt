package com.example.novastreammobile.data

import com.example.novastreammobile.data.api.toAnimeSearchResult
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.hindi.HindiAnimeItem
import com.example.novastreammobile.data.hindi.HindiAnimeRepository
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.sync.AppUpdateManager
import com.example.novastreammobile.ui.discover.DiscoverMode
import com.example.novastreammobile.ui.stats.StatsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaStreamV15Test {

    @Test
    fun testDownloadIdForRegularAndHindiMultiSeason() {
        assertEquals("21-ep5", EpisodeDownloadManager.getDownloadId("21", 5))
        assertEquals(
            "hindi_animesalt_one-piece-s20-ep1",
            EpisodeDownloadManager.getDownloadId("hindi_animesalt_one-piece", 1, 20)
        )
        assertEquals(20, EpisodeDownloadManager.parseSeasonFromDownloadId("hindi_animesalt_one-piece-s20-ep1"))
        assertEquals(1, EpisodeDownloadManager.parseSeasonFromDownloadId("21-ep5"))
    }

    @Test
    fun testHindiLibraryAndVideoIdHelpers() {
        val rawItem = HindiAnimeItem(
            id = "animesalt_one-piece",
            title = "One Piece",
            posterUrl = "https://example.com/poster.jpg",
            pageUrl = "https://animesalt.cx/series/one-piece/",
            isMovie = false,
            sourceName = "AnimeSalt"
        )
        assertEquals("hindi_animesalt_one-piece", HindiAnimeRepository.toLibraryId(rawItem))
        assertEquals(
            "hindi_animesalt_one-piece",
            HindiAnimeRepository.toLibraryId(rawItem.copy(id = "hindi_animesalt_one-piece"))
        )
        assertEquals(
            "hindi_animesalt_one-piece-s21-ep12",
            HindiAnimeRepository.toVideoId("hindi_animesalt_one-piece", 21, 12)
        )
    }

    @Test
    fun testDiscoverModesComplete() {
        assertEquals(listOf(DiscoverMode.FOR_YOU, DiscoverMode.SCHEDULE, DiscoverMode.EXPLORE), DiscoverMode.entries)
    }

    @Test
    fun testAppUpdateSemverComparison() {
        assertTrue(AppUpdateManager.isNewerVersion("v1.6.0", "1.5.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.5.1", "1.5.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.5.9.1", "1.5.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.5.9.1"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.5.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.5.0", "1.5.0"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.4.9", "1.5.0"))
    }

    @Test
    fun testMidHardStatsXpAndAchievements() {
        val now = 1_760_000_000_000L
        val history = (1..10).map { ep ->
            WatchHistoryEntity(
                videoId = "21-ep$ep",
                animeId = "21",
                animeTitle = "One Piece",
                episodeNumber = ep,
                progressTime = 1400f,
                duration = 1440f,
                isWatched = true,
                updatedAt = now - (ep * 86_400_000L)
            )
        }
        val library = listOf(
            AnimeEntity(
                id = "21",
                title = "One Piece",
                provider = "jikan",
                poster = null,
                status = "watching",
                totalEpisodes = 1100,
                watchedEpisodes = 10,
                genres = "Action, Adventure, Fantasy",
                addedAt = now,
                updatedAt = now
            )
        )
        val stats = StatsEngine.computeStats(history, library, emptyList(), nowMillis = now)
        assertEquals(10, stats.totalEpisodesWatched)
        assertEquals(10, stats.bestStreak)
        assertEquals(650, stats.xpBreakdown.totalXp) // 10*15 + 10*50 = 650 XP -> Rank 2 (Genin)
        assertEquals(2, stats.currentRank.level)
        assertTrue(stats.achievements.first { it.id == "first_ignition" }.unlocked)
        assertTrue(stats.achievements.first { it.id == "week_of_fire" }.unlocked)
        assertEquals(22, stats.achievements.size)
        assertFalse(stats.achievements.first { it.id == "library_curator" }.unlocked)
        assertFalse(stats.achievements.first { it.id == "century_club" }.unlocked)
        assertFalse(stats.achievements.first { it.id == "season_finisher" }.unlocked)
        assertFalse(stats.achievements.first { it.id == "celestial_immortal" }.unlocked)
    }

    @Test
    fun `jikan movie mapping preserves mediaType and DiscoverResponse holds movies`() {
        val jikanMovie = com.example.novastreammobile.data.api.JikanAnime(
            mal_id = 32281,
            title = "Kimi no Na wa.",
            title_english = "Your Name.",
            type = "Movie",
            episodes = 1,
            score = 8.84
        )
        val mapped = jikanMovie.toAnimeSearchResult()
        assertEquals("Your Name.", mapped.title)
        assertEquals("Movie", mapped.mediaType)
        assertEquals(1, mapped.episodes)

        val discover = com.example.novastreammobile.data.api.DiscoverResponse(
            trending = emptyList(),
            popular = emptyList(),
            recent = emptyList(),
            movies = listOf(mapped)
        )
        assertEquals(1, discover.movies.size)
        assertEquals("Movie", discover.movies.first().mediaType)
    }

    @Test
    fun testV2WrappedAndNova2SyncCodeRoundTrip() {
        val sampleJson = """{"app":"NovaStreamMobile","schemaVersion":2,"library":[{"id":"21","title":"One Piece"}],"history":[]}"""
        val code = com.example.novastreammobile.data.backup.BackupManager.compressJsonToSyncCode(sampleJson)
        assertTrue(code.startsWith("NOVA2:"))
        val restored = com.example.novastreammobile.data.backup.BackupManager.decompressSyncCodeToJson(code)
        assertEquals(sampleJson, restored)

        val now = 1_760_000_000_000L
        val history = (1..12).map { idx ->
            WatchHistoryEntity(
                videoId = "21-ep$idx",
                animeId = "21",
                animeTitle = "One Piece",
                episodeNumber = idx,
                progressTime = 1440f,
                duration = 1440f,
                isWatched = true,
                updatedAt = now
            )
        }
        val library = listOf(
            AnimeEntity(
                id = "21",
                title = "One Piece",
                provider = "jikan",
                poster = null,
                status = "watching",
                totalEpisodes = 1100,
                watchedEpisodes = 12,
                genres = "Action, Adventure, Fantasy, Comedy",
                addedAt = now,
                updatedAt = now
            )
        )
        val stats = StatsEngine.computeStats(history, library, emptyList(), nowMillis = now)
        assertEquals(364, stats.heatmap365Days.size)
        assertEquals(1, stats.activeDaysCount)
        assertEquals(12, stats.maxInSingleDay)
        assertEquals("marathon_titan", stats.archetype.id)
        assertEquals(4, stats.radarGenres.size)
        assertFalse(AppUpdateManager.isNewerVersion("v2.0.0", "2.0.0"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0-beta.2", "2.0.0-beta.1"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "2.0.0-beta.1"))
        assertFalse(AppUpdateManager.isNewerVersion("v2.0.0-beta.1", "2.0.0"))
    }

    @Test
    fun testStitchThemePresetsAndOled() {
        val presets = com.example.novastreammobile.theme.NovaThemePreset.entries
        assertEquals(6, presets.size)
        assertEquals(
            com.example.novastreammobile.theme.NovaThemePreset.VIVID_PRISM_DARK,
            com.example.novastreammobile.theme.NovaThemePreset.fromId("unknown_id")
        )
        val darkOled = com.example.novastreammobile.theme.NovaThemeTokens.forPreset(
            com.example.novastreammobile.theme.NovaThemePreset.VIVID_PRISM_DARK,
            oledBlack = true
        )
        assertEquals(androidx.compose.ui.graphics.Color(0xFF000000), darkOled.surface)

        val lightOled = com.example.novastreammobile.theme.NovaThemeTokens.forPreset(
            com.example.novastreammobile.theme.NovaThemePreset.VIVID_PRISM_LIGHT,
            oledBlack = true
        )
        assertTrue(lightOled.isLight)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFFEF7FF), lightOled.surface)
    }

    @Test
    fun testWatchAnimeWorldPrimaryOrderingAndMirror() {
        val waw = com.example.novastreammobile.data.hindi.HindiAnimeItem(
            id = "watchanimeworld_solo-leveling",
            title = "Solo Leveling",
            posterUrl = "https://watchanimeworld.one/p.jpg",
            pageUrl = "https://watchanimeworld.one/series/solo-leveling/",
            isMovie = false,
            sourceName = "WatchAnimeWorld"
        )
        val asAlt = com.example.novastreammobile.data.hindi.HindiAnimeItem(
            id = "animesalt_solo-leveling",
            title = "Solo Leveling!",
            posterUrl = "https://animesalt.cx/p.jpg",
            pageUrl = "https://animesalt.cx/series/solo-leveling/",
            isMovie = false,
            sourceName = "AnimeSalt"
        )
        val merged = com.example.novastreammobile.data.hindi.HindiAnimeRepository.mergeCatalogSources(
            primary = listOf(waw),
            secondary = listOf(asAlt)
        )
        assertEquals(1, merged.size)
        assertEquals("WatchAnimeWorld", merged.first().sourceName)

        assertEquals(
            listOf(
                "https://animesalt.cx/episode/solo-leveling-1x1/",
                "https://animesalt.at/episode/solo-leveling-1x1/"
            ),
            com.example.novastreammobile.data.hindi.HindiAnimeRepository.buildMirrorEpisodeUrls(
                "https://watchanimeworld.one/episode/solo-leveling-1x1/"
            )
        )
        assertEquals(
            "https://watchanimeworld.one/episode/solo-leveling-1x1/",
            com.example.novastreammobile.data.hindi.HindiAnimeRepository.buildMirrorEpisodeUrl(
                "https://animesalt.cx/episode/solo-leveling-1x1/"
            )
        )
    }

    @Test
    fun testRemainingWatchTimeFormatter_271() {
        assertEquals("Completed", com.example.novastreammobile.ui.library.formatRemainingWatchTime(0))
        assertEquals("1 ep left · ~24m", com.example.novastreammobile.ui.library.formatRemainingWatchTime(1))
        assertEquals("7 eps left · ~2h 48m", com.example.novastreammobile.ui.library.formatRemainingWatchTime(7))
        assertEquals("5 eps left · ~2h", com.example.novastreammobile.ui.library.formatRemainingWatchTime(5))
    }

    @Test
    fun testDownloadAudioBadge_231() {
        assertEquals("SUB", com.example.novastreammobile.data.local.formatDownloadAudioBadge("ja-JP"))
        assertEquals("DUB", com.example.novastreammobile.data.local.formatDownloadAudioBadge("en-US"))
        assertEquals("HINDI", com.example.novastreammobile.data.local.formatDownloadAudioBadge("hi-IN"))
    }

    @Test
    fun testRetryBackoffAndAutoDeleteWatchedDownloads_209_241() {
        assertEquals(1000L, EpisodeDownloadManager.computeRetryBackoffMs(0))
        assertEquals(2000L, EpisodeDownloadManager.computeRetryBackoffMs(1))
        assertEquals(4000L, EpisodeDownloadManager.computeRetryBackoffMs(2))

        val now = 1_800_000_000_000L
        val d1 = com.example.novastreammobile.data.local.DownloadEntity(
            id = "21-ep1",
            animeId = "21",
            animeTitle = "One Piece",
            episodeNumber = 1,
            posterUrl = null,
            streamUrl = null,
            filePath = "/tmp/21_ep1.mp4",
            status = "COMPLETED",
            audioLanguage = "ja-JP"
        )
        val d2 = d1.copy(id = "21-ep2", episodeNumber = 2, filePath = "/tmp/21_ep2.mp4")
        val d3 = d1.copy(id = "21-ep3", episodeNumber = 3, filePath = "/tmp/21_ep3.mp4")
        val history = mapOf(
            "21-ep1" to WatchHistoryEntity("21-ep1", "21", "One Piece", 1, null, 1440f, 1440f, isWatched = true, updatedAt = now - 30 * 3_600_000L),
            "21-ep2" to WatchHistoryEntity("21-ep2", "21", "One Piece", 2, null, 1440f, 1440f, isWatched = true, updatedAt = now - 2 * 3_600_000L),
            "21-ep3" to WatchHistoryEntity("21-ep3", "21", "One Piece", 3, null, 100f, 1440f, isWatched = false, updatedAt = now - 3_600_000L)
        )

        val keepLast1 = EpisodeDownloadManager.computeDownloadsToAutoDelete(
            mode = com.example.novastreammobile.data.local.UserPreferences.AUTO_DELETE_KEEP_LAST_1,
            downloads = listOf(d1, d2, d3),
            historyByVideoId = history,
            nowMs = now
        )
        assertEquals(listOf("21-ep1"), keepLast1.map { it.id })

        val after24h = EpisodeDownloadManager.computeDownloadsToAutoDelete(
            mode = com.example.novastreammobile.data.local.UserPreferences.AUTO_DELETE_AFTER_24H,
            downloads = listOf(d1, d2, d3),
            historyByVideoId = history,
            nowMs = now
        )
        assertEquals(listOf("21-ep1"), after24h.map { it.id })
    }

    @Test
    fun testDiscordBugReportFormatter_456() {
        val report = com.example.novastreammobile.data.sync.AppDiagnosticsLog.formatBugReport(
            appVersion = "2.0.0 (10)",
            osVersion = "14",
            sdkInt = 34,
            deviceModel = "Pixel 8",
            themeName = "Obsidian Crimson",
            userDescription = "Subtitles didn't show up",
            recentLogs = listOf("[12:00:01] E/PlayerScreen: HTTP 403")
        )
        assertTrue(report.contains("v2.0.0 (10)"))
        assertTrue(report.contains("Android 14 (API 34)"))
        assertTrue(report.contains("Pixel 8"))
        assertTrue(report.contains("Obsidian Crimson"))
        assertTrue(report.contains("Subtitles didn't show up"))
        assertTrue(report.contains("HTTP 403"))
    }
}
