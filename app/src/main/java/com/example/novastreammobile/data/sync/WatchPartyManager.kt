package com.example.novastreammobile.data.sync

import android.content.Context
import android.os.Build
import com.example.novastreammobile.data.local.UserPreferences
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class WatchPartyMember(
    val uid: String = "",
    val username: String = "Guest",
    val avatarId: String = "torii",
    val platform: String = "mobile"
)

data class WatchPartyChatMsg(
    val id: String = "",
    val uid: String = "",
    val username: String = "Guest",
    val text: String = "",
    val createdAt: Long = 0L
)

data class WatchPartyRoom(
    val roomCode: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val animeId: String = "",
    val animeTitle: String = "",
    val poster: String = "",
    val episodeNumber: Int = 1,
    val audioMode: String = "sub",
    val isHindi: Boolean = false,
    val isPlaying: Boolean = true,
    val position: Int = 0,
    val updatedAt: Long = 0L,
    val members: List<WatchPartyMember> = emptyList(),
    val chat: List<WatchPartyChatMsg> = emptyList()
)

object WatchPartyManager {
    private val _room = MutableStateFlow<WatchPartyRoom?>(null)
    val room: StateFlow<WatchPartyRoom?> = _room.asStateFlow()

    @Volatile
    private var activeCode: String? = null

    @Volatile
    private var listener: ValueEventListener? = null

    private fun genCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    private fun currentUid(): String? = try {
        FirebaseAuth.getInstance().currentUser?.uid
    } catch (_: Exception) {
        null
    }

    private fun memberMap(context: Context, uid: String): Map<String, Any> {
        val profile = UserPreferences.getUserProfile(context)
        val handle = profile.username.trim().ifBlank {
            profile.displayName.trim().ifBlank { "Member" }
        }.let { if (it.startsWith("@")) it else "@$it" }
        return mapOf(
            "uid" to uid,
            "username" to handle,
            "avatarId" to profile.avatarId.ifBlank { "torii" },
            "platform" to "mobile",
            "joinedAt" to System.currentTimeMillis()
        )
    }

    fun createRoom(
        context: Context,
        animeId: String,
        animeTitle: String,
        poster: String,
        episodeNumber: Int,
        audioMode: String,
        isHindi: Boolean,
        isPlaying: Boolean,
        positionSec: Int,
        onResult: (WatchPartyRoom?, String?) -> Unit
    ) {
        val uid = currentUid()
        if (uid.isNullOrBlank()) {
            onResult(null, "Sign in with Google first")
            return
        }
        val code = genCode()
        val now = System.currentTimeMillis()
        val member = memberMap(context, uid)
        val roomMap = mapOf(
            "roomCode" to code,
            "hostUid" to uid,
            "hostName" to (member["username"] ?: "@host"),
            "animeId" to animeId,
            "animeTitle" to animeTitle,
            "poster" to poster,
            "episodeNumber" to episodeNumber,
            "audioMode" to audioMode,
            "isHindi" to isHindi,
            "isPlaying" to isPlaying,
            "position" to positionSec,
            "updatedAt" to now,
            "members" to mapOf(uid to member)
        )
        FirebaseDatabase.getInstance().getReference("watch_parties/$code")
            .setValue(roomMap)
            .addOnSuccessListener {
                attachListener(code)
                onResult(_room.value ?: WatchPartyRoom(roomCode = code, hostUid = uid), null)
            }
            .addOnFailureListener { e ->
                onResult(null, e.message ?: "RTDB write denied")
            }
    }

    fun joinRoom(
        context: Context,
        rawCode: String,
        onResult: (WatchPartyRoom?, String?) -> Unit
    ) {
        val uid = currentUid()
        if (uid.isNullOrBlank()) {
            onResult(null, "Sign in with Google first")
            return
        }
        val code = rawCode.trim().uppercase()
        if (code.length < 4) {
            onResult(null, "Enter a valid room code")
            return
        }
        val ref = FirebaseDatabase.getInstance().getReference("watch_parties/$code")
        ref.get()
            .addOnSuccessListener { snap ->
                if (!snap.exists()) {
                    onResult(null, "Room $code not found")
                    return@addOnSuccessListener
                }
                val parsed = parseRoom(snap)
                ref.child("members/$uid").setValue(memberMap(context, uid))
                attachListener(code)
                onResult(parsed, null)
            }
            .addOnFailureListener { e ->
                onResult(null, e.message ?: "Failed to join room")
            }
    }

    private fun attachListener(code: String) {
        detachListener()
        val ref = FirebaseDatabase.getInstance().getReference("watch_parties/$code")
        val l = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!snapshot.exists()) {
                    _room.value = null
                    return
                }
                _room.value = parseRoom(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {}
        }
        activeCode = code
        listener = l
        ref.addValueEventListener(l)
    }

    private fun detachListener() {
        val code = activeCode
        val l = listener
        activeCode = null
        listener = null
        if (code != null && l != null) {
            try {
                FirebaseDatabase.getInstance().getReference("watch_parties/$code")
                    .removeEventListener(l)
            } catch (_: Exception) {}
        }
    }

    fun syncPlayback(isPlaying: Boolean, positionSec: Int, episodeNumber: Int) {
        val code = activeCode ?: return
        val uid = currentUid() ?: return
        if (_room.value?.hostUid != uid) return
        val updates = mapOf(
            "isPlaying" to isPlaying,
            "position" to positionSec,
            "episodeNumber" to episodeNumber,
            "updatedAt" to System.currentTimeMillis()
        )
        FirebaseDatabase.getInstance().getReference("watch_parties/$code").updateChildren(updates)
    }

    fun sendChat(context: Context, text: String) {
        val code = activeCode ?: return
        val uid = currentUid() ?: return
        val clean = text.trim().take(300)
        if (clean.isBlank()) return
        val member = memberMap(context, uid)
        val now = System.currentTimeMillis()
        val id = "m_${now}_${UUID.randomUUID().toString().take(4)}"
        val msg = mapOf(
            "id" to id,
            "uid" to uid,
            "username" to (member["username"] ?: "@user"),
            "text" to clean,
            "createdAt" to now
        )
        FirebaseDatabase.getInstance().getReference("watch_parties/$code/chat/$id").setValue(msg)
    }

    fun leaveRoom() {
        val code = activeCode
        val uid = currentUid()
        detachListener()
        _room.value = null
        if (code != null && uid != null) {
            try {
                FirebaseDatabase.getInstance().getReference("watch_parties/$code/members/$uid")
                    .removeValue()
            } catch (_: Exception) {}
        }
    }

    private fun parseRoom(snap: DataSnapshot): WatchPartyRoom {
        val members = snap.child("members").children.mapNotNull { c ->
            val u = c.child("uid").getValue(String::class.java) ?: return@mapNotNull null
            WatchPartyMember(
                uid = u,
                username = c.child("username").getValue(String::class.java) ?: "Member",
                avatarId = c.child("avatarId").getValue(String::class.java) ?: "torii",
                platform = c.child("platform").getValue(String::class.java) ?: "mobile"
            )
        }
        val chat = snap.child("chat").children.mapNotNull { c ->
            val id = c.child("id").getValue(String::class.java) ?: return@mapNotNull null
            WatchPartyChatMsg(
                id = id,
                uid = c.child("uid").getValue(String::class.java) ?: "",
                username = c.child("username").getValue(String::class.java) ?: "Member",
                text = c.child("text").getValue(String::class.java) ?: "",
                createdAt = c.child("createdAt").getValue(Long::class.java) ?: 0L
            )
        }.sortedBy { it.createdAt }
        return WatchPartyRoom(
            roomCode = snap.child("roomCode").getValue(String::class.java) ?: "",
            hostUid = snap.child("hostUid").getValue(String::class.java) ?: "",
            hostName = snap.child("hostName").getValue(String::class.java) ?: "",
            animeId = snap.child("animeId").getValue(String::class.java) ?: "",
            animeTitle = snap.child("animeTitle").getValue(String::class.java) ?: "",
            poster = snap.child("poster").getValue(String::class.java) ?: "",
            episodeNumber = (snap.child("episodeNumber").getValue(Long::class.java) ?: 1L).toInt(),
            audioMode = snap.child("audioMode").getValue(String::class.java) ?: "sub",
            isHindi = snap.child("isHindi").getValue(Boolean::class.java) == true,
            isPlaying = snap.child("isPlaying").getValue(Boolean::class.java) != false,
            position = (snap.child("position").getValue(Long::class.java) ?: 0L).toInt(),
            updatedAt = snap.child("updatedAt").getValue(Long::class.java) ?: 0L,
            members = members,
            chat = chat
        )
    }
}
