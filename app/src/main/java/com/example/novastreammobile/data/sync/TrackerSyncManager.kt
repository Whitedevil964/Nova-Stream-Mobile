package com.example.novastreammobile.data.sync

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class SyncResultSummary(
    val pulledCount: Int,
    val pushedCount: Int,
    val accountName: String,
    val serviceName: String
)

/**
 * Handles Watchlist & Episode Progress synchronization with AniList (GraphQL)
 * and MyAnimeList (API v2). Supports public AniList username import as well as
 * OAuth / Bearer token two-way sync.
 */
object TrackerSyncManager {
    private const val TAG = "TrackerSyncManager"
    private const val ANILIST_GRAPHQL = "https://graphql.anilist.co"
    private const val MAL_API_BASE = "https://api.myanimelist.net/v2"
    private const val MAL_TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val malToAniListCache = ConcurrentHashMap<Int, Int>()

    fun buildAniListOAuthUrl(clientId: String): String {
        val cleanId = Uri.encode(clientId.trim())
        return "https://anilist.co/api/v2/oauth/authorize?client_id=$cleanId&response_type=token"
    }

    fun generatePkceVerifier(): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        val rng = SecureRandom()
        return buildString(64) {
            repeat(64) { append(chars[rng.nextInt(chars.length)]) }
        }
    }

    fun buildMalOAuthUrl(context: Context, clientId: String): String {
        val verifier = generatePkceVerifier()
        UserPreferences.setMalPkceVerifier(context, verifier)
        val cleanId = Uri.encode(clientId.trim())
        val redirect = Uri.encode("novastream://auth/mal")
        return "https://myanimelist.net/v1/oauth2/authorize?response_type=code&client_id=$cleanId&code_challenge=$verifier&code_challenge_method=plain&redirect_uri=$redirect"
    }

    suspend fun verifyAndSaveAniListToken(context: Context, rawToken: String): Result<String> = withContext(Dispatchers.IO) {
        val token = rawToken.trim().removePrefix("Bearer ").trim()
        if (token.isBlank()) return@withContext Result.failure(Exception("Token cannot be empty"))

        try {
            val payload = JSONObject().put("query", "query { Viewer { id name } }").toString()
            val req = Request.Builder()
                .url(ANILIST_GRAPHQL)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(Exception("AniList rejected token (HTTP ${resp.code})"))
                }
                resp.body?.string() ?: return@withContext Result.failure(Exception("Empty AniList response"))
            }

            val viewerName = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Viewer")
                ?.optString("name")
                ?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(Exception("Could not verify AniList account"))

            UserPreferences.setAniListToken(context, token)
            UserPreferences.setAniListUsername(context, viewerName)
            Result.success(viewerName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exchangeMalAuthCode(context: Context, code: String): Result<String> = withContext(Dispatchers.IO) {
        val clientId = UserPreferences.getMalClientId(context)
        val verifier = UserPreferences.getMalPkceVerifier(context)
        if (clientId.isBlank() || verifier.isBlank()) {
            return@withContext Result.failure(Exception("Missing MAL Client ID or PKCE session"))
        }

        try {
            val form = FormBody.Builder()
                .add("client_id", clientId)
                .add("code", code)
                .add("code_verifier", verifier)
                .add("grant_type", "authorization_code")
                .add("redirect_uri", "novastream://auth/mal")
                .build()
            val req = Request.Builder().url(MAL_TOKEN_URL).post(form).build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(Exception("MAL token error HTTP ${resp.code}"))
                resp.body?.string() ?: return@withContext Result.failure(Exception("Empty MAL token response"))
            }
            val token = JSONObject(body).optString("access_token")
            if (token.isBlank()) return@withContext Result.failure(Exception("No access_token in MAL response"))
            verifyAndSaveMalToken(context, token)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyAndSaveMalToken(context: Context, rawToken: String): Result<String> = withContext(Dispatchers.IO) {
        val token = rawToken.trim().removePrefix("Bearer ").trim()
        if (token.isBlank()) return@withContext Result.failure(Exception("Token cannot be empty"))

        try {
            val req = Request.Builder()
                .url("$MAL_API_BASE/users/@me")
                .get()
                .header("Authorization", "Bearer $token")
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(Exception("MAL rejected token (HTTP ${resp.code})"))
                resp.body?.string() ?: return@withContext Result.failure(Exception("Empty MAL user response"))
            }
            val name = JSONObject(body).optString("name").ifBlank { "MAL User" }
            UserPreferences.setMalToken(context, token)
            UserPreferences.setMalUsername(context, name)
            Result.success(name)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pulls an AniList user's public/authenticated anime list and merges into Room.
     * If an AniList Bearer token is configured, also pushes non-Hindi watchlist updates back.
     */
    suspend fun syncWithAniList(context: Context, userNameOverride: String? = null): Result<SyncResultSummary> =
        withContext(Dispatchers.IO) {
            val token = UserPreferences.getAniListToken(context)
            val userName = (userNameOverride?.trim()?.takeIf { it.isNotBlank() }
                ?: UserPreferences.getAniListUsername(context))

            if (userName.isBlank() && token.isBlank()) {
                return@withContext Result.failure(Exception("Enter an AniList username or connect an access token first"))
            }

            try {
                val effectiveName = if (userName.isNotBlank()) {
                    UserPreferences.setAniListUsername(context, userName)
                    userName
                } else {
                    verifyAndSaveAniListToken(context, token).getOrThrow()
                }

                val pulled = pullAniListCollection(context, effectiveName, token.takeIf { it.isNotBlank() })
                var pushed = 0
                if (token.isNotBlank()) {
                    pushed = pushLibraryToAniList(context, token)
                }
                UserPreferences.setLastSyncTimestamp(context, System.currentTimeMillis())

                Result.success(
                    SyncResultSummary(
                        pulledCount = pulled,
                        pushedCount = pushed,
                        accountName = effectiveName,
                        serviceName = "AniList"
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun pullAniListCollection(
        context: Context,
        userName: String,
        token: String?
    ): Int {
        val query = """
            query(${'$'}userName: String) {
              MediaListCollection(userName: ${'$'}userName, type: ANIME) {
                lists {
                  entries {
                    status
                    progress
                    updatedAt
                    media {
                      id
                      idMal
                      episodes
                      genres
                      title { english romaji }
                      coverImage { large }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val payload = JSONObject().apply {
            put("query", query)
            put("variables", JSONObject().put("userName", userName))
        }.toString()

        val reqBuilder = Request.Builder()
            .url(ANILIST_GRAPHQL)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
        if (!token.isNullOrBlank()) {
            reqBuilder.header("Authorization", "Bearer $token")
        }

        val body = client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) throw Exception("AniList fetch failed (HTTP ${resp.code})")
            resp.body?.string() ?: throw Exception("Empty AniList list response")
        }

        val lists = JSONObject(body)
            .optJSONObject("data")
            ?.optJSONObject("MediaListCollection")
            ?.optJSONArray("lists") ?: JSONArray()

        val db = AppDatabase.getDatabase(context)
        val dao = db.animeDao()
        var imported = 0
        val now = System.currentTimeMillis()

        for (l in 0 until lists.length()) {
            val entries = lists.optJSONObject(l)?.optJSONArray("entries") ?: continue
            for (i in 0 until entries.length()) {
                val entry = entries.optJSONObject(i) ?: continue
                val media = entry.optJSONObject("media") ?: continue
                val alId = media.optInt("id", 0)
                val malId = media.optInt("idMal", 0)
                if (alId > 0 && malId > 0) {
                    malToAniListCache[malId] = alId
                }

                val targetId = when {
                    malId > 0 -> malId.toString()
                    alId > 0 -> "al_$alId"
                    else -> continue
                }
                val titleObj = media.optJSONObject("title")
                val title = titleObj?.optString("english")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: titleObj?.optString("romaji")?.takeIf { it.isNotBlank() && it != "null" }
                    ?: continue
                val poster = media.optJSONObject("coverImage")?.optString("large")
                val totalEps = media.optInt("episodes", 0)
                val progress = entry.optInt("progress", 0)
                val status = when (entry.optString("status")) {
                    "CURRENT", "REPEATING" -> "watching"
                    "COMPLETED" -> "completed"
                    else -> "plan_to_watch"
                }
                val genresArr = media.optJSONArray("genres") ?: JSONArray()
                val genres = (0 until genresArr.length()).mapNotNull { g ->
                    genresArr.optString(g).takeIf { it.isNotBlank() }
                }.joinToString(", ")

                val remoteUpdatedMs = entry.optLong("updatedAt", 0L) * 1000L
                val existing = dao.getAnime(targetId)
                val merged = if (existing == null) {
                    AnimeEntity(
                        id = targetId,
                        title = title,
                        provider = "anilist",
                        poster = poster,
                        status = status,
                        totalEpisodes = totalEps,
                        watchedEpisodes = progress,
                        genres = genres,
                        addedAt = now,
                        updatedAt = maxOf(now, remoteUpdatedMs)
                    )
                } else {
                    existing.copy(
                        watchedEpisodes = maxOf(existing.watchedEpisodes, progress),
                        totalEpisodes = maxOf(existing.totalEpisodes, totalEps),
                        status = if (remoteUpdatedMs > existing.updatedAt) status else existing.status,
                        poster = existing.poster ?: poster,
                        genres = existing.genres?.takeIf { it.isNotBlank() } ?: genres,
                        updatedAt = maxOf(existing.updatedAt, remoteUpdatedMs)
                    )
                }
                dao.insertAnime(merged)
                imported++
            }
        }
        return imported
    }

    private suspend fun pushLibraryToAniList(context: Context, token: String): Int {
        val db = AppDatabase.getDatabase(context)
        val localList = db.animeDao().getAllAnime().first()
            .filterNot { it.id.startsWith("hindi_") }
            .take(50)

        var pushed = 0
        for (anime in localList) {
            if (pushSingleAnimeToAniList(token, anime.id, anime.status, anime.watchedEpisodes)) {
                pushed++
            }
        }
        return pushed
    }

    fun pushProgressFireAndForget(context: Context, animeId: String, watchedEpisode: Int, totalEpisodes: Int) {
        if (animeId.startsWith("hindi_")) return
        val token = UserPreferences.getAniListToken(context)
        if (token.isNotBlank() && UserPreferences.getAutoSyncAniList(context)) {
            val status = if (totalEpisodes in 1..watchedEpisode) "completed" else "watching"
            pushSingleAnimeToAniList(token, animeId, status, watchedEpisode)
        }
        val malToken = UserPreferences.getMalToken(context)
        val malId = animeId.toIntOrNull()
        if (malToken.isNotBlank() && malId != null) {
            val malStatus = if (totalEpisodes in 1..watchedEpisode) "completed" else "watching"
            pushSingleAnimeToMal(malToken, malId, malStatus, watchedEpisode)
        }
    }

    private fun pushSingleAnimeToAniList(
        token: String,
        animeId: String,
        status: String,
        progress: Int
    ): Boolean {
        val mediaId = resolveAniListMediaId(animeId) ?: return false
        val alStatus = when (status.lowercase()) {
            "watching" -> "CURRENT"
            "completed" -> "COMPLETED"
            else -> "PLANNING"
        }

        val mutation = """
            mutation(${'$'}mediaId: Int, ${'$'}status: MediaListStatus, ${'$'}progress: Int) {
              SaveMediaListEntry(mediaId: ${'$'}mediaId, status: ${'$'}status, progress: ${'$'}progress) {
                id
                progress
              }
            }
        """.trimIndent()

        val payload = JSONObject().apply {
            put("query", mutation)
            put(
                "variables",
                JSONObject().apply {
                    put("mediaId", mediaId)
                    put("status", alStatus)
                    put("progress", progress.coerceAtLeast(0))
                }
            )
        }.toString()

        return try {
            val req = Request.Builder()
                .url(ANILIST_GRAPHQL)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (e: Exception) {
            Log.d(TAG, "Failed pushing AniList progress for $animeId: ${e.message}")
            false
        }
    }

    private fun resolveAniListMediaId(animeId: String): Int? {
        if (animeId.startsWith("al_")) return animeId.removePrefix("al_").toIntOrNull()
        val malId = animeId.toIntOrNull() ?: return null
        malToAniListCache[malId]?.let { return it }

        val query = """
            query(${'$'}malId: Int) {
              Media(idMal: ${'$'}malId, type: ANIME) { id }
            }
        """.trimIndent()

        val payload = JSONObject().apply {
            put("query", query)
            put("variables", JSONObject().put("malId", malId))
        }.toString()

        return try {
            val req = Request.Builder()
                .url(ANILIST_GRAPHQL)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            } ?: return null

            val alId = JSONObject(body)
                .optJSONObject("data")
                ?.optJSONObject("Media")
                ?.optInt("id", 0) ?: 0
            if (alId > 0) {
                malToAniListCache[malId] = alId
                alId
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Two-way MyAnimeList sync using authenticated MAL API v2 Bearer token.
     */
    suspend fun syncWithMal(context: Context): Result<SyncResultSummary> = withContext(Dispatchers.IO) {
        val token = UserPreferences.getMalToken(context)
        if (token.isBlank()) {
            return@withContext Result.failure(Exception("Connect your MyAnimeList token or OAuth first"))
        }

        try {
            val userName = UserPreferences.getMalUsername(context).ifBlank {
                verifyAndSaveMalToken(context, token).getOrThrow()
            }

            val req = Request.Builder()
                .url("$MAL_API_BASE/users/@me/animelist?fields=list_status,num_episodes&limit=200")
                .get()
                .header("Authorization", "Bearer $token")
                .build()

            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext Result.failure(Exception("MAL sync failed (HTTP ${resp.code})"))
                resp.body?.string() ?: return@withContext Result.failure(Exception("Empty MAL list response"))
            }

            val dataArr = JSONObject(body).optJSONArray("data") ?: JSONArray()
            val db = AppDatabase.getDatabase(context)
            val dao = db.animeDao()
            val now = System.currentTimeMillis()
            var pulled = 0

            for (i in 0 until dataArr.length()) {
                val row = dataArr.optJSONObject(i) ?: continue
                val node = row.optJSONObject("node") ?: continue
                val listStatus = row.optJSONObject("list_status")
                val malId = node.optInt("id", 0)
                if (malId <= 0) continue
                val idStr = malId.toString()
                val title = node.optString("title").takeIf { it.isNotBlank() } ?: continue
                val poster = node.optJSONObject("main_picture")?.optString("large")
                    ?: node.optJSONObject("main_picture")?.optString("medium")
                val totalEps = node.optInt("num_episodes", 0)
                val watched = listStatus?.optInt("num_episodes_watched", 0) ?: 0
                val status = when (listStatus?.optString("status")) {
                    "watching" -> "watching"
                    "completed" -> "completed"
                    else -> "plan_to_watch"
                }

                val existing = dao.getAnime(idStr)
                val merged = if (existing == null) {
                    AnimeEntity(
                        id = idStr,
                        title = title,
                        provider = "mal",
                        poster = poster,
                        status = status,
                        totalEpisodes = totalEps,
                        watchedEpisodes = watched,
                        genres = null,
                        addedAt = now,
                        updatedAt = now
                    )
                } else {
                    existing.copy(
                        watchedEpisodes = maxOf(existing.watchedEpisodes, watched),
                        totalEpisodes = maxOf(existing.totalEpisodes, totalEps),
                        poster = existing.poster ?: poster,
                        updatedAt = now
                    )
                }
                dao.insertAnime(merged)
                pulled++
            }

            var pushed = 0
            val localList = dao.getAllAnime().first().filterNot { it.id.startsWith("hindi_") }.take(50)
            for (anime in localList) {
                val malId = anime.id.toIntOrNull() ?: continue
                if (pushSingleAnimeToMal(token, malId, anime.status, anime.watchedEpisodes)) {
                    pushed++
                }
            }

            UserPreferences.setLastSyncTimestamp(context, System.currentTimeMillis())
            Result.success(
                SyncResultSummary(
                    pulledCount = pulled,
                    pushedCount = pushed,
                    accountName = userName,
                    serviceName = "MyAnimeList"
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun pushSingleAnimeToMal(
        token: String,
        malId: Int,
        status: String,
        watchedEpisodes: Int
    ): Boolean {
        val malStatus = when (status.lowercase()) {
            "watching" -> "watching"
            "completed" -> "completed"
            else -> "plan_to_watch"
        }
        return try {
            val form = FormBody.Builder()
                .add("status", malStatus)
                .add("num_watched_episodes", watchedEpisodes.coerceAtLeast(0).toString())
                .build()
            val req = Request.Builder()
                .url("$MAL_API_BASE/anime/$malId/my_list_status")
                .patch(form)
                .header("Authorization", "Bearer $token")
                .build()
            client.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }
}
