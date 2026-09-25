package com.example.novastreammobile

import android.app.Application
import com.example.novastreammobile.di.ServiceLocator

/**
 * NovaStream Application class.
 * Initializes the ServiceLocator (manual DI) on startup.
 */
class NovaStreamApp : Application() {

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

        // Schedule background check for new anime episodes
        com.example.novastreammobile.data.sync.NewEpisodeWorker.schedule(this)
    }
}
