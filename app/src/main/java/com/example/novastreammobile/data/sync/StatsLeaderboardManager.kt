package com.example.novastreammobile.data.sync

import android.content.Context
import android.util.Log
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.ui.stats.UserStatsState
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class LeaderboardSort(val field: String, val label: String) {
    XP("xp", "XP"),
    EPISODES("totalEpisodes", "Episodes"),
    STREAK("bestStreak", "Best Streak")
}

data class LeaderboardEntry(
    val uid: String = "",
    val displayName: String = "Watcher",
    val photoUrl: String? = null,
    val xp: Int = 0,
    val rankLevel: Int = 1,
    val rankTitle: String = "Academy Student",
    val rankEmoji: String = "🎒",
    val totalEpisodes: Int = 0,
    val hoursWatched: Double = 0.0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val completedCount: Int = 0,
    val topGenre: String = "",
    val topAnime: String = "",
    val archetypeTitle: String = "",
    val updatedAt: Long = 0L
)

/**
 * Syncs opted-in signed-in users' lightweight (~250B) stats profiles to Firebase RTDB `/leaderboard/<uid>`
 * and fetches community rankings for Leaderboard & Head-to-Head Compare.
 */
object StatsLeaderboardManager {
    private const val TAG = "StatsLeaderboard"
    private const val NODE_LEADERBOARD = "leaderboard"

    @Volatile
    private var lastSyncedSignature: String? = null

    suspend fun syncCurrentUserStatsIfEnabled(
        context: Context,
        stats: UserStatsState,
        force: Boolean = false
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            if (!UserPreferences.getShareStatsLeaderboard(appCtx)) {
                return@withContext Result.success(Unit)
            }
            val auth = AuthManager.refreshState(appCtx)
            if (!auth.isSignedIn || auth.uid.isBlank()) {
                return@withContext Result.success(Unit)
            }

            val topGenre = stats.topGenres.firstOrNull()?.name ?: "Anime"
            val topAnime = stats.topWatchedAnime.firstOrNull()?.title ?: ""
            val hours = ((stats.totalSecondsWatched / 3600.0) * 10.0).toInt() / 10.0

            val sig = "${auth.uid}|${auth.displayName}|${stats.xpBreakdown.totalXp}|${stats.totalEpisodesWatched}|${stats.streak}|${stats.bestStreak}|${stats.completedAnimeCount}|$topGenre"
            if (!force && sig == lastSyncedSignature) {
                return@withContext Result.success(Unit)
            }

            val payload = mapOf<String, Any?>(
                "uid" to auth.uid,
                "displayName" to auth.displayName.take(36),
                "photoUrl" to auth.photoUrl,
                "xp" to stats.xpBreakdown.totalXp,
                "rankLevel" to stats.currentRank.level,
                "rankTitle" to stats.currentRank.title,
                "rankEmoji" to stats.currentRank.emoji,
                "totalEpisodes" to stats.totalEpisodesWatched,
                "hoursWatched" to hours,
                "currentStreak" to stats.streak,
                "bestStreak" to stats.bestStreak,
                "completedCount" to stats.completedAnimeCount,
                "topGenre" to topGenre.take(28),
                "topAnime" to topAnime.take(48),
                "archetypeTitle" to stats.archetype.title,
                "updatedAt" to System.currentTimeMillis()
            )

            val ref = FirebaseDatabase.getInstance().getReference(NODE_LEADERBOARD).child(auth.uid)
            suspendCancellableCoroutine<Unit> { cont ->
                ref.setValue(payload)
                    .addOnSuccessListener {
                        lastSyncedSignature = sig
                        UserPreferences.setLastLeaderboardSyncTimestamp(appCtx, System.currentTimeMillis())
                        if (cont.isActive) cont.resume(Unit)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Log.w(TAG, "Leaderboard sync skipped: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun removeCurrentUserFromLeaderboard(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val uid = AuthManager.refreshState(context.applicationContext).uid
            if (uid.isBlank()) return@withContext Result.success(Unit)
            val ref = FirebaseDatabase.getInstance().getReference(NODE_LEADERBOARD).child(uid)
            suspendCancellableCoroutine<Unit> { cont ->
                ref.removeValue()
                    .addOnSuccessListener {
                        lastSyncedSignature = null
                        if (cont.isActive) cont.resume(Unit)
                    }
                    .addOnFailureListener { err ->
                        if (cont.isActive) cont.resumeWithException(err)
                    }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchLeaderboard(
        sortBy: LeaderboardSort = LeaderboardSort.XP,
        limit: Int = 50
    ): Result<List<LeaderboardEntry>> = withContext(Dispatchers.IO) {
        try {
            val query = FirebaseDatabase.getInstance()
                .getReference(NODE_LEADERBOARD)
                .orderByChild(sortBy.field)
                .limitToLast(limit)

            val entries = withTimeoutOrNull(12_000L) {
                suspendCancellableCoroutine<List<LeaderboardEntry>> { cont ->
                    val listener = object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val list = mutableListOf<LeaderboardEntry>()
                            for (child in snapshot.children) {
                                val uid = child.child("uid").getValue(String::class.java) ?: child.key.orEmpty()
                                val name = child.child("displayName").getValue(String::class.java) ?: "Watcher"
                                if (uid.isBlank()) continue
                                list.add(
                                    LeaderboardEntry(
                                        uid = uid,
                                        displayName = name,
                                        photoUrl = child.child("photoUrl").getValue(String::class.java),
                                        xp = (child.child("xp").getValue(Long::class.java) ?: 0L).toInt(),
                                        rankLevel = (child.child("rankLevel").getValue(Long::class.java) ?: 1L).toInt(),
                                        rankTitle = child.child("rankTitle").getValue(String::class.java) ?: "Academy Student",
                                        rankEmoji = child.child("rankEmoji").getValue(String::class.java) ?: "🎒",
                                        totalEpisodes = (child.child("totalEpisodes").getValue(Long::class.java) ?: 0L).toInt(),
                                        hoursWatched = child.child("hoursWatched").getValue(Double::class.java)
                                            ?: (child.child("hoursWatched").getValue(Long::class.java)?.toDouble() ?: 0.0),
                                        currentStreak = (child.child("currentStreak").getValue(Long::class.java) ?: 0L).toInt(),
                                        bestStreak = (child.child("bestStreak").getValue(Long::class.java) ?: 0L).toInt(),
                                        completedCount = (child.child("completedCount").getValue(Long::class.java) ?: 0L).toInt(),
                                        topGenre = child.child("topGenre").getValue(String::class.java).orEmpty(),
                                        topAnime = child.child("topAnime").getValue(String::class.java).orEmpty(),
                                        archetypeTitle = child.child("archetypeTitle").getValue(String::class.java).orEmpty(),
                                        updatedAt = child.child("updatedAt").getValue(Long::class.java) ?: 0L
                                    )
                                )
                            }
                            val sorted = when (sortBy) {
                                LeaderboardSort.XP -> list.sortedByDescending { it.xp }
                                LeaderboardSort.EPISODES -> list.sortedByDescending { it.totalEpisodes }
                                LeaderboardSort.STREAK -> list.sortedByDescending { it.bestStreak }
                            }
                            if (cont.isActive) cont.resume(sorted)
                        }

                        override fun onCancelled(error: DatabaseError) {
                            if (cont.isActive) cont.resumeWithException(error.toException())
                        }
                    }
                    query.addListenerForSingleValueEvent(listener)
                }
            } ?: return@withContext Result.failure(Exception("Timed out loading leaderboard"))

            Result.success(entries)
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching leaderboard: ${e.message}")
            Result.failure(e)
        }
    }
}
