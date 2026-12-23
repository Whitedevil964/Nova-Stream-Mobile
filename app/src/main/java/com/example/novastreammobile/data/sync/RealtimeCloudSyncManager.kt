package com.example.novastreammobile.data.sync

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class CloudRealtimeStatus(
    val active: Boolean = false,
    val lastSyncAt: Long = 0L,
    val lastDevice: String? = null,
    val permissionDenied: Boolean = false,
    val error: String? = null
)

data class HandoffRequest(
    val id: String = "",
    val fromPlatform: String = "pc",
    val fromDevice: String = "",
    val targetPlatform: String = "mobile",
    val animeId: String = "",
    val animeTitle: String = "",
    val poster: String = "",
    val episodeNumber: Int = 1,
    val videoId: String = "",
    val position: Int = 0,
    val audioMode: String = "sub",
    val isHindi: Boolean = false,
    val createdAt: Long = 0L
)

/**
 * Netflix-style automatic cross-device cloud sync over Firebase Realtime Database (/users/$uid/sync_v2).
 * Keeps Continue Watching progress, Watchlist, and Hindi metadata continuously synchronized
 * across Android Mobile, NovaStream PC, and NovaStream Web without manual backups.
 */
object RealtimeCloudSyncManager {
    private const val TAG = "RealtimeCloudSync"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _status = MutableStateFlow(CloudRealtimeStatus())
    val status: StateFlow<CloudRealtimeStatus> = _status.asStateFlow()

    private val _pendingHandoff = MutableStateFlow<HandoffRequest?>(null)
    val pendingHandoff: StateFlow<HandoffRequest?> = _pendingHandoff.asStateFlow()

    @Volatile
    private var dismissedHandoffId: String = ""

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var listeningUid: String? = null

    @Volatile
    private var listener: ValueEventListener? = null

    @Volatile
    private var initialPushDoneForUid: String? = null

    private val lastHistoryPushAt = ConcurrentHashMap<String, Long>()

    private fun deviceLabel(): String =
        ("${Build.MANUFACTURER} ${Build.MODEL}").trim().ifBlank { "NovaStream-Android" }.take(48)

    fun rtdbKey(rawId: String): String {
        val bytes = rawId.toByteArray(Charsets.UTF_8)
        val table = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        val out = StringBuilder(((bytes.size + 2) / 3) * 4 + 2).append("k_")
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val has1 = i + 1 < bytes.size
            val has2 = i + 2 < bytes.size
            val b1 = if (has1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (has2) bytes[i + 2].toInt() and 0xFF else 0
            out.append(table[b0 ushr 2])
            out.append(table[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            if (has1) out.append(table[((b1 and 0x0F) shl 2) or (b2 ushr 6)])
            if (has2) out.append(table[b2 and 0x3F])
            i += 3
        }
        return out.toString()
    }

    fun init(context: Context) {
        appContext = context.applicationContext
        startListening(appContext!!)
    }

    fun startListening(context: Context) {
        appContext = context.applicationContext
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: run {
            stopListening()
            return
        }

        if (listeningUid == uid && listener != null) return
        stopListening()

        try {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2")
            val valListener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    scope.launch {
                        applyRemoteSnapshot(appContext!!, uid, snapshot)
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    val denied = error.code == DatabaseError.PERMISSION_DENIED
                    Log.w(TAG, "RTDB listener cancelled (${error.code}): ${error.message}")
                    _status.value = CloudRealtimeStatus(
                        active = false,
                        permissionDenied = denied,
                        error = error.message
                    )
                }
            }
            listeningUid = uid
            listener = valListener
            ref.addValueEventListener(valListener)
            _status.value = CloudRealtimeStatus(active = true)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to start RTDB listener: ${e.message}")
        }
    }

    fun stopListening() {
        val prevUid = listeningUid
        val prevListener = listener
        listeningUid = null
        listener = null
        initialPushDoneForUid = null
        _status.value = CloudRealtimeStatus(active = false)
        if (prevUid != null && prevListener != null) {
            try {
                FirebaseDatabase.getInstance().getReference("users/$prevUid/sync_v2")
                    .removeEventListener(prevListener)
            } catch (_: Exception) {}
        }
    }

    private suspend fun applyRemoteSnapshot(context: Context, uid: String, snapshot: DataSnapshot) {
        try {
            val hoSnap = snapshot.child("handoff")
            if (hoSnap.exists()) {
                val target = hoSnap.child("targetPlatform").getValue(String::class.java) ?: ""
                val id = hoSnap.child("id").getValue(String::class.java) ?: ""
                val createdAt = hoSnap.child("createdAt").getValue(Long::class.java) ?: 0L
                val fresh = (System.currentTimeMillis() - createdAt) < 900_000L
                if (target == "mobile" && fresh && id.isNotBlank() && id != dismissedHandoffId) {
                    _pendingHandoff.value = HandoffRequest(
                        id = id,
                        fromPlatform = hoSnap.child("fromPlatform").getValue(String::class.java) ?: "pc",
                        fromDevice = hoSnap.child("fromDevice").getValue(String::class.java) ?: "NovaStream PC",
                        targetPlatform = target,
                        animeId = hoSnap.child("animeId").getValue(String::class.java) ?: "",
                        animeTitle = hoSnap.child("animeTitle").getValue(String::class.java) ?: "",
                        poster = hoSnap.child("poster").getValue(String::class.java) ?: "",
                        episodeNumber = (hoSnap.child("episodeNumber").getValue(Long::class.java) ?: 1L).toInt(),
                        videoId = hoSnap.child("videoId").getValue(String::class.java) ?: "",
                        position = (hoSnap.child("position").getValue(Long::class.java) ?: 0L).toInt(),
                        audioMode = hoSnap.child("audioMode").getValue(String::class.java) ?: "sub",
                        isHindi = hoSnap.child("isHindi").getValue(Boolean::class.java) == true,
                        createdAt = createdAt
                    )
                } else if (target == "mobile") {
                    _pendingHandoff.value = null
                }
            } else {
                _pendingHandoff.value = null
            }
        } catch (_: Exception) {}

        try {
            val db = AppDatabase.getDatabase(context)
            val animeDao = db.animeDao()
            val histDao = db.watchHistoryDao()

            val localLib = animeDao.getAllAnime().first().associateBy { it.id }.toMutableMap()
            val localHist = histDao.getAllHistorySnapshot().associateBy { it.videoId }.toMutableMap()

            val libSnap = snapshot.child("library")
            val remoteLibTs = HashMap<String, Long>()
            for (child in libSnap.children) {
                val id = child.child("id").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: continue
                val deleted = child.child("_deleted").getValue(Boolean::class.java) == true
                val updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L
                remoteLibTs[id] = updatedAt
                val existing = localLib[id]

                if (deleted) {
                    if (existing != null && updatedAt > existing.updatedAt) {
                        animeDao.deleteAnime(id)
                        localLib.remove(id)
                    }
                    continue
                }

                val incoming = AnimeEntity(
                    id = id,
                    title = child.child("title").getValue(String::class.java) ?: "Unknown",
                    provider = child.child("provider").getValue(String::class.java),
                    poster = child.child("poster").getValue(String::class.java),
                    status = child.child("status").getValue(String::class.java) ?: "plan_to_watch",
                    totalEpisodes = (child.child("totalEpisodes").getValue(Long::class.java) ?: 0L).toInt(),
                    watchedEpisodes = (child.child("watchedEpisodes").getValue(Long::class.java) ?: 0L).toInt(),
                    genres = child.child("genres").getValue(String::class.java),
                    addedAt = child.child("addedAt").getValue(Long::class.java) ?: updatedAt,
                    updatedAt = updatedAt
                )
                if (existing == null || incoming.updatedAt > existing.updatedAt) {
                    val merged = if (existing == null) incoming else existing.copy(
                        title = incoming.title.ifBlank { existing.title },
                        provider = incoming.provider ?: existing.provider,
                        poster = incoming.poster ?: existing.poster,
                        status = if (incoming.updatedAt >= existing.updatedAt) incoming.status else existing.status,
                        totalEpisodes = maxOf(existing.totalEpisodes, incoming.totalEpisodes),
                        watchedEpisodes = maxOf(existing.watchedEpisodes, incoming.watchedEpisodes),
                        genres = incoming.genres ?: existing.genres,
                        updatedAt = maxOf(existing.updatedAt, incoming.updatedAt)
                    )
                    if (merged != existing) {
                        animeDao.insertAnime(merged)
                        localLib[id] = merged
                    }
                }
            }

            val histSnap = snapshot.child("history")
            val remoteHistTs = HashMap<String, Long>()
            for (child in histSnap.children) {
                val videoId = child.child("videoId").getValue(String::class.java)?.takeIf { it.isNotBlank() } ?: continue
                val deleted = child.child("_deleted").getValue(Boolean::class.java) == true
                val updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L
                remoteHistTs[videoId] = updatedAt
                val existing = localHist[videoId]

                if (deleted) {
                    if (existing != null && updatedAt > existing.updatedAt) {
                        histDao.deleteHistoryItem(videoId)
                        localHist.remove(videoId)
                    }
                    continue
                }

                val pt = (child.child("progressTime").getValue(Double::class.java) ?: 0.0).toFloat()
                val dur = (child.child("duration").getValue(Double::class.java) ?: 0.0).toFloat()
                val watched = child.child("isWatched").getValue(Boolean::class.java) == true
                val incoming = WatchHistoryEntity(
                    videoId = videoId,
                    animeId = child.child("animeId").getValue(String::class.java) ?: videoId.substringBefore("-ep"),
                    animeTitle = child.child("animeTitle").getValue(String::class.java) ?: "",
                    episodeNumber = (child.child("episodeNumber").getValue(Long::class.java) ?: 1L).toInt(),
                    posterUrl = child.child("posterUrl").getValue(String::class.java),
                    progressTime = pt,
                    duration = dur,
                    isWatched = watched || (existing?.isWatched == true),
                    updatedAt = updatedAt
                )
                if (existing == null || incoming.updatedAt > existing.updatedAt ||
                    (incoming.isWatched && !existing.isWatched)
                ) {
                    val toSave = if (existing != null && existing.updatedAt > incoming.updatedAt) {
                        existing.copy(isWatched = existing.isWatched || incoming.isWatched)
                    } else {
                        incoming
                    }
                    if (toSave != existing) {
                        histDao.updateWatchProgress(toSave)
                        localHist[videoId] = toSave
                    }
                }
            }

            // Merge Hindi Metadata cleanly
            val hindiSnap = snapshot.child("hindiMetadata")
            if (hindiSnap.exists()) {
                val metaJson = JSONObject()
                for (child in hindiSnap.children) {
                    val id = child.child("id").getValue(String::class.java) ?: continue
                    val rawMap = child.child("meta").value
                    if (rawMap is Map<*, *>) {
                        metaJson.put(id, JSONObject(rawMap))
                    }
                }
                if (metaJson.length() > 0) {
                    UserPreferences.importHindiMetaCacheJson(context, metaJson.toString(), false)
                }
            }

            // Merge Remote Profile if newer
            val profSnap = snapshot.child("profile")
            val remoteProfTs = profSnap.child("updatedAt").getValue(Long::class.java) ?: 0L
            if (profSnap.exists()) {
                val rawProf = profSnap.value as? Map<*, *>
                if (rawProf != null && UserPreferences.mergeUserProfileFromCloud(context, rawProf)) {
                    StatsLeaderboardManager.updateLeaderboardProfileIfPresent(context)
                }
            }

            // One-time initial diff push per signed-in session so offline/local items reach cloud automatically
            if (initialPushDoneForUid != uid) {
                initialPushDoneForUid = uid
                val patches = HashMap<String, Any>()
                val now = System.currentTimeMillis()
                val localProf = UserPreferences.getUserProfile(context)
                if (localProf.updatedAt > remoteProfTs) {
                    patches["profile"] = profileToMap(localProf)
                }
                localLib.values.forEach { item ->
                    val remTs = remoteLibTs[item.id]
                    if (remTs == null || item.updatedAt > remTs) {
                        patches["library/${rtdbKey(item.id)}"] = libraryToMap(item)
                    }
                }
                localHist.values.forEach { entry ->
                    val remTs = remoteHistTs[entry.videoId]
                    if (remTs == null || entry.updatedAt > remTs) {
                        patches["history/${rtdbKey(entry.videoId)}"] = historyToMap(entry)
                    }
                }
                if (patches.isNotEmpty()) {
                    patches["meta"] = mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
                    FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2")
                        .updateChildren(patches)
                }
            }

            val lastDev = snapshot.child("meta/lastDevice").getValue(String::class.java)
            _status.value = CloudRealtimeStatus(
                active = true,
                lastSyncAt = System.currentTimeMillis(),
                lastDevice = lastDev,
                permissionDenied = false,
                error = null
            )
        } catch (e: Exception) {
            Log.w(TAG, "applyRemoteSnapshot failed: ${e.message}")
        }
    }

    fun pushHistoryUpdate(entity: WatchHistoryEntity) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val now = System.currentTimeMillis()
        val lastAt = lastHistoryPushAt[entity.videoId] ?: 0L
        if (!entity.isWatched && (now - lastAt) < 2500L) return
        lastHistoryPushAt[entity.videoId] = now

        val patches = hashMapOf<String, Any>(
            "history/${rtdbKey(entity.videoId)}" to historyToMap(entity),
            "meta" to mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
        )
        val ctx = appContext
        if (ctx != null && entity.animeId.startsWith("hindi_")) {
            try {
                val metaObj = JSONObject(UserPreferences.exportHindiMetaCacheJson(ctx)).optJSONObject(entity.animeId)
                if (metaObj != null) {
                    patches["hindiMetadata/${rtdbKey(entity.animeId)}"] = mapOf(
                        "id" to entity.animeId,
                        "meta" to jsonToMap(metaObj),
                        "updatedAt" to now
                    )
                }
            } catch (_: Exception) {}
        }

        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    fun pushLibraryUpdate(anime: AnimeEntity) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val now = System.currentTimeMillis()
        val patches = hashMapOf<String, Any>(
            "library/${rtdbKey(anime.id)}" to libraryToMap(anime),
            "meta" to mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
        )
        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    fun pushStatusUpdate(animeId: String, status: String, updatedAt: Long) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val patches = hashMapOf<String, Any>(
            "library/${rtdbKey(animeId)}/status" to status,
            "library/${rtdbKey(animeId)}/updatedAt" to updatedAt,
            "meta" to mapOf("lastUpdatedAt" to updatedAt, "lastDevice" to deviceLabel())
        )
        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    fun pushDeleteHistory(videoIds: List<String>) {
        if (videoIds.isEmpty()) return
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val now = System.currentTimeMillis()
        val patches = HashMap<String, Any>()
        videoIds.forEach { vid ->
            patches["history/${rtdbKey(vid)}"] = mapOf(
                "videoId" to vid,
                "_deleted" to true,
                "updatedAt" to now
            )
        }
        patches["meta"] = mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    fun pushDeleteLibrary(animeId: String) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val now = System.currentTimeMillis()
        val patches = hashMapOf<String, Any>(
            "library/${rtdbKey(animeId)}" to mapOf(
                "id" to animeId,
                "_deleted" to true,
                "updatedAt" to now
            ),
            "meta" to mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
        )
        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    fun pushProfileUpdate(profile: UserPreferences.UserProfilePrefs) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) {
            null
        } ?: return

        val now = System.currentTimeMillis()
        val patches = hashMapOf<String, Any>(
            "profile" to profileToMap(profile),
            "meta" to mapOf("lastUpdatedAt" to now, "lastDevice" to deviceLabel())
        )
        try {
            FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2").updateChildren(patches)
        } catch (_: Exception) {}
    }

    private fun profileToMap(p: UserPreferences.UserProfilePrefs): Map<String, Any?> = mapOf(
        "username" to p.username,
        "displayName" to p.displayName,
        "avatarId" to p.avatarId,
        "avatarColor" to p.avatarColor,
        "avatarUrl" to p.avatarUrl,
        "bio" to p.bio,
        "hidePersonalInfo" to p.hidePersonalInfo,
        "updatedAt" to p.updatedAt
    )

    private fun libraryToMap(a: AnimeEntity): Map<String, Any?> = mapOf(
        "id" to a.id,
        "title" to a.title,
        "provider" to a.provider,
        "poster" to a.poster,
        "status" to a.status,
        "totalEpisodes" to a.totalEpisodes,
        "watchedEpisodes" to a.watchedEpisodes,
        "genres" to a.genres,
        "addedAt" to a.addedAt,
        "updatedAt" to a.updatedAt
    )

    private fun historyToMap(h: WatchHistoryEntity): Map<String, Any?> = mapOf(
        "videoId" to h.videoId,
        "animeId" to h.animeId,
        "animeTitle" to h.animeTitle,
        "episodeNumber" to h.episodeNumber,
        "posterUrl" to h.posterUrl,
        "progressTime" to h.progressTime.toDouble(),
        "duration" to h.duration.toDouble(),
        "isWatched" to h.isWatched,
        "updatedAt" to h.updatedAt,
        "device" to deviceLabel()
    )

    private fun jsonToMap(obj: JSONObject): Map<String, Any?> {
        val out = HashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            out[k] = when (v) {
                is JSONObject -> jsonToMap(v)
                JSONObject.NULL -> null
                else -> v
            }
        }
        return out
    }

    fun sendHandoffToPc(
        animeId: String,
        animeTitle: String,
        poster: String,
        episodeNumber: Int,
        videoId: String,
        positionSeconds: Int,
        audioMode: String,
        isHindi: Boolean,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) { null }
        if (uid.isNullOrBlank()) {
            onResult(false, "Sign in with Google first")
            return
        }
        val now = System.currentTimeMillis()
        val payload = mapOf(
            "id" to "ho_$now",
            "fromPlatform" to "mobile",
            "fromDevice" to deviceLabel(),
            "targetPlatform" to "pc",
            "animeId" to animeId,
            "animeTitle" to animeTitle,
            "poster" to poster,
            "episodeNumber" to episodeNumber,
            "videoId" to videoId,
            "position" to positionSeconds,
            "audioMode" to audioMode,
            "isHindi" to isHindi,
            "createdAt" to now
        )
        FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2/handoff")
            .setValue(payload)
            .addOnSuccessListener { onResult(true, null) }
            .addOnFailureListener { e -> onResult(false, e.message) }
    }

    fun dismissHandoff() {
        _pendingHandoff.value?.let { ho ->
            dismissedHandoffId = ho.id
        }
        _pendingHandoff.value = null
        val uid = try {
            FirebaseAuth.getInstance().currentUser?.uid
        } catch (_: Exception) { null }
        if (!uid.isNullOrBlank()) {
            try {
                FirebaseDatabase.getInstance().getReference("users/$uid/sync_v2/handoff").removeValue()
            } catch (_: Exception) {}
        }
    }
}
