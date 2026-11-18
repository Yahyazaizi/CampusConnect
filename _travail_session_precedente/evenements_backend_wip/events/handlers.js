"use strict";

const crypto = require("node:crypto");
const { HttpsError } = require("firebase-functions/v2/https");
const { generateToken, hashToken, toQrPayload, parseQrPayload } = require("./tokens");
const { validateNewEvent } = require("./validation");
const { eventTimes } = require("./timeRules");

// L'identifiant sert à construire des chemins Firestore : on refuse tout ce qui contient « / » ou autre.
const EVENT_ID = /^[A-Za-z0-9_-]{1,128}$/;

const REG = Object.freeze({ REGISTERED: "REGISTERED", CANCELLED: "CANCELLED", CHECKED_IN: "CHECKED_IN" });
const TICKET = Object.freeze({ ACTIVE: "ACTIVE", USED: "USED", REVOKED: "REVOKED", SUPERSEDED: "SUPERSEDED" });

// Le rôle vient du jeton Firebase vérifié par la plateforme (Custom Claim), jamais d'un champ envoyé par le client.
const isAdmin = (auth) => auth?.token?.role === "ADMIN";

function requireAuth(request) {
  if (!request.auth?.uid) throw new HttpsError("unauthenticated", "Connexion requise.");
  return request.auth;
}

function requireEventId(data) {
  const id = data?.eventId;
  if (typeof id !== "string" || !EVENT_ID.test(id)) {
    throw new HttpsError("invalid-argument", "Identifiant d'événement invalide.");
  }
  return id;
}

/** Nom affiché à l'organisateur lors du pointage : seule donnée personnelle copiée dans l'inscription. */
function participantNameOf(profile, auth) {
  const p = profile ?? {};
  const fromParts = [p.prenom, p.nom].filter((s) => typeof s === "string" && s.trim()).join(" ");
  const email = typeof auth?.token?.email === "string" ? auth.token.email.split("@")[0] : "";
  const name = (typeof p.name === "string" && p.name.trim()) || fromParts || email || "Participant";
  return name.trim().slice(0, 100);
}

/**
 * Toute la logique métier, indépendante de Firebase : `db` (Firestore), `Timestamp`, l'horloge et le
 * générateur aléatoire sont injectés, ce qui permet de tester chaque scénario (voir test/events.test.js).
 */
function createEventHandlers({ db, Timestamp, now = () => Date.now(), randomBytes = crypto.randomBytes }) {
  const ts = (ms) => Timestamp.fromMillis(ms);
  const eventRef = (id) => db.collection("events").doc(id);
  const regRef = (id, uid) => eventRef(id).collection("registrations").doc(uid);
  const myRegRef = (uid, id) => db.collection("users").doc(uid).collection("registrations").doc(id);
  const ticketRef = (hash) => db.collection("tickets").doc(hash);

  /** Nouveau billet : le jeton en clair n'est renvoyé qu'une fois ; seule son empreinte est stockée. */
  function newTicket() {
    const token = generateToken(randomBytes);
    return { hash: hashToken(token), qr: toQrPayload(token) };
  }

  const ticketDoc = (eventId, uid, times) => ({
    eventId,
    uid,
    status: TICKET.ACTIVE,
    createdAt: ts(now()),
    expiresAt: ts(times.checkInClosesAt),
  });

  // ---------------------------------------------------------------------------------------------
  // Création (administrateurs)
  // ---------------------------------------------------------------------------------------------
  async function createEvent(request) {
    const auth = requireAuth(request);
    if (!isAdmin(auth)) throw new HttpsError("permission-denied", "Réservé aux administrateurs.");
    const v = validateNewEvent(request.data, now());

    const profile = (await db.collection("users").doc(auth.uid).get()).data();
    const ref = db.collection("events").doc();
    const doc = {
      title: v.title,
      description: v.description,
      location: v.location,
      date: ts(v.startMs),
      capacity: v.capacity,
      // Champs gérés par le serveur : jamais repris de la requête
      organizerId: auth.uid,
      organizerName: participantNameOf(profile, auth),
      status: "PUBLISHED",
      registeredCount: 0,
      checkedInCount: 0,
      createdAt: ts(now()),
    };
    if (v.endMs !== null) doc.endDate = ts(v.endMs);
    await ref.set(doc);
    return { eventId: ref.id };
  }

  // ---------------------------------------------------------------------------------------------
  // Inscription : capacité et doublons contrôlés DANS la transaction
  // ---------------------------------------------------------------------------------------------
  async function registerForEvent(request) {
    const auth = requireAuth(request);
    const uid = auth.uid;
    const eventId = requireEventId(request.data);
    const ticket = newTicket();

    return db.runTransaction(async (tx) => {
      // Toutes les lectures d'abord (règle des transactions Firestore)
      const [evSnap, regSnap, profileSnap] = await Promise.all([
        tx.get(eventRef(eventId)),
        tx.get(regRef(eventId, uid)),
        tx.get(db.collection("users").doc(uid)),
      ]);
      if (!evSnap.exists) return { status: "EVENT_NOT_FOUND" };
      const ev = evSnap.data();
      const times = eventTimes(ev);
      if (!times) return { status: "EVENT_NOT_FOUND" };
      if ((ev.status ?? "PUBLISHED") === "CANCELLED") return { status: "EVENT_CANCELLED" };
      if (now() >= times.registrationClosesAt) return { status: "REGISTRATION_CLOSED" };

      const existing = regSnap.exists ? regSnap.data() : null;
      if (existing && (existing.status === REG.REGISTERED || existing.status === REG.CHECKED_IN)) {
        return { status: "ALREADY_REGISTERED" };
      }

      const capacity = ev.capacity ?? 0; // 0 ou absent (ancien événement) = places illimitées
      const registered = ev.registeredCount ?? 0;
      if (capacity > 0 && registered >= capacity) return { status: "EVENT_FULL" };

      const at = ts(now());
      tx.set(regRef(eventId, uid), {
        uid,
        eventId,
        status: REG.REGISTERED,
        participantName: participantNameOf(profileSnap.exists ? profileSnap.data() : null, auth),
        registeredAt: at,
        ticketHash: ticket.hash,
        ticketIssuedAt: at,
      });
      tx.set(ticketRef(ticket.hash), ticketDoc(eventId, uid, times));
      tx.set(myRegRef(uid, eventId), {
        eventId,
        title: ev.title ?? "",
        location: ev.location ?? "",
        date: ev.date,
        ...(ev.endDate ? { endDate: ev.endDate } : {}),
        status: REG.REGISTERED,
        registeredAt: at,
      });
      tx.update(eventRef(eventId), { registeredCount: registered + 1 });

      return { status: "REGISTERED", ticket: { qr: ticket.qr, expiresAtMillis: times.checkInClosesAt } };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Annulation d'inscription : libère la place et invalide le billet
  // ---------------------------------------------------------------------------------------------
  async function cancelRegistration(request) {
    const auth = requireAuth(request);
    const uid = auth.uid;
    const eventId = requireEventId(request.data);

    return db.runTransaction(async (tx) => {
      const [evSnap, regSnap] = await Promise.all([tx.get(eventRef(eventId)), tx.get(regRef(eventId, uid))]);
      if (!regSnap.exists) return { status: "NOT_REGISTERED" };
      const reg = regSnap.data();
      if (reg.status === REG.CANCELLED) return { status: "NOT_REGISTERED" };
      if (reg.status === REG.CHECKED_IN) return { status: "ALREADY_CHECKED_IN" };

      const ev = evSnap.exists ? evSnap.data() : null;
      const times = ev ? eventTimes(ev) : null;
      if (times && now() >= times.cancellationClosesAt) return { status: "TOO_LATE" };

      const at = ts(now());
      tx.update(regRef(eventId, uid), { status: REG.CANCELLED, cancelledAt: at });
      tx.set(ticketRef(reg.ticketHash), { status: TICKET.REVOKED, revokedAt: at }, { merge: true });
      tx.set(myRegRef(uid, eventId), { status: REG.CANCELLED, cancelledAt: at }, { merge: true });
      if (ev) tx.update(eventRef(eventId), { registeredCount: Math.max(0, (ev.registeredCount ?? 0) - 1) });
      return { status: "CANCELLED" };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Nouveau billet (perte du QR, nouvel appareil) : l'ancien devient inutilisable
  // ---------------------------------------------------------------------------------------------
  async function issueTicket(request) {
    const auth = requireAuth(request);
    const uid = auth.uid;
    const eventId = requireEventId(request.data);
    const ticket = newTicket();

    return db.runTransaction(async (tx) => {
      const [evSnap, regSnap] = await Promise.all([tx.get(eventRef(eventId)), tx.get(regRef(eventId, uid))]);
      if (!regSnap.exists) return { status: "NOT_REGISTERED" };
      const reg = regSnap.data();
      if (reg.status === REG.CANCELLED) return { status: "NOT_REGISTERED" };
      if (reg.status === REG.CHECKED_IN) return { status: "ALREADY_CHECKED_IN" };
      if (!evSnap.exists) return { status: "EVENT_NOT_FOUND" };
      const ev = evSnap.data();
      const times = eventTimes(ev);
      if (!times) return { status: "EVENT_NOT_FOUND" };
      if ((ev.status ?? "PUBLISHED") === "CANCELLED") return { status: "EVENT_CANCELLED" };
      if (now() > times.checkInClosesAt) return { status: "EVENT_ENDED" };

      const at = ts(now());
      tx.set(ticketRef(ticket.hash), ticketDoc(eventId, uid, times));
      tx.set(ticketRef(reg.ticketHash), { status: TICKET.SUPERSEDED, supersededAt: at }, { merge: true });
      tx.update(regRef(eventId, uid), { ticketHash: ticket.hash, ticketIssuedAt: at });
      return { status: "ISSUED", ticket: { qr: ticket.qr, expiresAtMillis: times.checkInClosesAt } };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Pointage : le contenu du QR code n'est JAMAIS une preuve en soi, tout est revérifié ici
  // ---------------------------------------------------------------------------------------------
  async function checkInParticipant(request) {
    const auth = requireAuth(request);
    const callerUid = auth.uid;
    const eventId = requireEventId(request.data);

    return db.runTransaction(async (tx) => {
      // 1. Droits : administrateur (claim) ou organisateur de CET événement. Refus avant toute autre lecture.
      const evSnap = await tx.get(eventRef(eventId));
      const ev = evSnap.exists ? evSnap.data() : null;
      const isOrganizer = ev !== null && ev.organizerId === callerUid;
      if (!isAdmin(auth) && !isOrganizer) {
        throw new HttpsError("permission-denied", "Seul l'organisateur peut valider les présences.");
      }
      if (!ev) return { status: "EVENT_NOT_FOUND" };

      // 2. Le QR doit avoir exactement notre format ; on retrouve le billet par l'empreinte de son jeton
      const token = parseQrPayload(request.data?.qr);
      if (!token) return { status: "INVALID_TICKET" };
      const hash = hashToken(token);
      const ticketSnap = await tx.get(ticketRef(hash));
      if (!ticketSnap.exists) return { status: "INVALID_TICKET" };
      const ticket = ticketSnap.data();

      // 3. L'événement scanné, son état et sa fenêtre horaire
      if (ticket.eventId !== eventId) return { status: "WRONG_EVENT" };
      if ((ev.status ?? "PUBLISHED") === "CANCELLED") return { status: "EVENT_CANCELLED" };
      const times = eventTimes(ev);
      if (!times) return { status: "EVENT_NOT_FOUND" };
      if (now() < times.checkInOpensAt) return { status: "CHECKIN_NOT_OPEN", opensAtMillis: times.checkInOpensAt };
      if (now() > times.checkInClosesAt) return { status: "CHECKIN_CLOSED" };

      // 4. Identité : un organisateur ne peut pas valider sa propre présence
      if (ticket.uid === callerUid) return { status: "SELF_CHECK_IN" };

      // 5. L'inscription du porteur du billet
      const regSnap = await tx.get(regRef(eventId, ticket.uid));
      if (!regSnap.exists) return { status: "NOT_REGISTERED" };
      const reg = regSnap.data();
      if (reg.status === REG.CHECKED_IN) {
        // Rejeu : aucune écriture, on indique seulement quand la présence a déjà été validée
        return {
          status: "ALREADY_CHECKED_IN",
          participantName: reg.participantName ?? "",
          checkedInAtMillis: reg.checkedInAt?.toMillis?.() ?? null,
        };
      }
      if (reg.status !== REG.REGISTERED) return { status: "NOT_REGISTERED" };

      // 6. Le billet présenté doit être LE billet actif de cette inscription
      if (ticket.status !== TICKET.ACTIVE || reg.ticketHash !== hash) return { status: "TICKET_NOT_ACTIVE" };

      // 7. Consommation atomique : inscription, billet, miroir du participant et compteur
      const at = ts(now());
      tx.update(regRef(eventId, ticket.uid), { status: REG.CHECKED_IN, checkedInAt: at, checkedInBy: callerUid });
      tx.update(ticketRef(hash), { status: TICKET.USED, usedAt: at, usedBy: callerUid });
      tx.set(myRegRef(ticket.uid, eventId), { status: REG.CHECKED_IN, checkedInAt: at }, { merge: true });
      tx.update(eventRef(eventId), { checkedInCount: (ev.checkedInCount ?? 0) + 1 });
      return { status: "OK", participantName: reg.participantName ?? "", checkedInAtMillis: at.toMillis() };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Annulation d'un événement (organisateur ou administrateur)
  // ---------------------------------------------------------------------------------------------
  async function cancelEvent(request) {
    const auth = requireAuth(request);
    const eventId = requireEventId(request.data);

    return db.runTransaction(async (tx) => {
      const evSnap = await tx.get(eventRef(eventId));
      const ev = evSnap.exists ? evSnap.data() : null;
      if (!isAdmin(auth) && !(ev && ev.organizerId === auth.uid)) {
        throw new HttpsError("permission-denied", "Seul l'organisateur peut annuler cet événement.");
      }
      if (!ev) return { status: "EVENT_NOT_FOUND" };
      if (ev.status === "CANCELLED") return { status: "ALREADY_CANCELLED" };
      tx.update(eventRef(eventId), { status: "CANCELLED", cancelledAt: ts(now()) });
      return { status: "OK" };
    });
  }

  return { createEvent, registerForEvent, cancelRegistration, issueTicket, checkInParticipant, cancelEvent };
}

module.exports = { createEventHandlers };
