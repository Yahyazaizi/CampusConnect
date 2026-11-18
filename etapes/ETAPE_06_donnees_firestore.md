# Étape 6 : Couche données Firestore temps réel

## Fichiers
- `data/CampusRepository.kt` : `Query.asFlow()` (écouteur Firestore → Flow) et toutes les opérations :
  annonces, planning, événements, covoiturage, chat, FAQ, inscription, check-in QR.
- `ui/CampusViewModel.kt` : expose les flux en `StateFlow` + actions (participer, réserver, scanner).
- `ui/ChatViewModel.kt` : messages de la salle `general` + envoi.

## Principe
Chaque `Flow` écoute Firestore et se désabonne tout seul (`awaitClose`).
`stateIn(WhileSubscribed(5000))` garde l'écoute 5 s après la sortie d'un écran (rotation) puis la coupe.
En cas d'erreur (permissions, index), le flux émet une liste vide au lieu de planter.

## Données de test (console Firestore)
| Collection | Champs |
|---|---|
| `announcements` | `title`, `body`, `createdAt` (timestamp) |
| `schedule` | `course`, `room`, `day`, `start` ("08:30"), `end`, `group` |
| `events` | `title`, `description`, `location`, `date` (timestamp), `attendees` (array vide) |
| `faq` | `question`, `answer` |

## Remarques
- `orderBy` sur `schedule`, `events` et `announcements` : si Logcat affiche « index required », clique sur le lien fourni.
- Nombre de places d'un trajet limité à 1–8 à la création.

## Prochaine étape
Étape 7 : écrans Accueil, Événements + QR, Covoiturage, Chat, et navigation.
