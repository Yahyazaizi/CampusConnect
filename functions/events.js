// Module événements : inscriptions, QR codes de présence et pointage, 100 % côté serveur.
//
// Principes de sécurité :
//  * Le QR code ne contient QU'UN JETON ALÉATOIRE de 192 bits (aucun uid, aucun nom, aucun id d'événement).
//    Le contenu d'un QR n'est donc jamais une preuve : il ne sert que de clé de recherche.
//  * Seul le hash SHA-256 du jeton est stocké (qrTokens/{hash}). Le jeton en clair n'existe que sur
//    le téléphone de l'étudiant.
//  * Le pointage vérifie, dans UNE transaction Firestore : droits de l'organisateur, événement, jeton
//    (existence, état, expiration, événement concerné), inscription active de l'étudiant, jeton courant
//    de cette inscription, absence de pointage antérieur. Le jeton est « consommé » dans la même transaction
//    (pas de rejeu, pas de double pointage, même en cas de scans simultanés).
//  * Les inscriptions / annulations / pointages ne sont JAMAIS écrits par le client (règles Firestore : write false).
//
// La logique est injectée (db, horloge, aléa) pour être testée sans émulateur (voir test/events.test.js).
const crypto = require("node:crypto");
const { HttpsError } = require("firebase-functions/v2/https");

const TOKEN_BYTES = 24;                       // 24 octets = 192 bits = 32 caractères base64url
const TOKEN_RE = /^[A-Za-z0-9_-]{32}$/;
const ID_RE = /^[A-Za-z0-9_-]{1,128}$/;
const CHECKIN_OPENS_BEFORE_MS = 2 * 3600e3;   // le pointage ouvre 2 h avant le début
const CHECKIN_CLOSES_AFTER_MS = 2 * 3600e3;   // et ferme 2 h après la fin
const DEFAULT_DURATION_MS = 3 * 3600e3;       // durée supposée d'un ancien événement sans endsAt

const sha256 = (s) => crypto.createHash("sha256").update(s).digest("hex");

function realDeps() {
  const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
  const { getAuth } = require("firebase-admin/auth");
  return {
    db: getFirestore(), FieldValue, Timestamp, now: () => Date.now(), randomBytes: crypto.randomBytes,
    // Rôle relu dans Firebase Auth (le jeton d'ID reste valide jusqu'à 1 h après une rétrogradation)
    isAdminNow: async (uid) => { const r = await getAuth().getUser(uid); return !r.disabled && r.customClaims?.role === "ADMIN"; },
  };
}

function makeHandlers(deps) {
  const { db, Timestamp, now, randomBytes, isAdminNow } = deps;
  const ts = (ms) => Timestamp.fromMillis(ms);

  const eventRef = (eventId) => db.collection("events").doc(eventId);
  const regRef = (eventId, uid) => eventRef(eventId).collection("registrations").doc(uid);
  const mirrorRef = (uid, eventId) => db.collection("users").doc(uid).collection("eventRegistrations").doc(eventId);
  const tokenRef = (hash) => db.collection("qrTokens").doc(hash);
  const checkinRef = (eventId, uid) => eventRef(eventId).collection("checkins").doc(uid);

  function requireUid(auth) {
    if (!auth || typeof auth.uid !== "string" || !auth.uid) {
      throw new HttpsError("unauthenticated", "Connecte-toi pour continuer.");
    }
    return auth.uid;
  }

  function requireEventId(data) {
    const id = data && data.eventId;
    if (typeof id !== "string" || !ID_RE.test(id)) throw new HttpsError("invalid-argument", "Événement invalide.");
    return id;
  }

  function times(ev) {
    const start = ev.date && typeof ev.date.toMillis === "function" ? ev.date.toMillis() : NaN;
    if (!Number.isFinite(start)) throw new HttpsError("failed-precondition", "Événement invalide (date manquante).");
    let end = ev.endsAt && typeof ev.endsAt.toMillis === "function" ? ev.endsAt.toMillis() : start + DEFAULT_DURATION_MS;
    if (!(end > start)) end = start + DEFAULT_DURATION_MS;
    return { start, end };
  }

  async function loadEvent(tx, eventId) {
    const snap = await tx.get(eventRef(eventId));
    if (!snap.exists) throw new HttpsError("not-found", "Événement introuvable.");
    return snap.data();
  }

  async function displayName(tx, uid, auth) {
    const p = await tx.get(db.collection("users").doc(uid));
    const d = p.exists ? p.data() : {};
    const full = (d.name || `${d.prenom || ""} ${d.nom || ""}`.trim() || "").trim();
    const fallback = typeof auth.token?.email === "string" ? auth.token.email.split("@")[0] : "Étudiant";
    return (full || fallback).slice(0, 80);
  }

  // ---------------------------------------------------------------------------------------------
  async function registerForEvent(auth, data) {
    const uid = requireUid(auth);
    const eventId = requireEventId(data);
    return db.runTransaction(async (tx) => {
      const ev = await loadEvent(tx, eventId);
      const reg = await tx.get(regRef(eventId, uid));
      const name = await displayName(tx, uid, auth);
      const { start } = times(ev);
      const t = now();

      if (t >= start) throw new HttpsError("failed-precondition", "Les inscriptions sont closes : l'événement a commencé.");
      if (reg.exists && reg.data().status === "REGISTERED") {
        throw new HttpsError("already-exists", "Tu es déjà inscrit à cet événement.");
      }
      const count = Number.isInteger(ev.registeredCount) ? ev.registeredCount : 0;
      // Pas de capacité (ancien événement) = illimité
      if (Number.isInteger(ev.capacity) && count >= ev.capacity) {
        throw new HttpsError("resource-exhausted", "Cet événement est complet.");
      }

      tx.set(regRef(eventId, uid), {
        uid, eventId, userName: name, status: "REGISTERED",
        registeredAt: ts(t), cancelledAt: null, attendedAt: null, checkedInBy: null, qrTokenHash: null,
      });
      tx.set(mirrorRef(uid, eventId), {
        eventId, eventTitle: ev.title ?? "", eventDate: ev.date, eventEndsAt: ev.endsAt ?? null, eventLocation: ev.location ?? "",
        status: "REGISTERED", registeredAt: ts(t), cancelledAt: null, attendedAt: null,
      });
      tx.update(eventRef(eventId), { registeredCount: count + 1 });
      return { status: "REGISTERED", registeredCount: count + 1 };
    });
  }

  // ---------------------------------------------------------------------------------------------
  async function cancelEventRegistration(auth, data) {
    const uid = requireUid(auth);
    const eventId = requireEventId(data);
    return db.runTransaction(async (tx) => {
      const ev = await loadEvent(tx, eventId);
      const reg = await tx.get(regRef(eventId, uid));
      const r = reg.exists ? reg.data() : null;
      const oldToken = r && r.qrTokenHash ? await tx.get(tokenRef(r.qrTokenHash)) : null;
      const { start } = times(ev);
      const t = now();

      if (!r || r.status !== "REGISTERED") throw new HttpsError("failed-precondition", "Tu n'as pas d'inscription active.");
      if (r.attendedAt) throw new HttpsError("failed-precondition", "Ta présence est déjà enregistrée : annulation impossible.");
      if (t >= start) throw new HttpsError("failed-precondition", "L'événement a commencé : annulation impossible.");

      const count = Number.isInteger(ev.registeredCount) ? ev.registeredCount : 0;
      tx.update(regRef(eventId, uid), { status: "CANCELLED", cancelledAt: ts(t), qrTokenHash: null });
      tx.update(mirrorRef(uid, eventId), { status: "CANCELLED", cancelledAt: ts(t) });
      if (oldToken && oldToken.exists && oldToken.data().status === "ACTIVE") {
        tx.update(tokenRef(r.qrTokenHash), { status: "REVOKED", revokedAt: ts(t) });
      }
      tx.update(eventRef(eventId), { registeredCount: Math.max(0, count - 1) });
      return { status: "CANCELLED", registeredCount: Math.max(0, count - 1) };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Émet un nouveau jeton pour l'inscription ACTIVE de l'appelant. L'éventuel jeton précédent est révoqué :
  // une capture d'écran ancienne ne vaut plus rien dès que l'étudiant rouvre son QR.
  async function issueEventQrToken(auth, data) {
    const uid = requireUid(auth);
    const eventId = requireEventId(data);
    return db.runTransaction(async (tx) => {
      const ev = await loadEvent(tx, eventId);
      const reg = await tx.get(regRef(eventId, uid));
      const r = reg.exists ? reg.data() : null;
      const oldToken = r && r.qrTokenHash ? await tx.get(tokenRef(r.qrTokenHash)) : null;
      const { end } = times(ev);
      const t = now();

      if (!r || r.status !== "REGISTERED") throw new HttpsError("failed-precondition", "Inscris-toi d'abord à cet événement.");
      if (r.attendedAt) throw new HttpsError("failed-precondition", "Ta présence est déjà enregistrée.");
      const expires = end + CHECKIN_CLOSES_AFTER_MS;
      if (t > expires) throw new HttpsError("failed-precondition", "L'événement est terminé.");

      const token = randomBytes(TOKEN_BYTES).toString("base64url");
      const hash = sha256(token);
      const fresh = await tx.get(tokenRef(hash));
      if (fresh.exists) throw new HttpsError("internal", "Réessaie dans un instant.");

      if (oldToken && oldToken.exists && oldToken.data().status === "ACTIVE") {
        tx.update(tokenRef(r.qrTokenHash), { status: "REVOKED", revokedAt: ts(t) });
      }
      tx.set(tokenRef(hash), { eventId, uid, status: "ACTIVE", createdAt: ts(t), expiresAt: ts(expires), usedAt: null, usedBy: null });
      tx.update(regRef(eventId, uid), { qrTokenHash: hash });
      return { token, expiresAtMillis: expires };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Pointage par l'organisateur de l'événement.
  async function checkInAttendee(auth, data) {
    const scannerUid = requireUid(auth);
    // Le rôle vient du Custom Claim signé du jeton Firebase, jamais d'un champ Firestore ni du client.
    if (auth.token?.role !== "ADMIN") throw new HttpsError("permission-denied", "Réservé aux organisateurs.");
    if (isAdminNow && !(await isAdminNow(scannerUid).catch(() => false))) throw new HttpsError("permission-denied", "Réservé aux organisateurs.");
    const eventId = requireEventId(data);
    const token = data.token;
    if (typeof token !== "string" || !TOKEN_RE.test(token)) throw new HttpsError("invalid-argument", "QR code invalide.");
    const hash = sha256(token);

    return db.runTransaction(async (tx) => {
      const ev = await loadEvent(tx, eventId);
      if (ev.organizerId !== scannerUid) {
        throw new HttpsError("permission-denied", "Seul l'organisateur de cet événement peut pointer les présences.");
      }
      const tok = await tx.get(tokenRef(hash));
      if (!tok.exists) throw new HttpsError("not-found", "QR code inconnu ou invalide.");
      const k = tok.data();
      const reg = await tx.get(regRef(k.eventId, k.uid));
      const r = reg.exists ? reg.data() : null;
      const { start, end } = times(ev);
      const t = now();

      if (k.eventId !== eventId) throw new HttpsError("failed-precondition", "Ce QR code concerne un autre événement.");
      if (k.status === "USED") throw new HttpsError("already-exists", "QR code déjà utilisé.");
      if (k.status !== "ACTIVE") throw new HttpsError("failed-precondition", "QR code remplacé ou annulé.");
      if (!k.expiresAt || t > k.expiresAt.toMillis()) throw new HttpsError("failed-precondition", "QR code expiré.");
      if (t < start - CHECKIN_OPENS_BEFORE_MS || t > end + CHECKIN_CLOSES_AFTER_MS) {
        throw new HttpsError("failed-precondition", "Le pointage n'est pas ouvert pour cet événement.");
      }
      if (!r || r.status !== "REGISTERED") throw new HttpsError("failed-precondition", "Inscription annulée ou introuvable.");
      if (r.uid !== k.uid || r.qrTokenHash !== hash) throw new HttpsError("failed-precondition", "QR code remplacé ou annulé.");
      if (r.attendedAt) throw new HttpsError("already-exists", "Présence déjà enregistrée.");

      tx.update(tokenRef(hash), { status: "USED", usedAt: ts(t), usedBy: scannerUid });
      tx.update(regRef(eventId, k.uid), { attendedAt: ts(t), checkedInBy: scannerUid });
      tx.update(mirrorRef(k.uid, eventId), { attendedAt: ts(t) });
      tx.set(checkinRef(eventId, k.uid), { uid: k.uid, scannedBy: scannerUid, scannedAt: ts(t) });
      return { attendeeName: r.userName || "Participant", scannedAtMillis: t };
    });
  }

  return { registerForEvent, cancelEventRegistration, issueEventQrToken, checkInAttendee };
}

module.exports = {
  makeHandlers, realDeps, sha256,
  TOKEN_RE, CHECKIN_OPENS_BEFORE_MS, CHECKIN_CLOSES_AFTER_MS, DEFAULT_DURATION_MS,
};
