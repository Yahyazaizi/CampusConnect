# NEXT_SESSION — reprise après la v18

**Session v18 (30/11/2026) :** build Android toujours IMPOSSIBLE (pas de Gradle/SDK/Maven/`javac` dans le bac à sable).
- **Testé réellement :** `functions` : `npm install` (le `node_modules` fourni était incomplet : `firebase-functions/v2/https` introuvable) puis `npm test` → **203 tests OK**.
- **Vérifié statiquement :** 19 destinations de `nav_graph.xml` (classe Fragment existante, arguments `id` lus par le code, liens profonds cohérents avec `Routes.java`), `check_gradle_catalog.py` (aucune anomalie).
- **Corrigé :** commentaire périmé de `nav_graph.xml` ; README (stack Java/Vues, état de validation) ; `_migration/build_and_test.ps1` réécrit (encodage UTF-8 unique — `Tee-Object -Append` mélangeait UTF-16/UTF-8 sous PowerShell 5.1 —, `npm.cmd`, `lintDebug`, journal complet par étape dans `_migration\logs`, code de sortie réel) : **non exécuté, non testé sous Windows**.
- **NON fait (faute d'environnement) :** refonte UI/UX, captures d'écran, APK, vérification à l'exécution de Firebase/FCM/Storage/QR/IA. Aucune modification de design n'a été faite : un redesign non compilé ni rendu serait du code non vérifié.

---
## Historique (sessions précédentes)

**Session v17 :** guide Windows `docs/GUIDE_VALIDATION_WINDOWS.md` + `_migration/build_and_test.ps1` (non exécuté). À la reprise : exiger `build_report.txt` réel avant toute correction ; ne modifier le code que sur preuve d'erreur.

**Session v16 :** gradlew/npm/lint retentés → bloqués (proxy 403 sur services.gradle.org, Maven, npm ; pas d'Android SDK). Détails : PROJECT_PROGRESS n°16. Nouveau : `_migration/build_and_test.sh` (lance contrôles + assembleDebug + testDebugUnitTest + lint + assembleRelease + npm install/test et écrit `_migration/build_report.txt`). Si `okhttp3` est introuvable au build : ajouter `com.squareup.okhttp3:okhttp:4.12.0` au catalogue et à `app/build.gradle.kts`.


Archive de départ : `CampusConnect-migration-lot5-v15.zip`. Ne jamais modifier/écraser v13, v14, v15.
État : 0 fichier Kotlin dans `app/src`, 0 plugin/dépendance Compose/Kotlin dans Gradle. Les 28 anciens `.kt` sont archivés en `.txt` dans `_migration/kotlin_originaux_lot5/`.

## À faire (dans cet ordre) — machine AVEC accès Maven Central, Google Maven, plugins.gradle.org, services.gradle.org, et Android SDK
1. `chmod +x gradlew && ./gradlew assembleDebug testDebugUnitTest`  (jamais réussi à ce jour).
2. Corriger les erreurs, par ordre probable : (a) dépendance transitive perdue (ex. classe `androidx.*` introuvable → ajouter l'artefact dans `gradle/libs.versions.toml` + `app/build.gradle.kts`) ; (b) attributs de style Material 1.12.0 / signatures Navigation écrits de mémoire ; (c) `FirebaseFunctionsException.getDetails()`.
3. `./gradlew assembleRelease` (R8) : vérifier `proguard-rules.pro` (règle `Continuation` retirée volontairement).
4. Essai sur appareil : connexion, 19 routes, scanner QR, notification → conversation, clair/sombre, arabe RTL, tablette.
5. `cd functions && npm install && npm test` ; déploiement Functions + secret `GEMINI_API_KEY` + documents `faq`.
6. Optionnel (accord utilisateur) : supprimer `LocalAssistantEngine`/`AssistantContent`, ressources inutilisées (1 string, 15 couleurs, 1 drawable, 3 layouts), anciens dossiers d'archives Kotlin.

## Si le build réel échoue sur Gradle/dépendances à cause de ce Lot
Retour arrière partiel : remettre `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `app/proguard-rules.pro` depuis la v14 (aucun `.kt` n'est nécessaire à la compilation : le Java est autonome).

## Vérifications JVM (sans Android) à relancer après toute modification
```
python3 -I _migration/verification_jvm/check_ui.py
python3 -I _migration/verification_jvm/check_gradle_catalog.py
JUNIT_CP=<junit-4.13.2.jar>:<hamcrest-core-1.3.jar> bash _migration/verification_jvm/run.sh   # 234 + Lot2/3/AI
```
(Jars JUnit disponibles dans `<gradle>/lib/`.) Ces contrôles utilisent des stubs : ils ne remplacent pas le build.
