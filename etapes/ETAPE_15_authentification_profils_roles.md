# Étape 15 : Authentification complète, profil étudiant et rôles

## Ce qui est en place
- **Inscription** : nom, prénom, email, mot de passe (8 car. min., lettres + chiffres) + confirmation, filière facultative. Validation locale en français (`data/Validation.kt`). Pour imposer l'email étudiant, renseigne `AuthValidator.allowedEmailDomains` (ex. `listOf("emsi-edu.ma")`) : appliqué à l'inscription seulement, jamais à la connexion.
- **Connexion / déconnexion / session** : `AuthRepository.authState()` écoute Firebase ; l'écran affiché suit l'état réel (`AuthViewModel.uid`). Un compte supprimé ou désactivé est déconnecté au lancement. Les ViewModels privés sont créés **par UID** (`MainScaffold`) : un autre compte ne retrouve jamais les données du précédent.
- **Vérification email** : envoyée à l'inscription. Bannière « Email non vérifié » (renvoyer / j'ai vérifié) sur l'accueil et le profil. Elle **ne bloque pas** l'accès, pour ne pas verrouiller les comptes existants.
- **Mot de passe oublié** : écran dédié, message neutre (ne révèle pas si le compte existe).
- **Erreurs** : `AuthErrors` / `toFrenchMessage()` (identifiants, réseau, trop de tentatives, compte désactivé, droits refusés, Storage…).
- **Profil** : `uid, name, nom, prenom, email, filiere, anneeEtude, groupe, photoUrl, role, createdAt` (`UserProfile`). Écran `ProfileScreen` : affichage du compte, modification validée, changement de photo (Firebase Storage, JPEG 512 px max).
- **Rôles** : `ETUDIANT` (défaut) et `ADMIN`. L'admin voit le formulaire « Publier une annonce » (`Permissions`). Le rôle de l'interface vient du **Custom Claim** du jeton.
- **Sécurité réelle** : `firestore.rules` et `storage.rules`. L'interface masque seulement des boutons ; un client modifié est refusé par le serveur.
  - le champ `users/{uid}.role` ne donne **aucun droit** ;
  - un étudiant ne peut ni créer un profil ADMIN, ni changer son rôle, ni modifier `uid`, `email`, `createdAt` ;
  - annonces, planning, FAQ, création d'événements, suppression de messages : admins seulement (claim).
- **Migration** : à chaque ouverture de session, `ensureProfile()` complète les anciens profils (champs manquants uniquement, rôle `ETUDIANT`, `createdAt` = date de création du compte, prénom/nom déduits de `name`). Rien n'est supprimé ni écrasé. Comptes et données existants sont conservés. Les mots de passe ne sont jamais stockés dans Firestore (Firebase Auth les gère).

## À faire dans la console Firebase
1. **Authentication → Sign-in method** : « Adresse e-mail/Mot de passe » activé (déjà fait à l'étape 2).
2. **Authentication → Templates** : pour *Validation de l'adresse e-mail* et *Réinitialisation du mot de passe*, clique sur le crayon, choisis la langue **Français** et personnalise l'expéditeur / l'objet si besoin.
3. **Authentication → Settings → Authorized domains** : vérifie que ton domaine d'envoi est listé (le lien d'email utilise le domaine `*.firebaseapp.com` par défaut).
4. *(Recommandé)* **Authentication → Settings → Password policy** : longueur mini 8 + chiffre, pour aligner le serveur sur l'application.
5. **Storage → Commencer** : crée le bucket (région proche, ex. `europe-west1`). Firebase exige désormais le **plan Blaze** pour créer un bucket ; la photo de profil ne fonctionne pas sans lui, le reste de l'app oui.
6. **Déployer les règles** (Firebase CLI) :
   ```bash
   firebase use --add
   firebase deploy --only firestore:rules,storage
   ```
   ou colle `firestore.rules` dans *Firestore → Règles* et `storage.rules` dans *Storage → Règles*.
7. **Cloud Function `setUserRole`** (plan Blaze) : `cd functions && npm install && cd .. && firebase deploy --only functions`.
8. **Créer le premier administrateur** (une seule fois, depuis ta machine) :
   - Console → *Paramètres du projet → Comptes de service → Générer une nouvelle clé privée* (ne jamais la versionner, la supprimer après).
   - Crée d'abord le compte dans l'app, puis :
     ```bash
     cd functions
     GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/set-role.js ton.email@exemple.com ADMIN
     ```
   - Dans l'app : Profil → **Actualiser mes droits** (ou reconnexion). Le rôle « Administrateur » apparaît et le formulaire d'annonces s'affiche.
9. Pour les admins suivants, appelle la fonction `setUserRole` (`{ uid, role }`) depuis un compte admin, ou relance le script.
10. Ajoute `google-services.json` à jour dans `app/` si tu as recréé l'app Android.

## Tests
- **Unitaires (JVM, sans Firebase)** : `./gradlew testDebugUnitTest` → `AuthValidatorTest`, `AuthErrorsTest`, `ProfileValidatorTest`, `ProfileMigrationTest`, `PermissionsTest`, `QrPayloadTest`.
- **Règles Firestore (émulateur, Java requis)** : `cd firestore-tests && npm install && npm test` → vérifie qu'un étudiant ne peut pas se donner le rôle ADMIN, que les anciens profils se migrent, que seul un admin (claim) publie des annonces, etc.
- **À la main** : inscription → email reçu → connexion ; mot de passe oublié ; modification du profil ; photo ; déconnexion (retour à l'écran de connexion, plus d'accès aux onglets) ; compte promu admin.

## Limites connues
- La vérification d'email n'est pas obligatoire côté règles (sinon les comptes existants seraient bloqués).
- Après un changement de rôle, le jeton garde l'ancien rôle jusqu'à son renouvellement (≤ 1 h) : d'où le bouton « Actualiser mes droits ».
- Les anciens profils dont `name` contient un nom composé reçoivent une séparation prénom/nom approximative (1er mot = prénom) : l'étudiant peut la corriger dans son profil.
