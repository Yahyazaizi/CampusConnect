# Étape 19 — Assistant IA universitaire (FR / العربية)

## Ce qui change
| Avant | Après |
|---|---|
| L'app appelait Gemini directement (Firebase AI Logic) avec toute la FAQ dans la consigne | L'app appelle la Cloud Function **`askAssistant`** ; plus aucune dépendance `firebase-ai` dans l'APK |
| Aucune limite, erreurs brutes, aucun historique | Quota serveur (30 questions/jour, 3 s mini entre deux), erreurs traduites FR/AR, historique par utilisateur |
| Réponses libres du modèle | Réponses **uniquement** à partir de `faq` (documents validés) ; sans source → le modèle n'est **pas appelé** et l'étudiant est orienté vers un service |

Fichiers : `functions/assistant.js`, `functions/test/assistant.test.js`, `functions/scripts/list-gemini-models.js`, `data/AssistantLogic.kt`, `data/AiRepository.kt`, `ui/AssistantViewModel.kt`, `ui/AssistantScreen.kt`, `firestore.rules`, `firestore-tests/`.

## Sécurité et données personnelles
- **Aucune clé dans l'app ni dans Git** : la clé Gemini est un secret Firebase (Secret Manager) lu uniquement par la fonction.
- **Envoyé au modèle** : la question et les 6 derniers messages **anonymisés** (emails, téléphones, CIN/CNE, longues suites de chiffres remplacés), plus les extraits de FAQ retenus. **Jamais** : uid, nom, email, filière.
- **Historique** `users/{uid}/assistantChats` : écrit par le serveur uniquement (un client ne peut pas fabriquer de réponse) ; lisible et supprimable par son propriétaire seulement. Il conserve la question **telle que saisie** : informe les étudiants de ne pas y saisir de données sensibles et décide d'une durée de conservation (conformité RGPD / loi 09-08 à valider par l'établissement).
- **Injection de consigne** : la question est traitée comme donnée non fiable (règle 4 de la consigne) ; elle n'est jamais insérée dans la consigne système.
- Limite connue : un modèle peut encore mal reformuler un document. Les réponses citent leurs sources et rappellent de vérifier auprès du secrétariat.

## Vérification du fournisseur et du SDK (28/10/2026)
- Serveur : `@google/genai` ^2.31 (`ai.models.generateContent`, clé API Developer) — signatures lues dans les typings installés.
- **Modèle** : `gemini-2.5-flash` est annoncé **retiré de Vertex AI le 20/10/2026** (information relevée sur des sites tiers qui relaient la page de cycle de vie de Google Cloud : à confirmer sur la documentation officielle). Sur l'API Gemini Developer, aucune date d'arrêt annoncée à la même date, mais un rapport isolé de 404 existe. Le nom du modèle est donc un **paramètre** (`GEMINI_MODEL`), pas une constante. N'utilise pas ce nom avec le backend Vertex.
- **Non vérifié ici** (pas de clé ni d'accès réseau vers les API Google) : l'appel réel à Gemini, le déploiement, l'émulateur Firestore, la compilation Gradle et l'exécution sur appareil.

## Configuration pas à pas
1. **Plan Blaze** sur le projet Firebase (Cloud Functions + Secret Manager).
2. Crée une clé dans **Google AI Studio** ; dans Google Cloud → Identifiants, restreins-la à l'API *Generative Language*.
3. `firebase functions:secrets:set GEMINI_API_KEY` (colle la clé ; ne la mets dans aucun fichier).
4. Choisis le modèle : `cd functions && npm install && GEMINI_API_KEY=... node scripts/list-gemini-models.js`, puis crée `functions/.env` avec `GEMINI_MODEL=<nom listé>`.
5. `cd functions && npm test` (127 tests, sans réseau).
6. `firebase deploy --only functions:askAssistant,firestore:rules`.
7. Console Firestore, collection **`faq`** (écriture admin uniquement) : `question`, `answer`, et facultativement `questionAr`, `answerAr`, `topic` (`inscription`, `emploi_du_temps`, `absences`, `examens`, `evenements`, `administratif`), `validated` (`false` = exclu). **Ne saisis que des informations validées par l'établissement.**
8. Collection **`adminServices`** : `name`, `nameAr`, `topics` (liste), `email`, `phone`, `hours`, `location`. Sans entrée, l'assistant propose seulement « Secrétariat / service de la scolarité », **sans inventer de contact**.
9. Recommandé : `ENFORCE_APP_CHECK=true` dans `functions/.env` une fois App Check actif (jetons de debug pour les builds debug).
10. Tests de règles (émulateur) : `cd firestore-tests && npm test`.

## Recette manuelle
Question FR · question arabe · question hors-sujet (→ service, pas de réponse inventée) · mode avion (message de connexion + Réessayer) · 31e question (limite quotidienne) · deux envois rapides (attente de quelques secondes) · historique : rouvrir puis supprimer une conversation.

## Reste à faire
Test du ViewModel avec un faux dépôt (extraire une interface) · export/suppression RGPD du compte · retrieval sémantique si la FAQ dépasse quelques centaines d'entrées · stratégie de rétention de l'historique.
