# Inventaire préparatoire du Lot 5 (NON exécuté — rien n'a été supprimé)
Établi le 30/11/2026 sur la base v12. **Prérequis avant toute suppression : un `./gradlew assembleDebug testDebugUnitTest` réussi + validation sur appareil/émulateur + accord explicite de l'utilisateur.**

## 1. Fichiers Kotlin encore présents : 28 fichiers, 5 812 lignes (aucun test Kotlin, aucun androidTest)
| Groupe | Fichiers | Remplacé par (Java/XML) | Référencé par du Java ? |
|---|---|---|---|
| Écrans Compose | `AdminScreen`, `AnnouncementsScreen`, `AssistantScreen`, `AuthScreen`, `ChatScreen`, `ChatComponents`, `ConversationScreen`, `ConversationsScreen`, `EventDetailScreen`, `EventParticipantsScreen`, `EventScannerScreen`, `EventsScreen`, `HomeScreen`, `JobDetailScreen`, `JobsScreen`, `NotificationsScreen`, `ProfileScreen`, `RidesScreen`, `ScheduleScreen`, `ScheduleDialogs` (`ui/`) | `*Fragment.java` + `layout/*.xml` + adapters | **Non** (seuls « DeleteTarget » et « Mode » apparaissent : classes imbriquées privées du Java, faux positifs) |
| Composants | `StateViews.kt`, `EventUi.kt`, `components/EmsiLogo.kt` | `layout/view_*_state`, `view_confirmation_banner`, `EventUi.java`, `view_emsi_logo/avatar` | Non |
| Thème Compose | `theme/Color.kt`, `Shape.kt`, `Theme.kt`, `Type.kt` | `values/colors.xml`, `shapes_campus.xml`, `themes_views.xml`, `type_campus.xml` (+ night) | Non. **`Color.kt` doit rester synchronisé avec `colors.xml` tant qu'il existe** (fait pour la couleur d'erreur sombre) |
| Pont | `data/KotlinBridge.kt` (106 l.) | — (facilités Kotlin pour les .kt restants) | Non |
| Déjà archivés (hors source set) | `_migration/kotlin_originaux_lot1..4/` (dont `MainActivity.kt`, `MainScaffold.kt`) | Java | — à conserver comme référence |

## 2. Compose encore *compilé* mais plus *atteignable*
Aucune activité/fragment Java n'instancie un `@Composable` ; `MainActivity.java` est l'unique activité du manifeste. Les 28 `.kt` compilent encore (plugin `kotlin.compose`, `buildFeatures.compose = true`) mais sont du code mort.

## 3. Dépendances Gradle
| Dépendance | Statut | Remarque / risque |
|---|---|---|
| `compose-bom`, `compose-ui`, `ui-tooling(-preview)`, `material3`, `material-icons-extended`, `navigation-compose`, `lifecycle-viewmodel-compose`, `lifecycle-runtime-compose`, `runtime-livedata` | retirables après suppression des `.kt` | — |
| **`androidx.activity:activity-compose`** | retirable **mais** fournit aujourd'hui `androidx.activity` (utilisé par `MainActivity` : `EdgeToEdge`, `ActivityResultContracts`, et les Fragments : `registerForActivityResult`) | **Risque n°1 : ajouter `androidx.activity:activity` (≥ 1.10) explicitement avant de retirer activity-compose** |
| `androidx.core:core-ktx` | retirable (le Java utilise `androidx.core`, fournie par appcompat/material) | vérifier à la compilation |
| `kotlinx-coroutines-play-services` | 0 import Java → retirable | utilisée seulement par les `.kt` |
| Plugins `kotlin.android`, `kotlin.compose`, bloc `kotlin { compilerOptions }`, `buildFeatures.compose` | retirables en dernier | si plus aucun `.kt` ; sinon garder `kotlin.android` |
| `lifecycle-livedata`, `fragment`, `navigation-fragment/ui`, `material`, `appcompat`, `recyclerview`, `constraintlayout`, `swiperefreshlayout`, Firebase, `zxing`, `retrofit(+gson)`, `junit`, `mockwebserver` | **à conserver** | — |
| `proguard-rules.pro` | 0 mention de Compose | à compléter si R8 retire des classes Firebase/Gson au 1er build release |

## 4. Anciennes classes / doublons
- Aucun doublon de nom de classe Java/Kotlin (vérifié) ; doublons *fonctionnels* : 20 écrans `.kt` ↔ 20 fragments, `Theme/Color/Shape/Type.kt` ↔ XML.
- `LocalAssistantEngine`, `AssistantContent` (moteur local par mots-clés) : **plus utilisés par l'app** (AiRepository appelle la Cloud Function) ; conservés uniquement car des tests JUnit Lot 1 existants les couvrent → à supprimer **avec** leurs tests (`AssistantLogicTest`, parties locales) au Lot 5.
- `NewsRepositoryTest` (Retrofit/MockWebServer) : non rejoué ici.

## 5. Ressources inutilisées (analyse par références `R.x.y` / `@x/y` / ViewBinding)
- strings : `admin_user_line_fmt` ; drawables : `bg_avatar_status_offline` ; layouts : `view_loading_state`, `view_error_state`, `view_confirmation_banner` (créés en équivalent de `StateViews.kt` mais non inclus par les fragments : les écrans gèrent leurs états en ligne) ;
- couleurs : 15 (`emsi_primary_green_dark`, `emsi_emerald_light`, `emsi_mint_container(_dark)`, `emsi_gold_light/dark`, `outline_variant`, `status_*` …) — palette d'origine, à conserver tant que le design n'est pas figé.
- **Rien n'a été supprimé.** Suppression sans risque une fois le build vert ; vérifier d'abord que ces ressources ne servent pas à `Color.kt`/Compose (qui disparaît aussi).

## 6. Risques de suppression
1. Retirer `activity-compose` sans déclarer `androidx.activity` ⇒ `EdgeToEdge`/`registerForActivityResult` introuvables (cf. §3).
2. Retirer `kotlin.android` alors qu'un `.kt` subsiste ⇒ erreur de compilation.
3. `Color.kt` désynchronisé de `colors.xml` si l'un est modifié seul.
4. Suppression de `LocalAssistantEngine` ⇒ supprimer/adapter les tests JUnit Lot 1 correspondants (234 → moins).
5. Aucune validation par build à ce jour : **impossible de prouver que la suppression ne casse rien**.
6. Conserver `_migration/` (originaux + scripts de vérification) jusqu'à validation finale.
