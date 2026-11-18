# API REST : état réel, architecture proposée, configuration

## 1. État réel (analyse du projet)
| Élément | Constat |
|---|---|
| Backend REST | **Aucun.** `functions/` ne contient aucune fonction HTTP (`onRequest`) : toutes sont des fonctions *callable* (`onCall`) ou des déclencheurs Firestore, appelées par le SDK Firebase, pas par des URL REST. |
| Endpoints réellement disponibles | **0.** |
| URL fictive trouvée | `https://your-backend.example.com/api/` dans l'ancien `RestApi.kt` : **supprimée**. |
| Client Retrofit | Un seul appel prévu, `GET v1/news`, **inactif** tant qu'aucune URL valide n'est configurée (aucun appel réseau). |
| Données de l'application | 100 % Firestore + Cloud Functions callable. Rien ne dépend du REST. |
| Secrets | Aucun dans l'application (pas de clé d'API, pas d'en-tête secret, pas d'intercepteur de journalisation). |

Aucune fausse intégration n'a été créée : l'application fonctionne exactement comme avant.

## 2. Configuration (développement / production)
| Variable | Où | Effet |
|---|---|---|
| `campus.restBaseUrl` | `gradle.properties` ou `~/.gradle/gradle.properties` | URL de base **release** (et debug si la suivante est vide). Vide = intégration désactivée. |
| `campus.restBaseUrl.debug` | idem | URL de base **debug** (ex. `http://10.0.2.2:8080/api/` vers la machine locale depuis l'émulateur). |

Règles appliquées à la compilation (`RestConfigParser`) : HTTPS obligatoire ; `http://` seulement en debug vers `10.0.2.2` / `localhost` / `127.0.0.1` ; hôtes locaux interdits en release ; URL fictives (`example.*`, `your-backend`, `changeme`, `.test`…) refusées ; identifiants (`user:pass@`), paramètres et fragments refusés ; barre finale ajoutée. Une valeur invalide désactive l'intégration (aucun appel). `network_security_config.xml` interdit le trafic en clair (sauf, en debug, vers 10.0.2.2 et localhost). **L'URL n'est pas un secret ; ne mets jamais de clé dans l'URL, `gradle.properties` ou le code.**

## 3. Contrat du seul endpoint prévu
`GET {base}v1/news?limit=10` → `200 application/json`
```json
[ { "title": "Portes ouvertes le 12 mars", "url": "https://univ.ma/actualites/portes-ouvertes" } ]
```
- `limit` : 1 à 20 (borné côté application). `204`, `[]` ou `null` = aucune actualité (succès).
- Les champs sont traités comme **non fiables** : entrées sans titre ou sans lien `https://` valides ignorées (comptées), doublons retirés, 20 éléments maximum, titre tronqué à 120 caractères. Jamais de `javascript:`, `intent:` ni `http:` ouvert depuis l'application.
- Erreurs gérées : 401, 403, 404, 408, 429, 5xx, délai dépassé (connexion 10 s, lecture 15 s, total 20 s), hôte injoignable, JSON illisible. Messages en français sans détail technique ; réessai proposé pour les erreurs temporaires.
- DTO (`NewsDto`, tous champs nullables) séparé du modèle d'interface (`NewsItem`, toujours valide) : `NewsMapper`.

## 4. Source de vérité (éviter les doublons incohérents)
| Donnée | Source de vérité | REST ? |
|---|---|---|
| Annonces, événements, emploi du temps, covoiturage, messagerie, FAQ, profils, rôles | Firestore, modifiée par les règles / Cloud Functions callable | **Non** : ne jamais les dupliquer en REST |
| Actualités externes (site de l'établissement, CMS) | Le système externe | Oui, lecture seule, **non copiée dans Firestore** |

## 5. Architecture proposée si un vrai backend est ajouté
1. **Cloud Functions HTTP** (`onRequest`, même projet Firebase, région `europe-west1`) ou service dédié derrière HTTPS ; versionnage `/api/v1/…` ; CORS fermé (appli mobile native).
2. **Authentification** : `Authorization: Bearer <jeton d'identité Firebase>` obtenu à l'appel (`getIdToken`), vérifié côté serveur avec le SDK Admin ; rôle lu dans le claim `role`, jamais dans le corps de la requête. À implémenter dans un intercepteur **uniquement** quand l'endpoint l'exige (jeton à courte durée, jamais stocké ni journalisé).
3. **App Check** activé et imposé sur les endpoints.
4. **Erreurs** : JSON `{ "code": "…", "message": "…" }` sans trace ; codes HTTP corrects ; `429` + `Retry-After`.
5. **Pagination** par curseur (`?limit=…&after=…`) ; **limitation de débit** par utilisateur.
6. Endpoints candidats seulement s'ils servent un besoin hors Firestore : `GET /v1/news` (existant), `GET /v1/campus-info` (infos pratiques statiques), `POST /v1/feedback` (retours, avec quota).

## 6. Actions pour connecter un vrai backend
1. Déployer l'endpoint conforme au §3 (HTTPS, certificat valide).
2. Renseigner `campus.restBaseUrl` (et `.debug` si besoin) puis recompiler.
3. Vérifier : `./gradlew testDebugUnitTest` (dont `NewsRepositoryTest`, qui interroge un faux serveur local), puis l'accueil de l'application : la section « Actualités » apparaît ; en cas d'échec, un message et « Réessayer ».
4. Si l'endpoint exige une authentification : ajouter l'intercepteur du §5.2 et le tester (cas 401).
