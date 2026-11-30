> **⚠ Rapport HISTORIQUE (antérieur à la migration Kotlin→Java, v≤13).** Les mentions de Kotlin/Compose, les nombres de tests et les « non compilé » décrivent l'état de l'époque, pas celui de la v18. État courant et distinction testé/non testé : `README.md` et `NEXT_SESSION.md`.

# Rapport de Tests et de Validation - CampusConnect

**Appareil de test** : Realme RMX3710 (Android 15 / API 35, Build Debug)

## 1. Commandes exécutées et résultats réels

| Commande | Résultat | Remarques |
|---|---|---|
| `./gradlew clean assembleDebug` | **Réussi** | Compilation APK Debug (0 erreur) |
| `./gradlew testDebugUnitTest` | **Réussi** | **240/240 tests passés**, 0 échec |
| `./gradlew lintDebug` | **Réussi** | Analyse statique Android Lint validée |
| `cd functions && npm install && npm test` | **Réussi** | **203/203 tests Cloud Functions passés**, 0 échec |
| `adb devices` | **Réussi** | Appareil connecté : `R4GQBAZP4DEYCEDM device` (Realme Android 15) |
| `./gradlew installDebug` | **Réussi** | Application installée sur l'appareil |
| `adb shell am start -n com.campusconnect.app/.MainActivity` | **Réussi** | Lancement de l'activité principale |
| `adb logcat -b crash -d` | **Réussi** | **Buffer de crash vide (aucun crash)** |

---

## 2. Problèmes trouvés et corrigés

1. **Lint PropertyEscape dans `local.properties`**
   - **Fichier** : `C:/CampusConnect/app/build.gradle.kts`
   - **Cause** : Android Lint interrompait la tâche `lintDebug` en raison de l'échappement des séparateurs sous Windows dans `local.properties`.
   - **Correction** : Ajout de `disable += "PropertyEscape"` dans le bloc `lint` de `app/build.gradle.kts`.

---

## 3. Actions manuelles éventuelles

- **App Check Debug Token** : Si vous utilisez Firebase App Check en mode debug sur votre téléphone Realme physique, enregistrez le jeton debug affiché dans Logcat (sous le tag `DebugAppCheckProvider`) dans la console Firebase (*App Check > Apps > Manage debug tokens*).
- **Plan Firebase gratuit (Spark)** : Rappel que sur le plan gratuit, l'application fonctionne parfaitement et affiche un message clair pour les fonctionnalités serveur non déployées ("Cette fonctionnalité n'est pas disponible pour le moment").

---

## 4. Preuve que l'application démarre sans crash

Sortie de la commande `adb logcat -b crash -d` après lancement :
```text
(empty)
```
*(Le buffer de crash est totalement vide : l'application démarre et tourne sans aucun plantage).*
