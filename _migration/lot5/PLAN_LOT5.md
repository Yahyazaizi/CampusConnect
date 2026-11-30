# Plan d'exécution du Lot 5 (préparé le 30/11/2026 — AUCUNE étape exécutée, rien supprimé)

Base : `CampusConnect-migration-lot4-v13.zip` (sauvegarde officielle, non modifiée) + ajouts de préparation listés en §6.

## 0. Règles
1. **Aucune étape sans accord explicite** de l'utilisateur, étape par étape.
2. **Avant chaque étape** : `_migration/lot5/lot5_wave.sh backup <n>` (zip complet, restauration = le décompresser à la racine).
3. **Après chaque étape** : build + tests (porte de validation). Si rouge → restaurer le backup, ne pas enchaîner.
4. Les originaux Kotlin restent dans `_migration/kotlin_originaux_lot1..4/` (hors compilation) jusqu'à validation finale.

## 1. Porte 0 — AVANT toute étape (non franchie à ce jour)
- `./gradlew assembleDebug testDebugUnitTest` **vert** sur machine avec réseau (jamais exécuté jusqu'ici).
- `python3 _migration/verification_jvm/check_gradle_catalog.py` → « aucune anomalie » (OK à ce jour).
- Essai sur appareil/émulateur du parcours complet (connexion, 19 routes, scanner, notification → conversation, clair/sombre, arabe).

## 2. Faits vérifiés (sur v13)
- 28 `.kt` / 5 812 lignes, **îlot isolé** : 0 symbole défini seulement en Kotlin référencé par le code Java ; 0 import `kotlin*`/`kotlinx*`/`androidx.compose*` dans le Java ; `MainActivity.java` est la seule activité du manifeste (thème `Theme.CampusConnect.Views`).
- Dépendances internes : `ProfileScreen.kt` est **réellement** utilisé (extension `Role.label()`), `KotlinBridge.kt` par 11 fichiers (`copy`), `Color.kt` par 13 → ils sont supprimés en dernier.
- Tests : 22 classes Java / 242 `@Test` ; **234 exécutés et verts** en JVM (21 classes) ; `NewsRepositoryTest` (8) non rejoué (OkHttp/Retrofit/MockWebServer absents). Aucun test Kotlin, aucun `androidTest`.
- Ressources inutilisées (mon analyse = l'inventaire) : 1 string, 15 couleurs, 1 drawable, 3 layouts — **conservées**.

## 3. Étapes (chacune = backup → action → build/tests → accord)
| Étape | Action | Fichiers | Gradle | Risque |
|---|---|---|---|---|
| 1 | **FAIT (additif)** : déclarer explicitement `activity`, `core`, `lifecycle-viewmodel`, `lifecycle-runtime` (mêmes versions) | `libs.versions.toml`, `app/build.gradle.kts` | + 4 `implementation` | très faible ; **à valider par un build** |
| 2 | Supprimer les 17 écrans Compose + `Theme.kt` | `ls: lot5_wave.sh list 2` (18) | inchangé | faible (îlot isolé) |
| 3 | Supprimer composants/thèmes dérivés | `list 3` (6) | inchangé | faible |
| 4 | Supprimer pont + dernières dépendances (`ProfileScreen`, `Color`, `ChatComponents`, `KotlinBridge`) → **0 `.kt`** | `list 4` (4) | inchangé | faible ; `Role.label()` n'est plus utilisé en Java |
| 5 | Nettoyage Gradle : appliquer `app.build.gradle.kts.cible` + `root.build.gradle.kts.cible` (retire plugins `kotlin.android`/`kotlin.compose`, `compose = true`, 12 dépendances Compose/core-ktx/coroutines-play-services) ; retirer aussi les alias inutilisés du catalogue | cibles validées (26 références, 0 anomalie) | **oui** | moyen : 1ᵉʳ vrai test de résolution |
| 6 | Optionnel (sur accord) : supprimer `LocalAssistantEngine`, `AssistantContent` et la partie locale de `AssistantLogicTest` (234 → moins de tests) ; ressources inutilisées ; règle ProGuard `Continuation` obsolète | — | non | faible, mais retire de la couverture |
| 7 | Validation finale : build debug + release (R8), tests, parcours sur appareil, comparaison visuelle avec captures Compose | — | — | — |

## 4. Résolution du risque n°1 `androidx.activity` (faite à l'étape 1)
- Cause : `MainActivity`, `AdminFragment`, `EventScannerFragment`, `ProfileFragment` utilisent `EdgeToEdge`, `OnBackPressedCallback`, `ActivityResultContracts` (dont `PickVisualMedia`), `registerForActivityResult` → artefact **`androidx.activity:activity`**, fourni jusqu'ici seulement par `activity-compose` 1.10.1.
- Sans correctif, retirer `activity-compose` aurait ramené `activity` à la version transitive d'AppCompat/Fragment (≈ 1.8.x) : API présente mais **version différente** de celle actuellement résolue.
- Correctif : `androidx.activity:activity:1.10.1` explicite (`activity = "1.10.1"` = `activityCompose`). Même traitement, pour la même raison, de `androidx.core:core` (← `core-ktx`), `lifecycle-viewmodel` et `lifecycle-runtime` (← modules `lifecycle-*-compose`) à la version `lifecycle = 2.8.7`.
- Contrôle : `check_gradle_catalog.py` — avant : 4 artefacts exigés par le Java non déclarés ; après : aucun.

## 5. Retour arrière
Restaurer le dernier `_backups/lot5_etape<n>_*.zip`. La copie officielle v13 n'est jamais modifiée.

## 6. Modifications faites pendant cette préparation (toutes additives)
`gradle/libs.versions.toml` (+1 version, +4 alias), `app/build.gradle.kts` (+4 lignes), `_migration/verification_jvm/check_gradle_catalog.py` (nouveau), `_migration/lot5/*` (nouveau), `PROJECT_PROGRESS.md`.
