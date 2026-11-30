# Guide de validation réelle — Windows PowerShell

> **Règle :** tant que `assembleDebug` n'a pas réussi *chez vous*, le projet n'est pas « compilable ». Chaque étape ci-dessous dit quoi constater et quoi me renvoyer. Ne modifiez rien « au hasard » : copiez l'erreur, je corrige uniquement ce qu'elle prouve.
> Toutes les commandes se tapent dans **PowerShell** (pas CMD). Prérequis : Windows 10/11, ~15 Go libres, accès Internet.

## 0. Préparer le dossier
```powershell
# Décompressez CampusConnect-migration-lot5-v17.zip (clic droit > Extraire tout), puis :
cd C:\dev\CampusConnect-main          # adaptez le chemin ; évitez les chemins très longs ou avec espaces
Get-ChildItem                         # vous devez voir gradlew.bat, app, functions, settings.gradle.kts
```
Conservez l'archive d'origine intacte : c'est votre retour arrière.

## 1. Java 17 et Android SDK
### 1.1 Java 17 (JDK Temurin)
```powershell
winget install --id EclipseAdoptium.Temurin.17.JDK -e
# Fermez puis rouvrez PowerShell, puis :
java -version                          # doit afficher 17.x
```
Si `java -version` affiche une autre version ou rien :
```powershell
$jdk = (Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory | Where-Object Name -like 'jdk-17*' | Select-Object -First 1).FullName
[Environment]::SetEnvironmentVariable('JAVA_HOME', $jdk, 'User')
[Environment]::SetEnvironmentVariable('Path', "$jdk\bin;" + [Environment]::GetEnvironmentVariable('Path','User'), 'User')
# rouvrez PowerShell
```
### 1.2 Android Studio + SDK (méthode la plus simple)
```powershell
winget install --id Google.AndroidStudio -e
```
Lancez Android Studio une fois → assistant « Standard » → il installe le SDK (par défaut `C:\Users\<vous>\AppData\Local\Android\Sdk`).
Puis **SDK Manager** (More Actions > SDK Manager) → onglet *SDK Platforms* : cochez **Android 16 (API 36)** ; onglet *SDK Tools* : cochez **Android SDK Build-Tools**, **Platform-Tools**, **Android Emulator**, **Command-line Tools (latest)** → Apply.
### 1.3 Variables d'environnement et licences
```powershell
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
[Environment]::SetEnvironmentVariable('ANDROID_HOME', $sdk, 'User')
[Environment]::SetEnvironmentVariable('Path', "$sdk\platform-tools;$sdk\cmdline-tools\latest\bin;" + [Environment]::GetEnvironmentVariable('Path','User'), 'User')
# rouvrez PowerShell
adb --version
sdkmanager --licenses                   # répondre y à chaque question
sdkmanager --list_installed             # doit lister platforms;android-36 et build-tools
```
### 1.4 Dire à Gradle où est le SDK
```powershell
cd C:\dev\CampusConnect-main
$p = ($env:ANDROID_HOME -replace '\\','\\' -replace ':','\:')
"sdk.dir=$p" | Set-Content local.properties -Encoding ASCII
Get-Content local.properties            # ex. sdk.dir=C\:\\Users\\vous\\AppData\\Local\\Android\\Sdk
```
(`local.properties` est propre à votre machine, ne le partagez pas.)
### 1.5 Firebase : `google-services.json`
Console Firebase > votre projet > Paramètres > Applications Android, identifiant **`com.campusconnect.app`** → téléchargez `google-services.json` → placez-le dans `app\google-services.json`. Sans lui, le build passe mais Firebase est inactif (connexion impossible).

## 2. Vérifier Gradle et les dépendances
```powershell
.\gradlew.bat --version                 # télécharge Gradle 8.14.7 (1re fois), doit afficher JVM 17
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath > deps.txt
Select-String -Path deps.txt -Pattern "FAILED|Could not resolve" | Select-Object -First 10   # doit être vide
Select-String -Path deps.txt -Pattern "androidx.activity:activity|okhttp3|kotlin-stdlib" | Select-Object -First 10
```
Derrière un proxy d'entreprise : ajoutez dans `%USERPROFILE%\.gradle\gradle.properties` `systemProp.https.proxyHost=…` et `systemProp.https.proxyPort=…`.

## 3. Build, tests, lint (réels)
Tout d'un coup, avec rapport automatique :
```powershell
powershell -ExecutionPolicy Bypass -File .\_migration\build_and_test.ps1
```
Il écrit `_migration\build_report.txt` (résultat de chaque étape + tableau OK/ECHEC). Ou à la main :
```powershell
.\gradlew.bat assembleDebug --stacktrace           # APK : app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat testDebugUnitTest --stacktrace       # rapport : app\build\reports\tests\testDebugUnitTest\index.html
.\gradlew.bat lint                                  # rapport : app\build\reports\lint-results-debug.html
```
**Critères de succès :** `BUILD SUCCESSFUL` pour chaque commande. Un lint avec avertissements n'est pas un échec ; des *erreurs* lint le sont.

## 4. Corriger les erreurs réelles
1. `Copy-Item -Recurse . ..\CampusConnect-avant-corrections` (sauvegarde).
2. Ne gardez que les **premières** lignes `e: `/`error:`/`> Could not resolve` : `Select-String -Path _migration\build_report.txt -Pattern "error:|FAILED|Could not resolve" | Select-Object -First 30`.
3. Renvoyez-moi `_migration\build_report.txt` (+ `app\build\reports\lint-results-debug.txt` si lint échoue). Je corrige fichier par fichier et vous renvoie un ZIP ; relancez l'étape 3.
Suspects probables (hypothèses, pas des constats) : artefact transitif manquant (ex. `okhttp`), attributs de style Material 1.12, signatures Navigation, `FirebaseFunctionsException.getDetails()`, ressources AAPT2. Boucle : corriger → relancer → jusqu'à `BUILD SUCCESSFUL` partout.

## 5. Tester sur émulateur ou téléphone
**Émulateur :** Android Studio > Device Manager > Create device (Pixel) avec une image **« Google APIs » ou « Google Play »** (Firebase Messaging l'exige), API 34 à 36 → démarrer.
**Téléphone :** Options pour développeurs > Débogage USB ; `adb devices` doit lister l'appareil *authorized*.
```powershell
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.campusconnect.app/.MainActivity
adb logcat -c; adb logcat "*:E" | Select-String "campusconnect|AndroidRuntime|FATAL"    # Ctrl+C pour arrêter
```
**App Check (build debug) :** au 1er lancement, `adb logcat | Select-String DebugAppCheckProvider` donne un jeton → Firebase > App Check > Apps > *Gérer les jetons de debug* → l'ajouter. Sans cela, si `ENFORCE_APP_CHECK=true` côté Functions, les appels sont refusés.
**Test des 19 routes** (connecté, par lien profond ; remplacez `ID`) :
```powershell
$routes = 'home','profile','events','schedule','rides','jobs','ai','notifications','chat','chat/general','chat/new','announcements','admin',
          'event/ID','event/ID/participants','event/ID/scan','conversation/ID','job_detail/ID','announcement/ID'
foreach ($r in $routes) { "-> $r"; adb shell am start -a android.intent.action.VIEW -d "campusconnect://app/$r" com.campusconnect.app; Start-Sleep 3 }
```
Pour chacune : l'écran s'ouvre sans crash (`adb logcat "*:E"`), bouton retour OK.
**Check-list à cocher et à me renvoyer :** inscription/connexion/déconnexion/reconnexion · rôles (étudiant/admin) · profil (modification, photo) · événements (inscription, QR, scanner avec permission caméra et refus) · planning (cours/examens) · covoiturage · offres (favori, candidature) · chat général et conversation privée · notification → bonne conversation (appli ouverte, en arrière-plan, fermée) · badges Messages/Notifications · Admin (utilisateurs, audit) · mode sombre · langue arabe (RTL : Paramètres > Langue) · rotation · tablette (émulateur 10"). Capturez les écrans : `adb exec-out screencap -p > capture_home.png`.

## 6. Firebase et Cloud Functions
```powershell
winget install --id OpenJS.NodeJS -e            # le projet exige Node 22 : node -v doit afficher v22.x
npm install -g firebase-tools
firebase login
cd functions; npm install; npm test; cd ..      # 5 fichiers de tests, tous doivent passer
firebase use                                     # vérifie le projet (.firebaserc)
```
**Assistant IA (Gemini) — prérequis :** projet en forfait **Blaze** ; puis
```powershell
firebase functions:secrets:set GEMINI_API_KEY       # collez la clé (Google AI Studio) ; jamais dans l'app ni dans Git
firebase deploy --only functions,firestore:rules,storage
```
Créez dans Firestore des documents validés dans `faq` (champs `question`, `answer`, option `questionAr`, `answerAr`, `topic`) ; sans eux le serveur répond `NO_SOURCE`. `adminServices` sert aux orientations. Option : `GEMINI_MODEL` (défaut `gemini-2.5-flash`).
Test réel : dans l'appli (connecté) → Assistant → poser une question couverte par une FAQ ; vérifiez la réponse + la source, puis l'historique dans Firestore `users/<uid>/assistantChats`, puis le message d'erreur en mode avion. Journal côté serveur : `firebase functions:log --only askAssistant`.
Notifications (FCM) : appareil avec Google Play services ; autorisez les notifications (Android 13+) ; déclenchez un message depuis un autre compte.
Optionnel local : `firebase emulators:start --only firestore` (voir `firebase.json`).

## 7. Mettre à jour les documents
```powershell
Get-Content _migration\build_report.txt | Select-Object -Last 25      # résumé réel
```
Puis : 1) joignez-moi `build_report.txt`, les captures et la check-list ; 2) je mets à jour `PROJECT_PROGRESS.md` et `NEXT_SESSION.md` **uniquement** avec ce qui est prouvé. Pour le faire vous-même, ajoutez en tête de `PROJECT_PROGRESS.md` : date, commandes lancées, `BUILD SUCCESSFUL`/`FAILED` mot pour mot, tests passés/échoués (nombres du rapport HTML), ce qui n'a pas été testé.
Sauvegarde : `Compress-Archive -Path .\* -DestinationPath ..\CampusConnect-apres-validation.zip` puis `Expand-Archive` dans un dossier temporaire pour contrôler (équivalent de `unzip -t`).

## Décision finale (à ne prendre qu'avec des preuves)
**A — validé techniquement** seulement si : `assembleDebug`, `testDebugUnitTest` et `lint` = SUCCESS, l'appli démarre sur appareil, les 19 routes s'ouvrent, et la check-list est cochée. Sinon **B**, avec la liste des échecs.
