package com.example.novastreammobile.data.hindi

import android.util.Log
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import com.example.novastreammobile.data.scraper.ResolvedStream
import com.example.novastreammobile.data.scraper.StreamSource
import com.example.novastreammobile.data.scraper.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class HindiAnimeItem(
    val id: String,
    val title: String,
    val posterUrl: String,
    val pageUrl: String,
    val isMovie: Boolean,
    val sourceName: String
)

data class HindiSeason(
    val seasonNumber: Int,
    val postId: String,
    val label: String,
    val isSubOnly: Boolean = false
)

data class HindiEpisode(
    val number: Int,
    val title: String,
    val episodeUrl: String,
    val thumbnailUrl: String? = null
)

data class HindiAnimeDetail(
    val item: HindiAnimeItem,
    val synopsis: String?,
    val genres: List<String>,
    val languages: List<String>,
    val seasons: List<HindiSeason>,
    val episodes: List<HindiEpisode>
)

/**
 * Self-contained repository & stream extractor for the dedicated Hindi Dub section.
 * Completely isolated from the main Sub/English Dub pipeline.
 */
object HindiAnimeRepository {
    private const val TAG = "HindiAnimeRepository"
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private const val WAW_BASE = "https://watchanimeworld.one"
    private const val ANIMESALT_BASE = "https://animesalt.cx"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchHindiCatalog(page: Int = 1): List<HindiAnimeItem> = withContext(Dispatchers.IO) {
        coroutineScope {
            val wawUrl = if (page <= 1) "$WAW_BASE/category/language/hindi/" else "$WAW_BASE/category/language/hindi/page/$page/"
            val asUrl = if (page <= 1) "$ANIMESALT_BASE/category/language/hindi/" else "$ANIMESALT_BASE/category/language/hindi/page/$page/"

            val asDeferred = async { fetchAndParseCards(asUrl, "AnimeSalt") }
            val wawDeferred = async { fetchAndParseCards(wawUrl, "WatchAnimeWorld") }

            // Prioritize AnimeSalt so full multi-season series (e.g. One Piece S1-S21) win deduplication
            val combined = asDeferred.await() + wawDeferred.await()
            deduplicateItems(combined)
        }
    }

    suspend fun searchHindiAnime(query: String): List<HindiAnimeItem> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(clean, "UTF-8")

        coroutineScope {
            val asDeferred = async { fetchAndParseCards("$ANIMESALT_BASE/?s=$encoded", "AnimeSalt") }
            val wawDeferred = async { fetchAndParseCards("$WAW_BASE/?s=$encoded", "WatchAnimeWorld") }

            val combined = asDeferred.await() + wawDeferred.await()
            deduplicateItems(combined)
        }
    }

    suspend fun fetchDetail(item: HindiAnimeItem): HindiAnimeDetail = withContext(Dispatchers.IO) {
        // If item originated from WatchAnimeWorld, check if AnimeSalt has a more complete entry (e.g. more seasons)
        var effectiveItem = item
        var html = fetchHtml(item.pageUrl, siteRootOf(item.pageUrl))
        if (!item.isMovie && item.sourceName != "AnimeSalt") {
            val slug = item.pageUrl.trimEnd('/').substringAfterLast('/')
            val asCandidateUrl = "$ANIMESALT_BASE/series/$slug/"
            val asHtml = fetchHtml(asCandidateUrl, "$ANIMESALT_BASE/")
            if (!asHtml.isNullOrBlank()) {
                val wawSeasonsCount = html?.let { parseSeasons(it).size } ?: 0
                val asSeasonsCount = parseSeasons(asHtml).size
                if (asSeasonsCount > wawSeasonsCount) {
                    effectiveItem = item.copy(
                        pageUrl = asCandidateUrl,
                        sourceName = "AnimeSalt"
                    )
                    html = asHtml
                }
            }
        }

        if (html.isNullOrBlank()) {
            return@withContext HindiAnimeDetail(
                item = effectiveItem,
                synopsis = null,
                genres = emptyList(),
                languages = listOf("Hindi"),
                seasons = emptyList(),
                episodes = if (effectiveItem.isMovie) {
                    listOf(HindiEpisode(1, effectiveItem.title, effectiveItem.pageUrl, effectiveItem.posterUrl))
                } else {
                    emptyList()
                }
            )
        }

        val synopsis = extractSynopsis(html)
        val genres = extractGenres(html)
        val languages = extractLanguages(html).ifEmpty { listOf("Hindi") }

        if (effectiveItem.isMovie) {
            return@withContext HindiAnimeDetail(
                item = effectiveItem,
                synopsis = synopsis,
                genres = genres,
                languages = languages,
                seasons = emptyList(),
                episodes = listOf(HindiEpisode(1, "Full Movie (Hindi Dub)", effectiveItem.pageUrl, effectiveItem.posterUrl))
            )
        }

        val seasons = parseSeasons(html)
        val firstSeasonEpisodes = if (seasons.isNotEmpty()) {
            val firstSeason = seasons.first()
            fetchSeasonEpisodes(effectiveItem.pageUrl, firstSeason.postId, firstSeason.seasonNumber)
                .ifEmpty { parseEpisodesFromHtml(html, effectiveItem.posterUrl) }
        } else {
            parseEpisodesFromHtml(html, effectiveItem.posterUrl)
        }

        HindiAnimeDetail(
            item = effectiveItem,
            synopsis = synopsis,
            genres = genres,
            languages = languages,
            seasons = seasons,
            episodes = firstSeasonEpisodes
        )
    }

    suspend fun fetchSeasonEpisodes(
        seriesPageUrl: String,
        postId: String,
        seasonNumber: Int
    ): List<HindiEpisode> = withContext(Dispatchers.IO) {
        try {
            val siteRoot = siteRootOf(seriesPageUrl)
            val body = FormBody.Builder()
                .add("action", "action_select_season")
                .add("season", seasonNumber.toString())
                .add("post", postId)
                .build()

            val req = Request.Builder()
                .url("$siteRoot/wp-admin/admin-ajax.php")
                .post(body)
                .header("User-Agent", CHROME_UA)
                .header("Referer", seriesPageUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            val html = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return@withContext emptyList()

            parseEpisodesFromHtml(html, null)
        } catch (e: Exception) {
            Log.w(TAG, "Failed loading season $seasonNumber for post $postId: ${e.message}")
            emptyList()
        }
    }

    suspend fun resolveHindiEpisodeStream(episodeUrl: String): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        try {
            val siteRoot = siteRootOf(episodeUrl)
            val html = fetchHtml(episodeUrl, "$siteRoot/")
                ?: return@withContext Result.failure(Exception("Could not load Hindi episode page"))

            // Collect FirePlayer embeds first (ravok.buzz, play.zephyrix.org, or any /video/{hex} player)
            val iframeUrls = Regex("""<iframe[^>]+(?:src|data-src)="([^"]+)"""", RegexOption.IGNORE_CASE)
                .findAll(html)
                .map { formatUrl(it.groupValues[1], siteRoot) }
                .distinct()
                .toList()

            val firePlayerEmbeds = iframeUrls.filter {
                it.contains("/video/", ignoreCase = true)
            }

            for (embedUrl in firePlayerEmbeds) {
                val resolved = extractFromFirePlayer(embedUrl, "$siteRoot/")
                if (resolved != null) {
                    return@withContext Result.success(resolved)
                }
            }

            // Fallback to MegaPlay embeds for Sub/Multi-season arcs (e.g. One Piece S2-S19)
            val megaPlayEmbeds = iframeUrls.filter {
                it.contains("megaplay.buzz/stream/", ignoreCase = true)
            }.sortedBy { if (it.endsWith("/sub")) 0 else 1 }

            for (embedUrl in megaPlayEmbeds) {
                val streamType = if (embedUrl.contains("/dub", ignoreCase = true)) "dub" else "sub"
                val resolved = AnimeStreamResolver.extractFromMegaPlayEmbedUrl(embedUrl, streamType, isFallback = true)
                if (resolved != null) {
                    return@withContext Result.success(resolved)
                }
            }

            Result.failure(Exception("Hindi stream server unavailable for this episode"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed resolving Hindi episode stream for $episodeUrl", e)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Internal HTML & FirePlayer Extractors
    // -------------------------------------------------------------------------

    private fun extractFromFirePlayer(embedUrl: String, siteReferer: String): ResolvedStream? {
        return try {
            val match = Regex("""^(https?://[^/]+)/video/([A-Za-z0-9]+)""").find(embedUrl)
                ?: return null
            val playerBase = match.groupValues[1]
            val hash = match.groupValues[2]

            // Fetch embed page to confirm reachability & optionally inspect subtitles
            val embedHtml = fetchHtml(embedUrl, siteReferer) ?: ""

            val postBody = FormBody.Builder()
                .add("hash", hash)
                .add("r", siteReferer)
                .build()

            val apiReq = Request.Builder()
                .url("$playerBase/player/index.php?data=$hash&do=getVideo")
                .post(postBody)
                .header("User-Agent", CHROME_UA)
                .header("Referer", embedUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            val jsonStr = client.newCall(apiReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null

            val root = JSONObject(jsonStr)
            val secured = root.optString("securedLink").takeIf { it.startsWith("http") }
            val fallbackSrc = root.optString("videoSource").takeIf { it.startsWith("http") }
            val candidates = listOfNotNull(secured, fallbackSrc).distinct()

            val subtitles = extractFirePlayerSubtitles(embedHtml, playerBase)

            for (m3u8Url in candidates) {
                if (verifyM3u8(m3u8Url, "$playerBase/")) {
                    Log.i(TAG, "Resolved FirePlayer Hindi HLS: $m3u8Url")
                    return ResolvedStream(
                        sources = listOf(
                            StreamSource(
                                url = m3u8Url,
                                quality = "HD",
                                isM3U8 = true
                            )
                        ),
                        subtitles = subtitles,
                        referer = "$playerBase/",
                        userAgent = CHROME_UA,
                        serverName = "Hindi HD",
                        audioLanguage = "hi-IN",
                        isFallback = false
                    )
                }
            }
            null
        } catch (e: Exception) {
            Log.w(TAG, "FirePlayer extraction failed for $embedUrl: ${e.message}")
            null
        }
    }

    private fun extractFirePlayerSubtitles(embedHtml: String, playerBase: String): List<SubtitleTrack> {
        val list = mutableListOf<SubtitleTrack>()
        try {
            val regex = Regex("""(https?://[^\s"'\\]+\.(?:vtt|srt))""", RegexOption.IGNORE_CASE)
            regex.findAll(embedHtml).forEach { m ->
                val url = m.groupValues[1]
                if (!url.contains("thumb", ignoreCase = true) && list.none { it.url == url }) {
                    list.add(SubtitleTrack(url = url, lang = "English"))
                }
            }
        } catch (_: Exception) {}
        return list
    }

    private fun verifyM3u8(url: String, referer: String): Boolean {
        return try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", referer)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body?.string() ?: return false
                body.trimStart().startsWith("#EXTM3U")
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchAndParseCards(url: String, sourceName: String): List<HindiAnimeItem> {
        val siteRoot = siteRootOf(url)
        val html = fetchHtml(url, "$siteRoot/") ?: return emptyList()
        val results = mutableListOf<HindiAnimeItem>()

        val articleRegex = Regex("""<article[^>]*>(.*?)</article>""", RegexOption.DOT_MATCHES_ALL)
        val linkRegex = Regex("""href="(https?://[^"]+/(?:series|movies)/[^"]+)"""")
        val titleRegex = Regex("""<h2[^>]*class="[^"]*entry-title[^"]*"[^>]*>(.*?)</h2>""", RegexOption.DOT_MATCHES_ALL)
        val dataSrcRegex = Regex("""data-src="([^"]+)"""")
        val srcRegex = Regex("""src="([^"]+)"""")

        for (match in articleRegex.findAll(html)) {
            val block = match.groupValues[1]
            val pageUrl = linkRegex.find(block)?.groupValues?.get(1) ?: continue
            val rawTitle = titleRegex.find(block)?.groupValues?.get(1) ?: continue
            val title = decodeHtmlEntities(rawTitle.replace(Regex("<[^>]+>"), "")).trim()
            if (title.isBlank()) continue

            val rawPoster = dataSrcRegex.find(block)?.groupValues?.get(1)
                ?: srcRegex.findAll(block).map { it.groupValues[1] }.firstOrNull { !it.startsWith("data:") }
                ?: ""
            val poster = formatUrl(rawPoster, siteRoot)
            val isMovie = pageUrl.contains("/movies/", ignoreCase = true)

            val slugId = pageUrl.trimEnd('/').substringAfterLast('/')
            results.add(
                HindiAnimeItem(
                    id = "${sourceName.lowercase()}_$slugId",
                    title = title,
                    posterUrl = poster,
                    pageUrl = pageUrl,
                    isMovie = isMovie,
                    sourceName = sourceName
                )
            )
        }
        return results
    }

    private fun parseSeasons(html: String): List<HindiSeason> {
        val list = mutableListOf<HindiSeason>()
        val seen = mutableSetOf<Int>()

        val anchorA = Regex("""<a[^>]*data-post="(\d+)"[^>]*data-season="(\d+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        val anchorB = Regex("""<a[^>]*data-season="(\d+)"[^>]*data-post="(\d+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)

        for (m in anchorA.findAll(html)) {
            val postId = m.groupValues[1]
            val seasonNum = m.groupValues[2].toIntOrNull() ?: continue
            val rawLabel = decodeHtmlEntities(m.groupValues[3].replace(Regex("<[^>]+>"), "")).trim()
            val label = rawLabel.ifBlank { "Season $seasonNum" }
            val isSubOnly = label.contains("[Sub]", ignoreCase = true)
            if (seen.add(seasonNum)) {
                list.add(HindiSeason(seasonNum, postId, label, isSubOnly))
            }
        }
        for (m in anchorB.findAll(html)) {
            val seasonNum = m.groupValues[1].toIntOrNull() ?: continue
            val postId = m.groupValues[2]
            val rawLabel = decodeHtmlEntities(m.groupValues[3].replace(Regex("<[^>]+>"), "")).trim()
            val label = rawLabel.ifBlank { "Season $seasonNum" }
            val isSubOnly = label.contains("[Sub]", ignoreCase = true)
            if (seen.add(seasonNum)) {
                list.add(HindiSeason(seasonNum, postId, label, isSubOnly))
            }
        }

        // Fallback if season attributes are on non-anchor elements
        if (list.isEmpty()) {
            val regexA = Regex("""data-post="(\d+)"[^>]*data-season="(\d+)"""")
            for (m in regexA.findAll(html)) {
                val postId = m.groupValues[1]
                val seasonNum = m.groupValues[2].toIntOrNull() ?: continue
                if (seen.add(seasonNum)) {
                    list.add(HindiSeason(seasonNum, postId, "Season $seasonNum", false))
                }
            }
        }

        return list.sortedBy { it.seasonNumber }
    }

    private fun parseEpisodesFromHtml(html: String, fallbackThumb: String?): List<HindiEpisode> {
        val list = mutableListOf<HindiEpisode>()
        val seenUrls = mutableSetOf<String>()
        val articleRegex = Regex("""<article[^>]*episodes[^>]*>(.*?)</article>""", RegexOption.DOT_MATCHES_ALL)
        val linkRegex = Regex("""href="(https?://[^"]+/episode/[^"]+)"""")
        val numRegex = Regex("""<span[^>]*class="[^"]*num-epi[^"]*"[^>]*>([^<]+)</span>""")
        val titleRegex = Regex("""<h2[^>]*class="[^"]*entry-title[^"]*"[^>]*>(.*?)</h2>""", RegexOption.DOT_MATCHES_ALL)
        val imgRegex = Regex("""(?:data-src|src)="(https?:[^"]+|//[^"]+)"""")

        var seqIndex = 1
        for (match in articleRegex.findAll(html)) {
            val block = match.groupValues[1]
            val epUrl = linkRegex.find(block)?.groupValues?.get(1) ?: continue
            if (!seenUrls.add(epUrl)) continue

            val numRaw = numRegex.find(block)?.groupValues?.get(1)?.trim() ?: ""
            // num-epi may be "1" or "1x12"
            val parsedNum = numRaw.substringAfter('x', numRaw).filter { it.isDigit() }.toIntOrNull()
                ?: seqIndex
            val rawTitle = titleRegex.find(block)?.groupValues?.get(1) ?: "Episode $parsedNum"
            val epTitle = decodeHtmlEntities(rawTitle.replace(Regex("<[^>]+>"), "")).trim()
                .ifBlank { "Episode $parsedNum" }
            val thumb = imgRegex.find(block)?.groupValues?.get(1)?.let { formatUrl(it, siteRootOf(epUrl)) }
                ?: fallbackThumb

            list.add(
                HindiEpisode(
                    number = parsedNum,
                    title = epTitle,
                    episodeUrl = epUrl,
                    thumbnailUrl = thumb
                )
            )
            seqIndex++
        }

        return list.sortedBy { it.number }
    }

    private fun extractSynopsis(html: String): String? {
        val descRegex = Regex("""<div[^>]*class="[^"]*description[^"]*"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
        val raw = descRegex.find(html)?.groupValues?.get(1) ?: return null
        val cleaned = decodeHtmlEntities(raw.replace(Regex("<[^>]+>"), " "))
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.takeIf { it.length > 10 }
    }

    private fun extractGenres(html: String): List<String> {
        val regex = Regex("""href="https?://[^"]+/category/genre/[^"]+"[^>]*>([^<]+)</a>""")
        return regex.findAll(html).map { decodeHtmlEntities(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(6)
            .toList()
    }

    private fun extractLanguages(html: String): List<String> {
        val regex = Regex("""href="https?://[^"]+/category/language/[^"]+"[^>]*>([^<]+)</a>""")
        return regex.findAll(html).map { decodeHtmlEntities(it.groupValues[1]).trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    private fun deduplicateItems(items: List<HindiAnimeItem>): List<HindiAnimeItem> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<HindiAnimeItem>()
        for (item in items) {
            val key = item.title.lowercase().replace(Regex("[^a-z0-9]"), "")
            if (key.isNotBlank() && seen.add(key)) {
                result.add(item)
            }
        }
        return result
    }

    private fun fetchHtml(url: String, referer: String): String? {
        return try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", referer)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        } catch (e: Exception) {
            Log.w(TAG, "GET $url failed: ${e.message}")
            null
        }
    }

    private fun siteRootOf(url: String): String {
        val match = Regex("""^(https?://[^/]+)""").find(url)
        return match?.groupValues?.get(1) ?: ANIMESALT_BASE
    }

    private fun formatUrl(url: String, siteRoot: String): String {
        val trimmed = url.trim()
        return when {
            trimmed.isBlank() -> ""
            trimmed.startsWith("//") -> "https:$trimmed"
            trimmed.startsWith("/") -> "$siteRoot$trimmed"
            else -> trimmed
        }
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&#8217;", "'")
            .replace("&#8211;", "-")
            .replace("&#8212;", "-")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
