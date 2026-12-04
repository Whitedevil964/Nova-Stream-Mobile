package com.example.novastreammobile.data.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.novastreammobile.MainActivity
import com.example.novastreammobile.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object NovaStreamNotificationHelper {
    const val CHANNEL_EPISODES = "episode_updates"
    const val CHANNEL_DOWNLOADS = "downloads"
    const val CHANNEL_APP_UPDATES = "app_updates"

    private const val CHANNEL_EPISODES_NAME = "New Episodes"
    private const val CHANNEL_DOWNLOADS_NAME = "Downloads"
    private const val CHANNEL_APP_UPDATES_NAME = "App Updates"

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val episodeChannel = NotificationChannel(
                CHANNEL_EPISODES,
                CHANNEL_EPISODES_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications when new anime episodes air"
                enableLights(true)
                enableVibration(true)
            }

            val downloadChannel = NotificationChannel(
                CHANNEL_DOWNLOADS,
                CHANNEL_DOWNLOADS_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Progress notifications for offline episode downloads"
            }

            val updateChannel = NotificationChannel(
                CHANNEL_APP_UPDATES,
                CHANNEL_APP_UPDATES_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when a new NovaStream Mobile version is released"
                enableLights(true)
                enableVibration(true)
            }

            notificationManager.createNotificationChannels(listOf(episodeChannel, downloadChannel, updateChannel))
        }
    }

    suspend fun showNewEpisodeNotification(
        context: Context,
        animeId: String,
        animeTitle: String,
        episodeNumber: Int,
        posterUrl: String? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        createNotificationChannels(context)

        // Deep link intent to open anime details
        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("novastream://anime/$animeId")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("animeId", animeId)
            putExtra("animeTitle", animeTitle)
            putExtra("posterUrl", posterUrl)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            animeId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Attempt to load poster bitmap for large icon
        val largeIcon: Bitmap? = if (!posterUrl.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                try {
                    val loader = ImageLoader(context)
                    val req = ImageRequest.Builder(context)
                        .data(posterUrl)
                        .allowHardware(false)
                        .build()
                    val result = loader.execute(req)
                    if (result is SuccessResult) {
                        (result.drawable as? BitmapDrawable)?.bitmap
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
        } else null

        val notificationId = (animeId.hashCode() + episodeNumber).coerceAtLeast(1)

        val builder = NotificationCompat.Builder(context, CHANNEL_EPISODES)
            .setSmallIcon(R.drawable.ic_novastream_logo)
            .setContentTitle("New Episode Available!")
            .setContentText("$animeTitle • Episode $episodeNumber is now streaming")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Episode $episodeNumber of $animeTitle has just aired! Tap to stream now in HD.")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }

    fun createDownloadProgressNotification(
        context: Context,
        animeTitle: String,
        episodeNumber: Int,
        progressPercent: Int,
        downloadId: String
    ): android.app.Notification {
        createNotificationChannels(context)

        return NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_novastream_logo)
            .setContentTitle("Downloading $animeTitle")
            .setContentText("Episode $episodeNumber • $progressPercent%")
            .setProgress(100, progressPercent, false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    fun showDownloadCompleteNotification(
        context: Context,
        animeTitle: String,
        episodeNumber: Int,
        downloadId: String
    ) {
        createNotificationChannels(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(R.drawable.ic_novastream_logo)
            .setContentTitle("Download Complete")
            .setContentText("$animeTitle • Episode $episodeNumber is ready to watch offline")
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(downloadId.hashCode(), notif)
        } catch (_: SecurityException) {}
    }

    fun showAppUpdateNotification(
        context: Context,
        update: com.example.novastreammobile.data.sync.AppUpdateInfo
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            )
            if (permission != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }

        createNotificationChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_update_check", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            8801,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cleanSummary = update.releaseNotes
            .replace(Regex("[#*`>]"), "")
            .lines()
            .firstOrNull { it.isNotBlank() }
            ?.trim()
            ?.take(120)
            ?: "Tap to download and install the latest release."

        val notif = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
            .setSmallIcon(R.drawable.ic_novastream_logo)
            .setContentTitle("Update Available: ${update.tagName}")
            .setContentText("${update.title} • Tap to update")
            .setStyle(NotificationCompat.BigTextStyle().bigText("${update.title}\n$cleanSummary"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(8801, notif)
        } catch (_: SecurityException) {}
    }
}
