# Étape 12 : ViewModels

Un fichier par ViewModel dans `ui/` :
- `AuthViewModel.kt` : login / register / logout, états `loading`, `error`, `loggedIn` (setters privés, garde anti double-clic).
- `CampusViewModel.kt` : flux `announcements`, `schedule`, `events`, `rides` (StateFlow), actions `joinEvent`, `joinRide`, `createRide`, `handleScan` (via `QrPayload.parse`), actualités REST (`news`).
- `ChatViewModel.kt` : flux des messages de la salle `general`, `send`.
- `AssistantViewModel.kt` : historique `AiMessage`, `ask`, état `thinking`.

Les ViewModels sont instanciés dans `MainScaffold` / `AppRoot` avec `viewModel()`.
Test unitaire associé : `src/test/.../QrPayloadTest.kt`.
