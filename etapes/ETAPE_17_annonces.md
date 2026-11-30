# Étape 17 : Module des annonces

## Fonctionnalités (Accueil → « 📢 Annonces → Voir tout »)
- **Liste** : plus récentes en premier, avec catégorie, priorité, date de publication, auteur, extrait, pastille ● pour les non lues, étoile pour les favoris.
- **Recherche** (titre, contenu, auteur, catégorie ; insensible à la casse et aux accents, tous les mots doivent être présents) et **filtres** par catégorie + « Toutes / Non lues / Favoris ».
- **Détail** : contenu complet, dates de publication / modification / expiration, favori, « Marquer comme non lue ». L'ouverture marque l'annonce comme lue.
- **Urgentes** : section « 🚨 Urgentes » en tête de liste et sur l'accueil (priorité `URGENTE`, non expirées). La notification push porte « 🚨 Urgent : ».
- **Chargement progressif** : pages de 15 (curseur Firestore `orderBy(createdAt desc)` + `startAfter`) ; la page suivante se charge quand la fin de liste est visible, plus un bouton « Charger plus ».
- **Administrateurs** : « + Annonce » (publier), « Modifier » et « Supprimer » dans le détail, interrupteur « Afficher les expirées ».
- États : chargement, erreur avec « Réessayer », liste vide, aucun résultat (bouton « Réinitialiser »).

## Modèle `announcements/{id}`
| Champ | Remarque |
|---|---|
| `title` (≤ 120), `body` (≤ 5000) | titre et contenu (`body` existait déjà) |
| `category` | `GENERAL`, `SCOLARITE`, `EXAMENS`, `EVENEMENTS`, `VIE_CAMPUS`, `STAGES` (vide/inconnu = `GENERAL`) |
| `priority` | `NORMALE`, `IMPORTANTE`, `URGENTE` (vide/inconnu = `NORMALE`) |
| `createdAt` | date de publication, **posée par le serveur** à la création, immuable ensuite (existait déjà) |
| `updatedAt` | posée par le serveur à chaque modification |
| `expiresAt` | facultatif ; l'annonce est masquée après cette date |
| `authorId` | UID de l'admin qui publie (vérifié par les règles) ; `authorName` est informatif |

États personnels : `users/{uid}/announcementStates/{announcementId}` → `read`, `favorite`, `readAt` (synchronisés entre appareils, lisibles uniquement par leur propriétaire).

## Sécurité (vérifiée côté serveur : `firestore.rules`)
- **Lecture** : tout compte connecté.
- **Publier / modifier / supprimer** : uniquement un compte dont le **Custom Claim `role` vaut `ADMIN`** (étape 15). Le champ `role` du profil et l'interface ne comptent pas : un étudiant, même avec un client modifié, est refusé.
- **Publication** : `authorId` = UID de l'admin connecté, `createdAt` = heure du serveur (pas d'antidatage), titre/contenu/catégorie/priorité valides, `expiresAt` dans le futur, aucun champ inconnu.
- **Modification** : `createdAt` et `authorId` ne peuvent pas changer, `updatedAt` = heure du serveur. Exception : une **ancienne annonce sans auteur** est « signée » par l'admin qui la modifie en premier.
- **Expiration** : c'est un masquage d'affichage, **pas un contrôle d'accès** (les règles ne peuvent pas filtrer une liste selon la date). Une annonce expirée reste lisible par requête directe.
- **Lu / favoris** : chacun ne lit et n'écrit que les siens, clés `read`, `favorite`, `readAt` uniquement.

## Anciennes annonces : rien n'est supprimé
- Les annonces existantes (`title`, `body`, `createdAt`) s'affichent telles quelles : catégorie Général, priorité Normale, pas d'expiration, pas d'auteur.
- Migration facultative et non destructive (ajoute seulement les champs manquants) :
  ```bash
  cd functions && npm install
  GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-announcements.js          # simulation
  GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-announcements.js --apply  # écrit
  ```
- Attention : les règles refusent les champs inconnus. Si tu as ajouté à la main d'autres champs dans une annonce, une modification depuis l'app sera refusée tant qu'ils existent.
- L'ancien formulaire de publication de l'accueil est remplacé par « + Annonce » (il n'aurait plus passé les règles).

## Déploiement
```bash
firebase deploy --only firestore:rules,functions   # functions : plan Blaze
```
Aucun index composite n'est nécessaire (tri sur un seul champ, filtre d'égalité simple pour les urgentes).

## Limites connues
- La recherche et les filtres portent sur les annonces **déjà chargées** (pagination). La page suivante se charge automatiquement quand la liste filtrée est courte, mais une très ancienne annonce n'apparaît qu'une fois sa page chargée.
- La liste se met à jour à l'ouverture, avec « Actualiser » et après une publication ; elle n'est pas en temps réel (les notifications push signalent les nouvelles annonces).
- Les urgentes sont lues par une requête séparée (30 max).

## Tests
- `./gradlew testDebugUnitTest` : `AnnouncementEngineTest` (tri, fusion, recherche sans accents, catégories, lu/favoris, expiration, urgentes, valeurs par défaut des anciennes annonces), `AnnouncementValidatorTest` (champs, longueurs, expiration).
- `cd firestore-tests && npm install && npm test` : un étudiant ne peut ni publier ni modifier ni supprimer ; un admin publie avec auteur et date serveur ; dates antidatées, auteur usurpé, champs invalides et champs inconnus refusés ; immuabilité de `createdAt`/`authorId` ; migration d'une ancienne annonce ; états lu/favoris privés.
