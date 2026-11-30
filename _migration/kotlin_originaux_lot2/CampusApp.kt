package com.campusconnect.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager

class CampusApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // App Check : fournisseur « debug » en debug, Play Integrity en release (voir src/debug et src/release)
        runCatching { AppCheckSetup.install() }
        createNotificationChannel()
    }

    // minSdk = 26 : les canaux de notification sont toujours disponibles
    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "CampusConnect", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Annonces et informations du campus" }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_ID = "campus_channel"
    }
}
