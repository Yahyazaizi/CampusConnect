package com.campusconnect.app.notifications;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.app.Notification;
import android.content.Intent;
import android.content.pm.PackageManager;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import com.campusconnect.app.CampusApp;
import com.campusconnect.app.MainActivity;
import com.campusconnect.app.R;
import com.campusconnect.app.ui.PendingNavigation;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;

public class CampusMessagingService extends FirebaseMessagingService {

    /** Le token change (réinstallation, nouvel appareil…) : on le met à jour pour l'utilisateur connecté. */
    @Override
    public void onNewToken(@NonNull String token) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).update("fcmToken", token);
    }

    /**
     * Appelé quand l'app est au premier plan, ou pour les messages « data ».
     * En arrière-plan, les messages « notification » sont affichés par le système
     * (canal indiqué dans le manifest).
     */
    @SuppressLint("MissingPermission")
    @Override
    public void onMessageReceived(@NonNull RemoteMessage message) {
        RemoteMessage.Notification n = message.getNotification();
        Map<String, String> data = message.getData();
        String title = n != null && n.getTitle() != null ? n.getTitle()
                : (data.get("title") != null ? data.get("title") : "CampusConnect");
        String body = n != null && n.getBody() != null ? n.getBody()
                : (data.get("body") != null ? data.get("body") : "");

        // Message privé : pas de notification si la conversation est déjà ouverte à l'écran
        String conversationId = data.get("conversationId");
        if (conversationId != null && conversationId.equals(PendingNavigation.activeConversationId)) return;

        boolean allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (!allowed) return;

        Intent intent = new Intent(this, MainActivity.class);
        if (conversationId != null) intent.putExtra("conversationId", conversationId);
        intent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(
                this, conversationId != null ? conversationId.hashCode() : 0, intent,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new NotificationCompat.Builder(this, CampusApp.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build();

        NotificationManagerCompat.from(this).notify((int) System.currentTimeMillis(), notification);
    }
}
