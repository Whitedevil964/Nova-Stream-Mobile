package com.example.novastreammobile.data.scraper

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.novastreammobile.data.api.EpisodeCountResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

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
    val audioLanguage: String = "ja-JP",
    val isFallback: Boolean = false
)

object AnimeStreamResolver {
    private const val TAG = "AnimeStreamResolver"
    private const val KAA_BASE_URL = "https://kaa.lt"
    private const val MEGAPLAY_BASE_URL = "https://megaplay.buzz"
    private const val DEFAULT_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"
    private const val CHROME_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    private data class MegaPlayCryptoKeys(
        val encKey: String,
        val encIv: String,
        val cdnTokenSecret: String?,
        val cdnTokenEnabled: Boolean
    )

    @Volatile
    private var cachedMegaPlayKeys: MegaPlayCryptoKeys? = null

    // #498: Smart Pre-fetch Episode Cache (20-minute TTL, max 6 episodes)
    private const val PREFETCH_TTL_MS = 20L * 60L * 1000L
    private const val MAX_PREFETCH_ENTRIES = 6
    private val prefetchCache = object : LinkedHashMap<String, Pair<Long, ResolvedStream>>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Pair<Long, ResolvedStream>>?): Boolean {
            return size > MAX_PREFETCH_ENTRIES
        }
    }
    private val activePrefetches = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private fun prefetchKey(animeId: String?, title: String, episodeNumber: Int, audioLanguage: String): String {
        val base = animeId?.takeIf { it.isNotBlank() } ?: title.trim().lowercase()
        return "$base|$episodeNumber|$audioLanguage"
    }

    private fun getCachedStream(key: String): ResolvedStream? {
        synchronized(prefetchCache) {
            val entry = prefetchCache[key] ?: return null
            if (System.currentTimeMillis() - entry.first > PREFETCH_TTL_MS) {
                prefetchCache.remove(key)
                return null
            }
            return entry.second
        }
    }

    private fun cacheResolvedStream(key: String, stream: ResolvedStream) {
        synchronized(prefetchCache) {
            prefetchCache[key] = System.currentTimeMillis() to stream
        }
    }

    /**
     * #498: Background pre-fetch for Ep N+1 while Ep N approaches completion.
     */
    suspend fun prefetchEpisode(
        title: String,
        episodeNumber: Int,
        audioLanguage: String = "ja-JP",
        alternativeTitle: String? = null,
        animeId: String? = null,
        context: Context? = null
    ) {
        if (episodeNumber <= 0) return
        val key = prefetchKey(animeId, title, episodeNumber, audioLanguage)
        if (getCachedStream(key) != null) return
        if (!activePrefetches.add(key)) return
        try {
            Log.d(TAG, "Pre-fetching Ep $episodeNumber for '$title' ($audioLanguage)...")
            resolve(
                title = title,
                episodeNumber = episodeNumber,
                audioLanguage = audioLanguage,
                alternativeTitle = alternativeTitle,
                animeId = animeId,
                context = context
            )
        } finally {
            activePrefetches.remove(key)
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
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
        animeId: String? = null,
        context: Context? = null,
        onStatusUpdate: (String) -> Unit = {}
    ): Result<ResolvedStream> = withContext(Dispatchers.IO) {
        try {
            val cacheKey = prefetchKey(animeId, title, episodeNumber, audioLanguage)
            getCachedStream(cacheKey)?.let { cached ->
                Log.i(TAG, "Pre-fetch cache hit for '$title' Ep=$episodeNumber ($audioLanguage)")
                onStatusUpdate("Ready (pre-fetched Ep $episodeNumber)")
                return@withContext Result.success(cached)
            }

            fun cachedSuccess(stream: ResolvedStream): Result<ResolvedStream> {
                cacheResolvedStream(cacheKey, stream)
                return Result.success(stream)
            }

            val isDubRequested = audioLanguage == "en-US"
            val audioLabel = if (isDubRequested) "English Dub" else "Japanese Sub"
            onStatusUpdate("Searching anime catalog ($audioLabel)...")
            Log.d(TAG, "Resolving '$title' (alt='$alternativeTitle', id='$animeId'), Ep=$episodeNumber, Lang=$audioLanguage")

            // Resolve verified (malId, anilistId) so MegaPlay always fetches the exact anime & type
            val idHint = animeId?.toIntOrNull()
            val verifiedIds = try {
                EpisodeCountResolver.resolveIds(idHint, title, alternativeTitle)
            } catch (_: Exception) {
                com.example.novastreammobile.data.api.AniListIds(idHint, idHint, null)
            }

            if (isDubRequested) {
                // 1. Primary English Dub source: MegaPlay (dedicated Dub streams for One Piece, DBZ, MHA, Naruto, etc.)
                onStatusUpdate("Connecting to English Dub stream servers...")
                val megaDub = resolveFromMegaPlay(
                    malId = verifiedIds.malId ?: idHint,
                    anilistId = verifiedIds.anilistId ?: idHint,
                    episodeNumber = episodeNumber,
                    streamType = "dub",
                    isFallback = false
                )
                if (megaDub != null) {
                    Log.i(TAG, "Resolved English Dub from MegaPlay for '$title' Ep $episodeNumber")
                    return@withContext cachedSuccess(megaDub)
                }

                // 2. Secondary English Dub source: kaa.lt (strictly TV-matched slugs)
                onStatusUpdate("Checking alternate Dub servers...")
                val kaaDub = resolveFromKaa(
                    title = title,
                    alternativeTitle = alternativeTitle,
                    episodeNumber = episodeNumber,
                    lang = "en-US",
                    isFallback = false,
                    onStatusUpdate = onStatusUpdate
                )
                if (kaaDub != null) {
                    return@withContext cachedSuccess(kaaDub)
                }

                // 3. Fallback to Japanese Sub if Dub truly doesn't exist for this episode
                onStatusUpdate("Dub unavailable. Locating Episode $episodeNumber (Japanese Sub)...")
                val kaaSub = resolveFromKaa(
                    title = title,
                    alternativeTitle = alternativeTitle,
                    episodeNumber = episodeNumber,
                    lang = "ja-JP",
                    isFallback = true,
                    onStatusUpdate = onStatusUpdate
                )
                if (kaaSub != null) {
                    return@withContext cachedSuccess(kaaSub)
                }

                val megaSub = resolveFromMegaPlay(
                    malId = verifiedIds.malId ?: idHint,
                    anilistId = verifiedIds.anilistId ?: idHint,
                    episodeNumber = episodeNumber,
                    streamType = "sub",
                    isFallback = true
                )
                if (megaSub != null) {
                    return@withContext cachedSuccess(megaSub)
                }
            } else {
                // Japanese Sub requested
                // 1. Primary Sub source: kaa.lt (strictly TV-matched slugs)
                val kaaSub = resolveFromKaa(
                    title = title,
                    alternativeTitle = alternativeTitle,
                    episodeNumber = episodeNumber,
                    lang = "ja-JP",
                    isFallback = false,
                    onStatusUpdate = onStatusUpdate
                )
                if (kaaSub != null) {
                    return@withContext cachedSuccess(kaaSub)
                }

                // 2. Secondary Sub source: MegaPlay
                onStatusUpdate("Connecting to alternate Sub servers...")
                val megaSub = resolveFromMegaPlay(
                    malId = verifiedIds.malId ?: idHint,
                    anilistId = verifiedIds.anilistId ?: idHint,
                    episodeNumber = episodeNumber,
                    streamType = "sub",
                    isFallback = false
                )
                if (megaSub != null) {
                    return@withContext cachedSuccess(megaSub)
                }

                // 3. Fallback to Dub if Sub is unavailable
                onStatusUpdate("Sub unavailable. Checking English Dub servers...")
                val megaDub = resolveFromMegaPlay(
                    malId = verifiedIds.malId ?: idHint,
                    anilistId = verifiedIds.anilistId ?: idHint,
                    episodeNumber = episodeNumber,
                    streamType = "dub",
                    isFallback = true
                )
                if (megaDub != null) {
                    return@withContext cachedSuccess(megaDub)
                }

                val kaaDub = resolveFromKaa(
                    title = title,
                    alternativeTitle = alternativeTitle,
                    episodeNumber = episodeNumber,
                    lang = "en-US",
                    isFallback = true,
                    onStatusUpdate = onStatusUpdate
                )
                if (kaaDub != null) {
                    return@withContext cachedSuccess(kaaDub)
                }
            }

            Result.failure(Exception("Could not find a playable stream for '$title' Episode $episodeNumber"))
        } catch (e: Exception) {
            Log.e(TAG, "Stream resolution failed", e)
            com.example.novastreammobile.data.sync.AppDiagnosticsLog.recordError(TAG, "Resolve failed for $title Ep$episodeNumber", e)
            Result.failure(e)
        }
    }

    suspend fun getWebMirrorUrl(
        title: String,
        episodeNumber: Int,
        audioLanguage: String,
        animeId: String?,
        alternativeTitle: String? = null
    ): String = withContext(Dispatchers.IO) {
        val streamType = if (audioLanguage == "en-US") "dub" else "sub"
        val idHint = animeId?.toIntOrNull()
        val ids = try {
            EpisodeCountResolver.resolveIds(idHint, title, alternativeTitle)
        } catch (_: Exception) {
            null
        }
        val malId = ids?.malId ?: idHint
        if (malId != null && malId > 0) {
            return@withContext "$MEGAPLAY_BASE_URL/stream/mal/$malId/$episodeNumber/$streamType"
        }
        val alId = ids?.anilistId
        if (alId != null && alId > 0) {
            return@withContext "$MEGAPLAY_BASE_URL/stream/ani/$alId/$episodeNumber/$streamType"
        }
        val encoded = URLEncoder.encode(title, "UTF-8")
        "https://reanime.to/search?q=$encoded"
    }

    // -------------------------------------------------------------------------
    // MegaPlay Pure-HTTP Extractor
    // -------------------------------------------------------------------------

    private fun resolveFromMegaPlay(
        malId: Int?,
        anilistId: Int?,
        episodeNumber: Int,
        streamType: String, // "dub" or "sub"
        isFallback: Boolean
    ): ResolvedStream? {
        val candidateUrls = buildList {
            if (malId != null && malId > 0) {
                add("$MEGAPLAY_BASE_URL/stream/mal/$malId/$episodeNumber/$streamType")
            }
            if (anilistId != null && anilistId > 0 && anilistId != malId) {
                add("$MEGAPLAY_BASE_URL/stream/ani/$anilistId/$episodeNumber/$streamType")
            }
        }

        for (embedUrl in candidateUrls) {
            val extracted = extractFromMegaPlayEmbedUrl(embedUrl, streamType, isFallback)
            if (extracted != null) return extracted
        }
        return null
    }

    internal fun extractFromMegaPlayEmbedUrl(
        embedUrl: String,
        streamType: String,
        isFallback: Boolean
    ): ResolvedStream? {
        try {
            val htmlReq = Request.Builder()
                .url(embedUrl)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", "$MEGAPLAY_BASE_URL/")
                .build()

            val html = client.newCall(htmlReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null

            if (html.contains("<title>Error - MegaPlay</title>", ignoreCase = true)) {
                Log.d(TAG, "MegaPlay has no $streamType stream at $embedUrl")
                return null
            }

            val dataId = Regex("""data-id="(\d+)"""").find(html)?.groupValues?.get(1)
            if (dataId.isNullOrBlank() || dataId == "0") {
                return null
            }

            val playerJsUrl = Regex("""src="(https://megaplay\.buzz/lib/e1-player\.min\.js[^"]*)"""")
                .find(html)?.groupValues?.get(1)
                ?: "$MEGAPLAY_BASE_URL/lib/e1-player.min.js"

            val sourcesReq = Request.Builder()
                .url("$MEGAPLAY_BASE_URL/stream/getSources?id=$dataId")
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", embedUrl)
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            val sourcesBody = client.newCall(sourcesReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null

            val root = JSONObject(sourcesBody)
            var rawMasterUrl: String? = null

            val encPayload = root.optString("enc")
            if (encPayload.isNotBlank()) {
                rawMasterUrl = decryptMegaPlayEnc(encPayload, playerJsUrl, forceRefresh = false)
                    ?: decryptMegaPlayEnc(encPayload, playerJsUrl, forceRefresh = true)
            }

            if (rawMasterUrl.isNullOrBlank()) {
                val sourcesArr = root.optJSONArray("sources")
                if (sourcesArr != null && sourcesArr.length() > 0) {
                    rawMasterUrl = sourcesArr.optJSONObject(0)?.optString("file")
                }
            }

            if (rawMasterUrl.isNullOrBlank()) return null

            val keys = cachedMegaPlayKeys
            val finalUrl = appendMegaPlayQueryParams(rawMasterUrl, streamType, keys)

            // Verify playlist is plain #EXTM3U and reachable
            if (!verifyHlsPlaylist(finalUrl, "$MEGAPLAY_BASE_URL/")) {
                Log.w(TAG, "MegaPlay M3U8 verification failed for $finalUrl")
                return null
            }

            val subtitles = mutableListOf<SubtitleTrack>()
            val tracks = root.optJSONArray("tracks")
            if (tracks != null) {
                for (i in 0 until tracks.length()) {
                    val t = tracks.optJSONObject(i) ?: continue
                    val kind = t.optString("kind").lowercase()
                    val file = t.optString("file").trim()
                    val isCaptionTrack = kind == "captions" || kind == "subtitles" ||
                        (kind.isBlank() && (file.contains(".vtt", ignoreCase = true) ||
                            file.contains(".srt", ignoreCase = true) ||
                            file.contains(".ass", ignoreCase = true)))
                    if (isCaptionTrack && file.isNotBlank()) {
                        val resolvedFile = when {
                            file.startsWith("http", ignoreCase = true) -> formatVideoUrl(file)
                            file.startsWith("//") -> "https:$file"
                            file.startsWith("/") -> "$MEGAPLAY_BASE_URL$file"
                            else -> "$MEGAPLAY_BASE_URL/$file"
                        }
                        val label = t.optString("label").ifBlank { t.optString("lang", "English") }
                        subtitles.add(SubtitleTrack(url = resolvedFile, lang = label))
                    }
                }
            }

            val audioLang = if (streamType == "dub") "en-US" else "ja-JP"
            return ResolvedStream(
                sources = listOf(StreamSource(url = finalUrl, quality = "1080p", isM3U8 = true)),
                subtitles = subtitles,
                referer = "$MEGAPLAY_BASE_URL/",
                userAgent = CHROME_UA,
                serverName = "MegaPlay HD",
                audioLanguage = audioLang,
                isFallback = isFallback
            )
        } catch (e: Exception) {
            Log.w(TAG, "MegaPlay extraction failed for $embedUrl: ${e.message}")
            return null
        }
    }

    private fun fetchMegaPlayKeys(playerJsUrl: String, forceRefresh: Boolean): MegaPlayCryptoKeys? {
        if (!forceRefresh && cachedMegaPlayKeys != null) {
            return cachedMegaPlayKeys
        }
        return try {
            val req = Request.Builder()
                .url(playerJsUrl)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", "$MEGAPLAY_BASE_URL/")
                .build()

            val js = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return cachedMegaPlayKeys

            val key = Regex("""SOURCE_ENC_KEY="([^"]+)"""").find(js)?.groupValues?.get(1)
            val iv = Regex("""SOURCE_ENC_IV="([^"]+)"""").find(js)?.groupValues?.get(1)
            val cdnSecret = Regex("""CDN_TOKEN_SECRET="([^"]+)"""").find(js)?.groupValues?.get(1)
            // e1-player's isCdnTokenEnabled() defaults to true whenever CDN_TOKEN_SECRET is present
            // unless explicitly disabled via cdnTokenEnable:false / !1 / "0"
            val explicitlyDisabled = js.contains("cdnTokenEnable:!1") ||
                js.contains("cdnTokenEnable:false") ||
                js.contains("cdnTokenEnable:\"0\"")
            val cdnEnabled = !cdnSecret.isNullOrBlank() && !explicitlyDisabled

            if (!key.isNullOrBlank() && !iv.isNullOrBlank()) {
                val parsed = MegaPlayCryptoKeys(key, iv, cdnSecret, cdnEnabled)
                cachedMegaPlayKeys = parsed
                parsed
            } else {
                cachedMegaPlayKeys
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching MegaPlay keys: ${e.message}")
            cachedMegaPlayKeys
        }
    }

    private fun decryptMegaPlayEnc(enc: String, playerJsUrl: String, forceRefresh: Boolean): String? {
        val keys = fetchMegaPlayKeys(playerJsUrl, forceRefresh) ?: return null
        return try {
            val keyBytes = ByteArray(32)
            val rawKey = keys.encKey.toByteArray(Charsets.UTF_8)
            System.arraycopy(rawKey, 0, keyBytes, 0, minOf(32, rawKey.size))

            val ivBytes = ByteArray(16)
            val rawIv = keys.encIv.toByteArray(Charsets.UTF_8)
            System.arraycopy(rawIv, 0, ivBytes, 0, minOf(16, rawIv.size))

            var b64 = enc.replace('-', '+').replace('_', '/')
            val pad = b64.length % 4
            if (pad != 0) b64 += "====".substring(pad)
            val cipherBytes = Base64.decode(b64, Base64.DEFAULT)

            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
            val plain = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
            val obj = JSONObject(plain)
            obj.optString("file").takeIf { it.startsWith("http") }
        } catch (e: Exception) {
            Log.w(TAG, "MegaPlay enc decryption failed (forceRefresh=$forceRefresh): ${e.message}")
            null
        }
    }

    private fun appendMegaPlayQueryParams(rawUrl: String, streamType: String, keys: MegaPlayCryptoKeys?): String {
        var url = rawUrl
        if (!url.contains("?t=") && !url.contains("&t=") && url.contains("/master.m3u8")) {
            val sep = if (url.contains("?")) "&" else "?"
            url = "$url${sep}t=$streamType"
        }
        if (keys?.cdnTokenEnabled == true && !keys.cdnTokenSecret.isNullOrBlank()) {
            val match = Regex("""/([a-f0-9]{32})/([a-f0-9]{32})/""", RegexOption.IGNORE_CASE).find(url)
            if (match != null) {
                val pathKey = "${match.groupValues[1].lowercase()}/${match.groupValues[2].lowercase()}"
                val exp = (System.currentTimeMillis() / 1000L) + 90L
                val msg = "$exp|$pathKey".toByteArray(Charsets.UTF_8)
                val mac = Mac.getInstance("HmacSHA256")
                mac.init(SecretKeySpec(keys.cdnTokenSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
                val sig = Base64.encodeToString(mac.doFinal(msg), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val msgB64 = Base64.encodeToString(msg, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                val sep = if (url.contains("?")) "&" else "?"
                url = "$url${sep}token=$msgB64.$sig"
            }
        }
        return url
    }

    private fun verifyHlsPlaylist(url: String, referer: String): Boolean {
        return try {
            val origin = referer.trimEnd('/')
            val req = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", referer)
                .header("Origin", origin)
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                resp.body?.string() ?: return false
            }
            if (!body.trimStart().startsWith("#EXTM3U")) return false

            // Resolve first child playlist if this is a master playlist so we catch segment CDNs
            // (e.g. vertexhub.bar) that return HTTP 403 while master.m3u8 still returns 200.
            var mediaPlaylistUrl = url
            var mediaPlaylistBody = body
            if (body.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
                val childRef = body.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                    ?: return false
                mediaPlaylistUrl = resolvePlaylistRef(url, childRef)
                val childReq = Request.Builder()
                    .url(mediaPlaylistUrl)
                    .get()
                    .header("User-Agent", CHROME_UA)
                    .header("Referer", referer)
                    .header("Origin", origin)
                    .build()
                mediaPlaylistBody = client.newCall(childReq).execute().use { resp ->
                    if (!resp.isSuccessful) return false
                    resp.body?.string() ?: return false
                }
                if (!mediaPlaylistBody.trimStart().startsWith("#EXTM3U")) return false
            }

            val firstSegmentRef = mediaPlaylistBody.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
                ?: return true
            val firstSegmentUrl = resolvePlaylistRef(mediaPlaylistUrl, firstSegmentRef)
            val segReq = Request.Builder()
                .url(firstSegmentUrl)
                .get()
                .header("User-Agent", CHROME_UA)
                .header("Referer", referer)
                .header("Origin", origin)
                .header("Range", "bytes=0-1023")
                .build()
            client.newCall(segReq).execute().use { segResp ->
                segResp.isSuccessful
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun resolvePlaylistRef(baseUrl: String, ref: String): String {
        return try {
            java.net.URI(baseUrl).resolve(ref).toString()
        } catch (_: Exception) {
            formatVideoUrl(ref)
        }
    }

    // -------------------------------------------------------------------------
    // KickAssAnime (kaa.lt) Scraper with Strict TV vs Movie Isolation
    // -------------------------------------------------------------------------

    private fun resolveFromKaa(
        title: String,
        alternativeTitle: String?,
        episodeNumber: Int,
        lang: String,
        isFallback: Boolean,
        onStatusUpdate: (String) -> Unit
    ): ResolvedStream? {
        val candidateSlugs = searchCandidateSlugs(title, alternativeTitle)
        if (candidateSlugs.isEmpty()) return null

        val langText = if (lang == "en-US") "English Dub" else "Japanese Sub"
        onStatusUpdate("Locating Episode $episodeNumber ($langText)...")

        for (slug in candidateSlugs) {
            Log.d(TAG, "Evaluating kaa.lt slug '$slug' for lang=$lang (isFallback=$isFallback)")
            val episodePath = findEpisodePath(slug, episodeNumber, lang) ?: continue

            onStatusUpdate("Connecting to stream servers ($langText)...")
            val servers = fetchServers(episodePath)
            if (servers.isEmpty()) {
                Log.d(TAG, "No servers found on kaa.lt for $episodePath ($lang)")
                continue
            }

            onStatusUpdate("Extracting HD video stream ($langText)...")
            for ((serverName, playerUrl) in servers) {
                val extracted = extractFromPlayerUrl(playerUrl, serverName)
                if (extracted != null && extracted.sources.isNotEmpty()) {
                    Log.i(TAG, "Extracted ${extracted.sources.size} sources from kaa.lt $serverName ($lang) for '$slug'")
                    return extracted.copy(audioLanguage = lang, isFallback = isFallback)
                }
            }
        }
        return null
    }

    private fun searchCandidateSlugs(title: String, altTitle: String? = null): List<String> {
        val queries = buildSearchQueries(title, altTitle)
        val candidateSlugs = mutableListOf<String>()
        val seen = mutableSetOf<String>()

        val lowerTitle = title.lowercase()
        val wantMovieOrSpecial = lowerTitle.contains("movie") ||
            lowerTitle.contains("film") ||
            lowerTitle.contains("ova") ||
            lowerTitle.contains("special")

        for (query in queries) {
            try {
                val jsonBody = JSONObject().apply {
                    put("query", query)
                    put("page", 1)
                }.toString()

                val request = Request.Builder()
                    .url("$KAA_BASE_URL/api/fsearch")
                    .post(jsonBody.toRequestBody("application/json".toMediaType()))
                    .header("User-Agent", DEFAULT_UA)
                    .header("Referer", "$KAA_BASE_URL/anime")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string() ?: return@use
                    val root = JSONObject(body)
                    val results = root.optJSONArray("result") ?: return@use

                    val items = mutableListOf<JSONObject>()
                    for (i in 0 until results.length()) {
                        items.add(results.getJSONObject(i))
                    }

                    // Filter out promos/trailers and prevent TV series searches from matching movies/OVAs/specials!
                    val filtered = items.filter { item ->
                        val slug = item.optString("slug").lowercase()
                        val itemTitle = item.optString("title")
                        val itemType = item.optString("type").lowercase()
                        val isPromo = slug.contains("-pv") ||
                            slug.contains("trailer") ||
                            slug.contains("-preview") ||
                            slug.contains("-jump-festa") ||
                            slug.contains("teaser") ||
                            slug.contains("recap")
                        if (isPromo) return@filter false

                        if (!wantMovieOrSpecial && itemType in setOf("movie", "ova", "special")) {
                            return@filter false
                        }

                        // Ensure title has at least one significant word in common
                        if (itemTitle.isNotBlank()) {
                            EpisodeCountResolver.titlesMatch(title, altTitle, listOf(itemTitle))
                        } else {
                            true
                        }
                    }

                    val sorted = filtered.sortedWith(
                        compareBy<JSONObject> { item ->
                            val type = item.optString("type").lowercase()
                            when (type) {
                                "tv" -> 0
                                "ona" -> 1
                                "movie" -> 2
                                else -> 3
                            }
                        }.thenBy { item ->
                            val itemTitle = item.optString("title").lowercase().trim()
                            val cleanTarget = cleanTitle(title).lowercase().trim()
                            when {
                                itemTitle == title.lowercase().trim() -> 0
                                itemTitle == cleanTarget -> 1
                                itemTitle.startsWith(cleanTarget) -> 2
                                else -> 3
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
                Log.w(TAG, "kaa.lt search query '$query' failed: ${e.message}")
            }

            if (candidateSlugs.size >= 5) {
                break
            }
        }
        return candidateSlugs
    }

    private fun buildSearchQueries(title: String, altTitle: String?): List<String> {
        val list = mutableListOf<String>()

        fun addVariations(t: String) {
            val trimmed = t.trim()
            if (trimmed.isNotBlank()) list.add(trimmed)
            val cleaned = cleanTitle(trimmed)
            if (cleaned.isNotBlank() && cleaned != trimmed) list.add(cleaned)
            val prefix = trimmed.split(Regex("[:\\-]")).firstOrNull()?.trim()
            if (!prefix.isNullOrBlank() && prefix != trimmed && prefix != cleaned) list.add(prefix)
        }

        addVariations(title)
        if (!altTitle.isNullOrBlank()) {
            addVariations(altTitle)
        }

        return list.distinct().filter { it.isNotBlank() }
    }

    private fun findEpisodePath(slug: String, epNum: Int, lang: String): String? {
        val page = ((epNum - 1) / 100) + 1
        return queryEpisodeList(slug, epNum, page, lang)
    }

    private fun queryEpisodeList(slug: String, epNum: Int, page: Int, lang: String): String? {
        try {
            val url = "$KAA_BASE_URL/api/show/$slug/episodes?page=$page&lang=$lang"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "$KAA_BASE_URL/anime")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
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
            val url = "$KAA_BASE_URL/api/show/$episodePath"
            val request = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "$KAA_BASE_URL/anime")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return list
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

    private fun extractFromPlayerUrl(playerUrl: String, serverName: String): ResolvedStream? {
        try {
            val request = Request.Builder()
                .url(playerUrl)
                .get()
                .header("User-Agent", DEFAULT_UA)
                .header("Referer", "$KAA_BASE_URL/")
                .build()

            val html = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.string() ?: return null
            }

            val propsRegex = Regex("""props="([^"]+)"""")
            val match = propsRegex.find(html) ?: return null
            val unescaped = unescapeHtml(match.groupValues[1])
            val data = JSONObject(unescaped)

            val sources = mutableListOf<StreamSource>()
            val playerOrigin = try {
                val u = java.net.URI(playerUrl)
                "${u.scheme ?: "https"}://${u.host}"
            } catch (_: Exception) {
                KAA_BASE_URL
            }

            val unwrappedData = (unwrapAstroValue(data) as? JSONObject) ?: data
            val manifestUrls = extractUrlList(unwrappedData.opt("manifest"))
            val primaryUrl = manifestUrls.firstOrNull {
                !it.contains(".mpd", ignoreCase = true)
            } ?: manifestUrls.firstOrNull().orEmpty()

            if (primaryUrl.isNotBlank()) {
                val cleanUrl = formatVideoUrl(primaryUrl, playerOrigin)
                if (!cleanUrl.contains(".mpd", ignoreCase = true)) {
                    sources.add(
                        StreamSource(
                            url = cleanUrl,
                            quality = unwrappedData.optString("quality", "1080p"),
                            isM3U8 = cleanUrl.contains(".m3u8") || cleanUrl.contains("hls") || unwrappedData.optBoolean("hls", true)
                        )
                    )
                }
            }

            try {
                val qualities = unwrappedData.optJSONArray("qualities")
                if (qualities != null) {
                    for (i in 0 until qualities.length()) {
                        val qObj = qualities.optJSONObject(i) ?: continue
                        val qUrl = qObj.optString("url")
                        val qLabel = qObj.optString("quality", "HD")
                        if (qUrl.isNotBlank()) {
                            val formatted = formatVideoUrl(qUrl, playerOrigin)
                            if (!formatted.contains(".mpd", ignoreCase = true) && sources.none { it.url == formatted }) {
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
            } catch (_: Exception) {}

            val subtitles = extractKaaSubtitles(data.opt("subtitles"), playerOrigin)

            if (sources.isNotEmpty()) {
                val refererUrl = if (playerUrl.contains("krussdomi")) "https://krussdomi.com/" else "$KAA_BASE_URL/"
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

    internal fun unwrapAstroValue(raw: Any?): Any? {
        return when (raw) {
            is JSONArray -> {
                val firstFlag = (raw.opt(0) as? Number)?.toInt()
                if (raw.length() == 2 && (firstFlag == 0 || firstFlag == 1)) {
                    unwrapAstroValue(raw.opt(1))
                } else {
                    JSONArray().apply {
                        for (i in 0 until raw.length()) {
                            put(unwrapAstroValue(raw.opt(i)))
                        }
                    }
                }
            }
            is JSONObject -> {
                JSONObject().apply {
                    val keys = raw.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        put(k, unwrapAstroValue(raw.opt(k)))
                    }
                }
            }
            else -> raw
        }
    }

    internal fun extractKaaSubtitles(rawSubs: Any?, baseOrigin: String = KAA_BASE_URL): List<SubtitleTrack> {
        val list = mutableListOf<SubtitleTrack>()
        try {
            val unwrapped = unwrapAstroValue(rawSubs)
            val arr = unwrapped as? JSONArray ?: return list
            for (i in 0 until arr.length()) {
                val sObj = arr.optJSONObject(i) ?: continue
                val src = sObj.optString("src").ifBlank { sObj.optString("file") }.trim()
                val label = sObj.optString("name").ifBlank {
                    sObj.optString("label").ifBlank { sObj.optString("language", "English") }
                }
                if (src.isNotBlank()) {
                    val cleanUrl = formatVideoUrl(src, baseOrigin)
                    if (list.none { it.url == cleanUrl }) {
                        list.add(SubtitleTrack(url = cleanUrl, lang = label))
                    }
                }
            }
        } catch (_: Exception) {}
        return list
    }

    private fun extractUrlList(raw: Any?): List<String> {
        val out = mutableListOf<String>()
        when (raw) {
            is String -> if (raw.startsWith("http") || raw.startsWith("//") || raw.startsWith("/")) out.add(raw)
            is JSONArray -> {
                for (i in 0 until raw.length()) {
                    val item = raw.optString(i)
                    if (item.startsWith("http") || item.startsWith("//") || item.startsWith("/")) {
                        out.add(item)
                    }
                }
            }
        }
        return out
    }

    private fun formatVideoUrl(url: String, baseOrigin: String = KAA_BASE_URL): String {
        val trimmed = url.trim().replace(Regex("^(https?:)//+"), "$1//")
        return when {
            trimmed.startsWith("//") -> "https:${trimmed.replace(Regex("^/+"), "//")}"
            trimmed.startsWith("/") -> "${baseOrigin.trimEnd('/')}$trimmed"
            !trimmed.startsWith("http", ignoreCase = true) -> "https://$trimmed"
            else -> trimmed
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

    internal fun cleanTitle(title: String): String {
        return title
            .replace(Regex("""(?i)\b(tv|season\s*\d+|part\s*\d+|cour\s*\d+|2nd\s*season|3rd\s*season|4th\s*season)\b"""), "")
            .replace(Regex("""\([^)]*\)"""), "")
            .replace(Regex("""\[[^\]]*\]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
