# Étape 5 : Authentification

## Fichiers
- `data/AuthRepository.kt` : connexion, inscription (profil dans `users/{uid}`), déconnexion, token FCM.
- `ui/AuthViewModel.kt` : état `loading`, `error`, `loggedIn`.
- `ui/AuthScreen.kt` : formulaire connexion / inscription.
- `MainActivity.kt` : affiche `AuthScreen`, puis un écran « Connecté ✅ » provisoire.

## Améliorations par rapport au guide
- Le nom saisi est enregistré comme `displayName` Firebase (utilisé comme auteur des messages et trajets).
- Un échec d'enregistrement du token FCM ne bloque plus la connexion.
- Écran compatible edge-to-edge et clavier (scroll + `imePadding`).

## Prérequis (étape 2)
- `google-services.json` dans `app/`, sinon Firebase ne s'initialise pas et l'app plante.
- Console Firebase → Authentication → Email/Mot de passe activé.
- Firestore créé (la collection `users` est écrite à l'inscription).

## Test
1. Lance l'app, clique « Pas de compte ? S'inscrire », crée un compte.
2. Vérifie l'utilisateur dans Authentication et le document dans `users`.
3. Déconnecte-toi, reconnecte-toi. Relance l'app : tu restes connecté.

## Erreurs fréquentes
- « An internal error has occurred » / API key : mauvais `google-services.json` ou package différent.
- « Missing or insufficient permissions » : règles Firestore à publier (étape 10 du README).
