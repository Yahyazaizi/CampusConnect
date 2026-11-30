# CampusConnect

### Plateforme mobile intelligente pour la vie universitaire

CampusConnect est une application Android conçue pour faciliter le
quotidien des étudiants et améliorer la communication au sein de
l'établissement. Elle regroupe, dans une seule application, les
informations et les services utiles à la vie du campus.

L'application propose notamment la consultation de l'emploi du temps,
les annonces, les événements, le covoiturage, la messagerie, les
notifications et un assistant intelligent.

------------------------------------------------------------------------

## 1. Fonctionnalités principales

  -----------------------------------------------------------------------
  Module                              Description
  ----------------------------------- -----------------------------------
  Authentification et profil          Connexion des utilisateurs, profil
                                      étudiant et gestion des rôles
                                      Étudiant / Administrateur.

  Emploi du temps                     Consultation par jour ou par
                                      semaine, affichage des examens et
                                      rappels.

  Annonces                            Publication et consultation
                                      d'annonces classées par catégorie
                                      et priorité, avec recherche et
                                      favoris.

  Événements                          Consultation, inscription et
                                      gestion de la présence à l'aide de
                                      QR codes.

  Covoiturage                         Espace dédié aux propositions et
                                      recherches de trajets entre
                                      étudiants.

  Messagerie                          Conversations privées, indicateurs
                                      de messages non lus et salon
                                      général.

  Assistant IA                        Assistant en français et en arabe,
                                      avec historique et réponses fondées
                                      sur les sources disponibles.

  Notifications                       Notifications push pour informer
                                      les utilisateurs des nouveautés et
                                      événements importants.
  -----------------------------------------------------------------------

Les fonctionnalités indiquées correspondent à l'architecture et au
périmètre décrits dans le projet. Leur disponibilité effective dépend de
la configuration des services Firebase et de la validation sur appareil.

## 2. Technologies utilisées

-   **Langage :** Java 17
-   **Interface Android :** Fragments XML, Android Views, Navigation
    Component et Material Components
-   **Backend et services :** Firebase Authentication, Cloud Firestore,
    Cloud Functions, Firebase Cloud Messaging et Firebase Storage
-   **Communication REST :** Retrofit (optionnelle selon la
    configuration)
-   **QR codes :** ZXing
-   **Build :** Gradle

## 3. Organisation du projet

Le dépôt contient notamment :

-   `app/` : application Android et ses sources Java/XML
-   `functions/` : fonctions Firebase côté serveur
-   `etapes/` : documentation détaillée des différentes étapes de
    réalisation
-   `docs/` : guides techniques, validation et informations
    complémentaires
-   `NEXT_SESSION.md` : notes de reprise et tâches restantes

Pour comprendre le fonctionnement d'un module, consulter le document
correspondant dans `etapes/`.

## 4. Installation et lancement

### Prérequis

-   Android Studio
-   JDK 17
-   Android SDK correspondant au `compileSdk` défini dans le projet
-   Un projet Firebase configuré pour l'application
-   Un appareil Android ou un émulateur

### Étapes

1.  Télécharger ou cloner le dépôt Git.
2.  Ouvrir le dossier racine du projet dans Android Studio avec **File →
    Open**.
3.  Attendre la synchronisation Gradle et installer les composants SDK
    demandés.
4.  Ajouter le fichier `google-services.json` fourni par le projet
    Firebase correspondant.
5.  Vérifier que le package Android déclaré dans Firebase correspond à
    celui de l'application.
6.  Sélectionner un appareil ou un émulateur, puis lancer l'application
    avec **Run**.

Le fichier `google-services.json` est une configuration propre au projet
Firebase. Il doit être obtenu depuis la console Firebase et placé dans
`app/`. Ne pas utiliser un fichier provenant d'un autre projet.

### Compilation depuis le terminal

Sous Windows PowerShell :

``` powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
```

Pour générer l'APK de test, le fichier se trouve normalement ici :

``` text
app/build/outputs/apk/debug/app-debug.apk
```

## 5. Configuration de Firebase et de l'assistant IA

L'application utilise Firebase pour l'authentification, les données, les
notifications, le stockage et les fonctions serveur.

Avant de tester les modules dépendants de Firebase :

-   configurer le projet Firebase ;
-   enregistrer l'application Android avec son identifiant de package ;
-   placer le fichier `app/google-services.json` correspondant ;
-   déployer et configurer les Cloud Functions nécessaires ;
-   définir les secrets requis côté serveur.

Pour l'assistant IA, consulter `etapes/ETAPE_19_assistant_ia.md`. La clé
du fournisseur IA doit rester dans les secrets côté serveur : elle ne
doit pas être intégrée au code Android ni publiée dans le dépôt.

## 6. État de validation

La distinction entre compilation, tests automatisés et essais réels est
importante. Un build réussi ne garantit pas à lui seul que tous les
services distants et toutes les fonctionnalités fonctionnent sur un
téléphone.

### Résultats documentés dans la version de travail

-   Les tests des Firebase Cloud Functions sont indiqués comme réussis :
    **203 tests sur 203**, selon le rapport de travail fourni.
-   Le graphe de navigation et les destinations sont documentés comme
    ayant fait l'objet d'une vérification statique.
-   La configuration Gradle et les modules applicatifs sont décrits dans
    la documentation du projet.

### Points à valider avant une livraison finale

-   Configuration Firebase réelle et présence du bon
    `google-services.json`.
-   Compilation et tests Android sur l'environnement de livraison.
-   Exécution sur téléphone et émulateur.
-   Authentification et règles d'accès Firestore.
-   Réception des notifications FCM.
-   Lecture et génération des QR codes.
-   Échanges réels avec l'assistant IA et disponibilité du modèle côté
    serveur.
-   Vérification visuelle des écrans sur différentes tailles
    d'appareils.

**État local communiqué pour la migration Java v19 :**
`testDebugUnitTest`, `lintDebug`, `assembleDebug` et `assembleRelease`
ont été exécutés avec succès sur Windows. Un essai sur téléphone a
toutefois révélé une erreur d'initialisation Firebase liée à l'absence
de `app/google-services.json`. La configuration Firebase doit donc être
ajoutée avant de considérer le lancement sur appareil comme validé.

## 7. Documentation complémentaire

-   `NEXT_SESSION.md` : état du travail et consignes pour reprendre le
    projet.
-   `docs/GUIDE_VALIDATION_WINDOWS.md` : procédure de validation sous
    Windows.
-   `docs/API_REST.md` : état et architecture envisagée pour l'API REST.
-   `etapes/ETAPE_19_assistant_ia.md` : architecture et configuration de
    l'assistant IA.
-   `etapes/ETAPE_21_espace_admin.md` : périmètre de l'espace
    administrateur.

## 8. Améliorations prévues

L'espace administrateur peut être approfondi afin de proposer un tableau
de bord, la gestion des rôles et des contenus ainsi qu'un journal
d'audit. L'intégration d'une API REST reste documentée comme une
possibilité d'évolution ; elle ne doit pas être présentée comme un
backend déjà opérationnel si elle n'est pas effectivement déployée.

------------------------------------------------------------------------

**CampusConnect --- Un espace numérique pour simplifier la vie
universitaire.**
