package com.example.novastreammobile.di

import android.content.Context
import com.example.novastreammobile.data.local.AppDatabase
import com.example.novastreammobile.data.repository.AnimeRepository
import com.example.novastreammobile.data.repository.DownloadRepository
import com.example.novastreammobile.data.repository.WatchHistoryRepository
import com.example.novastreammobile.data.sync.RealtimeCloudSyncManager

/**
 * Manual service locator / lightweight DI container.
 * Provides singleton repository instances backed by the Room database.
 *
 * Usage: ServiceLocator.init(applicationContext) in Application.onCreate()
 *        Then access via ServiceLocator.animeRepository, etc.
 */
object ServiceLocator {

    @Volatile
    private var database: AppDatabase? = null

    val animeRepository: AnimeRepository by lazy {
        AnimeRepository(requireDatabase().animeDao())
    }

    val watchHistoryRepository: WatchHistoryRepository by lazy {
        WatchHistoryRepository(requireDatabase().watchHistoryDao())
    }

    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(requireDatabase().downloadDao())
    }

    /**
     * Initialize the service locator with the application context.
     * Must be called once in Application.onCreate().
     */
    fun init(context: Context) {
        if (database == null) {
            synchronized(this) {
                if (database == null) {
                    database = AppDatabase.getDatabase(context.applicationContext)
                }
            }
        }
        RealtimeCloudSyncManager.init(context.applicationContext)
    }

    /** Get the database instance, or throw if not initialized. */
    fun getDatabase(): AppDatabase = requireDatabase()

    private fun requireDatabase(): AppDatabase {
        return database ?: throw IllegalStateException(
            "ServiceLocator not initialized. Call ServiceLocator.init(context) in Application.onCreate()"
        )
    }
}
