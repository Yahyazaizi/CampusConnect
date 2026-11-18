# Étape 11 : Notifications push (FCM)

Détail complet dans `ETAPE_09_notifications_api_rest.md` (partie notifications). Résumé :

## Fichiers
- `CampusApp.kt` : crée le canal `campus_channel` (`CampusApp.CHANNEL_ID`).
- `notifications/CampusMessagingService.kt` : `onNewToken` (met à jour `users/{uid}.fcmToken`) et `onMessageReceived` (notification au premier plan, vérifie `POST_NOTIFICATIONS`).
- `res/drawable/ic_notification.xml` : icône monochrome.
- `AndroidManifest.xml` : service `MESSAGING_EVENT`, canal et icône par défaut.
- `MainActivity.kt` : demande la permission `POST_NOTIFICATIONS` (Android 13+).
- `functions/index.js` : Cloud Function `notifyAnnouncement` (optionnelle, plan Blaze).

## Test
Console Firebase → Messaging → Nouvelle campagne → rubrique `announcements`.
