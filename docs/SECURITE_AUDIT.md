# Audit de sécurité statique — CampusConnect (base « complet à jour 7 »)

> Audit **statique** du code et des règles (lecture + tests unitaires). Il ne garantit pas une sécurité absolue : rien n'a été
> testé contre un projet Firebase réel, les règles n'ont pas été exécutées dans l'émulateur (non téléchargeable ici) et Gradle
> n'a pas pu compiler l'application.

## Constats corrigés (avant → après)

| # | Constat (confirmé dans le code) | Gravité | Avant | Après |
|---|---|---|---|---|
| 1 | `photoUrl` libre recopiée dans l'annuaire lisible par tous (`directory`) : URL externe (pixel de suivi), texte injecté, avatar d'un autre | Moyenne | Toute chaîne ≤ 1000 car. | Règle : seule l'URL Storage de **son** `avatar.jpg` ; `chat.js` (`safePhotoUrl`) applique la même liste blanche côté serveur (couvre les anciens profils) |
| 2 | Profil `users/{uid}` sans liste de champs : champs arbitraires jusqu'à 1 Mo, `fcmToken`/`email` non bornés | Moyenne | Aucune liste blanche | `hasOnly` sur les 12 champs réellement écrits par l'app, `fcmToken` ≤ 512, `createdAt` timestamp |
| 3 | E-mail du profil libre (l'admin voit et recherche par e-mail) : usurpation d'identité dans l'espace admin | Moyenne | `email` quelconque à la création | `email` = e-mail du jeton d'authentification (casse ignorée) ; valeur ancienne inchangée tolérée |
| 4 | Tout admin pouvait réécrire n'importe quel profil depuis un client (nom, photo, rôle) sans trace | Moyenne | `allow update … \|\| isAdmin()` | Supprimé : le rôle passe par `setUserRole` (journalisé, jetons révoqués) |
| 5 | Droits admin des fonctions = claim du jeton, valable jusqu'à 1 h après rétrogradation ou désactivation | Haute | `auth.token.role` seul | `assertAdmin` relit le rôle dans Firebase Auth à chaque appel (désactivé ou rétrogradé → refus ; Auth injoignable → refus). Idem pour `checkInAttendee` (pointage) |
| 6 | Fonctions admin sans option App Check ; `eventOpts` était défini **après** leur usage (erreur `ReferenceError` au chargement si on l'avait appliqué naïvement) | Basse | Option absente | Option commune, définie avant, appliquée aux 7 fonctions admin |
| 7 | Salon général : `createdAt` libre (antidatage, message épinglé en l'an 3000), `senderName` non borné | Basse | Non validés | `createdAt` à ±1 h de l'heure serveur, `senderName` ≤ 80 |
| 8 | Storage : n'importe quel nom de fichier, `image/.*` (SVG accepté) | Moyenne | `image/.*` | `avatar.jpg` uniquement, JPEG/PNG/WebP, < 2 Mo ; reste du bucket refusé ; suppression par le propriétaire conservée |
| 9 | Déconnexion : le token FCM restait dans `users/{uid}` et sur l'appareil → les notifications de messages privés du compte précédent arrivaient chez le compte suivant | Moyenne | Seulement `signOut()` | `logout()` retire `fcmToken`, désinscrit du topic, supprime le token FCM, puis ferme la session (délais bornés, jamais bloquant) |
| 10 | Test instable existant (`le jeton ne contient ni … « e1 »`) : échec ~2 % des exécutions | Info | Aléatoire | Sous-chaîne de 2 caractères retirée |

Vérifié **sans** défaut : QR codes (32 octets aléatoires, seul le SHA-256 est stocké, usage unique, expiration, révocation à la réémission,
pointage réservé à l'organisateur), réservations et covoiturage (écritures serveur uniquement, coordonnées privées protégées),
conversations (participants contrôlés, expéditeur imposé par les règles, création par fonction), assistant (authentifié, quota serveur,
clé en secret Firebase, PII retirées), `qrTokens`/`aiUsage`/`adminAuditLogs` (aucun accès client en écriture), manifeste Android
(`allowBackup=false`, trafic clair interdit, composants non exportés sauf l'activité principale), journaux (un seul `console.warn`,
code d'erreur seulement), recherche de secrets (aucune clé, aucun `google-services.json`, aucune clé de service dans l'archive).

## Tests ajoutés
- `functions/test/admin.test.js` : pour **chacune** des 7 fonctions admin, admin rétrogradé (jeton encore ADMIN) → refus sans écriture ; Auth injoignable → refus ; compte désactivé → refus.
- `functions/test/events.test.js` : pointage refusé si l'organisateur n'est plus admin ou si Auth est injoignable.
- `functions/test/chat.test.js` : `safePhotoUrl` (URL externe, http, autre compte, SVG, domaine piégé, trop longue, types invalides).
- `firestore-tests/firestore.rules.test.js` : admin ne modifie plus un profil, photo/e-mail/champs/token, salon général (date et nom). **Écrits, non exécutés.**
- `firestore-tests/storage.rules.test.js` (nouveau) : propriétaire, autre compte, anonyme, SVG/HTML/PDF, nom de fichier, taille, lecture/suppression, reste du bucket. **Écrit, non exécuté.**
- Résultat exécuté ici : **203/203** tests Cloud Functions (186 de départ + 17).

## Dépendances
- `functions` : `npm audit` → 8 vulnérabilités **modérées**, 0 élevée/critique, toutes transitives de `firebase-admin` 13 (`@google-cloud/*`, `google-gax`, `retry-request`, `teeny-request`, `uuid`, `gaxios`). Le correctif proposé est `firebase-admin` 14 (changement majeur) : **non appliqué** (non testable de bout en bout ici). Lockfile inchangé.
- `firestore-tests` : outils de test seulement (non déployés).
- Android (Gradle) : **analyse impossible ici** (aucun accès aux dépôts Maven). À faire : `./gradlew dependencyUpdates` ou l'analyse des dépendances de Play Console / Dependabot.

## Risques résiduels
- Salon général : `senderName` saisi par le client (usurpable ; `senderId` est fiable). Ni anti-spam, ni blocage, ni signalement (messagerie privée comprise).
- Un admin peut lire `users/{uid}` complet (e-mail, `fcmToken`) via les règles.
- Annuaire lisible par tous les comptes connectés (nom, filière, année, photo).
- Les règles Firestore lisent le rôle dans le jeton : un admin rétrogradé garde ses **droits directs de règles** (annonces, emploi du temps, événements) jusqu'à 1 h ; `setUserRole` révoque les jetons de rafraîchissement, mais pas l'ID token en cours. Les fonctions, elles, sont immédiates.
- L'accès Firestore ne exige pas `email_verified` : un compte non vérifié peut lire/écrire selon les règles.
- Inscription ouverte à tout le monde. Les notifications de messages privés affichent le texte à l'écran verrouillé.
- Profil existant avec un champ inconnu : une mise à jour par l'étudiant sera refusée par la nouvelle liste blanche (voir action 7).

## Actions manuelles dans Firebase / Google Cloud
1. Déployer : `firebase deploy --only firestore:rules,storage,functions`. (Rien n'est déployé par ce ZIP.)
2. **App Check** : enregistrer l'app Android (Play Integrity), jetons de debug pour les tests, activer l'application sur Firestore, Storage et Functions, puis `ENFORCE_APP_CHECK=true` dans `functions/.env` et redéployer les fonctions.
3. **Authentication** : restreindre l'inscription (fonction de blocage ou liste de domaines universitaires), exiger l'e-mail vérifié (étudier l'ajout de `request.auth.token.email_verified` dans les règles après avoir testé les flux).
4. Premier admin : `node scripts/set-role.js <email> ADMIN` avec une clé de service **supprimée après usage**. Vérifier dans Authentication > Utilisateurs qu'aucun admin inattendu n'existe.
5. Secrets : `firebase functions:secrets:set GEMINI_API_KEY` ; restreindre la clé API Android (package + SHA-1) dans Google Cloud > Identifiants ; restreindre la clé Gemini ; `GEMINI_MODEL` à un modèle actuel (`node scripts/list-gemini-models.js`).
6. Budget et alertes de facturation (Blaze), alertes sur erreurs de fonctions.
7. **Avant** de déployer les règles : vérifier qu'aucun profil `users/*` n'a de champ hors liste (`uid, name, nom, prenom, email, filiere, anneeEtude, groupe, photoUrl, role, createdAt, fcmToken`). Les profils de l'app respectent cette liste ; un profil ancien avec un champ supplémentaire doit être nettoyé (champ à supprimer) sinon l'étudiant ne pourrait plus modifier son profil.
8. Exécuter `cd firestore-tests && npm install && npm test` (Java requis) : **les tests de règles n'ont pas été lancés ici.**
9. Les anciens fichiers Storage au nom différent de `avatar.jpg` restent lisibles et supprimables, mais ne peuvent plus être remplacés (l'app écrit toujours `avatar.jpg`). Aucune donnée n'est supprimée par cet audit.
10. Compiler et lancer les tests Android (`./gradlew testDebugUnitTest assembleDebug`) : seule la déconnexion (`AuthRepository.logout`, `AuthViewModel.logout`) a changé côté Kotlin.
