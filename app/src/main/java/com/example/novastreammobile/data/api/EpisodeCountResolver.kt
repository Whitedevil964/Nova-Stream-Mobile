package com.example.novastreammobile.data.api

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class AniListIds(
    val anilistId: Int?,
    val malId: Int?,
    val episodeCount: Int?
)

object EpisodeCountResolver {
    private const val TAG = "EpisodeCountResolver"

    private val knownEpisodeCounts = ConcurrentHashMap<String, Int>()

    fun cacheKnownCount(animeId: String, episodes: Int?) {
        if (animeId.isNotBlank() && episodes != null && episodes > 0) {
            knownEpisodeCounts[animeId] = episodes
        }
    }

    fun getCachedCount(animeId: String): Int? = knownEpisodeCounts[animeId]

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Resolves the accurate total or currently aired episode count for an anime.
     * Uses AniList GraphQL as the authoritative multi-source (supporting 1000+ episode long-running anime),
     * followed by KickAssAnime (kaa.lt) TV catalog, and falls back to Jikan or 12.
     */
    suspend fun resolve(malId: Int?, title: String, fallbackEpisodes: Int? = null): Int = withContext(Dispatchers.IO) {
        // 1. If Jikan/MAL already has a high definitive episode count (e.g. > 24), use it
        if (fallbackEpisodes != null && fallbackEpisodes > 24) {
            Log.d(TAG, "Using high fallback count from Jikan: $fallbackEpisodes for '$title'")
            return@withContext fallbackEpisodes
        }

        // 2. Query AniList GraphQL (authoritative for both finished anime and currently releasing 1000+ episode giants like One Piece)
        val cleanTitle = cleanSearchTitle(title)
        val anilistCount = (if (malId != null && malId > 0) queryAniList("idMal", malId, title) else null)
            ?: (if (malId != null && malId > 0) queryAniList("id", malId, title) else null)
            ?: (if (cleanTitle.isNotBlank()) queryAniList("search", cleanTitle, title) else null)

        if (anilistCount != null && anilistCount > 0) {
            Log.d(TAG, "AniList resolved episode count: $anilistCount for '$title' (malId: $malId)")
            return@withContext anilistCount
        }

        // 3. Fallback to stream scraper catalog (kaa.lt) - strictly preferring TV series slugs
        try {
            val searchJson = JSONObject().apply {
                put("query", cleanTitle.ifBlank { title })
                put("page", 1)
            }.toString()

            val searchReq = Request.Builder()
                .url("https://kaa.lt/api/fsearch")
                .post(searchJson.toRequestBody("application/json".toMediaType()))
                .header("Content-Type", "application/json")
                .header("User-Agent", "Mozilla/5.0")
                .header("Referer", "https://kaa.lt/anime")
                .build()

            httpClient.newCall(searchReq).execute().use { sResp ->
                if (sResp.isSuccessful) {
                    val sBody = sResp.body?.string()
                    if (!sBody.isNullOrBlank()) {
                        val sJson = JSONObject(sBody)
                        val results = sJson.optJSONArray("result")
                        if (results != null && results.length() > 0) {
                            // Prefer TV series over movies/specials/PVs
                            var chosenSlug = ""
                            for (i in 0 until results.length()) {
                                val item = results.getJSONObject(i)
                                val itemSlug = item.optString("slug")
                                val itemType = item.optString("type").lowercase()
                                val lowerSlug = itemSlug.lowercase()
                                val isPromo = lowerSlug.contains("-pv") || lowerSlug.contains("trailer")
                                if (!isPromo && itemType == "tv") {
                                    chosenSlug = itemSlug
                                    break
                                }
                            }
                            if (chosenSlug.isBlank()) {
                                chosenSlug = results.getJSONObject(0).optString("slug")
                            }

                            if (chosenSlug.isNotBlank()) {
                                val epReq = Request.Builder()
                                    .url("https://kaa.lt/api/show/$chosenSlug/episodes?page=1&lang=ja-JP")
                                    .header("User-Agent", "Mozilla/5.0")
                                    .build()

                                httpClient.newCall(epReq).execute().use { epResp ->
                                    if (epResp.isSuccessful) {
                                        val epBody = epResp.body?.string()
                                        if (!epBody.isNullOrBlank()) {
                                            val epJson = JSONObject(epBody)
                                            val pages = epJson.optJSONArray("pages")
                                            if (pages != null && pages.length() > 0) {
                                                val lastPage = pages.getJSONObject(pages.length() - 1)
                                                val epsArray = lastPage.optJSONArray("eps")
                                                if (epsArray != null && epsArray.length() > 0) {
                                                    val lastEp = epsArray.optDouble(epsArray.length() - 1, -1.0).toInt()
                                                    if (lastEp > 0) {
                                                        Log.d(TAG, "kaa.lt resolved latest episode: $lastEp for '$title'")
                                                        return@withContext lastEp
                                                    }
                                                }
                                                val toVal = lastPage.optString("to").toIntOrNull() ?: lastPage.optInt("to", -1)
                                                if (toVal > 0) {
                                                    Log.d(TAG, "kaa.lt resolved 'to' episode: $toVal for '$title'")
                                                    return@withContext toVal
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "kaa.lt resolution error for '$title': ${e.message}")
        }

        // 4. Return initial fallback or default to 12
        val finalCount = fallbackEpisodes?.takeIf { it > 0 } ?: 12
        Log.d(TAG, "Falling back to default episode count: $finalCount for '$title'")
        return@withContext finalCount
    }

    /**
     * Fetches full JikanAnime-compatible metadata from AniList GraphQL when Jikan fails or times out.
     */
    suspend fun fetchAniListAnimeDetails(id: Int?, title: String): JikanAnime? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanSearchTitle(title)
        val media = (if (id != null && id > 0) queryAniListMediaObject("idMal", id, title) else null)
            ?: (if (id != null && id > 0) queryAniListMediaObject("id", id, title) else null)
            ?: (if (cleanTitle.isNotBlank()) queryAniListMediaObject("search", cleanTitle, title) else null)
            ?: return@withContext null

        val malId = media.optInt("idMal", -1).takeIf { it > 0 } ?: id ?: 0
        val titleObj = media.optJSONObject("title")
        val english = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
        val romaji = titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
            ?: titleObj?.optString("userPreferred")?.takeIf { it.isNotBlank() && it != "null" }
            ?: title
        val coverObj = media.optJSONObject("coverImage")
        val largeImg = coverObj?.optString("extraLarge")?.takeIf { it.isNotBlank() && it != "null" }
            ?: coverObj?.optString("large")?.takeIf { it.isNotBlank() && it != "null" }
        val synopsisRaw = media.optString("description", "")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }
        val avgScore = media.optDouble("averageScore", 0.0).takeIf { it > 0.0 }?.let { it / 10.0 }
        val nextAiringObj = media.optJSONObject("nextAiringEpisode")
        val nextAiringEp = nextAiringObj?.optInt("episode", -1)?.takeIf { it > 0 }
        val nextAiringAtSec = nextAiringObj?.optLong("airingAt", -1L)?.takeIf { it > 0L }
        val totalEps = media.optInt("episodes", -1).takeIf { it > 0 }
            ?: nextAiringEp?.takeIf { it > 1 }?.let { it - 1 }
        val status = media.optString("status", "").takeIf { it.isNotBlank() && it != "null" }
        val genresArr = media.optJSONArray("genres")
        val genres = mutableListOf<JikanGenre>()
        if (genresArr != null) {
            for (i in 0 until genresArr.length()) {
                val name = genresArr.optString(i)
                if (name.isNotBlank()) genres.add(JikanGenre(i, name))
            }
        }

        JikanAnime(
            mal_id = malId,
            title = romaji,
            title_english = english,
            images = if (largeImg != null) JikanImages(jpg = JikanImageUrls(image_url = largeImg, large_image_url = largeImg)) else null,
            synopsis = synopsisRaw,
            score = avgScore,
            episodes = totalEps,
            status = status,
            genres = genres,
            nextAiringEpisode = nextAiringEp,
            nextAiringAtSec = nextAiringAtSec
        )
    }

    /**
     * Resolves verified AniList ID and MAL ID pair for an anime by ID and title.
     */
    suspend fun resolveIds(idHint: Int?, title: String, alternativeTitle: String? = null): AniListIds = withContext(Dispatchers.IO) {
        val cleanTitle = cleanSearchTitle(title)
        val cleanAlt = alternativeTitle?.let { cleanSearchTitle(it) }?.takeIf { it.isNotBlank() }

        val media = (if (idHint != null && idHint > 0) queryAniListMediaObject("idMal", idHint, title, alternativeTitle) else null)
            ?: (if (idHint != null && idHint > 0) queryAniListMediaObject("id", idHint, title, alternativeTitle) else null)
            ?: (if (cleanTitle.isNotBlank()) queryAniListMediaObject("search", cleanTitle, title, alternativeTitle) else null)
            ?: (if (cleanAlt != null) queryAniListMediaObject("search", cleanAlt, title, alternativeTitle) else null)

        if (media != null) {
            val alId = media.optInt("id", -1).takeIf { it > 0 }
            val malId = media.optInt("idMal", -1).takeIf { it > 0 }
            val epCount = media.optInt("episodes", -1).takeIf { it > 0 }
                ?: media.optJSONObject("nextAiringEpisode")?.optInt("episode", -1)?.takeIf { it > 1 }?.let { it - 1 }
            return@withContext AniListIds(anilistId = alId, malId = malId, episodeCount = epCount)
        }
        AniListIds(anilistId = idHint, malId = idHint, episodeCount = null)
    }

    private fun queryAniList(varName: String, varValue: Any?, expectedTitle: String): Int? {
        val media = queryAniListMediaObject(varName, varValue, expectedTitle) ?: return null
        val totalEps = media.optInt("episodes", -1)
        if (totalEps > 0) return totalEps
        val nextAiring = media.optJSONObject("nextAiringEpisode")
        if (nextAiring != null) {
            val nextEp = nextAiring.optInt("episode", -1)
            if (nextEp > 1) return nextEp - 1
        }
        return null
    }

    private fun queryAniListMediaObject(
        varName: String,
        varValue: Any?,
        expectedTitle: String,
        altExpectedTitle: String? = null
    ): JSONObject? {
        if (varValue == null) return null
        val isInt = varValue is Int || (varValue is String && varValue.toIntOrNull() != null)
        val typeStr = if (isInt) "Int" else "String"
        val argValue = if (isInt && varValue is String) varValue.toInt() else varValue

        val query = """
            query (${'$'}$varName: $typeStr) {
              Media ($varName: ${'$'}$varName, type: ANIME) {
                id
                idMal
                title { english romaji userPreferred native }
                description(asHtml: false)
                coverImage { large extraLarge }
                averageScore
                episodes
                status
                genres
                nextAiringEpisode {
                  episode
                  airingAt
                }
              }
            }
        """.trimIndent()

        val variables = JSONObject().apply {
            put(varName, argValue)
        }

        val requestBody = JSONObject().apply {
            put("query", query)
            put("variables", variables)
        }.toString()

        val request = Request.Builder()
            .url("https://graphql.anilist.co")
            .post(requestBody.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .header("User-Agent", "NovaStreamMobile/1.0")
            .build()

        return try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body?.string() ?: return null
                val json = JSONObject(body)
                val media = json.optJSONObject("data")?.optJSONObject("Media") ?: return null
                // If querying by numeric ID, verify the returned title resembles expectedTitle to guard against MAL<->AniList ID collisions
                if (isInt && expectedTitle.isNotBlank() && !expectedTitle.equals("Anime Details", ignoreCase = true)) {
                    val tObj = media.optJSONObject("title")
                    val candidateTitles = listOfNotNull(
                        tObj?.optString("english"),
                        tObj?.optString("romaji"),
                        tObj?.optString("userPreferred")
                    ).filter { it.isNotBlank() && it != "null" }
                    if (candidateTitles.isNotEmpty() && !titlesMatch(expectedTitle, altExpectedTitle, candidateTitles)) {
                        Log.d(TAG, "ID collision check rejected $varName=$varValue (${candidateTitles.first()}) for '$expectedTitle'")
                        return null
                    }
                }
                media
            }
        } catch (e: Exception) {
            Log.w(TAG, "AniList query error for $varName=$varValue: ${e.message}")
            null
        }
    }

    internal fun titlesMatch(expected: String, altExpected: String?, candidates: List<String>): Boolean {
        val stopWords = setOf("the", "of", "and", "a", "an", "in", "on", "to", "for", "tv", "season", "part")
        fun tokens(s: String): Set<String> = s.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 && it !in stopWords }
            .toSet()

        val expTokens = tokens(expected) + (altExpected?.let { tokens(it) } ?: emptySet())
        if (expTokens.isEmpty()) return true
        return candidates.any { cand ->
            val candTokens = tokens(cand)
            if (candTokens.isEmpty()) return@any false
            val overlap = expTokens.intersect(candTokens)
            overlap.isNotEmpty()
        }
    }

    private fun cleanSearchTitle(title: String): String {
        return title
            .replace(Regex("""(?i)\s*(season|\bpart\b|\bcour\b)\s*\d+.*"""), "")
            .replace(Regex("""(?i)\s*-\s*Starting Life in Another World.*"""), "")
            .replace(Regex("""[^\w\s]"""), " ")
            .trim()
    }
}
