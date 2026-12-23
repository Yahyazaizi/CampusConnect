# PROJECT_PROGRESS — Migration CampusConnect Kotlin → Java 17

## ⏸ POINT DE SAUVEGARDE n°17 (30/11/2026) — GUIDE DE VALIDATION WINDOWS (documentation seulement)
Ajouts : `docs/GUIDE_VALIDATION_WINDOWS.md` (Java 17, Android SDK, Gradle, assembleDebug/testDebugUnitTest/lint, correction des erreurs, émulateur/téléphone, 19 routes par lien profond, Firebase/Functions/Gemini) et `_migration/build_and_test.ps1` (écrit `_migration/build_report.txt`). **Aucun code applicatif modifié. Le script `.ps1` n'a PAS pu être exécuté ni vérifié syntaxiquement ici (pas de PowerShell dans l'environnement).** Aucun build réel à ce jour : le projet n'est pas déclaré compilable. Décision toujours **B**.

## ⏸ POINT DE SAUVEGARDE n°16 (30/11/2026) — VALIDATION TECHNIQUE FINALE : BUILD ANDROID TOUJOURS IMPOSSIBLE ICI, RIEN N'EST VALIDÉ PAR COMPILATION
**Base : `CampusConnect-migration-lot5-v15.zip` (intacte). Livrable : `CampusConnect-migration-lot5-v16.zip` (ajoute seulement `_migration/build_and_test.sh`, ce point et `NEXT_SESSION.md`). Aucun code applicatif modifié, aucune fonctionnalité touchée.**

### Commandes réellement tentées (résultats réels)
| Commande | Résultat | Cause exacte |
|---|---|---|
| `./gradlew assembleDebug testDebugUnitTest lint` | **ÉCHEC avant toute compilation** | Le wrapper télécharge `gradle-8.14.7-bin.zip` : proxy « 403 Forbidden (no rule or network setting allows this host) » pour services.gradle.org |
| `/opt/gradle-8.14.3/bin/gradle --offline assembleDebug` | **ÉCHEC** | plugin `com.android.application:8.13.0` introuvable (dépôts Google / Maven / Gradle Plugin Portal injoignables, aucun cache) ; en outre pas d'Android SDK (`ANDROID_HOME` vide, pas de `local.properties`) |
| `cd functions && npm test` | **ÉCHEC** : 5/5 | pas de `node_modules` (`firebase-functions` absent) ; `npm install` bloqué (le proxy refuse registry.npmjs.org, npm se termine par « Exit handler never called ») |
| Accès réseau testés (curl) | tous HTTP 000 | services.gradle.org, dl.google.com, repo.maven.apache.org, plugins.gradle.org, registry.npmjs.org |
`assembleDebug`, `testDebugUnitTest`, `lint`, `assembleRelease` : **non exécutés au sens build**. Aucune sortie n'a été simulée.

### Contrôles alternatifs réellement exécutés sur v15
| Contrôle | Résultat |
|---|---|
| Zip v15 `unzip -t` | OK |
| `find` des `.kt` dans `app/src` | **0** (les `.kt` visibles ailleurs sont des dossiers d'archives hors compilation : `backup_rides_*`, `_travail_session_precedente`) |
| Références `androidx.compose`, `kotlinx`, `import kotlin` dans `app/src` | **aucune** ; `proguard-rules.pro` et manifeste sans Compose/Kotlin |
| `check_ui.py` (161 XML, 62 Java UI : XML bien formés, ressources, ids ViewBinding, `R.*`, syntaxe) | OK |
| `check_gradle_catalog.py` (26 libs, références `libs.*`, artefacts exigés par le Java) | 0 anomalie, tout artefact utilisé directement par le Java est déclaré |
| `run.sh` (JUnit Lot 1 **234 OK**, Lot 2, Lot 3 : 52, Lot 3b, AiRepository : 28) contre stubs | **OK, exit 0** |
| Imports tiers du Java vs dépendances | firebase, material, recyclerview, fragment, lifecycle, navigation, constraintlayout, zxing, retrofit : couverts. **Latent :** `okhttp3.OkHttpClient` (2 imports en `main`) n'est PAS déclaré directement : il vient transitivement de Retrofit (compile) ; `androidx.annotation` vient d'appcompat/core. À déclarer explicitement si le build réel s'en plaint. |
| Layouts : vues personnalisées | toutes couvertes (material, recyclerview, constraintlayout, fragment, core NestedScrollView, zxing `DecoratedBarcodeView`, `AvatarView` interne) |
**Limite :** ces contrôles utilisent des stubs Android/Firebase ; ils ne prouvent ni la compilation réelle, ni l'exécution, ni le rendu.

### Non vérifié (aucun service disponible)
Routes à l'exécution (19 routes seulement vérifiées statiquement), ViewBinding généré, ressources fusionnées par AAPT2, lint, R8/release, Firebase réel, notifications (FCM), scanner QR/caméra, Assistant IA/Gemini réel, clair/sombre, RTL, tablette.

### Décision : **B** — projet Java 17 + XML converti, 0 Kotlin/Compose, **mais NON validé par compilation**. Ne pas le déclarer « compilable et fonctionnel » avant un build réel.
**Prochaine action unique :** sur une machine avec réseau + Android SDK, lancer `bash _migration/build_and_test.sh` (écrit `_migration/build_report.txt`) et fournir ce rapport.

## ✅ POINT DE SAUVEGARDE n°15 (30/11/2026) — LOT 5 EXÉCUTÉ : 0 Kotlin, 0 Compose dans le projet actif — BUILD ANDROID NON VALIDÉ
**Base : `CampusConnect-migration-lot4-v14-preparation-lot5.zip` (v13 et v14 non modifiées). Livrable : `CampusConnect-migration-lot5-v15.zip`.**

### Constat à la reprise
Les 28 `.kt` restants n'avaient **rien à convertir** : c'étaient les anciens écrans/composants Compose déjà remplacés au Lot 4 (20 `*Fragment.java` + dialogues + layouts XML, `view_*` pour logo/états/avatar) et le « pont » Kotlin dont chaque symbole a un équivalent Java (`EventMessages.eventActionMessage`, `FirebaseErrors.toFrenchMessage`, `ui/EventUi.java`, `EmailVerificationBanner.java`, `Role.java`…). Aucun nouveau code Java n'a donc été écrit pour le Lot 5 : la migration consistait à retirer ce code mort après vérification.

### Actions réalisées
| Étape | Action | Résultat |
|---|---|---|
| 2 | 18 fichiers (17 écrans Compose + `Theme.kt`) retirés de `app/src` | check_ui OK ; JVM OK |
| 3 | 6 fichiers (`EventUi.kt`, `ScheduleDialogs.kt`, `StateViews.kt`, `EmsiLogo.kt`, `Shape.kt`, `Type.kt`) | idem |
| 4 | 4 fichiers (`KotlinBridge.kt`, `ChatComponents.kt`, `Color.kt`, `ProfileScreen.kt`) → **0 `.kt` dans `app/src`** | idem |
| 5 | Gradle : `app/build.gradle.kts` + `build.gradle.kts` = fichiers `.cible` ; retirés : plugins `kotlin.android`/`kotlin.compose`, bloc `kotlin {}`, `compose = true`, BOM Compose + 7 libs Compose, `core-ktx`, `activity-compose`, `coroutines-play-services`, `compose-ui-tooling` ; catalogue purgé (13 libs, 2 plugins, 5 versions) ; `coreKtx` renommé `core` ; `kotlin.code.style` retiré ; règle ProGuard `kotlin.coroutines.Continuation` retirée (`CampusApi` est Java, sans `suspend`) | `check_gradle_catalog.py` : 26 références, **0 anomalie** |
Les originaux sont **archivés** (suffixe `.txt`, hors compilation) dans `_migration/kotlin_originaux_lot5/` ; retour arrière = v14 intacte, ou décompresser l'archive. Anciens dossiers d'archives Kotlin (`_migration/kotlin_originaux_lot1..4`, `_travail_session_precedente`, `backup_rides_*`) : **hors `app/src`, jamais compilés**.

### Contrôles réellement exécutés après chaque vague et à la fin
`check_ui.py` : OK (161 XML, 62 Java) · JUnit Lot 1 : **234 OK** · Lot 2, Lot 3 (52), Lot 3b, AiRepository (28) : OK (contre stubs) · `check_gradle_catalog.py` : 0 anomalie · `find app/src -name '*.kt'` : **0** · grep `kotlin|compose` dans Gradle/Java/XML actifs : plus que des commentaires.

### ❌ NON VALIDÉ (honnêtement)
- **`./gradlew assembleDebug` / `testDebugUnitTest` : JAMAIS réussis.** Constaté de nouveau : le wrapper échoue (403 proxy sur `services.gradle.org`) ; Gradle local `--offline` : « Plugin com.android.application 8.13.0 was not found » ; Maven Central, Google Maven, plugins.gradle.org bloqués ; pas d'Android SDK.
- Le retrait des plugins Kotlin/Compose et des dépendances est donc **le premier changement Gradle jamais résolu pour de vrai** : seul un build sur machine avec réseau le confirme.
- Aucun test sur appareil/émulateur, aucune comparaison visuelle, Firebase/Gemini non testés réellement.
- `NewsRepositoryTest` (8 tests) non rejoué.
**Risques à surveiller au 1er build :** (1) un import Java qui reposait sur une dépendance transitive de Compose/core-ktx (audit statique : aucun) ; (2) `android.nonTransitiveRClass`/AGP sans plugin Kotlin (normal pour un projet Java) ; (3) tous les risques d'API écrits de mémoire du point n°9/11.
**Prochaine action : voir `NEXT_SESSION.md`.**

---
## ⏸ POINT DE SAUVEGARDE n°14 (30/11/2026) — PRÉPARATION DU LOT 5 (rien supprimé, Lot 5 NON commencé)
**Base : `CampusConnect-migration-lot4-v13.zip` = sauvegarde officielle (non modifiée).** Cette version = v13 + ajouts de préparation uniquement.

| Contrôle exécuté dans cette session | Résultat réel |
|---|---|
| Kotlin restant | **28 fichiers / 5 812 lignes** (18 écrans+thème, 6 composants, 4 « pont/dépendances ») |
| Java → Kotlin | **0** symbole défini seulement en Kotlin référencé par le code Java ; 0 import `kotlin*`/`kotlinx*`/`compose` dans le Java |
| Dépendances entre les 28 `.kt` | graphe calculé : 4 vagues ; `ProfileScreen.kt` (`Role.label()`), `KotlinBridge.kt`, `Color.kt` à supprimer en dernier |
| JUnit (JVM, logique pure) | **234 tests OK** (21 classes). `NewsRepositoryTest` (8 tests) : non rejoué (OkHttp/Retrofit/MockWebServer absents) |
| Ressources inutilisées | 1 string, 15 couleurs, 1 drawable, 3 layouts (recoupe l'inventaire) — **conservées** |
| Catalogue Gradle (`check_gradle_catalog.py`, nouveau) | avant : 4 artefacts exigés par le Java non déclarés ; **après : aucun**, 0 anomalie |
| Fichiers Gradle cibles du Lot 5 (proposés, non appliqués) | `app`: 26 références, 0 anomalie |
| `lot5_wave.sh` | syntaxe OK ; 18+6+4 = 28 fichiers ; **refuse** de supprimer sans confirmation (code 3) — testé |
| `./gradlew assembleDebug testDebugUnitTest` | **toujours JAMAIS exécuté** (pas de réseau Gradle/Maven/SDK dans l'environnement) |

**Priorité traitée — `androidx.activity` :** utilisé directement par `MainActivity`, `AdminFragment`, `EventScannerFragment`, `ProfileFragment`, mais fourni seulement via `activity-compose`. Ajout **explicite** (additif) de `androidx.activity:activity:1.10.1`, `androidx.core:core`, `lifecycle-viewmodel`, `lifecycle-runtime` aux **mêmes versions que celles résolues aujourd'hui** → aucun changement de comportement attendu ; retirer Compose ne les fera plus rétrograder. **Non validé par un build.**

**Documents :** `_migration/lot5/PLAN_LOT5.md` (étapes, portes, retour arrière), `app/root.build.gradle.kts.cible`, `lot5_wave.sh`.
**Prochaine action :** lancer le build Gradle (porte 0), puis accord explicite pour l'étape 2.

---

## ⏸ POINT DE SAUVEGARDE n°13 (30/11/2026) — AUDIT FINAL LOT 4 (mission « audit complet et validation »)
**DÉCISION : B — Lot 4 converti (22/22), vérifié statiquement et en JVM ; validation technique INCOMPLÈTE.** Lot 5 NON commencé, rien supprimé.
**Blocages précis :** (1) `./gradlew assembleDebug` / `testDebugUnitTest` : le wrapper échoue au téléchargement de la distribution Gradle (403 proxy) ; avec le Gradle local (`/opt/gradle-8.14.3 --offline`) : « Plugin com.android.application 8.13.0 was not found » (aucun cache) ; de toute façon pas d'Android SDK ; (2) `cd functions && npm test` : 5/5 fichiers échouent faute de `firebase-functions`/`firebase-admin` (pas de `node_modules`, npm bloqué) ; (3) aucun émulateur/capture ; (4) Gemini/Firebase non joignables, ni clé, ni `google-services.json`.
**Actions nécessaires avant Lot 5 :** build Gradle vert sur machine avec réseau → tests → essai sur appareil (connexion, 19 routes, scanner caméra, notification → conversation, déconnexion/reconnexion, clair/sombre, arabe RTL, tablette) → déploiement Functions + `GEMINI_API_KEY` + FAQ → accord de l'utilisateur.

### Contrôles exécutés dans cette session (résultats réels)
| Contrôle | Résultat |
|---|---|
| `gradlew assembleDebug`, `gradlew testDebugUnitTest` | **ÉCHEC d'environnement** (téléchargement bloqué / plugin AGP introuvable) — **non exécutés au sens build** |
| `npm test` (functions) tel quel | **ÉCHEC d'environnement** : 5/5 fichiers, `Cannot find module 'firebase-functions/v2/https'` |
| Tests serveur avec module de remplacement `HttpsError` (NODE_PATH) | **203/203** (admin 64, chat 11, events 41, rides 55, assistant 32) — *avec un faux module, pas le vrai SDK* |
| JUnit Lot 1 (junit 4.13.2 du dossier lib de Gradle) | **234 OK** |
| Lot 2 (repositories) / Lot 3 (ViewModels, 52 contrôles) / **AiRepository (28)** contre stubs | **OK** |
| `check_ui.py` : XML bien formés, ressources, ids ViewBinding, `R.*`, syntaxe Java | **OK** (161 XML, 62 Java) |
| Appels Java → classes de l'appli (ViewModels, dépôts, modèles) | 0 symbole inexistant (javac contre stubs ; reste du bruit = types Android) |
| **Parité Compose → Java** : membres de ViewModel utilisés par chaque `*Screen.kt` retrouvés dans le Java correspondant | **20 écrans, 0 manquant** (4 faux positifs du Profil : bannière e-mail dans `EmailVerificationBanner`) ; Admin : 33/33 |
| Navigation : 19 routes + liens sortants des 8 écrans émetteurs (Home 11, Jobs, Notifications 4, Annonces, Événements, Détail événement 2, Conversations 3, Nouvelle conversation) | **0 manquant** |
| Manifeste : INTERNET, CAMERA (+ `uses-feature` non requis), POST_NOTIFICATIONS, `supportsRtl` ; scanner : demande + refus définitif gérés ; `MainActivity` : demande POST_NOTIFICATIONS | présents |
| Dépendances Gradle vs imports Java/widgets de layout | tout couvert |
**Limite de la parité :** elle prouve que chaque membre de ViewModel utilisé par Compose est *utilisé* côté Java, pas que le comportement est identique (ni que le rendu l'est). Les textes visibles n'ont pas pu être comparés automatiquement de façon fiable.
**Assistant IA (confirmé par lecture du code) :** `AiRepository.askTask` → callable `askAssistant` ; aucun `LocalAssistantEngine` appelé, aucun compteur 999 ; clé uniquement côté serveur (secret `GEMINI_API_KEY`). **Gemini réel NON testé.** Production : Blaze + `GEMINI_API_KEY` + déploiement Functions + documents `faq` validés (voir n°9).
**Inventaire Lot 5 :** `_migration/LOT5_INVENTAIRE.md` (28 `.kt` / 5 812 lignes, dépendances Compose, risque n°1 = `androidx.activity` fourni par `activity-compose`, ressources inutilisées, doublons).

## ⏸ POINT DE SAUVEGARDE n°12 (30/11/2026) — couleur d'erreur du mode sombre (violet → rouge EMSI-cohérent)
Décision validée par l'utilisateur : le violet d'origine (`ErrorDark` #A855F7, `OnErrorDark` #4C1D95) est remplacé, pour rester dans la même famille rouge que le mode clair (#DC2626).
| Rôle (sombre) | Avant | Après |
|---|---|---|
| `colorError` / `error_dark` | #A855F7 | **#F87171** |
| `colorOnError` / `on_error_dark` | #4C1D95 | **#450A0A** |
| `colorErrorContainer` / `error_container_dark` | #4A1515 | **#450A0A** |
| `colorOnErrorContainer` | #FEE2E2 | #FEE2E2 (inchangé) |
Modifié : `values/colors.xml`, `ui/theme/Color.kt` (thème Compose d'origine, gardé synchronisé jusqu'au Lot 5). `values-night/themes_views.xml` n'a pas changé (il référence ces couleurs).
**Composants concernés vérifiés** (tous pilotés par attributs de thème, donc suivent automatiquement) : textes d'erreur (Admin, Annonces, Nouvelle conversation, Participants, état d'erreur + icône `view_error_state`), pastilles de la barre du bas (`BadgeDrawable` = colorError/colorOnError), compteur « n nouvelles » (`bg_pill_error`), icônes de notification d'erreur, carte « annonce urgente » (Accueil, Annonces), alertes de l'Assistant (`fragment_assistant`), cartes d'erreur du planning, puces d'événements.
**Un vrai défaut trouvé et corrigé** : le bandeau de retour du **scanner d'événements** affichait du texte/icône **blanc fixe** sur `colorError` ; avec #F87171 cela ne ferait que 2,8:1. `EventScannerFragment` applique maintenant `colorOnError` (texte + icône) sur le fond d'erreur (blanc conservé sur vert/orange). Clair : `colorOnError` = blanc → rendu identique.
**Contrastes recalculés** (WCAG, calcul exact) — sombre : erreur sur surface **6,30:1**, sur fond 6,86:1, sur surfaceVariant 5,15:1, texte sur fond d'erreur **5,84:1**, texte sur conteneur 13,22:1, erreur sur son conteneur 5,84:1 → **tout ≥ 4,5:1**. (Correction d'une estimation antérieure : #F87171 sur #450A0A fait **5,84:1**, pas « ≥ 7:1 ».) Clair (inchangé, valeurs d'origine) : erreur sur surface 4,83:1 ; deux paires légèrement sous 4,5:1 : erreur sur `surfaceVariant` 4,41:1 et erreur sur son conteneur 3,95:1 — à ajuster seulement si vous le souhaitez (ex. #B91C1C).
**Non vérifié à l'écran** (aucune capture possible : pas d'émulateur ; voir n°11). `check_ui.py` : OK (161 XML, 62 Java). Build Gradle toujours non exécuté. **Lot 5 : NON commencé.**

## ⏸ POINT DE SAUVEGARDE n°11 (30/11/2026) — suite design + préparation du build (limites de l'environnement)
**Limites constatées (vérifiées, pas supposées) :** pas d'Android SDK, pas d'émulateur ni `aapt2` ; le proxy répond 403 « no rule or network setting allows this host » pour `repo.maven.apache.org`, `maven.google.com`, `dl.google.com`, `services.gradle.org`, `plugins.gradle.org`, `registry.npmjs.org` et `generativelanguage.googleapis.com` (GitHub est autorisé). Conséquences :
- **aucune capture d'écran réelle** n'a pu être produite → **aucune retouche visuelle écran par écran n'a été faite** (Home, Profil, Événements, Offres, Chat, Notifications, Admin ne sont améliorés que par les styles communs du point n°9) ;
- `./gradlew assembleDebug` / `testDebugUnitTest` : **non exécutables ici** ;
- **Assistant Gemini : non testé en réel** (aucune clé, aucun accès réseau, pas de `google-services.json` ni de `functions/.env` dans l'archive).

**Audit objectif du design (calculé, sans rendu)** :
- Contrastes WCAG 2.x sur les paires de rôles du thème : **clair : 13/14 OK** ; **sombre : 11/14 OK**. Échecs : `colorOutline` sur surface (clair 1,23:1, sombre 1,50:1 ; sert de filet décoratif, tolérable ; mais pas pour un composant interactif) et, **en sombre, `colorError` #A855F7 (violet) sur surface = 4,40:1 et `colorOnError` #4C1D95 sur `colorError` = 2,77:1** (texte des pastilles/erreurs en mode sombre).
  Ces couleurs violettes viennent de `Color.kt` d'origine (`ErrorDark`/`OnErrorDark`) : **non modifiées** (identité d'origine) — décision à prendre : ex. `#F87171` sur `#450A0A` (≥ 7:1) en sombre.
- **Corrigé** : trait des boutons « outlined » (`Widget.Campus.Button.Outlined`) : `colorOutline` (1,2:1) → `colorPrimary` (vert EMSI : 6,9:1 clair / 10:1 sombre).
- **Responsive** : `activity_main.xml` est désormais un `ConstraintLayout` ; le contenu est centré et limité à **840 dp** (`layout_constraintWidth_max`) : aucun changement sous 840 dp (téléphones), colonne centrée sur tablettes/pliables. Barre du bas masquée (GONE) : le contenu descend jusqu'au bas. **Non vérifié à l'écran.** Aucun `layout-sw600dp`/`layout-land` spécifique n'existe encore.
- RTL : **0** `marginLeft/Right`, `paddingLeft/Right`, `gravity left/right` dans les layouts (OK pour l'arabe) ; `textSize` en dp : 0 ; cible cliquable < 48 dp : 0 (faux positif `0dp` pondéré).
- Accessibilité : les boutons-icônes de l'assistant reçoivent leur `contentDescription` par le code (localisée FR/AR) — vérifié, pas de manque réel.
- 44 couleurs en dur (surtout `#FF000000` des icônes vectorielles, teintées à l'usage) ; à revoir en sombre : `item_job.xml` (`#16A34A`), `fragment_job_detail.xml` (`#66808080`).

**Préparation du build (audit statique)** : chaque import Java / widget de layout est couvert par une dépendance de `app/build.gradle.kts` (material 1.12.0, appcompat, fragment, navigation-fragment/ui 2.8.5, recyclerview, constraintlayout, swiperefreshlayout, firebase-functions/auth/firestore/messaging/storage via BOM 33.8.0, zxing, retrofit+gson ; `androidx.activity.EdgeToEdge` via `activity-compose` 1.10.1). `viewBinding = true` activé ; plugin `kotlin.compose` + `compose = true` **toujours actifs** (Lot 5 les retirera). Fonction serveur : `askAssistant` bien exportée (`functions/index.js`, secret `GEMINI_API_KEY`, région par défaut us-central1 = celle de `FirebaseFunctions.getInstance()`).

**À faire sur une machine avec accès réseau (dans cet ordre)** :
1. `./gradlew assembleDebug` → corriger les erreurs (attendues : attributs de style Material, `getDetails()`, signatures Navigation écrites de mémoire) ; 2. `./gradlew testDebugUnitTest` (234 tests Lot 1 attendus verts) ; 3. captures clair/sombre de chaque écran (téléphone 360 dp, tablette 800 dp, arabe/RTL) puis retouches de design ;
4. `cd functions && npm install && npm test` ; `firebase functions:secrets:set GEMINI_API_KEY` ; `firebase deploy --only functions,firestore:rules` ; ajouter des documents validés dans `faq` ; tester une vraie question dans l'appli (réponse sourcée, puis hors ligne, puis limite 3 s).
**Lot 5 : NON commencé.**

## 💾 SAUVEGARDE COMPLÈTE (30/11/2026) — archive `CampusConnect-migration-lot4-sauvegarde-v10.zip`
Contenu identique au point n°9 (aucun fichier supprimé, Lot 5 non commencé). Fichiers modifiés depuis la v8 : `data/AiRepository.java` (appel réel de la callable `askAssistant`), `MainActivity.java`, `ui/Routes.java`, `ui/AdminFragment.java`, `ui/PendingNavigation.java`, `AndroidManifest.xml`, `values{,-night}/themes_views.xml`, `values/styles_campus.xml`, `values/strings.xml`, `color/nav_item_color.xml`, `anim/nav_*.xml`, `layout/activity_main.xml`, `menu/bottom_nav.xml`, 44 layouts restylés, `_migration/verification_jvm/{run.sh,check_ui.py,tests/Lot4AiTest.java,stubs/.../functions/*}`.
**Tâches restantes** : (1) build réel `./gradlew assembleDebug testDebugUnitTest` (jamais exécuté : Gradle/SDK inaccessibles ici) ; (2) déployer Functions + secret `GEMINI_API_KEY` + documents `faq` (voir n°9) ; (3) validation visuelle clair/sombre et sur différentes tailles d'écran ; (4) amélioration design des écrans Home/Profil/Événements/Offres/Chat/Notifications au-delà des styles communs (non rendue, à faire avec captures) ; (5) Lot 5 uniquement sur votre accord.

## ⏸ POINT DE SAUVEGARDE n°9 (session du 29/11/2026, base = zip v8) — audit Lot 4, design, Assistant IA réel
**Statut honnête du Lot 4 : code converti (22/22) et vérifié STATIQUEMENT / en JVM ; NON validé par un build Android.** `./gradlew assembleDebug` et `testDebugUnitTest` n'ont **pas pu être exécutés** :
le proxy refuse `services.gradle.org` et `dl.google.com` (HTTP 403) et il n'y a pas d'Android SDK. Aucun écran n'a été rendu. Ne pas considérer le Lot 4 comme « validé » avant un build réel sur une machine avec accès Maven/Google.

### Contrôles réellement exécutés (cette session)
| Contrôle | Résultat |
|---|---|
| `check_ui.py` (XML bien formés, `@string/@color/@style/@drawable/@layout/@id`, ids ViewBinding, `R.xxx`, syntaxe Java) | **OK** — 161 XML, 62 fichiers Java |
| Routes : `nav_graph.xml` vs `MainScaffold.kt` d'origine | **19/19**, 0 manquante, 0 en trop ; tous les Fragments existent ; chaque `Routes.xxx()` a son lien profond |
| Doublons classes Java/Kotlin, ressources dupliquées, manifeste (4 classes) | aucun doublon ; manifeste cohérent |
| Appels Java→classes de l'appli (ViewModels, dépôts, modèles) : symbole inexistant ? | **0** (javac contre stubs ; seuls restent des types Android non résolus faute de SDK) |
| JUnit Lot 1 (via junit 4.13.2 du dossier lib de Gradle) | **234 tests OK** |
| Lot 2 (repositories) + Lot 3 (ViewModels, 52 contrôles) contre stubs | **OK** |
| **Lot4AiTest** (nouveau) : `AiRepository` contre un serveur simulé | **28 contrôles OK** |
| `functions/test/assistant.test.js` (serveur de l'assistant) | **32/32 OK** — avec un module de remplacement minimal pour `HttpsError` (le paquet `firebase-functions` n'est pas installé, pas de réseau) |
| `./gradlew assembleDebug`, `testDebugUnitTest` | **NON EXÉCUTÉS** (réseau/SDK) |
| Firebase réel (Auth, Firestore, Functions, FCM), Gemini réel | **NON TESTÉS** (aucun accès) |

### Assistant IA — constat et correction
- **Constat :** l'application n'appelait **aucune IA** : `AiRepository` (hérité de l'original Kotlin « Spark ») utilisait `LocalAssistantEngine` (mots-clés + textes codés en dur) et fixait `remaining = 999`. La vraie fonction serveur (`functions/assistant.js` : Gemini, quota 30/jour, 3 s entre questions, documents `faq` validés, anonymisation, historique écrit serveur) n'était pas utilisée.
- **Correction :** `AiRepository.askTask` appelle maintenant la callable **`askAssistant`** (`{question, lang, chatId?, topic?}`), lit la réponse via `AssistantParser.parseReply`, traduit les erreurs (`RATE`, `DAILY`, `PROVIDER`, `CONFIG`, réseau, session, réponse vide/non conforme) via `AssistantErrors.fromCode`. L'historique n'est plus écrit par le client (le serveur le fait). **Aucune réponse locale de repli.** `LocalAssistantEngine` reste dans le code uniquement pour ses tests JUnit existants (inutilisé par l'app ; à supprimer au Lot 5).
- **Ce qu'il faut pour que ça fonctionne réellement (rien de ceci n'est dans l'archive) :**
  1. Projet Firebase en forfait **Blaze** (les Cloud Functions ne tournent pas sur Spark) ;
  2. `cd functions && npm install` puis `firebase functions:secrets:set GEMINI_API_KEY` (clé Google AI Studio / Gemini API — **jamais dans l'app ni dans git**) ;
  3. optionnel : `functions/.env` → `GEMINI_MODEL=...` (défaut `gemini-2.5-flash` ; vérifier avec `functions/scripts/list-gemini-models.js`) ;
  4. `firebase deploy --only functions,firestore:rules` ;
  5. des documents **validés** dans la collection Firestore `faq` (`question`, `answer`, option `questionAr/answerAr/topic`) : sans eux, le serveur répond « NO_SOURCE » sans appeler le modèle (voulu : pas d'invention) ; renseigner `adminServices` pour les contacts orientés ;
  6. si App Check est imposé (`ENFORCE_APP_CHECK=true`), enregistrer l'app (SHA-256 debug/release) ; `google-services.json` du projet.
- États gérés côté UI (déjà en place) : chargement (« je réfléchis… »), erreur avec Réessayer / attente `RATE`, limite quotidienne, non configuré, hors ligne, réponse vide (message + service orienté), pas de source (service orienté), historique (liste, ouverture, suppression), FR/AR + RTL.

### Design (changements de style, SANS changement de fonctionnalité) — non rendus à l'écran
- `values/styles_campus.xml` (+ branchement dans `themes_views.xml` clair **et sombre**, qui sont deux définitions complètes) : `Widget.Campus.Card` (fond surface, filet `colorOutlineVariant`, 0 ombre, coins 16 dp), `Widget.Campus.Button`/`.Outlined` (coins 12 dp, 48 dp), `Widget.Campus.TextInputLayout` (coins 12 dp), `Widget.Campus.BottomNavigationView` (fond surface, indicateur vert clair `primaryContainer`, icône/libellé actifs en vert EMSI via `color/nav_item_color`, inactifs `onSurfaceVariant`, élévation 3 dp). 44 layouts migrés des styles Material bruts vers ces styles (cartes, boutons, champs) : appliqué d'un coup à Home, Profil, Événements, Offres, Chat, Notifications, Admin, Annonces, Auth, Planning…
- **Transitions** : `res/anim/nav_*` (fondu + glissement 6 %, 140–220 ms) appliquées à toute navigation (`Routes.go`, `goPoppingTo`, onglets, ouverture de conversation depuis une notification).
- **Tableau de bord admin** : chaque statistique = ligne libellé à gauche / valeur en gras vert EMSI à droite (au lieu d'une ligne de texte « libellé : valeur »), description d'accessibilité conservée.
- Identité EMSI inchangée (palette vert `#006837` / blanc / or, 63 couleurs déjà comparées à `Color.kt`).
- **Non fait / à valider visuellement** : captures clair + sombre, comparaison avec la version Compose, responsive (tablettes / paysage : aucun layout `sw600dp`), dialogues (restent des `MaterialAlertDialogBuilder`). Aucun test automatique ne détecte un défaut de rendu.

### Risques à valider au 1er build
1. Attributs de style Material 1.12.0 écrits de mémoire (`itemActiveIndicatorStyle`, `android:color` de l'indicateur, `strokeColor` des boutons, `boxCornerRadius*`).
2. `NavOptions.Builder.setEnterAnim/...` et animations en `%` sur des Fragments : OK en principe, à voir à l'exécution.
3. `FirebaseFunctionsException.getDetails()` (utilisé pour `details.reason`/`retryAfterSec`) : API connue, jamais compilée contre le vrai SDK.
4. Tous les risques du point n°8 (insets, clavier, onglet « aucun »).

**Lot 5 : NON commencé (en attente de votre accord).**

## ⏸ POINT DE SAUVEGARDE n°8 (session du 29/11/2026, reprise depuis le zip v7) — **Lot 4 : TOUTES les lignes sont converties**
> Constat à la reprise : la v7 contenait déjà `AdminFragment` (756 l.) + layouts `admin_*` + annonces. Ils n'ont **pas été refaits** ; `AdminFragment` a été **relu en entier contre `AdminScreen.kt`** :
> les 33 membres du ViewModel utilisés par le Compose (`vm.*`) sont tous appelés/observés dans le Java ; sections hub / tableau de bord / listes paginées / contenus / utilisateurs / audit / accès refusé /
> boîtes de dialogue / `BackHandler` / Snackbar présents. Seule retouche : variable inutilisée (`holder`) supprimée dans `detailDialog`. Aucun écran Lot 4 n'a été refait.

Ajouté / modifié dans cette session (Java + XML, contrôle `check_ui.py` : **OK**, 155 XML, 62 fichiers Java — statique uniquement, **aucun build Android**) :
- **`MainActivity.java`** (remplace `MainActivity.kt` + `AppRoot`) : `AppCompatActivity`, `EdgeToEdge.enable`, demande `POST_NOTIFICATIONS` (API 33+, une seule fois à la création), `handleIntent`/`onNewIntent` (extra `conversationId` → `PendingNavigation`).
  Connexion : `AuthViewModel.uid` observé → `AuthFragment` (déconnecté) ou `NavHostFragment.create(R.navigation.nav_graph)` (connecté), **recréé à chaque nouvelle session** (≈ MainScaffold quitté de la composition : pile de navigation remise à zéro).
- **Barre du bas** (`activity_main.xml`, `menu/bottom_nav.xml`, chaînes `nav_*`) : 5 onglets Accueil / Messages / Offres / Notifications / Profil ; identifiants de menu = identifiants de destinations ; navigation `popUpTo(start){saveState} + launchSingleTop + restoreState` ;
  sélection par rattachement (chat/* et conversation/* → Messages ; job_detail → Offres ; announcement* → Accueil ; autres écrans = aucun onglet, comme la `NavigationBar` Compose) ; pastilles `BadgeDrawable` (Messages : « 99+ », Notifications : nombre brut).
- **ViewModels de session** : les 11 sont instanciés à l'ouverture de session (comme `MainScaffold`), mêmes clés `xxx_$uid` que `SessionViewModels`.
- **`PendingNavigation.conversationId`** : `StateFlow` → `MutableLiveData<String>` (observé par `MainActivity`, consommé dès qu'une session est ouverte ; `navigate(conversation/{id}) { launchSingleTop }`). `Routes` rendue `public` (+ `conversation()`).
- **Manifeste** : thème de l'application et de l'activité = `Theme.CampusConnect.Views` ; `launchMode="singleTop"` (nécessaire à `onNewIntent` avec `FLAG_ACTIVITY_SINGLE_TOP`) ; `windowSoftInputMode="adjustResize"`.
- **`nav_graph.xml` vérifié** par script : les **19 routes** de `MainScaffold.kt` ont un `<fragment>` + `deepLink` (0 manquante, 0 en trop) ; tous les Fragments déclarés existent ; chaque `Routes.xxx()` a son lien profond.
- `MainActivity.kt` et `MainScaffold.kt` **déplacés** (pas supprimés) dans `_migration/kotlin_originaux_lot4/` (le premier aurait fait doublon de classe avec `MainActivity.java`, le second ne compile plus sans `StateFlow`).
- `check_ui.py` : analyse aussi `MainActivity.java` ; ignore « lambda expression not expected here » (artefact : types Android non résolus sans SDK).

**Le Lot 4 est terminé côté code. Le Lot 5 n'est PAS commencé.** Les écrans Compose (`*Screen.kt`, `StateViews.kt`, `EmsiLogo.kt`, `theme/*`) restent dans l'arbre : plus atteignables (plus de `MainActivity` Compose), à supprimer au Lot 5.

Écarts / risques propres à `MainActivity` (à valider au 1er build et sur appareil) :
1. **Insets** : le haut (barre d'état) est appliqué à `@id/content` seulement connecté (`AuthFragment` gère les siens) ; le bas repose sur l'inset **intégré** à `BottomNavigationView` (Material 1.12) — à vérifier, risque de double ou d'absence de marge.
2. **Clavier ouvert → barre du bas masquée** (Compose la laissait derrière le clavier) afin que `ImeInsets` (Chat, Conversation, Assistant) ne compte pas deux fois la barre ; `adjustResize` + edge-to-edge à tester sur API 26-29 (risque de double décalage).
3. « Aucun onglet sélectionné » obtenu en basculant temporairement le groupe du menu en non exclusif (`setGroupCheckable(0, true, false)`) : astuce connue, **non testée**.
4. Appui sur l'onglet déjà sélectionné : même navigation qu'un nouvel appui (ramène à la racine de l'onglet) — comportement Compose reproduit de mémoire, à comparer.
5. `NavOptions.Builder.setPopUpTo(id, inclusive, saveState)` / `setRestoreState` (Navigation 2.8.5) et `BadgeDrawable.setMaxCharacterCount(3)` ⇒ « 99+ » : signatures écrites de mémoire, jamais compilées.
6. Notification touchée **application tuée** : l'extra est conservé en attente jusqu'à la connexion ; si Firebase restaure la session après le démarrage, la navigation part à ce moment-là.
7. `ProfileViewModel.role` lu par `AdminFragment` via `getValue()` : valeur `ETUDIANT` tant que le profil n'est pas chargé (identique à `observeAsState(Role.ETUDIANT)`).

**Prochaine action = build réel** (`./gradlew assembleDebug testDebugUnitTest`, jamais exécuté), puis Lot 5 (suppression des `.kt`, des dépendances Compose, du plugin `kotlin.compose`) — uniquement après accord.

## ⏸ POINT DE SAUVEGARDE n°7 (session du 29/11/2026, reprise depuis le zip v6)
> Constat à la reprise : la v6 ne contenait **aucun `AdminFragment`** (ni layout `admin_*`) ; le dernier fichier modifié était `HomeFragment`. `AdminScreen` a donc été converti **en entier** ici.

Ajoutés (Java + XML, ViewBinding) — contrôle `check_ui.py` : OK (statique, aucun build Android) :
- **`AdminFragment`** (423 l. Compose) : hub, tableau de bord (statSpec), listes paginées 15/page (annonces, événements, cours, examens, covoiturage) avec recherche + filtres par badge + boutons Présences / Demandes / Supprimer + confirmation, contenus (3 onglets, formulaire d'ajout/modification, suppression), utilisateurs (recherche, rôle admin avec `RoleRules`, « Charger plus »), journal d'audit, écran « Accès refusé », `BackHandler`, Snackbar du message du ViewModel, effets de section (`observe/stopObserving/loadDashboard/searchUsers/loadAudit`). Layouts : `fragment_admin`, `admin_pane_{hub,dashboard,rows,users,audit,content}`, `item_admin_hub`, `item_admin_card`, ~75 chaînes `admin_*`.
- **`AnnouncementsFragment` + `AnnouncementDetailFragment` + `AnnouncementFormDialog` + `AnnouncementUi`** (430 l.) : recherche/filtres/modes, urgentes, chargement progressif (détection de fin de liste par défilement, seuil ≈ 330 dp ≈ « 3 derniers éléments »), état d'erreur / vide, actions admin, détail (lecture auto une seule fois, favori, « non lue », modifier / supprimer), formulaire de publication. Icônes `ic_star`, `ic_star_border` (de mémoire). `nav_graph.xml` : + `adminFragment`, `announcementsFragment`, `announcementDetailFragment`.
**Restent : ligne 3 `MainActivity` + `MainScaffold` (NavHostFragment, barre du bas + badges, thème, PendingNavigation → LiveData).** Le Lot 5 n'est PAS commencé.

Écarts / risques propres à ces écrans : (1) champ de recherche des annonces : bouton « Effacer » placé à côté du champ (pas en `trailingIcon`) ; (2) listes admin/annonces construites par code dans un `ScrollView` (pas de recyclage) : acceptable pour 15 éléments/page, à surveiller pour de longues listes d'annonces/audit ; (3) boîtes de dialogue `MaterialAlertDialogBuilder` + vues dessinées (pas de `AlertDialog` Compose) ; (4) détection « fin de liste » approximative ; (5) `MaterialSwitch` (Material 1.12) ; (6) toutes les icônes Material sont reconstituées de mémoire.

## ⏸ POINT DE SAUVEGARDE n°6 (session du 29/11/2026, reprise depuis le zip v5)
Ajouté : `HomeFragment` (+ `fragment_home.xml`, `item_home_*.xml`, icônes `ic_calendar_month/directions_car/smart_toy/admin_panel_settings/home/person`, `space_h12dp`) ;
`nav_graph.xml` : `startDestination` = `homeFragment` (n'est plus provisoire). Contrôle `check_ui.py` : OK (statique, aucun build).
Vérifié dans v5 (conversion déjà complète, non refaite) : `AssistantFragment`, `JobsFragment`, `JobDetailFragment` (tous les appels `vm.*` du Compose retrouvés dans le Java).
**Restent : 20 `AdminScreen`, 21 `AnnouncementsScreen` (+ `AnnouncementDetailScreen`), 3 `MainActivity`+`MainScaffold`.** Le point n°5 ci-dessous reste valable pour le reste.

## ⏸ POINT DE SAUVEGARDE n°5 (session du 29/11/2026) — à lire en premier
Lot 4 : **17 des 22 lignes converties** (1, 2, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 22). **Restent : 19 `HomeScreen`, 20 `AdminScreen`, 21 `AnnouncementsScreen` (+ `AnnouncementDetailScreen` du même fichier), 3 `MainActivity`/`MainScaffold` + `nav_graph.xml` complet.**
Ajoutés dans cette session : `EventScannerFragment`, `ScheduleFragment` + `ScheduleDialogs`, `AuthFragment`, `ProfileFragment` + `EmailVerificationBanner`, `RidesFragment`, `AssistantFragment`, `JobsFragment` + `JobAdapter` + `JobUi`, `JobDetailFragment` (layouts, icônes, chaînes `sch_*`, `auth_*`, `profile_*`, `rides_*`, `jobs_*`…).
`nav_graph.xml` : + eventScanner, schedule, profile, rides, assistant, jobs, jobDetail. Clés de ViewModels par session : campus, chat, conversations, ai, profile, schedule, announcements, events, admin, jobs, notif.
Contrôle : `python3 _migration/verification_jvm/check_ui.py` → OK (statique uniquement ; aucun build Android).

Dernière mise à jour : **session Lot 4 — point de sauvegarde n°4 (Notifications + Événements + Détail d'événement)** — 29/11/2026.

## ⚠️ ÉTAT ACTUEL (prioritaire sur le journal historique plus bas)

Dernière mise à jour : **session Lot 4 — conversion des écrans** (29/11/2026).

| Point | État réel |
|---|---|
| Build Gradle (`./gradlew assembleDebug testDebugUnitTest`) | **JAMAIS EXÉCUTÉ** (réseau Maven/Google/Gradle inaccessible, pas d'Android SDK). |
| Lots 1–3 | Code Java présent ; validation réelle = 234 tests JUnit JVM (Lot 1) + typage contre stubs. **Aucune compilation Android.** |
| **Lot 4 (interface)** | **Code complet (22/22) et vérifié statiquement/JVM (points n°8–9) ; NON validé par build Android** (Gradle/SDK inaccessibles). |
| Lot 5 | **Non commencé.** |

**Avancement du code applicatif converti en Java : ≈ 60 %** (7166 / 11885 lignes Kotlin d'origine ; Lot 4 : 1 434 lignes d'UI converties).
**Avancement validé par Gradle / sur appareil : 0 %.** Aucun écran n'a été rendu ni vu à l'écran.

### Point exact de reprise (Lot 4)
> Remarque : la consigne de reprise parlait d'« Événements et Notifications en cours ». L'archive reçue ne contenait **aucun fichier partiel** pour ces deux écrans
> (état réel = 6/22) : ils ont donc été convertis **entièrement dans cette session**. Rien n'a été perdu ni refait.

Prochain écran : **ligne 14 `EventScannerScreen.kt`** (caméra ZXing ; réutilise `EventUi`, `view_back_header`, `EventsViewModel.startScanSession/onScanned/getScanFeedback`), puis **6 `ScheduleDialogs` + 22 `ScheduleScreen`** (mêmes ViewModel/État),
9 `AuthScreen`, 10 `ProfileScreen`, 11 `RidesScreen`, 15 `AssistantScreen`, 17 `JobsScreen`, 18 `JobDetailScreen`, 19 `HomeScreen`, 20 `AdminScreen`, 21 `AnnouncementsScreen`.
**Ligne 3 en dernier** (`MainActivity`/`MainScaffold` → `NavHostFragment`, barre du bas + badges, `nav_graph.xml` complet, thème `Theme.CampusConnect.Views` dans le manifeste, `PendingNavigation` → LiveData).
Réutiliser `SessionViewModels`, `Routes`, `AvatarView`, `EventUi`, `NowLiveData`, `ImeInsets` et les layouts `view_*_state`.
Après chaque écran : `python3 _migration/verification_jvm/check_ui.py`. **Outil requis : `javac`** (absent par défaut dans le bac à sable : `apt-get update && apt-get install -y openjdk-21-jdk-headless junit4`).

### Contrôles exécutés sur le Lot 4 (sans SDK)
`python3 _migration/verification_jvm/check_ui.py` → XML bien formés, références `@string/@color/@drawable/@style/@layout/@id` résolues,
identifiants ViewBinding utilisés en Java présents dans les layouts, syntaxe Java (`javac -proc:none`, erreurs de symboles Android ignorées).
Ce script a été **éprouvé** (il détecte une erreur de syntaxe injectée et une ressource manquante). **Il ne compile pas contre Android** : types de widgets, attributs et styles Material
(`Widget.Material3.*`, `app:icon`, `chipStyle`…) restent à valider au premier build.

## Lot 4 — fait dans cette session

Tout est **généré depuis le Kotlin d'origine puis recoupé par un second parseur indépendant** :

| Élément | Fichiers | Vérification réalisée |
|---|---|---|
| Palette EMSI | `res/values/colors.xml` (63 couleurs) | 61 couleurs littérales de `Color.kt` comparées : **0 écart** |
| Thème clair/sombre | `res/values/themes_views.xml`, `res/values-night/themes_views.xml` → `Theme.CampusConnect.Views` (parent `Theme.Material3.DayNight.NoActionBar`) | 46 rôles (clair + sombre) comparés à `Theme.kt` : **0 écart** |
| Typographie | `res/values/type_campus.xml`, `res/values-v28/type_campus.xml` (14 `TextAppearance.Campus.*`) | taille, interligne, espacement (sp → em) comparés à `Type.kt` : **14/14** |
| Formes | `res/values/shapes_campus.xml` (8/12/16/20/28 dp) | généré depuis `Shape.kt` |
| Icônes | `ic_error_outline`, `ic_check_circle`, `ic_inbox`, `ic_school` | tracés Material Icons **reconstitués de mémoire** → à comparer visuellement |
| États d'écran | `layout/view_loading_state`, `view_error_state`, `view_empty_state`, `view_confirmation_banner` | équivalents XML de `StateViews.kt` ; **non rendus** |
| Marque EMSI | `layout/view_emsi_logo`, `view_emsi_brand_badge`, `view_emsi_avatar` + drawables `bg_*` + styles `TextAppearance.Campus.Emsi*` | équivalents XML de `EmsiLogo.kt` ; **non rendus** |
| Gradle | `libs.versions.toml` + `app/build.gradle.kts` : Material 1.12.0, AppCompat 1.7.0, Fragment 1.8.5, Navigation 2.8.5, RecyclerView 1.3.2, ConstraintLayout 2.2.0, SwipeRefresh 1.1.0 ; `viewBinding = true` | **versions non résolues** (pas de réseau) ; à valider au 1er build |
| Cohérence des ressources | 32 fichiers XML bien formés ; références `@color/@string/@drawable/@style` résolues (seules les références Material sont externes) | script maison (pas `aapt`) |

Décisions :
- Le thème existant `Theme.CampusConnect` (Compose) est **laissé intact** ; le nouveau thème des Vues s'appelle `Theme.CampusConnect.Views` et deviendra le thème de l'application au moment du basculement (fin Lot 4), afin de ne rien changer visuellement tant que Compose est actif.
- Rôles Material3 non fournis par `Theme.kt` (outlineVariant, inverse*) : valeurs par défaut M3 reconstituées de mémoire (`#CAC4D0`…) → **à valider visuellement**.
- API 26–27 : `SemiBold` approximé par `sans-serif-medium` (500) ; API 28+ : graisse exacte via `textFontWeight`.

## Lot 4 — écrans convertis dans cette session (Java + XML, ViewBinding)

| Compose d'origine | Remplacé par | Particularités reproduites |
|---|---|---|
| `EventUi.kt` | `EventUi.java` (constantes, `formatEventDate/Hour`, `qrBitmap`, `bindStatusChip`), `NowLiveData.java` (≈ `rememberNow`, 30 s), `view_back_header.xml` | `StatusChip` = fond couleur à 15 %, coins 28 dp ; `WriterException` ZXing encapsulée (Java a des exceptions contrôlées) |
| `ChatComponents.kt` | `AvatarView.java` (photo ou initiales, cache LRU 40, échecs mémorisés) | protège contre la réutilisation d'une vue de RecyclerView (la photo d'un autre utilisateur n'est pas affichée) |
| `ChatScreen.kt` | `ChatFragment` + `ChatMessageAdapter` + `fragment_chat.xml` + `item_chat_message.xml` | défilement seulement si le nombre de messages change ; clavier = `ImeInsets` |
| `EventParticipantsScreen.kt` | `EventParticipantsFragment` + `ParticipantAdapter` + layouts | filtres en `ChipGroup`, états chargement/erreur/vide, `stopParticipants()` à la destruction de la vue |
| `ConversationScreen.kt` | `ConversationFragment` + `PrivateMessageAdapter` + 3 layouts | liste inversée, séparateurs de jour (`firstOfDay`), pagination auto vers le haut, `PendingNavigation.activeConversationId`, limite `ChatLimits.TEXT_MAX` |
| `ConversationsScreen.kt` (2 écrans) | `ConversationsFragment` (onglet Chat) + `NewConversationFragment` (route `chat/new`) + `ConversationAdapter` + `DirectoryAdapter` + 4 layouts | badge « 99+ », gras si non lu, `popUpTo(chat)` à l'ouverture ; `resetSearch()` à la destruction |

Infrastructure ajoutée : `SessionViewModels` (≈ `viewModel(key="xxx_$uid")` : isolation PAR SESSION des ViewModels, sinon un 2ᵉ compte verrait les données du 1ᵉʳ),
`ImeInsets`, `Routes` (routes en liens profonds `campusconnect://app/<route>`, mêmes chemins que le NavHost Compose),
`res/navigation/nav_graph.xml` (**partiel** : conversationsFragment, chatFragment, newConversationFragment, eventParticipantsFragment, conversationFragment ;
`startDestination` PROVISOIRE), icônes `ic_arrow_back`, `ic_send`, `ic_add`, `ic_groups` (tracés de mémoire : à comparer visuellement), `bg_badge`, `bg_circle_primary_container`.

Décision corrigée en cours de route : `ConversationViewModel` était lié à l'**entrée de pile de navigation** en Compose (`viewModelStoreOwner = entry`) ;
le Fragment utilise `getBackStackEntry(R.id.conversationFragment)` (et non l'Activity) pour que les écoutes s'arrêtent en quittant la conversation.

Les fichiers Compose correspondants (`ChatScreen.kt`, `ConversationScreen.kt`, …) sont **TOUJOURS PRÉSENTS** : l'application active reste en Compose ;
les Fragments ne sont pas atteignables tant que `MainActivity`/`MainScaffold` ne sont pas convertis (étape 3 ci-dessous).

### Lot 4 — écrans ajoutés dans la session du 29/11/2026

| Compose d'origine | Remplacé par | Particularités reproduites |
|---|---|---|
| `NotificationsScreen.kt` (302 l.) | `NotificationsFragment` + `NotificationAdapter` + `fragment_notifications.xml`, `item_notification.xml`, `item_notification_header.xml` | en-tête + pastille « n nouvelle(s) » (`plurals`), bouton « tout marquer comme lu » visible si non lues, 4 chips (Toutes/Offres/Annonces/Messages, coché = vert EMSI + texte blanc), sections AUJOURD'HUI / HIER / PLUS ANCIEN (seuils 24 h / 48 h), carte : fond `primaryContainer` à 25 % + bordure verte 30 % + relief 2 dp si non lue, sinon surface + bordure `outline` 40 % + relief 0 ; icône par type (5 types), titre gras si non lu, heure `HH:mm` (Locale.FRANCE), point vert, 2 lignes max ; clic = `markAsRead` + navigation (JOB→`job_detail`, ANNOUNCEMENT→`announcement`, MESSAGE→`conversation`, EVENT→`events`, SYSTEM→rien) ; état vide |
| `EventsScreen.kt` (258 l.) | `EventsFragment` + `EventsAdapter` + `CreateEventDialog` + `fragment_events.xml`, `item_event*.xml` (3), `dialog_create_event.xml` | 3 onglets (`TabLayout`, onglet mémorisé à la rotation), bouton « + Événement » selon `Permissions.has(MANAGE_EVENTS)`, message de succès, chargement / erreur + « Réessayer » (`vm.start()`), badges d'état (Présent, Inscrit, Terminé, Complet, En cours) avec les mêmes priorités, historique trié par date d'inscription décroissante, carte d'historique désactivée si l'événement n'existe plus, « Pointé à HH:mm », `clearMessage()` à la destruction ; dialogue de création : 7 champs (valeurs initiales 50 / 120, longueurs max 5/10/5/4), erreurs par champ + erreur globale, annulation bloquée pendant la création, spinner dans le bouton « Créer », fermeture au succès |
| `EventDetailScreen.kt` (230 l.) | `EventDetailFragment` + `fragment_event_detail.xml` + `dialog_event_qr.xml` (+ `ic_qr_code_scanner`, `space_6dp`, `space_12dp`, `bg_qr_surface`) | colonne défilante à espacement 12 dp (divider transparent entre blocs visibles), carte d'infos (pastille de phase, dates, lieu, organisateur, capacité + barre de progression, « Complet » / places libres), description, section « Mon inscription » (présent / inscrit + QR + annulation / raison de blocage / s'inscrire, spinner dans le bouton si `busy`), message, « Espace organisateur » (ancien événement sans organisateur, scanner activé selon la fenêtre de pointage, « Participants (n) »), confirmation d'annulation, **dialogue QR en fenêtre sécurisée (`FLAG_SECURE`)**, QR fermé dès que la présence est enregistrée, `clearQr()/clearMessage()` à l'entrée et à la sortie, bitmap QR mémorisé par `payload` |

Ressources ajoutées : icônes `ic_work`, `ic_campaign`, `ic_chat`, `ic_event`, `ic_notifications` (**tracés Material reconstitués de mémoire → à comparer visuellement**), `bg_notif_icon`, `bg_pill_error_container`, `bg_dot_primary_green`,
`color/chip_notif_bg|text`, style `TextAppearance.Campus.SectionHeader` (1,2 sp ≈ 0,109 em), ~45 chaînes (`notifications_*`, `events_*`, `event_create_*`, `action_cancel`). `nav_graph.xml` : + `notificationsFragment`, `eventsFragment`.

Écarts / risques propres à ces deux écrans (à valider au 1er build et à l'écran) :
1. **Couleur de fond des `Card`** : `Widget.Material3.CardView.Filled` (surfaceVariant ou surfaceContainerHighest selon la version de Material) vs `Card` Compose (dépend de la version du BOM Compose). Texte des cartes d'événement posé en `colorOnSurface`.
2. Carte d'historique désactivée : seul le texte est atténué (alpha 0,38) ; la teinte de fond « désactivée » de Compose n'est pas reproduite.
3. `TabLayout` Material (Material 1.12) vs `TabRow` M3 : indicateur / hauteur / police à comparer.
4. Chips : `Chip` checkable avec sélecteurs de couleur (`chip_notif_*`) ; l'icône « coche » du `Chip` Material peut différer de celle de `FilterChip`.
5. Relief + fond translucide de la carte « non lue » : rendu de l'ombre à vérifier (même quirk possible en Compose).
6. Dialogue de création : `MaterialAlertDialogBuilder.setView` avec titre/boutons dessinés dans le layout (au lieu de l'`AlertDialog` Compose) → marges, ombre et largeur à comparer.
7. `Routes.go(...)` vers `job_detail`, `announcement`, `events`… : **échoue à l'exécution tant que ces destinations ne sont pas dans `nav_graph.xml`** (graphe partiel, voir ligne 3).
8. (Détail d'événement) `FLAG_SECURE` posé sur la fenêtre du dialogue QR (équivalent de `SecureFlagPolicy.SecureOn`) : à vérifier qu'aucune capture d'écran n'est possible. `LinearProgressIndicator` Material (max 1000) pour `LinearProgressIndicator(progress)`. `MaterialButton` désactivé + `ProgressBar` superposé au lieu du spinner dans le bouton Compose. Icône `ic_qr_code_scanner` de mémoire.
9. Attributs thème utilisés via `MaterialColors.getColor(view, attr)` (`colorTertiaryContainer`, `colorOnErrorContainer`, `colorOutline`…) : à valider contre `Theme.CampusConnect.Views` au 1er build.

### Écarts / risques à valider au 1er build et à l'écran
1. `SemiBold` : `sans-serif-medium` (500) approxime 600 (aperçu de conversation non lue).
2. `Modifier.imePadding()` → `ImeInsets` (padding bas = hauteur du clavier) : à tester avec `windowSoftInputMode` et edge-to-edge réels.
3. Chips de filtre : `Chip` Material (checkable) au lieu de `FilterChip` M3 : apparence à comparer.
4. `Conversation` n'implémente peut-être pas `equals` : `DiffUtil` recomparera par identité (rebind inutile mais correct).
5. Attributs `app:icon`, `Widget.Material3.Button.IconButton`, `Widget.Material3.CardView.Filled`, `ExtendedFloatingActionButton`, `MaterialDivider` : vérifiés comme **noms** (références), pas contre Material 1.12.0.

## Lot 4 — RESTE À FAIRE (liste exacte)

Ordre conseillé : composants partagés → navigation → écrans simples → écrans complexes. Pour chaque écran : fiche de spécification (dimensions, couleurs,
états) extraite du Compose, `layout/*.xml`, `Fragment` Java + ViewBinding, `ListAdapter`/`DiffUtil` pour les listes, branchement au ViewModel Java existant.

| # | Fichier Compose | Lignes | Notes |
|---|---|---|---|
| 1 | ~~`EventUi.kt` (chips, statuts)~~ ✅ → `EventUi.java + NowLiveData.java + view_back_header.xml` | 67 | composants partagés (`StatusChip`) |
| 2 | ~~`ChatComponents.kt`~~ ✅ → `AvatarView.java` | 61 | avatar de chat, utilise `ProfileRepository` |
| 3 | ~~`MainActivity.kt` + `MainScaffold.kt`~~ ✅ → `MainActivity.java + activity_main.xml + menu/bottom_nav.xml + nav_graph.xml (19 routes)` ; originaux dans `_migration/kotlin_originaux_lot4/` | 82 + 259 | NavHost → `NavHostFragment` + graphe `nav_graph.xml` (**20 routes** : home, jobs, job_detail/{id}, notifications, announcements, announcement/{id}, schedule, profile, events, event/{id}, event/{id}/participants, event/{id}/scan, rides, chat, chat/general, chat/new, conversation/{id}, ai, admin), barre du bas + badges, intercepteur de notification (`PendingNavigation` → LiveData) |
| 4 | ~~`ChatScreen.kt`~~ ✅ → `ChatFragment.java + ChatMessageAdapter.java + fragment_chat.xml + item_chat_message.xml` | 94 | |
| 5 | ~~`EventParticipantsScreen.kt`~~ ✅ → `EventParticipantsFragment.java + ParticipantAdapter.java + fragment_event_participants.xml + item_participant.xml` | 98 | |
| 6 | ~~`ScheduleDialogs.kt`~~ ✅ (converti, voir points n°5–7) | 100 | dialogues cours/examens |
| 7 | ~~`ConversationScreen.kt`~~ ✅ → `ConversationFragment.java + PrivateMessageAdapter.java + fragment_conversation.xml + item_private_message.xml + item_load_older.xml` | 150 | |
| 8 | ~~`ConversationsScreen.kt`~~ ✅ → `ConversationsFragment.java + NewConversationFragment.java + ConversationAdapter.java + DirectoryAdapter.java + 4 layouts (conversations, new_conversation, item_conversation, item_directory_entry)` | 174 | |
| 9 | ~~`AuthScreen.kt`~~ ✅ (converti, voir points n°5–7) | 182 | |
| 10 | ~~`ProfileScreen.kt`~~ ✅ (converti, voir points n°5–7) | 192 | |
| 11 | ~~`RidesScreen.kt`~~ ✅ (converti, voir points n°5–7) | 213 | |
| 12 | ~~`EventDetailScreen.kt`~~ ✅ → `EventDetailFragment + fragment_event_detail.xml + dialog_event_qr.xml` | 230 | QR (ZXing) |
| 13 | ~~`EventsScreen.kt`~~ ✅ → `EventsFragment + EventsAdapter + CreateEventDialog + 5 layouts` | 258 | |
| 14 | ~~`EventScannerScreen.kt`~~ ✅ (converti, voir points n°5–7) | 267 | caméra ZXing |
| 15 | ~~`AssistantScreen.kt`~~ ✅ (converti, voir points n°5–7) | 281 | |
| 16 | ~~`NotificationsScreen.kt`~~ ✅ → `NotificationsFragment + NotificationAdapter + 3 layouts` | 302 | |
| 17 | ~~`JobsScreen.kt`~~ ✅ (converti, voir points n°5–7) | 306 | |
| 18 | ~~`JobDetailScreen.kt`~~ ✅ (converti, voir points n°5–7) | 329 | |
| 19 | ~~`HomeScreen.kt`~~ ✅ (converti, voir points n°5–7) | 365 | |
| 20 | ~~`AdminScreen.kt`~~ ✅ (converti, voir points n°5–7) | 423 | |
| 21 | ~~`AnnouncementsScreen.kt`~~ ✅ (converti, voir points n°5–7) | 430 | |
| 22 | ~~`ScheduleScreen.kt`~~ ✅ (converti, voir points n°5–7) | 544 | |
| 23 | `StateViews.kt`, `EmsiLogo.kt`, `theme/*.kt` | — | **remplacés** par les ressources ci-dessus (à supprimer en Lot 5) |

Pour la fidélité visuelle : fournir des **captures de la version Compose**, écran par écran (clair + sombre) ; aucun test automatique ne détecte une différence de rendu.

## Lot 5 — RESTE À FAIRE
1. Supprimer les 30 `.kt` restants + `KotlinBridge.kt` (ponts temporaires) ; supprimer `_migration/` uniquement après accord.
2. `app/build.gradle.kts` : retirer plugins `kotlin.android`/`kotlin.compose`, `compose = true`, toutes dépendances Compose, `androidx.activity.compose`, `navigation-compose`, `lifecycle-*-compose`, `runtime-livedata`, `kotlinx-coroutines-play-services` ; remplacer `PendingNavigation` (StateFlow) par LiveData.
3. `AndroidManifest.xml` : thème `Theme.CampusConnect.Views`.
4. `proguard-rules.pro` : retirer la règle obsolète `kotlin.coroutines.Continuation`.
5. Tests : un build + `testDebugUnitTest` **réels** ; vérification manuelle des 20 routes, notifications, QR, rappels.

## Reproduire / reprendre
1. `./gradlew assembleDebug testDebugUnitTest` sur ce dossier ; transmettre la sortie complète si rouge.
   Surveiller d'abord : versions de dépendances ajoutées, `themes_views.xml`, VM Java (`ui/*ViewModel.java`, `ListenerLiveData.java`), `data/KotlinBridge.kt`.
2. Reprendre à « Lot 4 — RESTE À FAIRE », ligne 1 (composants partagés), puis ligne 3 (navigation).

---
# JOURNAL HISTORIQUE (sessions précédentes — certaines lignes d'état ci-dessous sont périmées, voir « ÉTAT ACTUEL »)


Dernière mise à jour : **Lot 3 EN COURS — 4 ViewModels sur 13 convertis** (Chat, Campus, Jobs, Notifications), session du 28/11/2026.

## ⚠️ À lire d'abord

| Point | État |
|---|---|
| `./gradlew assembleDebug testDebugUnitTest` | **JAMAIS EXÉCUTÉ** (aucun accès à Google Maven / Maven Central / services.gradle.org / SDK Android dans l'environnement de travail, re-testé à cette session : toujours bloqué). |
| Lot 1 (modèles + logique) | Converti en Java ; **234 tests JUnit OK en JVM pure** (re-exécutés à cette session). **Pas validé par Gradle.** |
| Lot 2 (repositories, REST, services) | **Code entièrement converti en Java** (11 repositories + `AdminFunctions` + plateforme + REST). Compilé avec `javac` **contre des stubs écrits à la main** + tests de comportement JVM OK. **Pas validé par Gradle, ni par kotlinc pour `KotlinBridgeRepos.kt`.** |
| Lot 3 (ViewModels) | **EN COURS : 4/13 convertis en Java (LiveData)** — `ChatViewModel`, `CampusViewModel`, `JobsViewModel`, `NotificationsViewModel` + `ListenerLiveData`. Compilés avec `javac` contre des stubs écrits à la main + 56 contrôles de comportement JVM OK. **Les 7 écrans Compose modifiés ne sont PAS compilés (kotlinc/Gradle absents).** 9 ViewModels restent en Kotlin. |
| Lots 4 et 5 | **Non commencés.** |

**Avancement réel :** ≈ **38 %** du code applicatif converti en Java (4 509 / 11 885 lignes Kotlin d'origine : Lot 1 = 2 542, Lot 2 = 1 656, Lot 3 partiel = 311 sur 1 781).
**Avancement validé par Gradle / sur appareil : 0 %.**

## Point exact de reprise

**Prochaine action recommandée = build local** (4 lots de code n'ont jamais été compilés par Gradle) :

1. Sur CE dossier : `./gradlew assembleDebug testDebugUnitTest`. Transmettre la sortie complète des erreurs si rouge.
   Fichiers à surveiller en premier : `ui/ListenerLiveData.java`, `ui/CampusViewModel.java`, `ui/JobsViewModel.java`,
   les écrans Kotlin modifiés (`ChatScreen`, `HomeScreen`, `JobDetailScreen`, `JobsScreen`, `NotificationsScreen`, `RidesScreen`,
   `MainScaffold`), puis `data/KotlinBridge.kt`, `data/KotlinBridgeRepos.kt`, `data/AuthRepository.java`, `data/AiRepository.java`.
2. **Suite du Lot 3 (9 ViewModels restants, ≈ 1 470 lignes)**, du plus simple au plus complexe : `Auth` (112), `Profile` (135),
   `Conversations` (105), `Conversation` (123), `Announcements` (217), `Assistant` (151), `Admin` (147), `Schedule` (192), `Events` (288).
   Supprimer `KotlinBridgeRepos.kt` à la fin du Lot 3 (il ne contient plus que les extensions des repositories dont les VM
   Kotlin restants dépendent encore).
3. Si le build n'est toujours pas possible : le Lot 3 peut continuer, mais restera « non validé » (voir risques).

### Conventions établies au Lot 3 (à réutiliser pour les 9 ViewModels restants)
- ViewModel Java : constructeur sans argument **public** (requis par `viewModel(key=…)`) + constructeur avec dépendances (tests).
- État observable = `LiveData<T>` exposé par `getXxx()` (champ privé `MutableLiveData`). Booléens : `isApplying()` reste une
  **méthode** côté Kotlin (`vm.isApplying()`), pas une propriété. `setValue` sur le thread principal (callbacks `Task`, actions UI),
  `postValue` depuis un thread d'arrière-plan.
- Flux temps réel Firestore : `ListenerLiveData<T>` (écoute démarrée à la 1re observation, arrêtée 5 s après la dernière,
  erreur → liste vide ; remplace `catch{emptyList}.stateIn(WhileSubscribed(5000))`).
- Valeurs par défaut Kotlin → **surcharges Java** (ex. `applyToJob(id)`, `(id, note)`, `(id, Runnable)`, `(id, note, Runnable)`).
- Écrans Compose (pont jusqu'au Lot 4) : `vm.x.observeAsState(initial).value` (import
  `androidx.compose.runtime.livedata.observeAsState`) à la place de `collectAsStateWithLifecycle()` / lecture directe de `mutableStateOf`.
  Variable locale `val` (pas `by`) pour conserver le smart-cast (`message != null`, `?.let`).
- `viewModelScope.launch { … }` → `Task.addOnCompleteListener` ; `runCatching{…}` → `try/catch` + `t.isSuccessful()`.
- Appel bloquant (`NewsRepository`) → `TaskUtils.IO.execute(...)` puis `postValue`.

## Lot 1 — Modèles et logique métier

### Fait et vérifié (en JVM : javac source 17 + JUnit 4.13.2)
- 17 fichiers Kotlin (`data/`) convertis en **122 fichiers Java** (`data/*.java`, un type public par fichier).
- 21 classes de tests Kotlin converties en Java JUnit 4 (`src/test/.../data/*Test.java`).
- **Baseline** (Kotlin d'origine, compilé avec kotlinc 2.2.20) : 234 tests OK. **Java converti : 234 tests OK** (même nombre).
- Les 17 `.kt` et 21 tests `.kt` d'origine sont **conservés** dans `_migration/kotlin_originaux_lot1/` (hors compilation, non supprimés).
- Contrôle de fidélité automatique : 832 chaînes littérales (messages français/arabes…) du Kotlin retrouvées à l'identique dans le Java.
- Contrôle Firestore par réflexion : **21 modèles, getters et types identiques** au Kotlin compilé (0 différence).
- `typealias`, fonctions de niveau fichier, `copy()`, arguments nommés, déstructuration : couverts par `KotlinBridge.kt`
  (compilé avec kotlinc contre les classes Java : OK).

### NON vérifié
- Compilation de l'application complète (Android, Compose, Firebase, Hilt/Retrofit…) → Gradle requis.
- Compilation des fichiers Kotlin appelants modifiés (voir ci-dessous) : modifications minimales, relues, mais non compilées.
- Désérialisation Firestore réelle (`toObject`) sur appareil / émulateur.
- API Android : le Java n'utilise que `java.time`, `java.util`, `java.text`, `String.join` (disponibles minSdk 26) — non vérifié par lint.
- Compatibilité D8/R8 des `sealed interface` Java 17 (`RestConfig`, `ApiResult`) — attendue OK avec AGP 8.13, à confirmer au build.

### Fichiers Kotlin hors Lot 1 modifiés (adaptation minimale, comportement inchangé)
| Fichier | Modification |
|---|---|
| `data/KotlinBridge.kt` | **NOUVEAU, temporaire** (typealias `FieldErrors`, `eventActionMessage`, `copy()`, fabriques nommées, `component1/2`). À supprimer fin Lot 4. |
| `data/JobsRepository.kt` | `JobOpportunity(` → `jobOpportunity(` (6 offres de démonstration, inchangées). |
| `data/AuthRepository.kt` | `UserProfile(` → `userProfile(` ; `patchFor` en arguments positionnels. |
| `data/CampusRepository.kt` | `ChatMessage(` → `chatMessage(`. |
| `data/AiRepository.kt` | `AssistantReply` et `ChatSummary` en arguments positionnels. |
| `data/RestApi.kt` | Arguments de type explicites `ApiResult.Success/Failure<NewsMapping>`. |
| `ui/NotificationsViewModel.kt` | `CampusNotification(` → `campusNotification(` (5 notifications). |
| `ui/AnnouncementsScreen.kt` | `AnnouncementForm(...)` en arguments positionnels (design inchangé). |
| `ui/AnnouncementsViewModel.kt` | `includeExpired` passé en positionnel. |
| `test/.../NewsRepositoryTest.kt` | Reste en Kotlin (dépend de RestApi/Retrofit → Lot 2) ; `ApiResult.Failure<*>`. |

### Écarts par rapport au prompt initial (documentés)
- Tests convertis **avec** leur lot (sinon les tests Kotlin ne compilent plus). `NewsRepositoryTest` reporté au Lot 2.
- Pont Kotlin temporaire (`KotlinBridge.kt`) pour que le projet reste compilable pendant la transition.
- Nouvelles classes utilitaires Java : `Texts` (sémantique exacte de `trim/isBlank/take` de Kotlin), `Tuple2` (remplace `kotlin.Pair`).
- Fonctions Kotlin de niveau fichier déplacées : `RideLabels` (`requestStatusLabel`, `contributionLabel`, `rideActionMessage`, `RIDE_CURRENCY`), `EventMessages.eventActionMessage`.
- Valeurs par défaut Kotlin remplacées par des **surcharges Java** (`snippet`, `timeText`, `search`, `validate`, `plan`, `titleOf`, …).

### Risques connus (à tester)
1. `JobOpportunity.isFeatured/isBookmarked/isApplied` : en Java le setter est `setFeatured/...` (nom Firestore dérivé `featured`). Si des documents `jobs` existants utilisent un champ `isFeatured`, vérifier l'affichage.
2. Les modèles Firestore ont maintenant des setters (exigé par le plan) : lecture `toObject` au moins aussi complète qu'avant.
3. `ApiResult.Failure<T>` générique : si Kotlin signale une inférence de type dans `CampusViewModel`, ajouter les arguments de type.

## Lots restants

| Lot | Contenu | État |
|---|---|---|
| 1 | Modèles et logique métier (122 fichiers Java + 21 tests) | **Fait, JVM OK, non validé Gradle** |
| 2 | Repositories, Firebase, Retrofit/OkHttp, services (FCM, rappels, App Check), `NewsRepositoryTest` | **Fait (code), stubs + JVM OK, non validé Gradle** |
| 3 | 13 ViewModels Kotlin (≈ 1 780 lignes) : suspend/Flow → Task/LiveData | **EN COURS : 4/13 (311/1 781 lignes), JVM OK, non validé Gradle** |
| 4 | 29 fichiers UI Compose → Fragments + XML + ViewBinding + Navigation (design identique) | **En cours : 6/22 écrans convertis (non branchés, non rendus)** |
| 5 | Nettoyage Gradle (retrait Compose/Kotlin), ProGuard, suppression `KotlinBridge.kt`, validation finale | Non commencé |

Les 13 ViewModels (lignes) : Events 288, Schedule 192, Announcements 217, Assistant 151, Admin 147, Profile 135, Conversation 123,
Auth 112, Conversations 105, Jobs 98, Notifications 98, Campus 91, Chat 24.
Point d'attention Lot 3/4 : les écrans Compose consomment les ViewModels via `mutableStateOf`/`StateFlow` ; convertir les
ViewModels en Java (LiveData) avant les écrans impose un adaptateur temporaire (ex. `observeAsState`) — à décider avec un build disponible.

## Reproduire la vérification JVM (sans Android)
Outils utilisés (non inclus) : JDK 17+ (`javac --release 17`), JUnit 4.13.2 + Hamcrest 1.3, stubs `com.google.firebase.Timestamp`,
`com.google.firebase.firestore.DocumentId`, `androidx.annotation.{Nullable,NonNull}`. Compiler `app/src/main/**/data/*.java`
puis `app/src/test/**/data/*Test.java` et lancer `org.junit.runner.JUnitCore`.

## Journal — reprise du 28/11/2026 (après Lot 1)

**Vérification du build Gradle : IMPOSSIBLE dans l'environnement de travail (re-testé).**
`services.gradle.org`, `dl.google.com`, `maven.google.com`, `repo.maven.apache.org`, `plugins.gradle.org` : inaccessibles ;
aucun Android SDK. Aucun résultat de build n'a été fourni. Le Lot 1 reste donc **non validé par Gradle**.

**Décision :** les Lots 2 à 5 n'ont PAS été commencés. Écrire ~9 000 lignes d'API Android (Firebase Tasks, Retrofit,
Fragments, XML équivalents à Compose) sans pouvoir compiler ni rendre un seul écran produirait du code invérifiable, et un
build local rouge sur 60 fichiers serait très difficile à corriger. Conformément à la règle « ne jamais passer au lot
suivant sans build vert » et « ne jamais prétendre qu'un build a réussi », la migration est suspendue ici.

### Avancement réel (par lignes de Kotlin applicatif, main = 11 885 lignes)
| Mesure | Valeur |
|---|---|
| Logique/modèles convertis en Java (Lot 1) | 2 542 lignes ≈ **21 %** du code main |
| Tests convertis | 21 sur 22 classes (2 544 lignes sur 2 625) |
| Lots 2–5 (repositories, ViewModels, UI ≈ 5 900 lignes Compose, nettoyage Gradle) | **0 %** |
| **Avancement global implémenté** | **≈ 21 %** |
| **Avancement validé par Gradle / sur appareil** | **0 %** |

### Ce que j'attends pour continuer (une seule des deux options)
1. **Résultat local** de `./gradlew assembleDebug testDebugUnitTest` sur `CampusConnect-migration-lot1.zip`
   (sortie complète des erreurs si rouge) → je corrige, puis j'enchaîne le Lot 2.
2. **Ou** un environnement où Gradle peut télécharger ses dépendances (accès à Google Maven, Maven Central, Gradle
   services + Android SDK), ce qui me permettrait d'exécuter le build moi-même à chaque lot.
Pour le Lot 4 (design identique), des **captures d'écran de la version Kotlin**, écran par écran, sont fortement conseillées :
aucun test automatique ne détecte une différence visuelle.

## Journal — Lot 2 (en cours) — session du 28/11/2026

**Mode de travail :** Gradle/Android indisponibles → tout ce qui suit est **NON COMPILÉ par Gradle**. Vérification réalisée :
(a) `javac -source 17` sur la logique pure + 234 tests JUnit (OK, inchangé) ; (b) pour le code Firebase/Android :
analyse syntaxique + typage contre des **stubs écrits à la main** (signatures de Task, Firestore, Auth, Functions, Storage). Ce contrôle
valide la cohérence interne (génériques des chaînes de `Task`, références internes), PAS l'exactitude de l'API réelle des bibliothèques.

### Architecture de transition (décision)
- Repositories en **Java** : opérations = `Task<T>` (méthodes suffixées `…Task`), écoutes temps réel = `Listener<T>` (méthodes préfixées `listen…`).
- Les ViewModels Kotlin non convertis gardent leurs appels `suspend`/`Flow` grâce à **`KotlinBridgeRepos.kt`** (extensions `await()` / `callbackFlow`).
  Fichier temporaire : **à supprimer au Lot 3**.
- `TaskUtils` (Java) : propagation fidèle des exceptions d'origine (pas de `RuntimeExecutionException`), donc `toFrenchMessage()` continue de fonctionner.

### Converti en Java (Lot 2) — originaux Kotlin conservés dans `_migration/kotlin_originaux_lot2/`
| Domaine | Fichiers Java |
|---|---|
| Plateforme | `CampusApp`, `AppCheckSetup` (debug + release), `CampusMessagingService`, `ReminderPrefs/Receiver/Scheduler`, `PendingNavigation`, `ImageUtils` |
| Erreurs Firebase | `FirebaseErrors` (+ extension Kotlin `toFrenchMessage` dans `KotlinBridge.kt`) |
| REST | `CampusApi` (Retrofit `Call`), `RestClient`, `NewsRepository` (**bloquant** : appelé via `withContext(Dispatchers.IO)` dans `CampusViewModel`), test `NewsRepositoryTest.java` |
| Données | `ProfileRepository`, `ScheduleRepository`, `CampusRepository`, `AdminRepository`, `AdminFunctions`, types `Loaded`, `AdminUser`, `UsersPage`, `AuditEntry`, `AuditPage`, `RideOverview`, `Attendance`, `AdminCallException`, `Tuple3`, `QueryListeners`, `Listener`, `TaskUtils` |

### Reste du Lot 2 (Kotlin à convertir, mêmes principes)
`AuthRepository`, `AnnouncementRepository`, `JobsRepository`, `EventsRepository`, `ChatRepository`, `AiRepository`.

### Points d'attention (non vérifiés)
- `PendingNavigation` conserve un `MutableStateFlow` (kotlinx) tant que `MainScaffold` (Compose) le collecte ; à remplacer par LiveData au Lot 4.
- `NewsRepository.load()` n'est plus annulable (appel bloquant) ; comportement réseau/erreurs inchangé (mêmes `ApiErrors`).
- Compilation Kotlin des adaptateurs (`KotlinBridgeRepos.kt`) non testée : dépend des bibliothèques Firebase/coroutines.

## Journal — fin du Lot 2 — session du 28/11/2026 (suite)

### Converti en Java dans cette session (originaux Kotlin conservés dans `_migration/kotlin_originaux_lot2/`)
| Fichier Java | Remplace | Opérations (Task) / écoutes |
|---|---|---|
| `AuthRepository` | `AuthRepository.kt` | `loginTask`, `registerTask`, `sendPasswordResetTask`, `sendEmailVerificationTask`, `reloadUserTask`, `roleFromClaimsTask`, `onSessionStartedTask`, `ensureProfileTask`, `logoutTask` ; `listenAuthState` (distinctUntilChanged reproduit) ; verrou `profileLock` → file de tâches sérialisée |
| `AnnouncementRepository` + `AnnouncementPage` | `AnnouncementRepository.kt` | `firstPageTask`, `nextPageTask`, `urgentTask`, `getTask`, `setReadTask`, `setFavoriteTask`, `markAllReadTask` (lots de 400, commits séquentiels), `publishTask`, `updateTask`, `deleteTask` ; `listenStates` |
| `JobsRepository` | `JobsRepository.kt` | `getJobByIdTask`, `applyJobTask`, `toggleBookmark` (synchrone) ; `listenJobs` ; 6 offres d'exemple **générées depuis le Kotlin par script** (textes non retapés) |
| `EventsRepository` + `QrTicket`, `CheckInResult`, `EventCallException` | `EventsRepository.kt` | `registerTask`, `cancelRegistrationTask`, `issueQrTask`, `checkInTask`, `createEventTask` ; `listenEvents/MyRegistrations/Participants` |
| `ChatRepository` + `MessagePage` | `ChatRepository.kt` | `olderMessagesTask`, `markReadTask`, `openConversationTask`, `searchDirectoryTask` (caractère U+F8FF conservé), `send(…, Consumer<Throwable>)` ; `listenConversations/Conversation/LatestMessages` |
| `AiRepository` | `AiRepository.kt` | `askTask`, `loadChatTask`, `deleteChat` ; `listenChats` (une erreur → liste vide, comme avant) |
| `TaskUtils` (complété) | — | `ignoreFailure` (≈ `runCatching`), `ignoreFailureWithTimeout` (≈ `runCatching { withTimeoutOrNull }`) |

`KotlinBridgeRepos.kt` : ajout des extensions `suspend`/`Flow` pour ces 6 repositories (les ViewModels Kotlin restent inchangés) ;
l'objet temporaire `AdminCalls` a été retiré (plus aucun utilisateur : `AnnouncementRepository` appelle `AdminFunctions` directement).

### Vérifié (JVM, `bash _migration/verification_jvm/run.sh`)
- `javac --release 17 -Xlint:unchecked` des 6 repositories + types associés contre les stubs : **0 erreur, 0 avertissement**.
- Tests de comportement (`Lot2RepoTest`, 23 contrôles OK) : `ignoreFailure`, timeout 3 s sans échec, verrou de profil (séquentiel, une
  erreur ne bloque pas la suite), `markAllRead` (950 ids → commits 400/400/150 en séquence ; liste vide → aucun commit), 6 offres d'exemple
  (ids, favoris/mise en avant par défaut, types, catégories, dates, listes), `toggleBookmark`, `applyJob`.
- Régression Lot 1 : **234 tests JUnit OK**.
- Fidélité des chaînes : 182 littéraux Kotlin analysés ; seuls manquants = gabarits `$…` réécrits en concaténation, une annotation, et `"\uf8ff"` (même caractère).

### NON vérifié
- Tout ce qui touche aux **vraies** API Firebase/Play Services/Android : les stubs sont de mon écriture (signatures de mémoire).
  Points à surveiller au premier build : `Task.continueWithTask` (génériques), `FirebaseUser.getMetadata()`, `GetTokenResult.getClaims()`,
  `DocumentSnapshot.toObject(Class, ServerTimestampBehavior)`, `Query.startAfter(Object...)`, `FirebaseFunctionsException.getCode()`.
- Compilation Kotlin de `KotlinBridgeRepos.kt` (kotlinc + kotlinx-coroutines-play-services absents) et des ViewModels Kotlin appelants.
- Exécution réelle sur appareil/émulateur : écoutes temps réel, App Check, FCM, règles Firestore.
- `NewsRepositoryTest` (dépend de Retrofit/OkHttp) : non exécuté ici.

### Écarts de comportement connus (volontaires, à valider)
1. `AuthRepository` : une annulation de tâche pendant `validateSession` est traitée comme une erreur temporaire (la session est gardée) ; en Kotlin, une `CancellationException` était relancée.
2. `AnnouncementRepository.listenStates` : un état illisible est ignoré (comme avant) ; `AnnouncementState` vide si le document est vide.
3. `AiRepository.askTask` : la lecture des FAQ Firestore est conservée mais son résultat reste inutilisé (comme dans le Kotlin d'origine).
4. `ChatRepository.send` prend un `java.util.function.Consumer<Throwable>` (l'appel Kotlin avec lambda finale reste valide).

### Nettoyage de l'archive
7 fichiers **vides (0 octet)** à la racine, aux noms issus d'une redirection shell accidentelle (`Button(onClick`, `Unit`, `Text(Ton trajet)`,
`Text(Trajet indisponible ou complet)`, `System.currentTimeMillis()`, `System.currentTimeMillis())`, `{`), **exclus de l'archive** (aucun contenu perdu).
Le dossier `backup_rides_20261029_175624/` est conservé tel quel (sauvegarde volontaire).


## Journal — Lot 3 (début) — session du 28/11/2026

**Mode de travail :** Gradle, Android SDK et kotlinc toujours indisponibles (réseau vers Google Maven / Maven Central / Gradle
inaccessible, re-testé). `javac` + JUnit installés via apt (le JDK de l'environnement n'avait que le JRE).
Base rejouée avant de commencer : **234 tests Lot 1 OK, 23 contrôles Lot 2 OK**.

### Converti en Java (originaux Kotlin conservés dans `_migration/kotlin_originaux_lot3/`)
| Fichier Java (`ui/`) | Remplace | Exposé (LiveData) |
|---|---|---|
| `ListenerLiveData` (nouveau) | `.catch{}.stateIn(WhileSubscribed(5000))` | liste temps réel, écoute différée de 5 s, erreur → liste vide |
| `ChatViewModel` | `ChatViewModel.kt` (24 l.) | `getMessages()`, `getUid()`, `send()` (texte blanc ignoré, échec ignoré) |
| `CampusViewModel` | `CampusViewModel.kt` (91 l.) | `getAnnouncements/Schedule/Rides/RideMessage/News/NewsError()`, `loadNews()`, `joinRide`, `createRide`, `clearRideMessage` |
| `JobsViewModel` | `JobsViewModel.kt` (98 l.) | `getJobs/SearchQuery/SelectedCategory/SelectedContractType/BookmarksOnly/ApplicationSuccessMessage()`, `isApplying()`, `filterJobs()` (contains/equals insensibles à la casse, comme Kotlin) |
| `NotificationsViewModel` | `NotificationsViewModel.kt` (98 l.) | `getNotifications/SelectedFilter/UnreadCount()` ; liste remplacée à chaque modification (déclenche la recomposition) |

Écrans Kotlin modifiés (liaison de données uniquement, **aucun changement de design ni de texte**) : `ChatScreen`, `HomeScreen`,
`JobDetailScreen`, `JobsScreen`, `NotificationsScreen`, `RidesScreen`, `MainScaffold`. Gradle : ajout de
`androidx.lifecycle:lifecycle-livedata` (2.8.7) et `androidx.compose.runtime:runtime-livedata` (version du BOM Compose).
`KotlinBridgeRepos.kt` : retrait des extensions `CampusRepository` (7) et `JobsRepository` (3), plus aucun appelant.

### Vérifié (JVM : `bash _migration/verification_jvm/run.sh`, étape 4/4 ajoutée)
- `javac --release 17 -Xlint:unchecked` des 4 ViewModels + `ListenerLiveData` contre les stubs : **0 erreur, 0 avertissement**.
- `Lot3VmTest` : **56 contrôles OK** — écoute différée/annulée/relancée, erreur → liste vide, `send` (blanc ignoré), messages de
  trajet (succès, échec avec/sans message, exception synchrone), actualités (succès, erreur HTTP, `NOT_CONFIGURED` sans erreur),
  filtres d'offres (requête, compétences, catégorie, contrat, favoris), candidature (`isApplying` vrai→faux, message, `onDone`),
  notifications (5 initiales, non lues, `markAsRead`, `markAllAsRead`, filtre).
- Fidélité des chaînes : tous les littéraux des 4 ViewModels Kotlin sont retrouvés à l'identique dans le Java.
- Régression : Lot 1 (234 tests) et Lot 2 (23 contrôles) toujours OK.
- Relecture du diff des 7 écrans : uniquement des lignes de liaison de données.

### NON vérifié
- **Compilation Kotlin des 7 écrans modifiés** (inférence `observeAsState(emptyList())` avec types plateforme Java, import,
  appel `vm.applyToJob(id) { … }` vers la surcharge `Runnable`) — kotlinc absent.
- Les stubs `androidx.lifecycle` / `android.os.Handler` / Retrofit sont **écrits à la main** : ils valident la cohérence interne,
  pas l'exactitude des vraies bibliothèques. Rendu et recomposition Compose réels : non testés.
- Aucun test sur appareil/émulateur ; le design est inchangé par construction (aucune ligne de mise en page modifiée) mais non comparé visuellement.

### Écarts de comportement connus (volontaires, à valider)
1. `JobsViewModel.applyToJob` : si la tâche d'enregistrement échouait, Kotlin laissait l'exception remonter (arrêt de la
   coroutine) ; en Java l'échec est silencieux (message de succès non affiché, `isApplying` remis à faux). En pratique `applyJobTask` n'échoue pas (`ignoreFailure`).
2. `ChatViewModel.send` : l'échec d'envoi est ignoré (comme `runCatching`), sans attendre la fin de la tâche.
3. `CampusViewModel` : les actualités sont chargées sur `TaskUtils.IO` ; le résultat est publié via `postValue` (même comportement visible, plus de `viewModelScope` à annuler).
4. Les écoutes Firestore démarrent à la 1re observation (comme `WhileSubscribed`) ; le délai d'arrêt de 5 s utilise `Handler(Looper.getMainLooper())`.
5. `NotificationsViewModel.unreadCount` est maintenant une `LiveData<Integer>` mise à jour à chaque modification (valeur identique à l'ancien calcul).

---
## Session de reprise — Lot 3 TERMINÉ côté code (point de sauvegarde n°2)

**Lot 3 (ViewModels + écrans) : code terminé, NON validé par Gradle.**

- 13/13 ViewModels en Java (LiveData + Task). Originaux Kotlin et `KotlinBridgeRepos.kt` archivés dans `_migration/kotlin_originaux_lot3/`.
- 14 écrans/fichiers Compose adaptés : `observeAsState` à la place de l'état Compose / `collectAsStateWithLifecycle`
  (Auth, Profile, Conversations, Conversation, Announcements, Assistant, Admin, Schedule, Events, EventDetail, EventParticipants, EventScanner, Home, MainScaffold + MainActivity).
- Adaptations Kotlin↔Java à connaître : pas d'arguments nommés vers Java (`loadAudit(true)`), `ScheduleState`/`QrState` sont des classes scellées Java
  (`is QrState.Idle ->` au lieu de `QrState.Idle ->`), `vm.tab = t` devient `vm.setTab(t)`, `Image(bitmap.asImageBitmap())`.
- Vérification JVM (`bash _migration/verification_jvm/run.sh`) : Lot 2 OK · 234 tests JUnit Lot 1 OK · Lot 3 anciens ViewModels OK · **52 nouveaux contrôles de comportement** (9 ViewModels) OK.
  `-Xlint:unchecked` : 0 avertissement. Les stubs JVM sont écrits à la main : la compilation contre les vraies bibliothèques n'a PAS eu lieu.

**Non vérifié / risques** : le Kotlin des écrans n'a jamais été compilé ici (pas de kotlinc/Gradle). Premier `./gradlew assembleDebug` = premières erreurs probables
(inférence `observeAsState(emptyList())`, imports). `AnnouncementsViewModel.ensureLoaded` ignore un échec (le Kotlin plantait). Les `getValue()` nullables de LiveData sont supposés non nuls après init.

**Lots 4 et 5 : non commencés** (29 écrans Compose → Fragments/XML sans pouvoir rendre ni compiler ; Lot 5 dépend du Lot 4).

---
## Session v18 — 30/11/2026 (environnement : sans Gradle, Android SDK, Maven, javac)
- **Testé réellement :** `functions` → `npm install` + `npm test` : **203/203 OK** (le `node_modules` du ZIP v17 était incomplet).
- **Vérifié statiquement :** `nav_graph.xml` (19 destinations : classes Fragment existantes, argument `id` lu par le code, liens profonds ↔ `Routes.java`) ; `check_gradle_catalog.py` : aucune anomalie.
- **Modifié :** commentaire de `nav_graph.xml` ; README ; NEXT_SESSION ; bandeau « historique » sur `RAPPORT*.md` ; `_migration/build_and_test.ps1` réécrit (NON exécuté sous Windows).
- **Non fait :** build/APK/lint/R8, tests Android, captures d'écran, refonte UI/UX, test à l'exécution Firebase/FCM/Storage/QR/IA, `check_ui.py` et `run.sh` (javac absent). Aucun déploiement, aucune donnée de production touchée.

---
## Session v20 — 30/11/2026 — Audit et corrections finales (Assistant IA, Erreur NOT_FOUND Admin, Dialogues)
- **Assistant IA** : Correction du champ de saisie (`AssistantFragment.java` : passage de `setPlaceholderText` à `setHint`) pour que le texte d'aide reste visible de manière permanente (étiquette flottante Material 3).
- **Erreur NOT_FOUND Admin** : Amélioration de la traduction des `FirebaseFunctionsException` dans `AdminFunctions.java` pour traduire explicitement `NOT_FOUND` en un message français clair (*« Service admin non déployé ou introuvable sur le serveur »*) au lieu d'afficher le code brut.
- **Rapport d'audit et commandes de déploiement** : Génération du rapport complet (.artifacts/audit_and_fixes_report.artifact.md) et documentation des commandes CLI Firebase (`firebase functions:secrets:set GEMINI_API_KEY`, `firebase deploy --only functions,firestore:rules`).
- **Validation** : Vérifié par analyse statique (`analyze_file` : 0 erreur). Exécution Gradle non testée dans cet environnement sandboxé (pas d'accès réseau/SDK).

