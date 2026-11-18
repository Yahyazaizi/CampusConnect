// Module covoiturage : publication, demandes de réservation, acceptation / refus, annulations, clôture.
// Tout passe par des transactions côté serveur : le client n'écrit JAMAIS un trajet, une demande ou un nombre de places.
//
// Machines à états (toute autre transition est refusée) :
//   Trajet  : OPEN <-> FULL ; OPEN|FULL -> CANCELLED ; OPEN|FULL -> COMPLETED ; CANCELLED et COMPLETED sont terminaux.
//   Demande : PENDING -> ACCEPTED | REFUSED | CANCELLED ; ACCEPTED -> CANCELLED ; REFUSED et CANCELLED sont terminaux
//             (une demande CANCELLED peut être refaite : requestRide repart de zéro, jamais après un REFUSED).
//
// Données personnelles : le document public d'un trajet ne contient que des villes, la date, les places, la contribution,
// une description et le conducteur sous forme « Prénom I. » + filière. Le point de rendez-vous précis et le contact du
// conducteur sont dans rides/{id}/private/contact, lisible par le conducteur et les passagers ACCEPTÉS seulement.
// Jamais d'email, de téléphone ni d'uid de passager dans un document public.
const { HttpsError } = require("firebase-functions/v2/https");

const RIDE = { OPEN: "OPEN", FULL: "FULL", CANCELLED: "CANCELLED", COMPLETED: "COMPLETED" };
const REQ = { PENDING: "PENDING", ACCEPTED: "ACCEPTED", REFUSED: "REFUSED", CANCELLED: "CANCELLED" };

const RIDE_TRANSITIONS = {
  OPEN: ["FULL", "CANCELLED", "COMPLETED"],
  FULL: ["OPEN", "CANCELLED", "COMPLETED"],
  CANCELLED: [],
  COMPLETED: [],
};
const REQ_TRANSITIONS = {
  PENDING: ["ACCEPTED", "REFUSED", "CANCELLED"],
  ACCEPTED: ["CANCELLED"],
  REFUSED: [],
  CANCELLED: [],
};

const LIMITS = {
  MAX_SEATS: 8, MAX_REQUEST_SEATS: 4, MAX_PENDING: 20, MAX_ACTIVE_RIDES: 10,
  MAX_CONTRIBUTION: 1000, MAX_HORIZON_MS: 180 * 24 * 3600e3,
  MAX_DESCRIPTION: 500, MAX_MEETING_POINT: 120, MAX_CONTACT: 60, MAX_MESSAGE: 200,
  CITY_MIN: 2, CITY_MAX: 60,
};

const ID_RE = /^[A-Za-z0-9_-]{1,128}$/;
const CITY_RE = /^\p{L}[\p{L} '’.-]*$/u;

const normalize = (s) => s.normalize("NFD").replace(/\p{Mn}+/gu, "").toLowerCase().replace(/\s+/g, " ").trim();
const collapse = (s) => s.replace(/\s+/g, " ").trim();

function assertTransition(table, from, to, message) {
  if (!(table[from] || []).includes(to)) throw new HttpsError("failed-precondition", message);
}

/** « Alice M. » : prénom + initiale du nom. Jamais l'email, jamais le nom complet. */
function publicName(profile, auth) {
  const p = profile || {};
  let first = (p.prenom || "").trim();
  let last = (p.nom || "").trim();
  if (!first && typeof p.name === "string" && p.name.trim()) {
    const parts = p.name.trim().split(/\s+/);
    first = parts[0];
    last = parts.slice(1).join(" ");
  }
  if (!first) first = typeof auth?.token?.email === "string" ? auth.token.email.split("@")[0] : "Étudiant";
  const initial = last ? ` ${[...last][0].toUpperCase()}.` : "";
  return (first + initial).slice(0, 40);
}

function makeRideHandlers(deps) {
  const { db, Timestamp, now } = deps;
  const ts = (ms) => Timestamp.fromMillis(ms);

  const rideRef = (id) => db.collection("rides").doc(id);
  const privateRef = (id) => rideRef(id).collection("private").doc("contact");
  const requestRef = (id, pid) => rideRef(id).collection("requests").doc(pid);
  const bookingRef = (pid, id) => db.collection("users").doc(pid).collection("rideBookings").doc(id);
  const inboxRef = (driverId, id, pid) => db.collection("users").doc(driverId).collection("rideInbox").doc(`${id}_${pid}`);

  function requireUid(auth) {
    if (!auth || typeof auth.uid !== "string" || !auth.uid) throw new HttpsError("unauthenticated", "Connecte-toi pour continuer.");
    return auth.uid;
  }
  function requireId(value, label = "Trajet") {
    if (typeof value !== "string" || !ID_RE.test(value)) throw new HttpsError("invalid-argument", `${label} invalide.`);
    return value;
  }
  function optionalText(value, max, label) {
    if (value === undefined || value === null) return "";
    if (typeof value !== "string") throw new HttpsError("invalid-argument", `${label} invalide.`);
    const v = value.trim();
    if (v.length > max) throw new HttpsError("invalid-argument", `${label} : ${max} caractères maximum.`);
    return v;
  }
  function intIn(value, min, max, label, fallback) {
    if ((value === undefined || value === null) && fallback !== undefined) return fallback;
    if (!Number.isInteger(value) || value < min || value > max) throw new HttpsError("invalid-argument", `${label} : entre ${min} et ${max}.`);
    return value;
  }
  function cityOf(value, label) {
    if (typeof value !== "string") throw new HttpsError("invalid-argument", `${label} invalide.`);
    const v = collapse(value);
    if (v.length < LIMITS.CITY_MIN || v.length > LIMITS.CITY_MAX || !CITY_RE.test(v)) {
      throw new HttpsError("invalid-argument", `${label} invalide (lettres, espaces, apostrophes et tirets).`);
    }
    return v;
  }
  async function profileOf(tx, uid) {
    const s = await tx.get(db.collection("users").doc(uid));
    return s.exists ? s.data() : {};
  }
  async function loadRide(tx, id) {
    const s = await tx.get(rideRef(id));
    if (!s.exists) throw new HttpsError("not-found", "Trajet introuvable.");
    return s.data();
  }
  const depMs = (ride) => (ride.departureAt && typeof ride.departureAt.toMillis === "function" ? ride.departureAt.toMillis() : NaN);

  /** Refus lisibles quand un trajet n'accepte plus d'action. */
  function assertRideActive(ride) {
    if (ride.status === RIDE.CANCELLED) throw new HttpsError("failed-precondition", "Ce trajet a été annulé.");
    if (ride.status === RIDE.COMPLETED) throw new HttpsError("failed-precondition", "Ce trajet est terminé.");
  }

  // ---------------------------------------------------------------------------------------------
  async function publishRide(auth, data) {
    const uid = requireUid(auth);
    const d = data || {};
    const fromCity = cityOf(d.fromCity, "Ville de départ");
    const toCity = cityOf(d.toCity, "Destination");
    if (normalize(fromCity) === normalize(toCity)) throw new HttpsError("invalid-argument", "Le départ et la destination doivent être différents.");
    const t = now();
    const dep = d.departureAtMillis;
    if (!Number.isInteger(dep) || dep <= t) throw new HttpsError("invalid-argument", "Le départ doit être dans le futur.");
    if (dep > t + LIMITS.MAX_HORIZON_MS) throw new HttpsError("invalid-argument", "Le départ ne peut pas dépasser 6 mois.");
    const seats = intIn(d.seats, 1, LIMITS.MAX_SEATS, "Places");
    const contribution = intIn(d.contribution, 0, LIMITS.MAX_CONTRIBUTION, "Contribution", 0);
    const description = optionalText(d.description, LIMITS.MAX_DESCRIPTION, "Description");
    const meetingPoint = optionalText(d.meetingPoint, LIMITS.MAX_MEETING_POINT, "Point de rendez-vous");
    const contact = optionalText(d.contact, LIMITS.MAX_CONTACT, "Contact");

    // Garde-fou anti-abus : un nombre limité de trajets actifs par conducteur
    const active = await db.collection("rides").where("driverId", "==", uid).where("status", "in", [RIDE.OPEN, RIDE.FULL])
      .limit(LIMITS.MAX_ACTIVE_RIDES + 1).get();
    if (active.docs.length >= LIMITS.MAX_ACTIVE_RIDES) {
      throw new HttpsError("resource-exhausted", `Tu as déjà ${LIMITS.MAX_ACTIVE_RIDES} trajets actifs : termine ou annule-en un d'abord.`);
    }

    const ref = db.collection("rides").doc();
    await db.runTransaction(async (tx) => {
      const profile = await profileOf(tx, uid);
      tx.set(ref, {
        driverId: uid, driverName: publicName(profile, auth), driverFiliere: String(profile.filiere || "").slice(0, 40),
        fromCity, toCity, departureAt: ts(dep), seats, seatsLeft: seats, pendingCount: 0, contribution, description,
        status: RIDE.OPEN, createdAt: ts(t), updatedAt: ts(t),
      });
      tx.set(privateRef(ref.id), { meetingPoint, contact });
    });
    return { rideId: ref.id };
  }

  // ---------------------------------------------------------------------------------------------
  async function requestRide(auth, data) {
    const uid = requireUid(auth);
    const d = data || {};
    const rideId = requireId(d.rideId);
    const seats = intIn(d.seats, 1, LIMITS.MAX_REQUEST_SEATS, "Places demandées", 1);
    const message = optionalText(d.message, LIMITS.MAX_MESSAGE, "Message");

    return db.runTransaction(async (tx) => {
      const ride = await loadRide(tx, rideId);
      const existing = await tx.get(requestRef(rideId, uid));
      const profile = await profileOf(tx, uid);
      const t = now();
      const prev = existing.exists ? existing.data() : null;

      if (ride.driverId === uid) throw new HttpsError("failed-precondition", "Tu ne peux pas réserver ton propre trajet.");
      assertRideActive(ride);
      if (ride.status === RIDE.FULL) throw new HttpsError("resource-exhausted", "Ce trajet est complet.");
      if (!(t < depMs(ride))) throw new HttpsError("failed-precondition", "Le départ a déjà eu lieu.");
      if (prev && (prev.status === REQ.PENDING || prev.status === REQ.ACCEPTED)) {
        throw new HttpsError("already-exists", prev.status === REQ.ACCEPTED ? "Tu as déjà une place sur ce trajet." : "Ta demande est déjà en attente.");
      }
      if (prev && prev.status === REQ.REFUSED) throw new HttpsError("failed-precondition", "Le conducteur a refusé ta demande.");
      if (seats > ride.seatsLeft) throw new HttpsError("resource-exhausted", `Il ne reste que ${ride.seatsLeft} place(s).`);
      if ((ride.pendingCount || 0) >= LIMITS.MAX_PENDING) throw new HttpsError("resource-exhausted", "Trop de demandes en attente sur ce trajet.");

      const name = publicName(profile, auth);
      const filiere = String(profile.filiere || "").slice(0, 40);
      tx.set(requestRef(rideId, uid), {
        rideId, driverId: ride.driverId, passengerId: uid, passengerName: name, passengerFiliere: filiere, seats, message,
        status: REQ.PENDING, createdAt: ts(t), decidedAt: null, cancelledAt: null,
      });
      tx.set(bookingRef(uid, rideId), {
        rideId, driverName: ride.driverName, fromCity: ride.fromCity, toCity: ride.toCity, departureAt: ride.departureAt,
        contribution: ride.contribution, seats, status: REQ.PENDING, rideStatus: ride.status, requestedAt: ts(t), decidedAt: null,
      });
      tx.set(inboxRef(ride.driverId, rideId, uid), {
        rideId, passengerId: uid, passengerName: name, passengerFiliere: filiere, seats, message, status: REQ.PENDING,
        fromCity: ride.fromCity, toCity: ride.toCity, departureAt: ride.departureAt, createdAt: ts(t), decidedAt: null,
      });
      tx.update(rideRef(rideId), { pendingCount: (ride.pendingCount || 0) + 1, updatedAt: ts(t) });
      return { status: REQ.PENDING };
    });
  }

  // ---------------------------------------------------------------------------------------------
  async function respondToRequest(auth, data) {
    const uid = requireUid(auth);
    const d = data || {};
    const rideId = requireId(d.rideId);
    const passengerId = requireId(d.passengerId, "Passager");
    if (d.decision !== "ACCEPT" && d.decision !== "REFUSE") throw new HttpsError("invalid-argument", "Décision invalide.");
    const target = d.decision === "ACCEPT" ? REQ.ACCEPTED : REQ.REFUSED;

    return db.runTransaction(async (tx) => {
      const ride = await loadRide(tx, rideId);
      const reqSnap = await tx.get(requestRef(rideId, passengerId));
      const t = now();

      if (ride.driverId !== uid) throw new HttpsError("permission-denied", "Seul le conducteur peut répondre aux demandes.");
      if (!reqSnap.exists) throw new HttpsError("not-found", "Demande introuvable.");
      const r = reqSnap.data();
      assertTransition(REQ_TRANSITIONS, r.status, target, "Cette demande a déjà été traitée.");
      assertRideActive(ride);

      const patch = { updatedAt: ts(t), pendingCount: Math.max(0, (ride.pendingCount || 0) - 1) };
      if (target === REQ.ACCEPTED) {
        if (ride.status === RIDE.FULL) throw new HttpsError("resource-exhausted", "Ce trajet est complet.");
        if (!(t < depMs(ride))) throw new HttpsError("failed-precondition", "Le départ a déjà eu lieu.");
        if (r.seats > ride.seatsLeft) throw new HttpsError("resource-exhausted", `Il ne reste que ${ride.seatsLeft} place(s).`);
        patch.seatsLeft = ride.seatsLeft - r.seats;
        patch.status = patch.seatsLeft === 0 ? RIDE.FULL : RIDE.OPEN;
        if (patch.status !== ride.status) assertTransition(RIDE_TRANSITIONS, ride.status, patch.status, "Transition de trajet interdite.");
      }
      tx.update(requestRef(rideId, passengerId), { status: target, decidedAt: ts(t) });
      tx.update(bookingRef(passengerId, rideId), { status: target, decidedAt: ts(t), rideStatus: patch.status || ride.status });
      tx.update(inboxRef(ride.driverId, rideId, passengerId), { status: target, decidedAt: ts(t) });
      tx.update(rideRef(rideId), patch);
      return { status: target, seatsLeft: patch.seatsLeft ?? ride.seatsLeft, rideStatus: patch.status || ride.status };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Le passager annule sa demande ou sa réservation : les places sont rendues dans la même transaction.
  async function cancelRideRequest(auth, data) {
    const uid = requireUid(auth);
    const rideId = requireId((data || {}).rideId);

    return db.runTransaction(async (tx) => {
      const ride = await loadRide(tx, rideId);
      const reqSnap = await tx.get(requestRef(rideId, uid));
      const t = now();

      if (!reqSnap.exists) throw new HttpsError("failed-precondition", "Tu n'as pas de réservation sur ce trajet.");
      const r = reqSnap.data();
      assertTransition(REQ_TRANSITIONS, r.status, REQ.CANCELLED, "Cette réservation ne peut plus être annulée.");
      assertRideActive(ride);
      if (!(t < depMs(ride))) throw new HttpsError("failed-precondition", "Le départ a déjà eu lieu : annulation impossible.");

      const patch = { updatedAt: ts(t) };
      if (r.status === REQ.PENDING) {
        patch.pendingCount = Math.max(0, (ride.pendingCount || 0) - 1);
      } else {
        patch.seatsLeft = Math.min(ride.seats, ride.seatsLeft + r.seats);
        patch.status = patch.seatsLeft > 0 ? RIDE.OPEN : RIDE.FULL;
        if (patch.status !== ride.status) assertTransition(RIDE_TRANSITIONS, ride.status, patch.status, "Transition de trajet interdite.");
      }
      tx.update(requestRef(rideId, uid), { status: REQ.CANCELLED, cancelledAt: ts(t) });
      tx.update(bookingRef(uid, rideId), { status: REQ.CANCELLED, rideStatus: patch.status || ride.status });
      tx.update(inboxRef(ride.driverId, rideId, uid), { status: REQ.CANCELLED });
      tx.update(rideRef(rideId), patch);
      return { status: REQ.CANCELLED, seatsLeft: patch.seatsLeft ?? ride.seatsLeft, rideStatus: patch.status || ride.status };
    });
  }

  // ---------------------------------------------------------------------------------------------
  // Clôture d'un trajet (annulation ou fin) : toutes les demandes ouvertes sont mises à jour dans la même transaction.
  // Borne : ≤ 20 demandes en attente + ≤ 8 acceptées (somme des places ≤ 8) → toujours < 100 documents.
  async function closeRide(uid, auth, rideId, target) {
    return db.runTransaction(async (tx) => {
      const ride = await loadRide(tx, rideId);
      const open = await tx.get(rideRef(rideId).collection("requests").where("status", "in", [REQ.PENDING, REQ.ACCEPTED]).limit(100));
      const t = now();
      const isAdmin = auth.token?.role === "ADMIN";

      if (target === RIDE.CANCELLED) {
        if (ride.driverId !== uid && !isAdmin) throw new HttpsError("permission-denied", "Seul le conducteur peut annuler ce trajet.");
      } else if (ride.driverId !== uid) {
        throw new HttpsError("permission-denied", "Seul le conducteur peut terminer ce trajet.");
      }
      assertTransition(RIDE_TRANSITIONS, ride.status, target,
        ride.status === RIDE.CANCELLED ? "Ce trajet a déjà été annulé." : "Ce trajet est déjà terminé.");
      if (target === RIDE.CANCELLED && ride.driverId === uid && !isAdmin && !(t < depMs(ride))) {
        throw new HttpsError("failed-precondition", "Le départ a eu lieu : termine le trajet au lieu de l'annuler.");
      }
      if (target === RIDE.COMPLETED && t < depMs(ride)) {
        throw new HttpsError("failed-precondition", "Le trajet n'a pas encore eu lieu : tu ne peux pas le terminer avant le départ.");
      }

      for (const doc of open.docs) {
        const r = doc.data();
        // Annulation : tout le monde est prévenu (CANCELLED). Fin : les passagers acceptés ont voyagé, les autres demandes tombent.
        const keep = target === RIDE.COMPLETED && r.status === REQ.ACCEPTED;
        const reqStatus = keep ? REQ.ACCEPTED : REQ.CANCELLED;
        if (!keep) tx.update(doc.ref, { status: REQ.CANCELLED, cancelledAt: ts(t) });   // jamais de update vide : Firestore le refuse
        tx.update(bookingRef(r.passengerId, rideId), { status: reqStatus, rideStatus: target });
        tx.update(inboxRef(ride.driverId, rideId, r.passengerId), { status: reqStatus });
      }
      tx.update(rideRef(rideId), { status: target, pendingCount: 0, updatedAt: ts(t) });
      return { status: target };
    });
  }

  async function cancelRide(auth, data) {
    return closeRide(requireUid(auth), auth, requireId((data || {}).rideId), RIDE.CANCELLED);
  }

  async function completeRide(auth, data) {
    return closeRide(requireUid(auth), auth, requireId((data || {}).rideId), RIDE.COMPLETED);
  }

  return { publishRide, requestRide, respondToRequest, cancelRideRequest, cancelRide, completeRide };
}

module.exports = { makeRideHandlers, publicName, normalize, RIDE, REQ, RIDE_TRANSITIONS, REQ_TRANSITIONS, LIMITS };
