# Étape 7 : Écrans et navigation

## Fichiers (`ui/`)
- `MainScaffold.kt` : barre de navigation à 5 onglets (Accueil, Événements, Covoiturage, Chat, Assistant).
- `HomeScreen.kt` : annonces + emploi du temps + déconnexion.
- `EventsScreen.kt` : liste, bouton « Participer », « Mon QR code » (`event:{id}:{uid}`), scanner ZXing.
- `RidesScreen.kt` : liste des trajets, réservation, création via boîte de dialogue.
- `ChatScreen.kt` : messagerie temps réel (salle `general`), défilement automatique.
- `MainActivity.kt` : affiche `MainScaffold` quand l'utilisateur est connecté.

## Détails
- `consumeWindowInsets` sur le `NavHost` : sans cela, les `Scaffold` internes doublent les marges système.
- `imePadding` sur les écrans de chat : le champ de saisie remonte avec le clavier.
- Clés (`key = { it.id }`) dans les listes pour des animations et recompositions correctes.
- Marge en bas des listes pour que les boutons flottants ne masquent pas la dernière carte.
- Icône Chat en version `AutoMirrored` (l'ancienne est dépréciée).

## Test
1. Ajoute des données de test dans Firestore (voir étape 6).
2. Participe à un événement, ouvre « Mon QR code ».
3. Scanne ce QR avec un autre appareil connecté (le scan écrit dans `events/{id}/checkins/{uid}`).
4. Propose un trajet, puis réserve-le avec un second compte.
5. Envoie un message depuis deux appareils.
