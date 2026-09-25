package com.example.novastreammobile.data.api

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object EpisodeCountResolver {
    private const val TAG = "EpisodeCountResolver"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    /**
     * Resolves the accurate total or currently aired episode count for an anime.
     * Uses AniList GraphQL as the authoritative multi-source (supporting 1000+ episode long-running anime),
     * followed by KickAssAnime (kaa.lt) scraper catalog, and falls back to Jikan or 12.
     */
    suspend fun resolve(malId: Int?, title: String, fallbackEpisodes: Int? = null): Int = withContext(Dispatchers.IO) {
        // 1. If Jikan/MAL already has a high definitive episode count (e.g. > 24), use it
        if (fallbackEpisodes != null && fallbackEpisodes > 24) {
            Log.d(TAG, "Using high fallback count from Jikan: $fallbackEpisodes for '$title'")
            return@withContext fallbackEpisodes
        }

        // 2. Query AniList GraphQL (authoritative for both finished anime and currently releasing 1000+ episode giants like One Piece)
        val cleanTitle = cleanSearchTitle(title)
        val anilistCount = (if (malId != null && malId > 0) queryAniList("idMal", malId) else null)
            ?: (if (malId != null && malId > 0) queryAniList("id", malId) else null)
            ?: (if (cleanTitle.isNotBlank()) queryAniList("search", cleanTitle) else null)

        if (anilistCount != null && anilistCount > 0) {
            Log.d(TAG, "AniList resolved episode count: $anilistCount for '$title' (malId: $malId)")
            return@withContext anilistCount
        }

        // 3. Fallback to stream scraper catalog (kaa.lt)
        try {
            val cleanTitle = cleanSearchTitle(title)
            val searchJson = JSONObject().apply {
                put("query", cleanTitle)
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
                            val slug = results.getJSONObject(0).optString("slug")
                            if (slug.isNotBlank()) {
                                val epReq = Request.Builder()
                                    .url("https://kaa.lt/api/show/$slug/episodes?page=1&lang=ja-JP")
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
                                                    val lastEp = epsArray.optInt(epsArray.length() - 1, -1)
                                                    if (lastEp > 0) {
                                                        Log.d(TAG, "kaa.lt resolved latest episode: $lastEp for '$title'")
                                                        return@withContext lastEp
                                                    }
                                                }
                                                val toVal = lastPage.optInt("to", -1)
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

    private fun queryAniList(varName: String, varValue: Any?): Int? {
        if (varValue == null) return null
        val isInt = varValue is Int || (varValue is String && varValue.toIntOrNull() != null)
        val typeStr = if (isInt) "Int" else "String"
        val argValue = if (isInt && varValue is String) varValue.toInt() else varValue

        val query = """
            query (${'$'}$varName: $typeStr) {
              Media ($varName: ${'$'}$varName, type: ANIME) {
                id
                idMal
                episodes
                status
                nextAiringEpisode {
                  episode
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
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (!body.isNullOrBlank()) {
                        val json = JSONObject(body)
                        val media = json.optJSONObject("data")?.optJSONObject("Media")
                        if (media != null) {
                            val totalEps = media.optInt("episodes", -1)
                            if (totalEps > 0) return totalEps
                            val nextAiring = media.optJSONObject("nextAiringEpisode")
                            if (nextAiring != null) {
                                val nextEp = nextAiring.optInt("episode", -1)
                                if (nextEp > 1) return nextEp - 1
                            }
                        }
                    }
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "AniList query error for $varName=$varValue: ${e.message}")
            null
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

