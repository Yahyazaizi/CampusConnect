# Plan d'Audit et de Correction (CampusConnect v19)

## Diagnostic & Preuves par le Code

### A. Erreur NOT_FOUND (Écrans Admin & Assistant)
- **Preuve par le code** : Les noms des fonctions appelées dans Java (`AdminRepository.java`, `AdminFunctions.java`, `AiRepository.java`) correspondent exactement aux exports de `functions/index.js` (`adminDashboard`, `adminListUsers`, `setUserRole`, `adminSaveContent`, `adminRideOverview`, `adminEventAttendance`, `adminDeleteContent`, `askAssistant`).
- **Cause réelle** : L'erreur `NOT_FOUND` provient du SDK Firebase Functions lorsqu'aucune fonction n'a encore été déployée sur le projet Firebase distant (ou en mode hors-ligne sans émulateur Functions).
- **Correction UI** : Traduction centralisée de `NOT_FOUND` (`FirebaseFunctionsException`) en un message français clair (« Service non déployé ou introuvable sur le serveur ») avec bouton « Réessayer », et états de chargement / erreur / vide robustes pour le tableau de bord admin et l'assistant.

### B. Assistant IA (Champ de saisie et Gestion d'erreurs)
- **Cause** : Le placeholder dynamique disparaissait lors de la perte de focus.
- **Correction** : Utilisation de `android:hint` sur le `TextInputLayout` (`fragment_assistant.xml`) pour garder le texte d'aide visible en permanence, et amélioration de la gestion des erreurs réseau/service avec bouton « Réessayer » renvoyant la dernière question.

### C. Dialogue « Créer un utilisateur »
- **Correction** : Remplacement du rôle texte libre par un `AutoCompleteTextView` (Menu déroulant Material) avec les valeurs `ETUDIANT` et `ADMIN`. Validation stricte (nom, email valide, mot de passe ≥ 6 caractères) et correction du style d'autofill.

### D. Dialogue « Ajouter un examen / événement »
- **Correction** : Intégration de sélecteurs de date (`DatePicker`) et d'heure (`TimePicker`), menu déroulant pour l'année (1 à 7), validation chronologique (fin après début), et correction du défilement/padding pour éviter toute troncature.

### E. Cohérence visuelle admin & navigation
- **Correction** : Remplacement du texte « ← Retour » par une Toolbar Material avec flèche, remplacement des emojis par des icônes vectorielles Material, ajout de boîtes de dialogue de confirmation avant suppression (`MaterialAlertDialogBuilder`), et correction de la troncature des labels de navigation.

### F. Qualité générale
- **Vérifications** : Chaînes extraites dans `strings.xml`, accessibilité (contentDescription), cibles tactiles ≥ 48dp, thèmes clair et sombre respectés.
