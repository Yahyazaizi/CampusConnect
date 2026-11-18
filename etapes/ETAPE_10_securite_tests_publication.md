# Étape 10 : Sécurité, tests et publication

## 1. Règles Firestore (`firestore.rules`)
Déploiement : copie le contenu dans *Firestore → Règles → Publier*, ou `firebase deploy --only firestore:rules`.

Ce qu'elles garantissent :
- `users` : seul le propriétaire lit et écrit son profil (email, token FCM).
- `announcements`, `schedule`, `faq` : lecture seule pour les utilisateurs connectés.
- `events` : un étudiant ne peut modifier que `attendees`, et seulement pour **s'ajouter lui-même**. Les événements se créent depuis la console.
- `checkins` : le scanneur doit s'identifier (`scannedBy`) et l'étudiant scanné doit être inscrit à l'événement.
- `rides` : création avec `driverId` = soi-même et 1 à 8 places ; un passager peut seulement s'ajouter, dans la limite des places ; seul le conducteur supprime.
- `messages` : création avec son propre `senderId`, texte de 1 à 1000 caractères, jamais de modification.

Teste-les dans *Règles → Aire de jeux de règles* (lecture d'une annonce connecté / déconnecté, ajout d'un autre uid dans `attendees`, etc.).

**Limite connue** : tout étudiant connecté peut encore valider la présence d'un autre inscrit. Pour la production, ajoute un rôle organisateur (custom claim `organizer`) et exige-le dans la règle `checkins`.

## 2. App Check
- `src/debug/.../AppCheckSetup.kt` : fournisseur debug. Au premier lancement, cherche `DebugAppCheckProvider` dans Logcat, puis enregistre le jeton dans *App Check → Apps → Gérer les jetons de débogage*.
- `src/release/.../AppCheckSetup.kt` : Play Integrity.
- Console Firebase → **App Check** : enregistre l'app avec Play Integrity, puis active l'application sur **Firestore** et **AI Logic**. Fais-le seulement après avoir testé, sinon les requêtes sont refusées.

## 3. Tests unitaires
`app/src/test/.../QrPayloadTest.kt` vérifie le format du QR code (aller-retour, mauvais préfixe, segments manquants, identifiants vides).
Lancement : clic droit sur le fichier → *Run*, ou `./gradlew test`.

## 4. Build de publication
1. **Build → Generate Signed App Bundle** (AAB pour le Play Store), ou génère la clé en ligne de commande :
   `keytool -genkeypair -v -keystore campusconnect-release.jks -alias campusconnect -keyalg RSA -keysize 2048 -validity 10000`
2. Pour signer en ligne de commande : copie `keystore.properties.example` en `keystore.properties`, remplis-le, puis `./gradlew bundleRelease`.
3. **Sauvegarde le fichier `.jks` et ses mots de passe** : sans eux, tu ne pourras plus mettre à jour l'app. Ils ne doivent jamais être versionnés (déjà dans `.gitignore`).
4. Le build release active R8 (`isMinifyEnabled`) : les règles `proguard-rules.pro` protègent les modèles Firestore/Gson. **Teste l'APK release sur un téléphone** (connexion, chat, QR, assistant) avant de publier.
5. Ajoute l'empreinte **SHA-1 / SHA-256 de la clé de signature** (et celle de la clé Play App Signing) dans *Paramètres du projet → Vos applications*, puis re-télécharge `google-services.json`.

## 5. Check-list avant diffusion
- [ ] Règles Firestore publiées et testées
- [ ] App Check activé pour Firestore et AI Logic
- [ ] `BASE_URL` remplacé (ou section actualités laissée inactive)
- [ ] `versionCode` incrémenté à chaque envoi sur le Play Store
- [ ] Page de politique de confidentialité (obligatoire : l'app collecte email et nom)
- [ ] APK release testé sur un vrai appareil
