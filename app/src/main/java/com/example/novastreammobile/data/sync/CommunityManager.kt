package com.example.novastreammobile.data.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CommunityMessage(
    val id: String,
    val senderId: String,
    val alias: String,
    val platform: String,
    val text: String,
    val createdAt: Long
)

object CommunityManager {
    private const val API_URL = "https://novastreamwebsite.syedzaid9944.workers.dev/api/community/messages"
    private const val PREFS_NAME = "novastream_community_prefs"
    private const val KEY_SENDER_ID = "sender_id"
    private const val KEY_ALIAS = "alias"

    private val PREFIXES = listOf(
        "Kitsune", "Ronin", "Shinobi", "Tengu", "Valkyrie", "Phantom", "Akatsuki",
        "Senpai", "Oni", "Samurai", "Kuro", "Shiro", "Aoi", "Sakura", "Nova",
        "Ryuu", "Hayate", "Zephyr", "Kage", "Hikari", "Tsuki", "Sora"
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSenderId(context: Context): String {
        val p = prefs(context)
        val existing = p.getString(KEY_SENDER_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "and_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        p.edit().putString(KEY_SENDER_ID, created).apply()
        return created
    }

    private fun randomAlias(): String =
        "${PREFIXES.random()}-${(1000..9999).random()}"

    fun getOrCreateAlias(context: Context): String {
        val p = prefs(context)
        val existing = p.getString(KEY_ALIAS, null)
        if (!existing.isNullOrBlank()) return existing
        val created = randomAlias()
        p.edit().putString(KEY_ALIAS, created).apply()
        return created
    }

    fun rerollAlias(context: Context): String {
        val next = randomAlias()
        prefs(context).edit().putString(KEY_ALIAS, next).apply()
        return next
    }

    private fun parseMessages(json: JSONObject): List<CommunityMessage> {
        val arr = json.optJSONArray("messages") ?: return emptyList()
        return List(arr.length()) { i ->
            val o = arr.optJSONObject(i) ?: return@List null
            CommunityMessage(
                id = o.optString("id"),
                senderId = o.optString("senderId"),
                alias = o.optString("alias", "Anon"),
                platform = o.optString("platform", "pc"),
                text = o.optString("text"),
                createdAt = o.optLong("createdAt", 0L)
            )
        }.filterNotNull()
    }

    suspend fun fetchMessages(channel: String = "general"): Result<List<CommunityMessage>> =
        withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("$API_URL?channel=$channel")
                    .header("User-Agent", "NovaStream-Android/2.6.7.1")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(Exception("HTTP ${resp.code}"))
                    }
                    val raw = resp.body?.string() ?: "{}"
                    Result.success(parseMessages(JSONObject(raw)))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    suspend fun sendMessage(
        context: Context,
        channel: String,
        text: String
    ): Result<List<CommunityMessage>> = withContext(Dispatchers.IO) {
        val trimmed = text.trim().take(400)
        if (trimmed.isEmpty()) {
            return@withContext Result.failure(Exception("Message cannot be empty"))
        }
        try {
            val payload = JSONObject().apply {
                put("channel", channel)
                put("senderId", getSenderId(context))
                put("alias", getOrCreateAlias(context))
                put("platform", "android")
                put("text", trimmed)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url(API_URL)
                .header("User-Agent", "NovaStream-Android/2.6.7.1")
                .post(body)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string() ?: "{}"
                val obj = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
                if (!resp.isSuccessful) {
                    val err = obj.optString("error").ifBlank { "Failed (${resp.code})" }
                    return@withContext Result.failure(Exception(err))
                }
                Result.success(parseMessages(obj))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
