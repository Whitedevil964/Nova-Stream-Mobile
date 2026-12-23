package com.example.novastreammobile.data.sync

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.novastreammobile.MainActivity
import com.example.novastreammobile.R
import com.example.novastreammobile.data.notification.NovaStreamNotificationHelper
import com.example.novastreammobile.di.ServiceLocator
import com.example.novastreammobile.ui.stats.StatsEngine
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class StreakReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "NovaStream_StreakReminder"
        private const val PREF_NAME = "novastream_streak_reminder"
        private const val KEY_LAST_NOTIFIED_DAY = "last_notified_day"
        private const val NOTIF_ID = 77401

        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<StreakReminderWorker>(
                repeatInterval = 4,
                repeatIntervalTimeUnit = TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }

    override suspend fun doWork(): Result {
        return try {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (hour !in 20..23) return Result.success()

            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val prefs = applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            if (prefs.getString(KEY_LAST_NOTIFIED_DAY, "") == today) return Result.success()

            val history = ServiceLocator.watchHistoryRepository.getAllHistory().firstOrNull() ?: emptyList()
            val library = ServiceLocator.animeRepository.getAllAnime().firstOrNull() ?: emptyList()
            val downloads = ServiceLocator.downloadRepository.getAllDownloads().firstOrNull() ?: emptyList()
            val stats = StatsEngine.computeStats(history, library, downloads)

            if (stats.streak > 0 && !stats.isStreakActiveToday) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(applicationContext, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    return Result.success()
                }
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val pi = PendingIntent.getActivity(
                    applicationContext,
                    NOTIF_ID,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val hoursLeft = (24 - hour).coerceAtLeast(1)
                val body = if (stats.streakFreezes > 0) {
                    "Watch 1 episode in the next ${hoursLeft}h to save your ${stats.streak}-day streak (or use 1 of ${stats.streakFreezes} Freeze)."
                } else {
                    "Your ${stats.streak}-day streak expires in ~${hoursLeft}h! Watch 1 episode before midnight."
                }
                val notif = NotificationCompat.Builder(applicationContext, NovaStreamNotificationHelper.CHANNEL_EPISODES)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle("🔥 ${stats.streak}-Day Streak at Risk!")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build()
                NotificationManagerCompat.from(applicationContext).notify(NOTIF_ID, notif)
                prefs.edit().putString(KEY_LAST_NOTIFIED_DAY, today).apply()
            }
            Result.success()
        } catch (_: Exception) {
            Result.success()
        }
    }
}
