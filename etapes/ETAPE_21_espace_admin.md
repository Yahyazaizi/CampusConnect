# Étape 21 : Espace administrateur

Onglet **Admin** (visible uniquement pour un compte ADMIN) → hub de 9 sections : tableau de bord, annonces, événements et présences, cours, examens, covoiturage (consultation), catégories et contenus administratifs, utilisateurs et rôles, journal d'audit.

## Sécurité (défense en profondeur)
| Exigence | Mise en œuvre |
|---|---|
| Interfaces séparées | `AdminScreen` + onglet absent pour un étudiant (`AdminAccess.canEnter`, permission `ACCESS_ADMIN_SPACE`) ; écran « Accès refusé » si la route est atteinte autrement. Simple confort d'affichage. |
| Rôle vérifié côté serveur | `functions/admin.js` : `requireAdmin` lit le **claim `role` du jeton** à chaque appel (jamais un paramètre, jamais `users.role`). Étudiant → `permission-denied`, non connecté → `unauthenticated`. |
| Règles Firestore | `faq`, `faqCategories`, `adminServices` : écriture refusée à tous les clients ; suppression d'annonces, événements, cours, examens : refusée aux clients (passage obligé par `adminDeleteContent`) ; `adminAuditLogs` : lecture admin, écriture serveur seule. |
| Pas d'élévation de privilèges | Le rôle n'est modifiable que par `setUserRole` (admin, claim posé côté Admin SDK, sessions révoquées à la rétrogradation, auto-rétrogradation refusée). Les règles interdisent déjà tout changement de `role` dans le profil. Le premier admin se crée avec `scripts/set-role.js`. **Aucun droit admin par défaut.** |
| Permissions par opération | Chaque fonction appelle `requireAdmin` ; liste blanche des collections supprimables et des types de contenu (`Object.hasOwn`, clés de prototype refusées) ; champs inconnus ignorés (impossible d'écrire `role`, `createdBy`…). |
| Journal | `adminAuditLogs` : écrit **dans la même transaction** que la modification (pas de modification sans trace). Contient : date serveur, uid de l'admin, action, cible, libellé court. Jamais de jeton, mot de passe, e-mail, téléphone ni contenu de document (`safeDetails` filtre). |
| Covoiturage | Consultation seule : noms publics et statuts des demandes, jamais contact ni point de rendez-vous ni uid passager (les règles les refusent aussi aux admins). Chaque consultation est journalisée. |

## Fonctions (Cloud Functions callables)
`adminDashboard`, `adminListUsers` (pagination par curseur, recherche par préfixe d'e-mail, sans jeton FCM), `setUserRole`, `adminDeleteContent`, `adminSaveContent` (faq, services, catégories), `adminRideOverview`, `adminEventAttendance`.

## Statistiques
Lues à l'instant dans la base (plafond 1000 documents par collection). Valeur illisible = `null` → « — » / « Indisponible » ; plafond atteint → « valeurs partielles ». Aucune valeur par défaut ni estimation.

## Recherche, filtres, pagination, confirmations
Listes : recherche sans accent ni casse, filtre par badge, 15 par page (`AdminList`). Utilisateurs et journal : pagination par curseur. Confirmation avant suppression, changement de rôle et suppression de contenu.

## Réutilisation
Création/modification des annonces, événements et cours/examens : écrans existants (bouton « Créer / modifier dans l'écran de gestion »). Leurs suppressions passent désormais par `AdminCalls.deleteContent`.

## À faire pour déployer
`cd functions && npm install && npm test` ; `firebase deploy --only functions,firestore:rules` ; créer le premier admin : `node scripts/set-role.js <email> ADMIN`.

## Limites connues
- Modifier un contenu depuis la liste ne pré-remplit que le titre : la réponse d'une question doit être ressaisie (les champs vides d'un service conservent leur valeur).
- Les modifications d'annonces, d'événements et de cours faites par les écrans de gestion existants restent des écritures directes validées par les règles : elles ne sont pas dans le journal (seules les suppressions, rôles et contenus administratifs le sont).
- Statistiques : plafond de lecture de 1000 documents par collection (signalé « partiel »).
