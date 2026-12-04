package com.example.novastreammobile.data.sync

import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import com.example.novastreammobile.BuildConfig
import com.example.novastreammobile.data.local.UserPreferences
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener

/**
 * Tracks real-time active users via Firebase Analytics + Firebase Realtime Database
 * (.info/connected + onDisconnect() presence).
 */
object FirebasePresenceManager {
    private const val TAG = "FirebasePresence"

    private var analytics: FirebaseAnalytics? = null
    private var connectedListener: ValueEventListener? = null
    private var installId: String? = null
    private var isForeground = false

    fun init(context: Context) {
        val appCtx = context.applicationContext
        installId = UserPreferences.getOrCreateInstallId(appCtx)
        try {
            analytics = FirebaseAnalytics.getInstance(appCtx).apply {
                setUserProperty("app_version", BuildConfig.VERSION_NAME)
                logEvent(FirebaseAnalytics.Event.APP_OPEN, null)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Analytics init skipped: ${e.message}")
        }
    }

    fun onForeground(context: Context) {
        isForeground = true
        val appCtx = context.applicationContext
        val id = installId ?: UserPreferences.getOrCreateInstallId(appCtx).also { installId = it }

        try {
            val db = FirebaseDatabase.getInstance()
            val connectedRef = db.getReference(".info/connected")
            val onlineRef = db.getReference("online_users").child(id)
            val installRef = db.getReference("installs").child(id)

            connectedListener?.let { connectedRef.removeEventListener(it) }

            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val connected = snapshot.getValue(Boolean::class.java) == true
                    if (!connected || !isForeground) return

                    onlineRef.onDisconnect().removeValue()
                    onlineRef.setValue(
                        mapOf(
                            "version" to BuildConfig.VERSION_NAME,
                            "device" to "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                            "sdk" to Build.VERSION.SDK_INT,
                            "connectedAt" to ServerValue.TIMESTAMP
                        )
                    )
                    installRef.setValue(
                        mapOf(
                            "version" to BuildConfig.VERSION_NAME,
                            "device" to "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                            "lastSeen" to ServerValue.TIMESTAMP
                        )
                    )
                }

                override fun onCancelled(error: DatabaseError) {
                    Log.w(TAG, "Presence listener cancelled: ${error.message}")
                }
            }

            connectedListener = listener
            connectedRef.addValueEventListener(listener)
        } catch (e: Exception) {
            Log.w(TAG, "Realtime Database presence error: ${e.message}")
        }
    }

    fun onBackground() {
        isForeground = false
        val id = installId ?: return
        try {
            val db = FirebaseDatabase.getInstance()
            connectedListener?.let { db.getReference(".info/connected").removeEventListener(it) }
            connectedListener = null
            db.getReference("online_users").child(id).removeValue()
        } catch (e: Exception) {
            Log.w(TAG, "Presence background cleanup error: ${e.message}")
        }
    }

    fun logEvent(name: String, params: Bundle? = null) {
        try {
            analytics?.logEvent(name, params)
        } catch (_: Exception) {}
    }
}
