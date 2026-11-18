# Étape 3 : Gradle, dépendances et permissions

## Ce qui a changé
- `gradle/libs.versions.toml` : versions + bibliothèques (Firebase BoM 34.3.0, Navigation, Lifecycle,
  ZXing, Retrofit, coroutines-play-services) + plugin `google-services`.
- `build.gradle.kts` (racine) : déclare le plugin `google-services` (`apply false`).
- `app/build.gradle.kts` : ajoute les dépendances. Le plugin Google Services n'est appliqué
  que si `app/google-services.json` existe (étape 2). Sans ce fichier, le projet compile
  mais Firebase ne pourra pas s'initialiser.
- `AndroidManifest.xml` : permissions INTERNET, CAMERA, POST_NOTIFICATIONS.
  Le service FCM et `CampusApp` seront déclarés à l'étape 9, quand leurs classes existeront.

## À faire
1. Android Studio → **Sync Now**.
2. Vérifie que l'écran « Environnement prêt ✅ » s'affiche toujours.
3. Une fois l'étape 2 faite : place `google-services.json` dans `app/` puis re-synchronise.

## Si une version n'est pas trouvée
Ouvre `libs.versions.toml` et mets la dernière version proposée par Android Studio (Alt+Entrée).
