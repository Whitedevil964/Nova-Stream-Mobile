package com.example.novastreammobile.data.sync

import android.content.Context
import android.util.Log
import androidx.work.*
import com.example.novastreammobile.data.api.ApiClient
import com.example.novastreammobile.data.api.EpisodeCountResolver
import com.example.novastreammobile.data.notification.NovaStreamNotificationHelper
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.flow.firstOrNull
import java.util.concurrent.TimeUnit

class NewEpisodeWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "NewEpisodeWorker"
        const val WORK_NAME = "NovaStream_NewEpisodeCheck"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val periodicWork = PeriodicWorkRequestBuilder<NewEpisodeWorker>(
                repeatInterval = 6,
                repeatIntervalTimeUnit = TimeUnit.HOURS,
                flexTimeInterval = 30,
                flexTimeIntervalUnit = TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )
            Log.d(TAG, "Scheduled periodic new episode check every 6 hours")
        }
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "Executing background check for new anime episodes...")
        return try {
            val animeRepo = ServiceLocator.animeRepository
            val allAnime = animeRepo.getAllAnime().firstOrNull() ?: emptyList()

            val activeAnime = allAnime.filter {
                it.status.equals("watching", ignoreCase = true) ||
                it.status.equals("plan_to_watch", ignoreCase = true) ||
                it.status.equals("Watching", ignoreCase = true) ||
                it.status.equals("Plan to Watch", ignoreCase = true)
            }

            for (anime in activeAnime) {
                try {
                    val id = anime.id.toIntOrNull() ?: continue
                    val res = ApiClient.api.getAnimeDetails(id)
                    val details = res.data
                    val resolvedTitle = details.title_english?.takeIf { it.isNotBlank() } ?: details.title.ifBlank { anime.title }
                    val latestEpisodes = EpisodeCountResolver.resolve(id, resolvedTitle, details.episodes)
                    val knownEpisodes = anime.totalEpisodes

                    if (latestEpisodes > knownEpisodes && knownEpisodes > 0) {
                        Log.d(TAG, "New episode detected for ${anime.title}: Ep $latestEpisodes")
                        NovaStreamNotificationHelper.showNewEpisodeNotification(
                            context = applicationContext,
                            animeId = anime.id,
                            animeTitle = anime.title,
                            episodeNumber = latestEpisodes,
                            posterUrl = anime.poster
                        )
                        // Update stored total episodes
                        animeRepo.upsertAnime(anime.copy(totalEpisodes = latestEpisodes, updatedAt = System.currentTimeMillis()))
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Error checking updates for ${anime.title}: ${e.message}")
                }
            }

            // Check GitHub Releases for a newer app version once per release tag
            try {
                val updateResult = AppUpdateManager.checkForUpdate(applicationContext, ignoreSkipped = false)
                val update = updateResult.getOrNull()
                if (update != null &&
                    com.example.novastreammobile.data.local.UserPreferences.getLastNotifiedUpdateVersion(applicationContext) != update.tagName
                ) {
                    NovaStreamNotificationHelper.showAppUpdateNotification(applicationContext, update)
                    com.example.novastreammobile.data.local.UserPreferences.setLastNotifiedUpdateVersion(
                        applicationContext,
                        update.tagName
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Background app update check failed: ${e.message}")
            }

            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "NewEpisodeWorker error", e)
            Result.retry()
        }
    }
}
