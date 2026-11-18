# Étape 13 : Écrans Compose

Détail dans `ETAPE_07_ecrans.md`. Écrans présents dans `ui/` :
- `AuthScreen.kt` : connexion / inscription (nom, filière, email, mot de passe ≥ 6 caractères).
- `HomeScreen.kt` : annonces, emploi du temps, actualités REST (si configurées), déconnexion.
- `EventsScreen.kt` : participation, « Mon QR code » (`event:{id}:{uid}`), scanner ZXing.
- `RidesScreen.kt` : trajets, réservation, création via dialogue.
- `ChatScreen.kt` : messagerie temps réel, défilement automatique.
- `AssistantScreen.kt` : chat avec l'assistant IA (Gemini).
- `theme/` : thème `CampusConnectTheme` (Color, Type, Theme).
