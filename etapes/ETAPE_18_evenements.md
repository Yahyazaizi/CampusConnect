# Étape 18 : Événements et contrôle de présence par QR code

## Fonctionnalités
- **Onglets** : À venir (et en cours) · Passés · Mes inscriptions (historique : inscrit, présent, absent, annulé).
- **Détail** : titre, description, lieu, début → fin, organisateur, capacité (jauge, places libres), état.
- **Inscription / annulation** (étudiant), avec capacité et doublons contrôlés par le serveur.
- **QR code personnel** : jeton aléatoire, affiché dans une fenêtre sécurisée (capture d'écran bloquée).
- **Scanner** (organisateur) : permission caméra expliquée, scan continu, retour visuel vert / orange / rouge + vibration + lecture TalkBack.
- **Espace administrateur** : « + Événement », liste des participants (inscrits / présents / absents / annulés, filtres).

## Modèle de sécurité (rien n'est cru sur parole du client)
| Sujet | Mécanisme (côté serveur) |
|---|---|
| Contenu du QR | `ccqr1:` + 192 bits aléatoires. **Aucun uid, nom, ni id d'événement.** Ce n'est qu'une clé de recherche, jamais une preuve. |
| Stockage du jeton | Seul le **hash SHA-256** est stocké (`qrTokens/{hash}`, inaccessible aux clients). Le jeton en clair n'existe que sur le téléphone de l'étudiant. |
| Inscription / annulation / pointage | **Cloud Functions transactionnelles** (`functions/events.js`). Les règles Firestore interdisent toute écriture client sur inscriptions, présences et jetons. |
| Capacité | Lue et mise à jour dans la même transaction que l'inscription : 3 inscriptions simultanées pour 2 places → 2 réussissent. |
| Doublons | Le document d'inscription a pour id l'uid de l'étudiant ; une inscription active existante est refusée. |
| Droits du pointage | Claim `role = ADMIN` du jeton Firebase **et** `organizerId` de l'événement = appelant. Un autre admin, un étudiant, ou l'étudiant lui-même sont refusés. |
| Vérifications au pointage | événement existant · jeton connu, `ACTIVE`, non expiré, **de cet événement** · inscription active de **cet** étudiant · jeton = jeton courant de l'inscription · pas déjà pointé · fenêtre de pointage ouverte. |
| Rejeu | Le jeton passe `USED` dans la transaction du pointage : un second scan (même simultané) est refusé. |
| Double pointage | `attendedAt` déjà posé → refusé ; plus aucun QR n'est délivré après le pointage. |
| QR volé / capturé | Chaque ouverture du QR **révoque le précédent** ; annuler l'inscription révoque aussi le jeton ; le nom de l'étudiant s'affiche à l'organisateur pour contrôle visuel. |
| Données personnelles | QR : aucune. `events` : infos publiques. Liste des participants : lisible par les admins seulement. Historique : lisible par son propriétaire seulement. |

Fenêtres de temps : inscription jusqu'au début ; annulation jusqu'au début (et tant que non pointé) ; pointage de **début − 2 h** à **fin + 2 h** ; jeton valable jusqu'à fin + 2 h.

## Modèle de données
- `events/{id}` : `title`, `description`, `location`, `date` (début), `endsAt`, `capacity`, `registeredCount` (**écrit par le serveur**), `organizerId`, `organizerName`, `createdAt`.
- `events/{id}/registrations/{uid}` (serveur) : `userName`, `status`, `registeredAt`, `cancelledAt`, `attendedAt`, `checkedInBy`, `qrTokenHash`.
- `events/{id}/checkins/{uid}` (serveur) : journal de pointage (`scannedBy`, `scannedAt`).
- `users/{uid}/eventRegistrations/{eventId}` (serveur) : historique personnel.
- `qrTokens/{hash}` (serveur) : `eventId`, `uid`, `status` (ACTIVE / USED / REVOKED), `expiresAt`, `usedAt`, `usedBy`.

## Déploiement
```bash
cd functions && npm install && cd ..
firebase deploy --only firestore:rules,functions    # les Cloud Functions exigent le plan Blaze
```
Les fonctions sont **obligatoires** : sans elles, ni inscription ni pointage ne fonctionnent (c'est voulu).
Après avoir enregistré le jeton App Check de debug, tu peux imposer App Check aux fonctions : `ENFORCE_APP_CHECK=true` dans `functions/.env`, puis redéployer.

### Anciens événements
Ils restent lisibles (capacité illimitée, durée supposée 3 h) mais n'ont pas d'organisateur : personne ne peut pointer. Migration facultative, non destructive :
```bash
cd functions
GOOGLE_APPLICATION_CREDENTIALS=cle.json node scripts/migrate-events.js <uidAdmin> "Nom Admin"                      # simulation
GOOGLE_APPLICATION_CREDENTIALS=cle.json node scripts/migrate-events.js <uidAdmin> "Nom Admin" --apply --capacity=100
```
Les anciens `attendees` sont convertis en inscriptions réelles ; la liste d'origine est conservée mais plus utilisée. Les étudiants ne peuvent plus modifier un événement (l'ancienne inscription par `attendees` est supprimée).

## Tests
- `cd functions && npm test` : **40 tests** (faux Firestore en mémoire avec verrouillage optimiste) : inscription, doublon, capacité, concurrence, annulation, génération du QR (aléa, hash seul stocké, aucun uid dans le jeton), pointage autorisé, et refus : non connecté, étudiant, admin non organisateur, auto-pointage, jeton mal formé / inconnu / d'un autre événement / remplacé / expiré, rejeu, scans simultanés, hors fenêtre, inscription annulée.
- `cd firestore-tests && npm install && npm test` : règles (émulateur Firestore, Java requis) : l'étudiant ne peut ni s'inscrire, ni se pointer, ni lire un jeton ; création et modification d'événement par les seuls admins ; immuabilité de l'organisateur et du compteur ; lecture des participants et de l'historique.
- `./gradlew testDebugUnitTest` : `QrPayloadTest`, `EventEngineTest`, `EventValidatorTest`, `ScanFeedbackTest`.

## Limites connues
- Le QR exige une connexion pour être généré (le jeton vient du serveur) ; le pointage exige aussi une connexion côté organisateur.
- Un QR montré à quelqu'un d'autre reste utilisable une fois tant que l'étudiant n'a pas rouvert son QR : l'organisateur voit le nom du participant pour vérifier son identité.
- Pas de modification / suppression d'événement dans l'interface (les règles les permettent aux admins ; à ajouter si besoin).
