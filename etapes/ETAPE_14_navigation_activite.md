# Étape 14 : Navigation et activité principale

- `ui/MainScaffold.kt` : `NavigationBar` à 5 onglets (home, events, rides, chat, ai), `NavHost`, ViewModels partagés créés une fois (`viewModel()`), `consumeWindowInsets` pour éviter le double padding.
- `MainActivity.kt` : `enableEdgeToEdge()`, `CampusConnectTheme`, `AppRoot` (demande `POST_NOTIFICATIONS` sur Android 13+ si pas déjà accordée, puis `MainScaffold` si connecté, sinon `AuthScreen`).
