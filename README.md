# CampusConnect — Campus universitaire intelligent

Application Android de vie étudiante : emplois du temps, événements, annonces,
covoiturage, messagerie, assistant IA, notifications push et QR codes.

**Stack (v17) :** Java · Vues Android (Fragments XML + Navigation Component + Material) · Firebase (Auth, Firestore, FCM, Functions, Storage) · API REST optionnelle (Retrofit) · ZXing

> **État de validation (30/11/2026)** : le code n'a **jamais été compilé par Gradle** (SDK Android et dépôts Maven inaccessibles dans l'environnement de travail). Testé réellement : Cloud Functions (`cd functions && npm install && npm test` → 203/203). Vérifié statiquement seulement : graphe de navigation (19 destinations), catalogue Gradle. **Non testé** : build Android, tests unitaires Android, lint, R8, exécution sur appareil/émulateur, UI, FCM, scanner QR, assistant IA. Voir `NEXT_SESSION.md` et `docs/GUIDE_VALIDATION_WINDOWS.md`.

## Progression

| # | Étape | État |
|---|-------|------|
| 1 | Environnement et création du projet | ✅ dans ce ZIP |
| 2 | Configuration de Firebase | ⏳ |
| 3 | Configuration Gradle (dépendances) | ✅ dans ce ZIP |
| 4 | Modèles de données | ✅ dans ce ZIP |
| 5 | Authentification | ✅ dans ce ZIP |
| 6 | Couche données (Firestore temps réel) | ✅ dans ce ZIP |
| 7 | Écrans : accueil, événements + QR, covoiturage, chat | ✅ dans ce ZIP |
| 8 | Assistant IA (Gemini) | ✅ dans ce ZIP |
| 9 | Notifications push + API REST | ✅ dans ce ZIP |
| 10 | Sécurité, tests et publication | ✅ dans ce ZIP |
| 11 | Notifications FCM (guide) | ✅ = étape 9 (`ETAPE_11`) |
| 12 | ViewModels (guide) | ✅ = étapes 5 à 8 (`ETAPE_12`) |
| 13 | Écrans Compose (guide) | ✅ = étape 7 (`ETAPE_13`) |
| 14 | Navigation et activité (guide) | ✅ = étape 7 (`ETAPE_14`) |
| 15 | Authentification, profil étudiant, rôles ETUDIANT/ADMIN | ✅ dans ce ZIP |
| 16 | Emploi du temps (jour/semaine, examens, rappels, admin) | ✅ dans ce ZIP |
| 17 | Annonces (catégories, priorités, recherche, lu/favoris, admin) | ✅ dans ce ZIP |
| 18 | Événements (inscription, QR de présence sécurisé, pointage, participants) | ✅ dans ce ZIP |
| 19 | Assistant IA (FR/AR, historique, quotas, sources validées) | ✅ dans ce ZIP |
| 20 | Messagerie privée (conversations, non-lus, notifications, salon général conservé) | ✅ dans ce ZIP |

Chaque étape détaillée se trouve dans le dossier `etapes/`.

## Ouvrir le projet

1. Décompresse le ZIP dans un dossier **sans espaces ni accents**.
2. Android Studio → **File → Open** → sélectionne le dossier `CampusConnect`.
3. Attends la synchronisation Gradle (2 à 5 minutes la première fois).
4. Sélectionne un émulateur ou ton téléphone, puis clique sur **▶ Run 'app'**.
5. L'écran de connexion de CampusConnect doit s'afficher (il faut `app/google-services.json`, étape 2).

Si Android Studio propose de mettre à jour le plugin Android Gradle (AGP),
tu peux accepter. Garde `compileSdk = 36` (installe l'API 36 via le SDK Manager si besoin).

## Assistant IA (étape 19)
Voir `etapes/ETAPE_19_assistant_ia.md` : architecture, sécurité, configuration (clé Gemini en secret Firebase, modèle configurable) et recette.

- Étape 21 : espace administrateur (tableau de bord réel, rôles, contenus, journal d'audit) → `etapes/ETAPE_21_espace_admin.md`
- API REST : état réel (aucun backend), configuration et architecture proposée → `docs/API_REST.md`
