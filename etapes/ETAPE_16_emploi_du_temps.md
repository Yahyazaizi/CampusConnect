# Étape 16 : Emploi du temps (jour, semaine, examens, rappels, administration)

> **Aucun emploi du temps officiel n'est fourni.** Les horaires viennent uniquement de ce que l'administration saisit dans Firestore.
> Les seules données incluses sont des **données de démonstration** repérables (voir plus bas).

## Ce que fait l'écran (Accueil → carte « Emploi du temps »)
- **Jour** : navigation jour précédent/suivant, « Aujourd'hui ». **Semaine** : lundi → dimanche. **Examens** : section distincte (à venir / passés) pour les examens et événements importants.
- Chaque cours : matière, enseignant, salle, heure de début et de fin, public (filière · année · groupe), badge **DÉMO** si c'est une donnée de démonstration.
- **Filtres** (bouton « Filtres et rappels ») : filière, année, groupe. Pré-remplis depuis ton profil. Un cours sans filière/année/groupe renseigné s'affiche pour tout le monde.
- **Conflits** : deux cours du même jour qui se chevauchent dans ton emploi du temps sont signalés « ⚠ Chevauche un autre cours ».
- **Données invalides** (jour inconnu, heure illisible, fin ≤ début, date d'examen incorrecte, document illisible) : jamais affichées dans la grille ; une bannière indique le nombre d'entrées ignorées. Les administrateurs voient lesquelles et peuvent les corriger ou les supprimer.
- **États** : chargement, erreur réseau/droits avec bouton « Réessayer », emploi du temps vide (message différent pour les étudiants et les admins), aucun résultat pour les filtres (bouton de réinitialisation).
- **Rappels locaux** (désactivés par défaut) : notification 10/15/30/60 min avant chaque cours et examen du filtre, sur les 7 prochains jours (examens « toute la journée » rappelés à 08:00). Utilise `AlarmManager` (aucune permission spéciale) + l'autorisation de notifications déjà demandée au lancement.
  - Limite : les alarmes ne survivent pas à un redémarrage du téléphone ; elles sont reprogrammées à la prochaine ouverture de l'écran.
  - Les rappels sont **locaux** : ils ne remplacent pas les notifications FCM de l'étape 9.

## Modèle Firestore
`schedule/{id}` (cours) — les anciens documents restent valides :

| Champ | Type | Remarque |
|---|---|---|
| `course` | string | matière, obligatoire (≤ 80) |
| `teacher` | string | enseignant, facultatif |
| `room` | string | salle, facultatif |
| `day` | string | `Lundi` … `Dimanche` (abréviations/anglais lus par l'app ; l'app écrit le nom complet) |
| `start`, `end` | string | `HH:mm`, `start < end` |
| `filiere` | string | vide = toutes |
| `anneeEtude` | number | 0 = toutes, sinon 1 à 7 |
| `group` | string | vide = tous |
| `demo` | bool | `true` = donnée de démonstration |

`exams/{id}` (examens et événements) : `title`, `type` (`EXAMEN` ou `EVENEMENT`), `date` (`yyyy-MM-dd`, texte pour éviter les décalages de fuseau), `start`/`end` (vides = toute la journée), `room`, `filiere`, `anneeEtude`, `group`, `description`, `demo`.

Aucun index composite n'est nécessaire (pas de requête filtrée : le tri et le filtre se font dans l'app).

## Comment un administrateur gère les horaires
Prérequis : avoir le rôle ADMIN (étape 15 : claim `role`, bouton « Actualiser mes droits »).

**Dans l'application** (écran Emploi du temps, visible seulement pour les admins) :
1. **+ Cours** : matière, jour, début/fin, salle, enseignant, public. Les erreurs de saisie sont affichées sous chaque champ.
2. À l'enregistrement, l'app refuse un **conflit** : même jour, horaires qui se chevauchent, et même salle, **ou** même enseignant, **ou** public qui se recoupe. Le message nomme les cours en conflit.
3. **Modifier / Supprimer** sur chaque carte. **+ Examen / événement** pour la section Examens.
4. Les règles `firestore.rules` imposent les mêmes contrôles côté serveur (jour valide, heures `HH:mm`, début < fin, tailles) et réservent l'écriture aux comptes dont le **claim** vaut ADMIN. Un étudiant qui contournerait l'app est refusé.

**Dans la console Firebase** (saisie en masse) : *Firestore → schedule → Ajouter un document*, avec les champs du tableau ci-dessus. La console contourne les règles : respecte le format (`day` en toutes lettres, `HH:mm`). Les entrées incorrectes seront ignorées par l'app et signalées aux admins.

## Données de démonstration
Rien n'est inséré automatiquement. Pour tester l'écran sans vraies données :
```bash
cd functions && npm install
GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/seed-demo-schedule.js          # ajoute
GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/seed-demo-schedule.js --clear  # supprime
```
- 7 cours et 2 examens/événements **fictifs** : ids `demo_…`, `demo: true`, matières préfixées « [DÉMO] », enseignants « Prof. Démo A… », filière `DEMO` année 1. Ils portent le badge **DÉMO** dans l'app.
- Le script refuse d'écrire si les collections contiennent déjà des données non-démo (sauf `--force`) et `--clear` ne supprime que les documents `demo == true`.
- Pour les voir : filtre filière `DEMO` ou filtres vides.

## Déploiement
```bash
firebase deploy --only firestore:rules
```

## Tests
- `./gradlew testDebugUnitTest` : `ScheduleEngineTest` (jours/heures, données invalides, vues jour/semaine, filtres, conflits), `ScheduleValidatorTest` (formulaires admin), `ReminderPlannerTest` (rappels).
- `cd firestore-tests && npm install && npm test` : règles (lecture connectés, écriture admin seulement, cours/examens invalides refusés).
