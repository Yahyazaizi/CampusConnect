# Étape 9 : Notifications push (FCM) + API REST (Retrofit)

## Fichiers
- `CampusApp.kt` : crée le canal de notification `campus_channel` et installe App Check (étape 10).
- `notifications/CampusMessagingService.kt` : affiche la notification au premier plan, met à jour le token FCM (`onNewToken`).
- `res/drawable/ic_notification.xml` : petite icône monochrome (obligatoire pour une notification propre).
- `AndroidManifest.xml` : `android:name=".CampusApp"`, le service FCM, le canal et l'icône par défaut.
- `MainActivity.kt` : demande `POST_NOTIFICATIONS` au lancement (Android 13+).
- `data/AuthRepository.kt` : désabonnement du topic `announcements` à la déconnexion.
- `data/RestApi.kt` : Retrofit + OkHttp (timeouts), `CampusNews`, `RestClient`.
- `ui/CampusViewModel.kt` + `ui/HomeScreen.kt` : section « 📰 Actualités » affichée seulement si l'API répond.
- `functions/` + `firebase.json` : Cloud Function optionnelle qui notifie à chaque nouvelle annonce.

## Notifications : fonctionnement
- Au login, le token est enregistré dans `users/{uid}.fcmToken` et l'appareil s'abonne au topic `announcements`.
- **App au premier plan** : `onMessageReceived` construit la notification.
- **App en arrière-plan** : le système affiche lui-même les messages de type « notification », avec le canal et l'icône du manifest.

## Tester sans Cloud Function (plan gratuit)
1. Lance l'app, connecte-toi, accepte la permission.
2. Console Firebase → **Messaging** → *Nouvelle campagne* → *Notifications Firebase*.
3. Cible : **Rubrique** `announcements`. Envoie, puis mets l'app en arrière-plan.

## Envoi automatique à chaque annonce (plan Blaze requis)
```bash
npm install -g firebase-tools
firebase login
firebase use --add            # choisis ton projet
cd functions && npm install && cd ..
firebase deploy --only functions
```
Ajoute ensuite un document dans `announcements` : la notification part toute seule.

## API REST
1. (OBSOLÈTE, voir `docs/API_REST.md`) L'URL se règle maintenant dans `gradle.properties` (`campus.restBaseUrl`). Ancien texte : remplace `BASE_URL` par l'URL **HTTPS** de ton backend (elle doit finir par `/`).
2. Ton endpoint `GET /news?limit=10` doit renvoyer : `[{"title": "...", "url": "https://..."}]`.
3. Tant que l'URL contient `example.com`, l'app ne fait aucun appel réseau.
4. Les trafics HTTP en clair sont interdits (`usesCleartextTraffic="false"`).

## Erreurs fréquentes
- **Pas de notification sur Android 13+** : permission refusée, à réactiver dans les réglages de l'app.
- **Rien en arrière-plan avec la campagne** : vérifie que tu cibles bien la *rubrique* `announcements`, pas une application.
- **Émulateur sans notification** : utilise une image avec Google Play Services (icône Play Store).
- **`CLEARTEXT communication not permitted`** : ton backend doit être en HTTPS.
