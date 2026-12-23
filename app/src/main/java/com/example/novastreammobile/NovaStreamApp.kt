package com.example.novastreammobile

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.novastreammobile.data.download.EpisodeDownloadManager
import com.example.novastreammobile.data.local.UserPreferences
import com.example.novastreammobile.di.ServiceLocator

/**
 * NovaStream Application class.
 * Initializes the ServiceLocator (manual DI) and memory-aware Coil ImageLoader (#463) on startup.
 */
class NovaStreamApp : Application(), ImageLoaderFactory {

    companion object {
        lateinit var instance: NovaStreamApp
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        ServiceLocator.init(this)

        // Initialize Notification Channels
        com.example.novastreammobile.data.notification.NovaStreamNotificationHelper.createNotificationChannels(this)

        // Schedule background check for new anime episodes, streak reminders & app updates
        com.example.novastreammobile.data.sync.NewEpisodeWorker.schedule(this)
        com.example.novastreammobile.data.sync.StreakReminderWorker.schedule(this)

        // Initialize Firebase Analytics, Auth & live presence
        com.example.novastreammobile.data.sync.FirebasePresenceManager.init(this)
        com.example.novastreammobile.data.sync.AuthManager.init(this)

        // Run #209 auto-delete cleanup check on startup if configured
        EpisodeDownloadManager.cleanupWatchedDownloadsAsync(this)
    }

    override fun newImageLoader(): ImageLoader {
        val lowRam = UserPreferences.getLowRamMode(this)
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(if (lowRam) 0.10 else 0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(if (lowRam) 40L * 1024 * 1024 else 120L * 1024 * 1024)
                    .build()
            }
            .allowHardware(!lowRam)
            .crossfade(!lowRam)
            .build()
    }
}
