# Étape 4 : Modèles de données

Fichier ajouté : `app/src/main/java/com/campusconnect/app/data/Models.kt`

## Les 7 modèles
| Classe | Collection Firestore | Rôle |
|---|---|---|
| `UserProfile` | `users/{uid}` | profil + token FCM |
| `Announcement` | `announcements` | annonces de l'administration |
| `ScheduleItem` | `schedule` | emploi du temps |
| `Event` | `events` | événements, `attendees` = liste d'UID inscrits |
| `Ride` | `rides` | covoiturage, `passengers` = liste d'UID |
| `ChatMessage` | `rooms/{room}/messages` | messagerie temps réel |
| `FaqItem` | `faq` | base de connaissances de l'assistant IA |

## Points à retenir
- Valeurs par défaut partout : Firestore a besoin d'un constructeur sans argument.
- `@DocumentId` remplit `id` avec l'ID du document ; il n'est pas stocké comme champ.
- Les noms de champs doivent correspondre exactement à ceux de Firestore (étape 16 du guide : données de test).
- `from` est un mot courant mais pas un mot réservé Kotlin : il compile sans problème.

## À faire
1. Sync + Build (Build → Make Project) : aucune erreur attendue.
2. Rien ne change visuellement : ces classes serviront aux étapes 5 et 6.

## Prochaine étape
Étape 5 : authentification (`AuthRepository`, `AuthViewModel`, écran de connexion).
