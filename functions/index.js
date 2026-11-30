const { onDocumentCreated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { makeHandlers, realDeps } = require("./events");
const { makeRideHandlers } = require("./rides");
const { makeChatHandlers, directoryEntry } = require("./chat");

initializeApp();

// Chaque nouvelle annonce envoie une notification à tous les abonnés du topic « announcements ».
exports.notifyAnnouncement = onDocumentCreated("announcements/{id}", async (event) => {
  const d = event.data?.data();
  if (!d) return;
  // Une annonce déjà expirée à la création n'est pas notifiée
  if (d.expiresAt && d.expiresAt.toMillis() <= Date.now()) return;
  const urgent = d.priority === "URGENTE";
  await getMessaging().send({
    topic: "announcements",
    notification: { title: (urgent ? "🚨 Urgent : " : "") + (d.title ?? "CampusConnect"), body: d.body ?? "" },
    data: { announcementId: event.params.id },
    android: { priority: urgent ? "high" : "normal", notification: { channelId: "campus_channel" } },
  });
});

// App Check : appliqué à TOUTES les fonctions appelables (ENFORCE_APP_CHECK=true dans functions/.env une fois les jetons enregistrés).
const eventOpts = { enforceAppCheck: process.env.ENFORCE_APP_CHECK === "true" };

// --- Espace administrateur (voir admin.js) : rôle vérifié côté serveur à chaque appel, journal d'audit transactionnel ---
const { makeAdminHandlers, makePageQuery } = require("./admin");
const adminDb = getFirestore();
const admin = makeAdminHandlers({
  db: adminDb, authSdk: getAuth(), Timestamp: require("firebase-admin/firestore").Timestamp, now: () => Date.now(),
  pageQuery: makePageQuery(adminDb),
});

// Change le rôle d'un utilisateur (Custom Claim = source de vérité des règles). Admin uniquement ; l'utilisateur concerné
// doit rafraîchir son jeton. Le premier admin se crée avec scripts/set-role.js.
exports.setUserRole = onCall(eventOpts, (req) => admin.setUserRole(req.auth, req.data));
exports.adminDashboard = onCall(eventOpts, (req) => admin.dashboard(req.auth));
exports.adminListUsers = onCall(eventOpts, (req) => admin.listUsers(req.auth, req.data));
exports.adminDeleteContent = onCall(eventOpts, (req) => admin.deleteContent(req.auth, req.data));
exports.adminSaveContent = onCall(eventOpts, (req) => admin.saveContent(req.auth, req.data));
exports.adminRideOverview = onCall(eventOpts, (req) => admin.rideOverview(req.auth, req.data));
exports.adminEventAttendance = onCall(eventOpts, (req) => admin.eventAttendance(req.auth, req.data));

// --- Événements : inscriptions, QR de présence, pointage (voir events.js) ---
// Chaque appel exige un utilisateur connecté. Pour imposer aussi App Check côté serveur après avoir enregistré
// les jetons de debug : ENFORCE_APP_CHECK=true (fichier functions/.env) puis redéployer.
const events = makeHandlers(realDeps());
exports.registerForEvent = onCall(eventOpts, (req) => events.registerForEvent(req.auth, req.data));
exports.cancelEventRegistration = onCall(eventOpts, (req) => events.cancelEventRegistration(req.auth, req.data));
exports.issueEventQrToken = onCall(eventOpts, (req) => events.issueEventQrToken(req.auth, req.data));
exports.checkInAttendee = onCall(eventOpts, (req) => events.checkInAttendee(req.auth, req.data));

// --- Covoiturage : publication, demandes, acceptation / refus, annulations, clôture (voir rides.js) ---
const rides = makeRideHandlers(realDeps());
exports.publishRide = onCall(eventOpts, (req) => rides.publishRide(req.auth, req.data));
exports.requestRide = onCall(eventOpts, (req) => rides.requestRide(req.auth, req.data));
exports.respondToRideRequest = onCall(eventOpts, (req) => rides.respondToRequest(req.auth, req.data));
exports.cancelRideRequest = onCall(eventOpts, (req) => rides.cancelRideRequest(req.auth, req.data));
exports.cancelRide = onCall(eventOpts, (req) => rides.cancelRide(req.auth, req.data));
exports.completeRide = onCall(eventOpts, (req) => rides.completeRide(req.auth, req.data));

// --- Assistant IA universitaire (voir assistant.js) ---
// La clé Gemini est un SECRET Firebase (Secret Manager) : jamais dans le code, l'app Android ni le dépôt.
//   firebase functions:secrets:set GEMINI_API_KEY
// Le modèle se règle sans modifier le code (functions/.env : GEMINI_MODEL=...) ; vérifie son nom avec scripts/list-gemini-models.js.
const { defineSecret, defineString } = require("firebase-functions/params");
const { makeAssistantHandlers, realDeps: assistantDeps } = require("./assistant");
const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");
const GEMINI_MODEL = defineString("GEMINI_MODEL", { default: "gemini-2.0-flash" });
const assistant = makeAssistantHandlers(assistantDeps(() => {
  let apiKey = process.env.GEMINI_API_KEY || "";
  try { if (GEMINI_API_KEY.value()) apiKey = GEMINI_API_KEY.value(); } catch (e) { }
  let model = process.env.GEMINI_MODEL || "gemini-2.0-flash";
  try { if (GEMINI_MODEL.value()) model = GEMINI_MODEL.value(); } catch (e) { }
  return { apiKey, model };
}));
exports.askAssistant = onCall(
  { ...eventOpts, secrets: [GEMINI_API_KEY], timeoutSeconds: 60, maxInstances: 10 },
  (req) => assistant.askAssistant(req.auth, req.data)
);

// --- Messagerie privée (voir chat.js) ---
// Les conversations ne sont créées que par openConversation (participants contrôlés) ; les messages sont écrits par les
// clients (règles : expéditeur = jeton d'authentification, participant). Le déclencheur tient à jour résumé et non-lus.
const chat = makeChatHandlers({ db: getFirestore(), Timestamp: require("firebase-admin/firestore").Timestamp, now: () => Date.now() });

exports.openConversation = onCall(eventOpts, async (req) => {
  const uid = req.auth?.uid;
  const me = uid ? directoryEntry((await getFirestore().collection("users").doc(uid).get()).data(), uid) : null;
  return chat.openConversation(req.auth, req.data, { name: me?.name, photoUrl: me?.photoUrl });
});

exports.onPrivateMessageCreated = onDocumentCreated("conversations/{conversationId}/messages/{messageId}", async (event) => {
  const r = await chat.applyMessage(event.params.conversationId, event.params.messageId);
  if (r.status !== "OK") return;
  // Notification FCM seulement si le destinataire a un token (FCM configuré). Un échec n'annule rien.
  try {
    const token = (await getFirestore().collection("users").doc(r.recipientId).get()).data()?.fcmToken;
    if (!token) return;
    await getMessaging().send({
      token,
      notification: { title: r.senderName, body: r.preview },
      data: { type: "chat", conversationId: r.conversationId },
      android: { priority: "high", notification: { channelId: "campus_channel" } },
    });
  } catch (e) {
    console.warn("notification chat non envoyée", e?.code ?? e?.message);
  }
});

// Annuaire minimal (nom, filière, année, photo) pour retrouver un étudiant ; jamais d'e-mail ni de token.
exports.syncDirectory = onDocumentWritten("users/{uid}", async (event) => {
  const ref = getFirestore().collection("directory").doc(event.params.uid);
  const after = event.data?.after;
  const entry = after?.exists ? directoryEntry(after.data(), event.params.uid) : null;
  if (!entry) { await ref.delete(); return; }
  await ref.set(entry);
});
