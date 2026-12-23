package com.example.novastreammobile.data.hindi

import android.util.Log
import com.example.novastreammobile.data.scraper.AnimeStreamResolver
import com.example.novastreammobile.data.scraper.ResolvedStream
import com.example.novastreammobile.data.scraper.StreamSource
import com.example.novastreammobile.data.scraper.SubtitleTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val thumbnailUrl: String? = null,
    val seasonNumber: Int = 1
)

data class HindiAnimeDetail(
    val item: HindiAnimeItem,
    val synopsis: String?,
    val genres: List<String>,
    val languages: List<String>,
    val seasons: List<HindiSeason>,
    val episodes: List<HindiEpisode>
)

data class HindiSourceConfig(
    val name: String,
    val baseUrl: String,
    val priority: Int
)

/**
 * Self-contained repository & stream extractor for the dedicated Hindi Dub section.
 * Isolated from the main Sub/English Dub catalog while supporting Library, History, and Offline Vault.
 */
object HindiAnimeRepository {
    private const val TAG = "HindiAnimeRepository"
    private const val CHROME_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private const val WAW_BASE = "https://watchanimeworld.one"
    private const val ANIMESALT_BASE = "https://animesalt.cx"
    private const val ANIMESALT_MIRROR_BASE = "https://animesalt.at"
    private const val PROVIDER_META_PREFIX = "hindi_meta:"

    val HINDI_SOURCES = listOf(
        HindiSourceConfig(name = "WatchAnimeWorld", baseUrl = WAW_BASE, priority = 0),
        HindiSourceConfig(name = "AnimeSalt", baseUrl = ANIMESALT_BASE, priority = 1),
        HindiSourceConfig(name = "AnimeSalt Mirror", baseUrl = ANIMESALT_MIRROR_BASE, priority = 2)
    )

    fun toLibraryId(item: HindiAnimeItem): String =
        if (item.id.startsWith("hindi_")) item.id else "hindi_${item.id}"

    fun toVideoId(hindiAnimeId: String, seasonNumber: Int, episodeNumber: Int): String =
        "$hindiAnimeId-s${seasonNumber}-ep$episodeNumber"

    fun encodeProviderMeta(item: HindiAnimeItem): String {
        val obj = JSONObject().apply {
            put("id", item.id)
            put("title", item.title)
            put("posterUrl", item.posterUrl)
            put("pageUrl", item.pageUrl)
            put("isMovie", item.isMovie)
            put("sourceName", item.sourceName)
        }
        return "$PROVIDER_META_PREFIX$obj"
    }

    fun decodeProviderMeta(provider: String?): HindiAnimeItem? {
        if (provider.isNullOrBlank() || !provider.startsWith(PROVIDER_META_PREFIX)) return null
        return try {
            val obj = JSONObject(provider.removePrefix(PROVIDER_META_PREFIX))
            HindiAnimeItem(
                id = obj.optString("id"),
                title = obj.optString("title"),
                posterUrl = obj.optString("posterUrl"),
                pageUrl = obj.optString("pageUrl"),
                isMovie = obj.optBoolean("isMovie", false),
                sourceName = obj.optString("sourceName", "WatchAnimeWorld")
            ).takeIf { it.id.isNotBlank() && it.pageUrl.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val MATURE_HINDI_KEYWORDS = listOf(
        "overflow", "redo of healer", "kaifuku jutsushi", "interspecies reviewers",
        "ishuzoku reviewers", "world's end harem", "shuumatsu no harem",
        "harem in the labyrinth", "valkyrie drive", "kiss x sis", "seikon no qwaser",
        "shinmai maou", "testament of sister new devil", "high school dxd",
        "masou gakuen", "peter grill", "kaede to suzu", "yuragi-sou",
        "the share house", "yowayowa", "kamikatsu", "gantz",
        "hentai", "uncensored"
    )
    private val FAMILY_SAFE_EXCLUSIONS = listOf(
        "shinchan", "shin-chan", "shin chan", "crayon shin", "doraemon", "pokemon",
        "ranma", "dragon ball", "naruto", "one piece", "bleach", "ben 10", "beyblade",
        "more than a married", "tying the knot", "mushoku tensei"
    )

    private fun isFamilySafeTitle(title: String): Boolean {
        val lower = title.lowercase()
        return FAMILY_SAFE_EXCLUSIONS.any { lower.contains(it) }
    }

    fun isMatureHindiItem(title: String): Boolean {
        val lower = title.lowercase()
        return !isFamilySafeTitle(lower) && MATURE_HINDI_KEYWORDS.any { lower.contains(it) }
    }

    suspend fun filterMatureIfNeeded(items: List<HindiAnimeItem>, showMature: Boolean): List<HindiAnimeItem> {
        if (showMature || items.isEmpty()) return items
        return items.filterNot { isMatureHindiItem(it.title) }
    }

    suspend fun fetchHindiCatalog(page: Int = 1, matureOnly: Boolean = false): List<HindiAnimeItem> = withContext(Dispatchers.IO) {
        fetchHindiCatalogProgressive(page, matureOnly).lastOrNull().orEmpty()
    }

    /**
     * Queries every Hindi Dub source concurrently and emits the deduplicated catalog immediately
     * as each site responds ("first-responder wins" display speed, WatchAnimeWorld priority on merge).
     */
    fun fetchHindiCatalogProgressive(page: Int = 1, matureOnly: Boolean = false): Flow<List<HindiAnimeItem>> = channelFlow {
        val mutex = Mutex()
        val resultsByPriority = sortedMapOf<Int, List<HindiAnimeItem>>()

        coroutineScope {
            HINDI_SOURCES.forEach { source ->
                launch(Dispatchers.IO) {
                    val path = if (matureOnly) "/category/genre/ecchi" else "/category/language/hindi"
                    val catalogUrl = if (page <= 1) {
                        "${source.baseUrl}$path/"
                    } else {
                        "${source.baseUrl}$path/page/$page/"
                    }
                    val rawItems = fetchAndParseCards(catalogUrl, source.name)
                    val items = if (matureOnly) rawItems.filter { isMatureHindiItem(it.title) } else rawItems
                    if (items.isNotEmpty()) {
                        val mergedSnapshot = mutex.withLock {
                            resultsByPriority[source.priority] = items
                            mergePrioritizedBuckets(resultsByPriority)
                        }
                        trySend(mergedSnapshot)
                    }
                }
            }
        }
    }

    suspend fun searchHindiAnime(query: String): List<HindiAnimeItem> = withContext(Dispatchers.IO) {
        searchHindiAnimeProgressive(query).lastOrNull().orEmpty()
    }

    /**
     * Searches every Hindi Dub source concurrently and streams back results as soon as any site responds first.
     */
    fun searchHindiAnimeProgressive(query: String): Flow<List<HindiAnimeItem>> = channelFlow {
        val clean = query.trim()
        if (clean.isBlank()) {
            trySend(emptyList())
            return@channelFlow
        }
        val encoded = URLEncoder.encode(clean, "UTF-8")
        val mutex = Mutex()
        val resultsByPriority = sortedMapOf<Int, List<HindiAnimeItem>>()

        coroutineScope {
            HINDI_SOURCES.forEach { source ->
                launch(Dispatchers.IO) {
                    val items = fetchAndParseCards("${source.baseUrl}/?s=$encoded", source.name)
                    if (items.isNotEmpty()) {
                        val mergedSnapshot = mutex.withLock {
                            resultsByPriority[source.priority] = items
                            mergePrioritizedBuckets(resultsByPriority)
                        }
                        trySend(mergedSnapshot)
                    }
                }
            }
        }
    }

    suspend fun fetchDetail(item: HindiAnimeItem): HindiAnimeDetail = withContext(Dispatchers.IO) {
        // WatchAnimeWorld is primary; prefer WatchAnimeWorld when available, falling back to AnimeSalt if empty/unavailable
        var effectiveItem = item
        var html = fetchHtml(item.pageUrl, siteRootOf(item.pageUrl))
        val slug = item.pageUrl.trimEnd('/').substringAfterLast('/')
        val pathSegment = if (item.isMovie) "movies" else "series"

        if (item.sourceName != "WatchAnimeWorld") {
            val wawCandidateUrl = "$WAW_BASE/$pathSegment/$slug/"
            val wawHtml = fetchHtml(wawCandidateUrl, "$WAW_BASE/")
            if (!wawHtml.isNullOrBlank()) {
                val hasContent = if (item.isMovie) {
                    wawHtml.contains("<iframe", ignoreCase = true)
                } else {
                    parseSeasons(wawHtml).isNotEmpty() || parseEpisodesFromHtml(wawHtml, item.posterUrl).isNotEmpty()
                }
                if (hasContent || html.isNullOrBlank()) {
                    effectiveItem = item.copy(
                        pageUrl = wawCandidateUrl,
                        sourceName = "WatchAnimeWorld"
                    )
                    html = wawHtml
                }
            }
        } else if (html.isNullOrBlank()) {
            val asCandidateUrl = "$ANIMESALT_BASE/$pathSegment/$slug/"
            val asHtml = fetchHtml(asCandidateUrl, "$ANIMESALT_BASE/")
            if (!asHtml.isNullOrBlank()) {
                effectiveItem = item.copy(
                    pageUrl = asCandidateUrl,
                    sourceName = "AnimeSalt"
                )
                html = asHtml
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
        val firstSeasonNumber = seasons.firstOrNull()?.seasonNumber ?: 1
        val firstSeasonEpisodes = if (seasons.isNotEmpty()) {
            val firstSeason = seasons.first()
            fetchSeasonEpisodes(effectiveItem.pageUrl, firstSeason.postId, firstSeason.seasonNumber)
                .ifEmpty { parseEpisodesFromHtml(html, effectiveItem.posterUrl, firstSeasonNumber) }
        } else {
            parseEpisodesFromHtml(html, effectiveItem.posterUrl, 1)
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

            parseEpisodesFromHtml(html, null, seasonNumber)
        } catch (e: Exception) {
            Log.w(TAG, "Failed loading season $seasonNumber for post $postId: ${e.message}")
            emptyList()
        }
    }

    // #498: Smart Pre-fetch cache for Hindi episodes (20-min TTL, max 6)
    private val hindiPrefetchCache = object : LinkedHashMap<String, Pair<Long, ResolvedStream>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, ResolvedStream>>?): Boolean {
            return size > 6
        }
    }
    private val activeHindiPrefetches = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    suspend fun prefetchHindiEpisodeStream(episodeUrl: String) {
        if (episodeUrl.isBlank()) return
        synchronized(hindiPrefetchCache) {
            val cached = hindiPrefetchCache[episodeUrl]
            if (cached != null && System.currentTimeMillis() - cached.first < 20L * 60_000L) return
        }
        if (!activeHindiPrefetches.add(episodeUrl)) return
        try {
            Log.d(TAG, "Pre-fetching Hindi episode stream: $episodeUrl")
            resolveHindiEpisodeStream(episodeUrl)
        } finally {
            activeHindiPrefetches.remove(episodeUrl)
        }
    }

    suspend fun resolveHindiEpisodeStream(episodeUrl: String): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        try {
            synchronized(hindiPrefetchCache) {
                val cached = hindiPrefetchCache[episodeUrl]
                if (cached != null && System.currentTimeMillis() - cached.first < 20L * 60_000L) {
                    Log.i(TAG, "Pre-fetch cache hit for Hindi episode $episodeUrl")
                    return@withContext Result.success(cached.second)
                }
            }

            val primaryResolved = resolveSinglePageStream(episodeUrl)
            if (primaryResolved != null) {
                synchronized(hindiPrefetchCache) {
                    hindiPrefetchCache[episodeUrl] = System.currentTimeMillis() to primaryResolved
                }
                return@withContext Result.success(primaryResolved)
            }

            // Cross-source mirror race: queries remaining mirrors concurrently and returns whichever responds 1st
            val mirrorUrls = buildMirrorEpisodeUrls(episodeUrl)
            if (mirrorUrls.isNotEmpty()) {
                Log.i(TAG, "Primary Hindi stream failed for $episodeUrl, racing mirrors $mirrorUrls")
                val fastestMirror = channelFlow {
                    mirrorUrls.forEach { mirrorUrl ->
                        launch {
                            resolveSinglePageStream(mirrorUrl)?.let { trySend(it) }
                        }
                    }
                }.firstOrNull()
                if (fastestMirror != null) {
                    synchronized(hindiPrefetchCache) {
                        hindiPrefetchCache[episodeUrl] = System.currentTimeMillis() to fastestMirror
                    }
                    return@withContext Result.success(fastestMirror)
                }
            }

            Result.failure(Exception("Hindi stream server unavailable for this episode"))
        } catch (e: Exception) {
            Log.e(TAG, "Failed resolving Hindi episode stream for $episodeUrl", e)
            Result.failure(e)
        }
    }

    private suspend fun resolveSinglePageStream(episodeUrl: String): ResolvedStream? {
        val siteRoot = siteRootOf(episodeUrl)
        val html = fetchHtml(episodeUrl, "$siteRoot/") ?: return null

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
                return resolved
            }
        }

        // Fallback to MegaPlay embeds for Sub/Multi-season arcs
        val megaPlayEmbeds = iframeUrls.filter {
            it.contains("megaplay.buzz/stream/", ignoreCase = true)
        }.sortedBy { if (it.endsWith("/sub")) 0 else 1 }

        for (embedUrl in megaPlayEmbeds) {
            val streamType = if (embedUrl.contains("/dub", ignoreCase = true)) "dub" else "sub"
            val resolved = AnimeStreamResolver.extractFromMegaPlayEmbedUrl(embedUrl, streamType, isFallback = true)
            if (resolved != null) {
                return resolved
            }
        }
        return null
    }

    internal fun buildMirrorEpisodeUrl(episodeUrl: String): String? =
        buildMirrorEpisodeUrls(episodeUrl).firstOrNull()

    internal fun buildMirrorEpisodeUrls(episodeUrl: String): List<String> {
        val origin = HINDI_SOURCES.firstOrNull { episodeUrl.startsWith(it.baseUrl, ignoreCase = true) }
            ?: return emptyList()
        val path = episodeUrl.removePrefix(origin.baseUrl)
        return HINDI_SOURCES
            .filter { !it.baseUrl.equals(origin.baseUrl, ignoreCase = true) }
            .sortedBy { it.priority }
            .map { it.baseUrl + path }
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

    private fun parseEpisodesFromHtml(
        html: String,
        fallbackThumb: String?,
        seasonNumber: Int = 1
    ): List<HindiEpisode> {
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
                    thumbnailUrl = thumb,
                    seasonNumber = seasonNumber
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

    internal fun mergePrioritizedBuckets(buckets: Map<Int, List<HindiAnimeItem>>): List<HindiAnimeItem> {
        val combined = buckets.toSortedMap().values.flatten()
        return deduplicateItems(combined)
    }

    internal fun mergeCatalogSources(
        primary: List<HindiAnimeItem>,
        secondary: List<HindiAnimeItem>
    ): List<HindiAnimeItem> = deduplicateItems(primary + secondary)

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
        return match?.groupValues?.get(1) ?: WAW_BASE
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
