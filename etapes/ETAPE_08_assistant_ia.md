# Étape 8 : Assistant IA (Gemini via Firebase AI Logic)

## Fichiers
- `data/AiRepository.kt`
- `ui/AssistantViewModel.kt`
- `ui/AssistantScreen.kt` (onglet « Assistant »)

## Fonctionnement
La FAQ de la collection `faq` est chargée **une fois** et placée dans l'instruction système du modèle.
La conversation (`startChat`) garde l'historique, donc les questions de suivi fonctionnent
sans renvoyer toute la FAQ à chaque message (économie de tokens et de quota).
Le contexte est limité à 30 000 caractères.

## Prérequis console Firebase
1. Build → **AI Logic** → Get started → **Gemini Developer API**.
2. Ajoute quelques documents dans `faq` (`question`, `answer`).
3. Avant diffusion : active **App Check** (Play Integrity) pour protéger ton quota.

## Test
Pose « Comment obtenir une attestation de scolarité ? » (si ta FAQ le couvre), puis une question absente de la FAQ :
l'assistant doit renvoyer vers le secrétariat sans inventer.

## Erreurs fréquentes
- **403** : AI Logic non activé ou clé API restreinte.
- **404 / modèle introuvable** : change `MODEL_NAME` dans `AiRepository.kt` (voir la doc Firebase AI Logic).
- **Réponse vide** : vérifie la connexion et le quota gratuit.
