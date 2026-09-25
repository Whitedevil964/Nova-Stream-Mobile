package com.example.novastreammobile.data.scraper

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class StreamSource(
    val url: String,
    val quality: String = "1080p",
    val isM3U8: Boolean = true
)

data class SubtitleTrack(
    val url: String,
    val lang: String
)

data class ResolvedStream(
    val sources: List<StreamSource>,
    val subtitles: List<SubtitleTrack>,
    val referer: String,
    val userAgent: String,
    val serverName: String = "Cloud HD",
    val audioLanguage: String = "ja-JP"
)

object AnimeStreamResolver {
    private const val TAG = "AnimeStreamResolver"
    private const val BASE_URL = "https://kaa.lt"
    private const val DEFAULT_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun resolve(
        title: String,
        episodeNumber: Int,
        audioLanguage: String = "ja-JP",
        alternativeTitle: String? = null,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        try {
            val audioLabel = when (audioLanguage) {
                "hi-IN" -> "Hindi Dub"
                "en-US" -> "English Dub"
                else -> "Japanese Sub"
            }
            onStatusUpdate("Searching anime catalog ($audioLabel)...")
            Log.d(TAG, "Resolving anime: '$title' (alt: '$alternativeTitle'), Ep: $episodeNumber, Lang: $audioLanguage")

            // 1. Search candidate anime slugs with intelligent ranking
            val candidateSlugs = searchCandidateSlugs(title, alternativeTitle)
            if (candidateSlugs.isEmpty()) {
                return@withContext Result.failure(Exception("Anime '$title' not found in stream index"))
            }

            Log.d(TAG, "Found ${candidateSlugs.size} candidate slugs: $candidateSlugs")

            // Determine language priority: preferred language first, then fallback
            val langPriority = when (audioLanguage) {
                "hi-IN" -> listOf("hi-IN", "ja-JP", "en-US")
                "en-US" -> listOf("en-US", "ja-JP")
                else -> listOf("ja-JP", "en-US")
            }

            // 2. Iterate through candidate slugs and languages
            for (slug in candidateSlugs) {
                Log.d(TAG, "Evaluating candidate slug: '$slug'")

                for (lang in langPriority) {
                    val langText = when (lang) {
                        "hi-IN" -> "Hindi Dub"
                        "en-US" -> "English Dub"
                        else -> "Japanese Sub"
                    }
                    onStatusUpdate("Locating Episode $episodeNumber ($langText)...")

                    val episodePath = findEpisodePath(slug, episodeNumber, lang)
                    if (episodePath == null) {
                        Log.d(TAG, "No episode path for '$slug' ep $episodeNumber ($lang)")
                        continue
                    }

                    onStatusUpdate("Connecting to stream servers ($langText)...")
                    Log.d(TAG, "Querying servers for: $episodePath ($lang)")
                    val servers = fetchServers(episodePath)
                    if (servers.isEmpty()) {
                        Log.d(TAG, "No servers found for $episodePath ($lang), trying alternate language/slug")
                        continue
                    }

                    onStatusUpdate("Extracting HD video stream ($langText)...")
                    for ((serverName, playerUrl) in servers) {
                        Log.d(TAG, "Attempting extraction from $serverName ($playerUrl)")
                        val extracted = extractFromPlayerUrl(playerUrl, serverName, episodePath)
                        if (extracted != null && extracted.sources.isNotEmpty()) {
                            Log.i(TAG, "Successfully extracted ${extracted.sources.size} stream sources from $serverName ($lang) for '$slug'")
                            return@withContext Result.success(extracted.copy(audioLanguage = lang))
                        }
                    }
                }
            }

            Result.failure(Exception("Could not extract playable stream from available servers"))
        } catch (e: Exception) {
            Log.e(TAG, "Stream resolution failed", e)
            Result.failure(e)
        }
    }

    private fun searchCandidateSlugs(title: String, altTitle: String? = null): List<String> {
        val queries = buildSearchQueries(title, altTitle)
        val candidateSlugs = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        for (query in queries) {
            try {
                val jsonBody = JSONObject().apply {
                    put("query", query)
                    put("page", 1)
                }.toString()

                val request = Request.Builder()
                    .url("$BASE_URL/api/fsearch")
                    .post(jsonBody.toRequestBody("application/json".toMediaType()))
                    .header("User-Agent", DEFAULT_UA)
                    .header("Referer", "$BASE_URL/anime")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.w(TAG, "fsearch query '$query' returned HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string() ?: return@use
                    val root = JSONObject(body)
                    val results = root.optJSONArray("result") ?: return@use

                    val items = mutableListOf<JSONObject>()
                    for (i in 0 until results.length()) {
                        items.add(results.getJSONObject(i))
                    }

                    val sorted = items.sortedWith(
                        compareBy<JSONObject> { item ->
                            val slug = item.optString("slug").lowercase()
                            val isPromo = slug.contains("-pv-") ||
                                    slug.contains("-preview-") ||
                                    slug.contains("-jump-festa-") ||
                                    slug.contains("-special-") ||
                                    slug.contains("recap")
                            if (isPromo) 1 else 0
                        }.thenBy { item ->
                            val type = item.optString("type").lowercase()
                            when (type) {
                                "tv" -> 0
                                "movie" -> 1
                                else -> 2
                            }
                        }
                    )

                    for (item in sorted) {
                        val slug = item.optString("slug").trim()
                        if (slug.isNotBlank() && seen.add(slug)) {
                            candidateSlugs.add(slug)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Search query '$query' failed: ${e.message}")
            }

            if (candidateSlugs.size >= 8) {
                break
            }
        }
        return candidateSlugs
    }

    private fun buildSearchQueries(title: String, altTitle: String?): List<String> {
        val list = mutableListOf<String>()

        fun addVariations(t: String) {
            val trimmed = t.trim()
            if (trimmed.isNotBlank()) {
                list.add(trimmed)
            }
            val cleaned = cleanTitle(trimmed)
            if (cleaned.isNotBlank() && cleaned != trimmed) {
                list.add(cleaned)
            }
            val prefix = trimmed.split(Regex("[:\\-]")).firstOrNull()?.trim()
            if (!prefix.isNullOrBlank() && prefix != trimmed && prefix != cleaned) {
                list.add(prefix)
            }
        }

        addVariations(title)
        if (!altTitle.isNullOrBlank()) {
            addVariations(altTitle)
        }

        return list.distinct().filter { it.isNotBlank() }
    }

    private fun findEpisodePath(slug: String, epNum: Int, lang: String): String? {
        val page = ((epNum - 1) / 100) + 1
        if (lang == "hi-IN") {
            val res1 = queryEpisodeList(slug, epNum, page, "hi")
            if (res1 != null) return res1
            return queryEpisodeList(slug, epNum, page, "hi-IN")
        }
        return queryEpisodeList(slug, epNum, page, lang)
    }

    private fun queryEpisodeList(slug: String, epNum: Int, page: Int, lang: String): String? {
        try {
            val url = "$BASE_URL/api/show/$slug/episodes?page=$page&lang=$lang"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "$BASE_URL/anime")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.d(TAG, "queryEpisodeList for '$slug' ($lang) returned HTTP ${response.code}")
                    return null
                }
                val body = response.body?.string() ?: return null
                val root = JSONObject(body)
                val results = root.optJSONArray("result") ?: return null

                for (i in 0 until results.length()) {
                    val epObj = results.getJSONObject(i)
                    val num = epObj.optDouble("episode_number", -1.0).toInt()
                    if (num == epNum) {
                        val epSlug = epObj.optString("slug")
                        return "$slug/episode/ep-$epNum-$epSlug"
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error querying episodes for '$slug' lang $lang: ${e.message}")
        }
        return null
    }

    private fun fetchServers(episodePath: String): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        try {
            val url = "$BASE_URL/api/show/$episodePath"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "$BASE_URL/anime")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "fetchServers for '$episodePath' returned HTTP ${response.code}")
                    return list
                }
                val body = response.body?.string() ?: return list
                val root = JSONObject(body)
                val servers = root.optJSONArray("servers") ?: return list

                for (i in 0 until servers.length()) {
                    val s = servers.getJSONObject(i)
                    val name = s.optString("name", "Unknown Server")
                    val src = s.optString("src")
                    if (src.isNotBlank()) {
                        list.add(name to src)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed fetching servers for '$episodePath': ${e.message}")
        }
        return list
    }

    private fun extractFromPlayerUrl(playerUrl: String, serverName: String, episodePath: String): ResolvedStream? {
        try {
            val request = Request.Builder()
                .url(playerUrl)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "https://kaa.lt/")
                .build()

            val html = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "extractFromPlayerUrl returned HTTP ${response.code} for $playerUrl")
                    return null
                }
                response.body?.string() ?: return null
            }

            // Extract props JSON from player HTML
            val propsRegex = Regex("""props="([^"]+)"""")
            val match = propsRegex.find(html) ?: return null
            val unescaped = unescapeHtml(match.groupValues[1])
            val data = JSONObject(unescaped)

            val sources = mutableListOf<StreamSource>()
            val subtitles = mutableListOf<SubtitleTrack>()

            // 1. Video manifest
            val manifest = data.optJSONArray("manifest")
            var primaryUrl = ""
            if (manifest != null) {
                for (i in 0 until manifest.length()) {
                    val item = manifest.optString(i)
                    if (item.startsWith("http") || item.startsWith("//")) {
                        primaryUrl = item
                        break
                    }
                }
            }

            if (primaryUrl.isNotBlank()) {
                val cleanUrl = formatVideoUrl(primaryUrl)
                sources.add(
                    StreamSource(
                        url = cleanUrl,
                        quality = data.optString("quality", "1080p"),
                        isM3U8 = cleanUrl.contains(".m3u8") || cleanUrl.contains("hls") || data.optBoolean("hls", true)
                    )
                )
            }

            // 2. Extra qualities (wrapped safely)
            try {
                val qualities = data.optJSONArray("qualities")
                if (qualities != null) {
                    for (i in 0 until qualities.length()) {
                        val qObj = qualities.optJSONObject(i) ?: continue
                        val qUrl = qObj.optString("url")
                        val qLabel = qObj.optString("quality", "HD")
                        if (qUrl.isNotBlank()) {
                            val formatted = formatVideoUrl(qUrl)
                            if (sources.none { it.url == formatted }) {
                                sources.add(
                                    StreamSource(
                                        url = formatted,
                                        quality = qLabel,
                                        isM3U8 = formatted.contains(".m3u8")
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Qualities extraction error: ${e.message}")
            }

            // 3. Subtitles
            try {
                val subs = data.optJSONArray("subtitles")
                if (subs != null) {
                    for (i in 0 until subs.length()) {
                        val sObj = subs.optJSONObject(i)
                        if (sObj != null) {
                            val src = sObj.optString("src")
                            val lang = sObj.optString("name", "English")
                            if (src.isNotBlank()) {
                                val formatted = formatVideoUrl(src)
                                subtitles.add(SubtitleTrack(url = formatted, lang = lang))
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Subtitles extraction error: ${e.message}")
            }

            if (sources.isNotEmpty()) {
                val refererUrl = if (playerUrl.contains("krussdomi")) "https://krussdomi.com/" else "https://kaa.lt/"
                return ResolvedStream(
                    sources = sources,
                    subtitles = subtitles,
                    referer = refererUrl,
                    userAgent = DEFAULT_UA,
                    serverName = serverName
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Player extraction failed for $playerUrl: ${e.message}")
        }
        return null
    }

    private fun formatVideoUrl(url: String): String {
        return when {
            url.startsWith("//") -> "https:$url"
            !url.startsWith("http") -> "https://$url"
            else -> url
        }
    }

    private fun unescapeHtml(input: String): String {
        return input
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
    }

    private fun cleanTitle(title: String): String {
        return title
            .replace(Regex("""(?i)\\b(tv|season\\s*\\d+|part\\s*\\d+|2nd\\s*season|3rd\\s*season|4th\\s*season)\\b"""), "")
            .replace(Regex("""\\([^)]*\\)"""), "")
            .replace(Regex("""\\[[^\\]]*\\]"""), "")
            .trim()
    }
}
