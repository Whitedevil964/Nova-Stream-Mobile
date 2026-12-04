package com.example.novastreammobile.data.download

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.novastreammobile.data.notification.NovaStreamNotificationHelper

/**
 * Foreground Service that keeps episode downloads alive in the background
 * and displays an ongoing notification with a progress bar.
 */
class NovaStreamDownloadService : Service() {

    companion object {
        private const val TAG = "DownloadService"
        const val FOREGROUND_NOTIF_ID = 9001

        const val ACTION_START = "com.example.novastreammobile.action.START_DOWNLOAD"
        const val ACTION_CANCEL = "com.example.novastreammobile.action.CANCEL_DOWNLOAD"
        const val ACTION_PAUSE = "com.example.novastreammobile.action.PAUSE_DOWNLOAD"
        const val ACTION_RESUME = "com.example.novastreammobile.action.RESUME_DOWNLOAD"

        const val EXTRA_ANIME_ID = "extra_anime_id"
        const val EXTRA_ANIME_TITLE = "extra_anime_title"
        const val EXTRA_EPISODE_NUM = "extra_episode_num"
        const val EXTRA_POSTER_URL = "extra_poster_url"
        const val EXTRA_AUDIO_LANG = "extra_audio_lang"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"
        const val EXTRA_EPISODE_PAGE_URL = "extra_episode_page_url"
        const val EXTRA_SEASON_NUM = "extra_season_num"

        fun startDownload(
            context: Context,
            animeId: String,
            animeTitle: String,
            episodeNumber: Int,
            posterUrl: String?,
            audioLanguage: String = "ja-JP",
            episodePageUrl: String? = null,
            seasonNumber: Int = 1
        ) {
            val intent = Intent(context, NovaStreamDownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ANIME_ID, animeId)
                putExtra(EXTRA_ANIME_TITLE, animeTitle)
                putExtra(EXTRA_EPISODE_NUM, episodeNumber)
                putExtra(EXTRA_POSTER_URL, posterUrl)
                putExtra(EXTRA_AUDIO_LANG, audioLanguage)
                if (!episodePageUrl.isNullOrBlank()) {
                    putExtra(EXTRA_EPISODE_PAGE_URL, episodePageUrl)
                }
                putExtra(EXTRA_SEASON_NUM, seasonNumber)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start foreground service", e)
                // Fallback to direct download
                EpisodeDownloadManager.startDownload(
                    context = context,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    episodeNumber = episodeNumber,
                    posterUrl = posterUrl,
                    audioLanguage = audioLanguage,
                    episodePageUrl = episodePageUrl,
                    seasonNumber = seasonNumber
                )
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NovaStreamNotificationHelper.createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY

        when (action) {
            ACTION_START -> {
                val animeId = intent.getStringExtra(EXTRA_ANIME_ID) ?: return START_NOT_STICKY
                val animeTitle = intent.getStringExtra(EXTRA_ANIME_TITLE) ?: "Anime"
                val episodeNumber = intent.getIntExtra(EXTRA_EPISODE_NUM, 1)
                val posterUrl = intent.getStringExtra(EXTRA_POSTER_URL)
                val audioLang = intent.getStringExtra(EXTRA_AUDIO_LANG) ?: "ja-JP"
                val episodePageUrl = intent.getStringExtra(EXTRA_EPISODE_PAGE_URL)
                val seasonNum = intent.getIntExtra(EXTRA_SEASON_NUM, 1)
                val downloadId = EpisodeDownloadManager.getDownloadId(animeId, episodeNumber, seasonNum)

                startInForeground(animeTitle, episodeNumber, 0, downloadId)
                EpisodeDownloadManager.startDownload(
                    context = applicationContext,
                    animeId = animeId,
                    animeTitle = animeTitle,
                    episodeNumber = episodeNumber,
                    posterUrl = posterUrl,
                    audioLanguage = audioLang,
                    episodePageUrl = episodePageUrl,
                    seasonNumber = seasonNum,
                    onProgress = { progressPercent ->
                        updateProgress(animeTitle, episodeNumber, progressPercent, downloadId)
                    },
                    onComplete = { success ->
                        if (success) {
                            NovaStreamNotificationHelper.showDownloadCompleteNotification(
                                applicationContext,
                                animeTitle,
                                episodeNumber,
                                downloadId
                            )
                        }
                        checkStopSelf()
                    }
                )
            }

            ACTION_CANCEL -> {
                val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                if (downloadId != null) {
                    EpisodeDownloadManager.cancelDownload(applicationContext, downloadId)
                }
                checkStopSelf()
            }

            ACTION_PAUSE -> {
                val downloadId = intent.getStringExtra(EXTRA_DOWNLOAD_ID)
                if (downloadId != null) {
                    EpisodeDownloadManager.pauseDownload(applicationContext, downloadId)
                }
                checkStopSelf()
            }
        }

        return START_NOT_STICKY
    }

    private fun startInForeground(
        title: String,
        episode: Int,
        progress: Int,
        downloadId: String
    ) {
        val notification = NovaStreamNotificationHelper.createDownloadProgressNotification(
            this,
            title,
            episode,
            progress,
            downloadId
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    FOREGROUND_NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(FOREGROUND_NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "startForeground error", e)
        }
    }

    private fun updateProgress(
        title: String,
        episode: Int,
        progress: Int,
        downloadId: String
    ) {
        val notification = NovaStreamNotificationHelper.createDownloadProgressNotification(
            this,
            title,
            episode,
            progress,
            downloadId
        )
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        nm?.notify(FOREGROUND_NOTIF_ID, notification)
    }

    private fun checkStopSelf() {
        if (!EpisodeDownloadManager.hasActiveDownloads()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }
}
