package com.example.novastreammobile.data.scraper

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

data class SkipTimes(
    val opStartMs: Long? = null,
    val opEndMs: Long? = null,
    val edStartMs: Long? = null,
    val edEndMs: Long? = null
)

/**
 * Queries the community AniSkip API v2 for episode OP/ED skip intervals.
 */
object AniSkipClient {
    private const val TAG = "AniSkipClient"

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val malIdCache = ConcurrentHashMap<String, Int>()
    private val skipCache = ConcurrentHashMap<String, SkipTimes>()

    suspend fun getSkipTimes(
        animeId: String,
        title: String,
        episodeNumber: Int
    ): SkipTimes? = withContext(Dispatchers.IO) {
        if (episodeNumber <= 0) return@withContext null
        val cacheKey = "$animeId:$episodeNumber"
        skipCache[cacheKey]?.let { return@withContext it }

        val malId = resolveMalId(animeId, title) ?: return@withContext null
        val url = "https://api.aniskip.com/v2/skip-times/$malId/$episodeNumber?types=op&types=ed&episodeLength=0"

        try {
            val req = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return@withContext null

            val root = JSONObject(body)
            if (!root.optBoolean("found", false)) return@withContext null

            val results = root.optJSONArray("results") ?: return@withContext null
            var opStart: Long? = null
            var opEnd: Long? = null
            var edStart: Long? = null
            var edEnd: Long? = null

            for (i in 0 until results.length()) {
                val obj = results.optJSONObject(i) ?: continue
                val skipType = obj.optString("skipType")
                val interval = obj.optJSONObject("interval") ?: continue
                val startSec = interval.optDouble("startTime", -1.0)
                val endSec = interval.optDouble("endTime", -1.0)
                if (startSec >= 0.0 && endSec > startSec) {
                    val startMs = (startSec * 1000.0).toLong()
                    val endMs = (endSec * 1000.0).toLong()
                    when (skipType) {
                        "op" -> {
                            opStart = startMs
                            opEnd = endMs
                        }
                        "ed" -> {
                            edStart = startMs
                            edEnd = endMs
                        }
                    }
                }
            }

            if (opStart != null || edStart != null) {
                val times = SkipTimes(opStart, opEnd, edStart, edEnd)
                skipCache[cacheKey] = times
                Log.d(TAG, "AniSkip hits for MAL $malId ep $episodeNumber: op=${opStart}..${opEnd}, ed=${edStart}..${edEnd}")
                times
            } else {
                null
            }
        } catch (e: Exception) {
            Log.d(TAG, "AniSkip unavailable for $animeId ep $episodeNumber: ${e.message}")
            null
        }
    }

    private fun resolveMalId(animeId: String, title: String): Int? {
        animeId.toIntOrNull()?.let { return it }
        malIdCache[animeId]?.let { return it }

        val alId = if (animeId.startsWith("al_")) animeId.removePrefix("al_").toIntOrNull() else null
        val gql = if (alId != null) {
            """{"query":"query(${'$'}id:Int){Media(id:${'$'}id,type:ANIME){idMal}}","variables":{"id":$alId}}"""
        } else {
            val cleanTitle = title.replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ").trim()
            if (cleanTitle.isBlank()) return null
            val escaped = JSONObject.quote(cleanTitle)
            """{"query":"query{Media(search:$escaped,type:ANIME){idMal}}"}"""
        }

        return try {
            val req = Request.Builder()
                .url("https://graphql.anilist.co")
                .post(gql.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null

            val idMal = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Media")
                ?.optInt("idMal", 0) ?: 0
            if (idMal > 0) {
                malIdCache[animeId] = idMal
                idMal
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }
}
