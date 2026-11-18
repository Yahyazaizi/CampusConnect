# Étape 1 : Préparer l'environnement et créer le projet

## 1.1 Installer Android Studio
1. Télécharge la dernière version stable sur developer.android.com/studio.
2. Garde les options par défaut (Android SDK, Platform, Virtual Device).
3. Au premier démarrage, laisse le Setup Wizard télécharger le SDK.

Configuration conseillée : 8 Go de RAM minimum (16 Go idéal), 10 Go d'espace disque libre.

## 1.2 Installer les composants SDK
SDK Manager → SDK Platforms : coche **Android 16 (API 36)** et **Android 14 (API 34)**.
SDK Tools : Build-Tools, Platform-Tools, Android Emulator, Google Play services.

## 1.3 Ouvrir le projet fourni dans ce ZIP
(Le projet est déjà créé : package `com.campusconnect.app`, Min SDK 26, Kotlin DSL, Compose.)

1. File → Open → dossier `CampusConnect`.
2. Attends la synchronisation Gradle.

Si tu préfères le créer toi-même : File → New → New Project → Empty Activity, 
Name `CampusConnect`, Package `com.campusconnect.app`, Kotlin, Min SDK API 26, Kotlin DSL.

> Le package doit être exactement `com.campusconnect.app` : il sera utilisé à l'étape 2 pour Firebase.

## 1.4 Créer un émulateur
Device Manager → Create Device → Pixel 8 → image système API 34 (ou 36) avec Google Play → Finish.
Ou utilise un vrai téléphone : Numéro de build ×7 → Options pour les développeurs → Débogage USB.

## 1.5 Structure des packages (déjà créée)
```
com.campusconnect.app
├── MainActivity.kt
├── data/            (vide, rempli aux étapes 4 et 6)
├── notifications/   (vide, rempli à l'étape 9)
└── ui/theme/        (Color.kt, Type.kt, Theme.kt)
```

## 1.6 Tester
Lance ▶ Run 'app' : l'écran affiche « CampusConnect — Environnement prêt ✅ ».

## 1.7 Git (recommandé)
```bash
git init
git add .
git commit -m "Etape 1 : projet CampusConnect initialisé"
```

## Fichiers ajoutés / modifiés dans cette étape
- Structure Gradle : `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`,
  `gradle/libs.versions.toml`, wrapper Gradle 8.13, `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/res/` : textes, thème, couleurs, icône adaptative
- `MainActivity.kt` (écran de test) et `ui/theme/` (thème Material 3 clair/sombre)

## Checklist de validation
- [ ] Android Studio installé et SDK téléchargé
- [ ] Projet ouvert et synchronisé sans erreur
- [ ] Émulateur (ou téléphone) fonctionnel
- [ ] L'écran « Environnement prêt ✅ » s'affiche

## Problèmes fréquents
- **Sync Gradle en échec** : vérifie ta connexion, puis File → Sync Project with Gradle Files. 
  Sinon File → Invalidate Caches → Invalidate and Restart.
- **« SDK location not found »** : File → Project Structure → SDK Location.
- **Émulateur lent** : active la virtualisation (VT-x / AMD-V) dans le BIOS, ou utilise un vrai téléphone.
- **« compileSdk 36 introuvable »** : installe Android 16 (API 36) dans le SDK Manager.

## Prochaine étape
Étape 2 : création du projet Firebase et ajout de `google-services.json`.
