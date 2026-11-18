# Étape 20 : Messagerie privée entre étudiants (portée sur la base « complet à jour 4 »)

## État de départ (examiné avant la migration)
L'application n'avait qu'**une salle générale codée en dur** : `ChatViewModel` fixait `roomId = "general"` et lisait `rooms/general/messages`. Les règles (`rooms/{room}/messages`) autorisaient **n'importe quel connecté à lire et écrire n'importe quelle salle**, et il n'existait ni conversation, ni liste, ni non-lus.

## Ce qui change (onglet « Chat »)
- **Liste « Messages »** : conversations de l'utilisateur connecté, avec avatar (photo de profil sinon initiales), nom, dernier message (« Toi : … » si c'est moi), heure / « Hier » / jour / date, pastille de **non-lus**, et total de non-lus sur l'icône de l'onglet. Plus récentes d'abord.
- **Nouveau message** : recherche d'un étudiant par nom (au moins 2 lettres, sans tenir compte des accents ni de la casse) → ouvre la conversation existante ou en crée une (une seule par paire).
- **Discussion** : messages texte (2000 caractères max) en temps réel ; les 30 derniers messages sont écoutés en direct, les plus anciens se chargent par pages de 30 en remontant (bouton + chargement automatique) ; séparateurs de jour ; marquage « lu » à l'ouverture et à chaque message reçu écran visible.
- **États** : chargement, erreur avec « Réessayer », liste vide, discussion vide.
- **Salon général conservé** : première ligne de la liste, mêmes messages qu'avant (aucun supprimé ni déplacé), avec un rappel qu'il est visible par tous.
- **Notifications** : à chaque message, le destinataire reçoit une notification FCM (s'il a un token) ; elle ouvre directement la conversation ; pas de notification pour la conversation déjà affichée.

## Modèle de données
| Chemin | Contenu | Écrit par |
|---|---|---|
| `conversations/{uid1_uid2}` | `participants` (2 uids, triés), `members` (nom + photo de chaque participant), `unread` (compteur par participant), `lastMessageText/SenderId/At`, `createdBy`, `createdAt` | Cloud Functions (le client ne peut que remettre à zéro **son** compteur) |
| `conversations/{id}/messages/{id}` | `senderId`, `text`, `createdAt` | le client participant (règles) |
| `directory/{uid}` | nom, `nameLower`, filière, année, photo (ni e-mail ni token) | fonction `syncDirectory` |
| `rooms/general/messages` | historique du salon général, inchangé | clients (règles resserrées) |

L'identifiant `uid1_uid2` (uids triés) garantit une seule conversation par paire, même si les deux ouvrent en même temps.

## Sécurité
| Exigence | Mise en œuvre |
|---|---|
| Liste de participants contrôlée | Création **uniquement** par la fonction `openConversation` (le client ne peut ni créer, ni supprimer, ni modifier `participants`) ; l'interlocuteur doit exister dans l'annuaire, pas de conversation avec soi-même |
| Lecture/écriture réservées aux participants | Règles : `request.auth.uid in conversations/{id}.participants` pour lire la conversation et ses messages et pour y écrire ; un admin n'a **aucun** accès particulier |
| Expéditeur vérifié par le serveur | Règles : `senderId == request.auth.uid` ; horodatage `createdAt == request.time` ; seules les clés `senderId/text/createdAt` ; texte 1–2000 caractères ; ni modification ni suppression. Le déclencheur revérifie : un message dont l'expéditeur n'est pas participant (ou texte invalide) est supprimé sans toucher aux compteurs |
| Pas de rejoindre arbitraire | Aucune règle ni fonction n'ajoute un participant ; pas de création de conversation depuis le client ; écrire dans une conversation inexistante est refusé |
| Messages privés hors collection publique | Les messages privés vivent sous `conversations/…` ; `rooms` n'accepte plus que `general` (lecture comme écriture) |
| Non-lus fiables | Le serveur incrémente le compteur du destinataire de façon idempotente (un message n'est compté qu'une fois même si la fonction est rejouée) ; le client ne peut que remettre le sien à 0 |

Limites connues : pas de blocage ni de signalement d'utilisateur ; pas de limitation de débit côté serveur ; pas de suppression/modification de message ; le texte du message apparaît dans la notification (écran verrouillé) ; l'annuaire (nom, filière, année, photo) est visible de tout étudiant connecté — retire la fonction `syncDirectory` si ce n'est pas souhaité ; pas d'indicateur de non-lus ni de pagination dans le salon général ; un admin ne peut pas modérer les messages privés (il peut le faire via la console Firebase).

## Fichiers
- Serveur : `functions/chat.js` (testé : `functions/test/chat.test.js`), `functions/index.js` (`openConversation`, `onPrivateMessageCreated`, `syncDirectory`), `functions/scripts/migrate-chat.js`.
- Règles : `firestore.rules`, tests `firestore-tests/firestore.rules.test.js` (describe « messagerie privée »).
- Android : `data/MessagingLogic.kt` (le nom `ChatLogic` est pris par l'assistant IA), `ChatRepository.kt`, `ui/ConversationsViewModel.kt`, `ConversationViewModel.kt`, `ConversationsScreen.kt` (liste + nouvelle conversation), `ConversationScreen.kt`, `ChatComponents.kt` (avatar), `PendingNavigation.kt`, `ChatScreen.kt` (salon général), test `MessagingLogicTest.kt`.
- Navigation : `chat` (liste) → `conversation/{id}` (discussion) ; `chat/new` (recherche, remplacée par la discussion à l'ouverture, « retour » ramène à la liste) ; `chat/general` (salon).

## Migration et déploiement
1. `cd functions && npm install && npm test`.
2. `firebase deploy --only functions,firestore:rules` (plan Blaze requis, comme pour les événements).
3. Annuaire des comptes existants : `GOOGLE_APPLICATION_CREDENTIALS=cle.json node scripts/migrate-chat.js` (simulation) puis `--apply`. Le script ne touche à aucun message : il liste aussi les messages de `rooms/*` (le salon `general` est conservé ; un autre salon éventuel n'est plus lisible dans l'app mais reste en base).
4. Tests de règles : `cd firestore-tests && npm test` (Java + émulateur Firestore). Tests Android : `./gradlew testDebugUnitTest`.
5. FCM : un destinataire sans token (ou notifications refusées) reçoit le message sans notification.
