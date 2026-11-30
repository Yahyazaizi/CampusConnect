package com.campusconnect.app;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

public class CampusApp extends Application {
    public static final String CHANNEL_ID = "campus_channel";

    @Override
    public void onCreate() {
        super.onCreate();
        // App Check : fournisseur « debug » en debug, Play Integrity en release (voir src/debug et src/release)
        try {
            AppCheckSetup.install();
        } catch (Throwable ignored) {
            // équivalent de runCatching : un échec d'App Check ne doit jamais empêcher le démarrage
        }
        createNotificationChannel();
    }

    // minSdk = 26 : les canaux de notification sont toujours disponibles
    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "CampusConnect", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Annonces et informations du campus");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
