package com.campusconnect.app.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.campusconnect.app.CampusApp
import com.campusconnect.app.MainActivity
import com.campusconnect.app.R
import com.campusconnect.app.ui.PendingNavigation
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class CampusMessagingService : FirebaseMessagingService() {

    /** Le token change (réinstallation, nouvel appareil…) : on le met à jour pour l'utilisateur connecté. */
    override fun onNewToken(token: String) {
        val uid = Firebase.auth.currentUser?.uid ?: return
        Firebase.firestore.collection("users").document(uid).update("fcmToken", token)
    }

    /**
     * Appelé quand l'app est au premier plan, ou pour les messages « data ».
     * En arrière-plan, les messages « notification » sont affichés par le système
     * (canal indiqué dans le manifest).
     */
    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "CampusConnect"
        val body = message.notification?.body ?: message.data["body"].orEmpty()

        // Message privé : pas de notification si la conversation est déjà ouverte à l'écran
        val conversationId = message.data["conversationId"]
        if (conversationId != null && conversationId == PendingNavigation.activeConversationId) return

        val allowed = ContextCompat.checkSelfPermission(
            this, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return

        val pending = PendingIntent.getActivity(
            this, conversationId?.hashCode() ?: 0,
            Intent(this, MainActivity::class.java).apply {
                conversationId?.let { putExtra("conversationId", it) }
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CampusApp.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()

        NotificationManagerCompat.from(this)
            .notify(System.currentTimeMillis().toInt(), notification)
    }
}
