// Tests du covoiturage : publication, demandes, acceptation / refus, annulations, clôture. Cas autorisés ET refusés.
// Lancer : cd functions && npm install && npm test
const { test, describe, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { makeRideHandlers, publicName, RIDE, REQ, RIDE_TRANSITIONS, REQ_TRANSITIONS } = require("../rides");
const { FakeFirestore, Timestamp } = require("./fakeFirestore");

const H = 3600e3;
const T0 = Date.UTC(2026, 10, 10, 8, 0, 0);
let db, clock, h;

const user = (uid) => ({ uid, token: { email: `${uid}@secret-mail.com` } });
const admin = (uid = "root") => ({ uid, token: { role: "ADMIN", email: `${uid}@secret-mail.com` } });

const validRide = (extra = {}) => ({
  fromCity: "Marrakech", toCity: "Casablanca", departureAtMillis: T0 + 24 * H, seats: 3, contribution: 50,
  description: "Départ devant la fac", meetingPoint: "Parking B, porte 2", contact: "WhatsApp 06 00 00 00 00", ...extra,
});

async function code(status, promise) {
  await assert.rejects(promise, (e) => {
    assert.equal(e.code, status, `attendu ${status}, reçu ${e.code} (${e.message})`);
    return true;
  });
}

beforeEach(() => {
  db = new FakeFirestore();
  clock = T0;
  h = makeRideHandlers({ db, Timestamp, now: () => clock });
  db.seed("users/driver", { prenom: "Alice", nom: "Martin", name: "Alice Martin", filiere: "3IIR", email: "driver@secret-mail.com" });
  for (const [u, p, n] of [["bob", "Bob", "Durand"], ["carl", "Carl", "Petit"], ["dina", "Dina", "Lopez"], ["eve", "Eve", "Roy"]]) {
    db.seed(`users/${u}`, { prenom: p, nom: n, name: `${p} ${n}`, filiere: "2GL", email: `${u}@secret-mail.com` });
  }
});

const publish = async (extra = {}, who = "driver") => (await h.publishRide(user(who), validRide(extra))).rideId;
const ride = (id) => db.get(`rides/${id}`);
const ask = (id, who, extra = {}) => h.requestRide(user(who), { rideId: id, ...extra });
const decide = (id, pid, decision, who = "driver") => h.respondToRequest(user(who), { rideId: id, passengerId: pid, decision });
const flight = (extra) => publish(extra);   // alias lisible

describe("publication", () => {
  test("autorisé : trajet valide, places disponibles = places publiées, état OPEN", async () => {
    const id = await publish();
    const r = ride(id);
    assert.equal(r.status, RIDE.OPEN);
    assert.equal(r.seats, 3);
    assert.equal(r.seatsLeft, 3);
    assert.equal(r.pendingCount, 0);
    assert.equal(r.fromCity, "Marrakech");
    assert.equal(r.contribution, 50);
    assert.equal(r.departureAt.toMillis(), T0 + 24 * H);
    assert.equal(r.driverId, "driver");
  });

  test("le conducteur est publié sous forme minimale : « Alice M. » + filière, sans email ni nom complet", async () => {
    const id = await publish();
    assert.equal(ride(id).driverName, "Alice M.");
    assert.equal(ride(id).driverFiliere, "3IIR");
    const publicDoc = JSON.stringify(ride(id));
    for (const secret of ["secret-mail", "Martin", "WhatsApp", "Parking B", "06 00"]) {
      assert.ok(!publicDoc.includes(secret), `« ${secret} » ne doit pas être dans le document public`);
    }
  });

  test("point de rendez-vous et contact : dans le document privé seulement", async () => {
    const id = await publish();
    assert.deepEqual(db.get(`rides/${id}/private/contact`), { meetingPoint: "Parking B, porte 2", contact: "WhatsApp 06 00 00 00 00" });
  });

  test("contribution facultative = 0, description et contact facultatifs", async () => {
    const id = (await h.publishRide(user("driver"), { fromCity: "Rabat", toCity: "Fès", departureAtMillis: T0 + H, seats: 1 })).rideId;
    assert.equal(ride(id).contribution, 0);
    assert.equal(ride(id).description, "");
  });

  test("refusé : non connecté", async () => {
    await code("unauthenticated", h.publishRide(null, validRide()));
  });

  test("refusé : villes invalides, identiques (accents et casse ignorés), ou absentes", async () => {
    await code("invalid-argument", publish({ fromCity: "" }));
    await code("invalid-argument", publish({ fromCity: "A" }));
    await code("invalid-argument", publish({ toCity: "<script>" }));
    await code("invalid-argument", publish({ toCity: "Casa123" }));
    await code("invalid-argument", publish({ fromCity: 42 }));
    await code("invalid-argument", publish({ toCity: "x".repeat(61) }));
    await code("invalid-argument", publish({ fromCity: "Fès", toCity: "  fes " }));
    await code("invalid-argument", publish({ fromCity: "Marrakech", toCity: "MARRAKECH" }));
    await code("invalid-argument", publish({ fromCity: "Béni Mellal", toCity: "beni  mellal" }));
  });

  test("refusé : date passée, présente, trop lointaine ou mal typée", async () => {
    await code("invalid-argument", publish({ departureAtMillis: T0 - 1 }));
    await code("invalid-argument", publish({ departureAtMillis: T0 }));
    await code("invalid-argument", publish({ departureAtMillis: T0 + 181 * 24 * H }));
    await code("invalid-argument", publish({ departureAtMillis: "demain" }));
    await code("invalid-argument", publish({ departureAtMillis: T0 + 1.5 * H + 0.5 }));
  });

  test("refusé : places hors 1..8, contribution négative / trop haute / non entière", async () => {
    for (const seats of [0, 9, -1, 2.5, "3", null]) await code("invalid-argument", publish({ seats }));
    for (const contribution of [-1, 1001, 10.5, "50"]) await code("invalid-argument", publish({ contribution }));
  });

  test("refusé : textes trop longs ou de mauvais type", async () => {
    await code("invalid-argument", publish({ description: "d".repeat(501) }));
    await code("invalid-argument", publish({ meetingPoint: "m".repeat(121) }));
    await code("invalid-argument", publish({ contact: "c".repeat(61) }));
    await code("invalid-argument", publish({ description: { x: 1 } }));
  });

  test("refusé : plus de 10 trajets actifs par conducteur ; un trajet annulé libère un quota", async () => {
    const ids = [];
    for (let i = 0; i < 10; i++) ids.push(await publish());
    await code("resource-exhausted", publish());
    await h.cancelRide(user("driver"), { rideId: ids[0] });
    await publish();
  });

  test("un champ glissé par le client (driverId, seatsLeft, status) est ignoré", async () => {
    const id = await publish({ driverId: "bob", seatsLeft: 99, status: "COMPLETED", pendingCount: 5, driverName: "Roi du campus" });
    const r = ride(id);
    assert.equal(r.driverId, "driver");
    assert.equal(r.seatsLeft, 3);
    assert.equal(r.status, RIDE.OPEN);
    assert.equal(r.pendingCount, 0);
    assert.equal(r.driverName, "Alice M.");
  });

  test("publicName : jamais d'email complet ni de nom complet", () => {
    assert.equal(publicName({ prenom: "Élodie", nom: "ébert" }, null), "Élodie É.");
    assert.equal(publicName({ name: "Jean Pierre Dupont" }, null), "Jean P.");
    assert.equal(publicName({}, { token: { email: "zoe.k@mail.com" } }), "zoe.k");
    assert.equal(publicName(null, null), "Étudiant");
  });
});

describe("demande de réservation", () => {
  let id;
  beforeEach(async () => { id = await publish(); });

  test("autorisé : demande créée EN ATTENTE ; aucune place consommée", async () => {
    await ask(id, "bob", { seats: 2, message: "Bonjour !" });
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.PENDING);
    assert.equal(ride(id).seatsLeft, 3);
    assert.equal(ride(id).pendingCount, 1);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).status, REQ.PENDING);
    assert.equal(db.get(`users/driver/rideInbox/${id}_bob`).passengerName, "Bob D.");
  });

  test("les miroirs ne contiennent ni email ni uid superflu ; le passager n'expose que « Prénom I. » + filière", async () => {
    await ask(id, "bob", { message: "salut" });
    const inbox = JSON.stringify(db.get(`users/driver/rideInbox/${id}_bob`));
    assert.ok(!inbox.includes("secret-mail") && !inbox.includes("Durand"));
    const booking = JSON.stringify(db.get(`users/bob/rideBookings/${id}`));
    assert.ok(!booking.includes("secret-mail") && !booking.includes("driver@"));
  });

  test("places demandées par défaut : 1", async () => {
    await ask(id, "bob");
    assert.equal(db.get(`rides/${id}/requests/bob`).seats, 1);
  });

  test("refusé : non connecté, trajet inconnu, identifiant invalide", async () => {
    await code("unauthenticated", h.requestRide(null, { rideId: id }));
    await code("not-found", ask("inconnu", "bob"));
    await code("invalid-argument", ask("../x", "bob"));
    await code("invalid-argument", h.requestRide(user("bob"), {}));
  });

  test("refusé : demande en double (en attente ou acceptée) ; compteur inchangé", async () => {
    await ask(id, "bob");
    await code("already-exists", ask(id, "bob"));
    await decide(id, "bob", "ACCEPT");
    await code("already-exists", ask(id, "bob"));
    assert.equal(ride(id).pendingCount, 0);
  });

  test("concurrence : le même passager qui double-clique n'a qu'une demande", async () => {
    const r = await Promise.allSettled([ask(id, "bob"), ask(id, "bob"), ask(id, "bob")]);
    assert.equal(r.filter((x) => x.status === "fulfilled").length, 1);
    assert.equal(ride(id).pendingCount, 1);
  });

  test("refusé : réserver son propre trajet", async () => {
    await code("failed-precondition", ask(id, "driver"));
  });

  test("refusé : places demandées hors 1..4 ou supérieures aux places libres", async () => {
    for (const seats of [0, 5, -1, 1.5, "2"]) await code("invalid-argument", ask(id, "bob", { seats }));
    await code("resource-exhausted", ask(id, "bob", { seats: 4 }));   // 3 places seulement
  });

  test("refusé : message trop long", async () => {
    await code("invalid-argument", ask(id, "bob", { message: "m".repeat(201) }));
  });

  test("refusé : départ passé", async () => {
    clock = T0 + 25 * H;
    await code("failed-precondition", ask(id, "bob"));
  });

  test("refusé : trajet complet, annulé ou terminé", async () => {
    await ask(id, "bob", { seats: 3 });
    await decide(id, "bob", "ACCEPT");
    assert.equal(ride(id).status, RIDE.FULL);
    await code("resource-exhausted", ask(id, "carl"));

    const other = await publish();
    await h.cancelRide(user("driver"), { rideId: other });
    await code("failed-precondition", ask(other, "carl"));

    const done = await publish({ departureAtMillis: T0 + H });
    clock = T0 + 2 * H;
    await h.completeRide(user("driver"), { rideId: done });
    await code("failed-precondition", ask(done, "carl"));
  });

  test("refusé : nouvelle demande après un REFUSAL ; autorisée après une annulation", async () => {
    await ask(id, "bob");
    await decide(id, "bob", "REFUSE");
    await code("failed-precondition", ask(id, "bob"));

    await ask(id, "carl");
    await h.cancelRideRequest(user("carl"), { rideId: id });
    await ask(id, "carl");                                       // redevient PENDING
    assert.equal(db.get(`rides/${id}/requests/carl`).status, REQ.PENDING);
    assert.equal(ride(id).pendingCount, 1);
  });

  test("refusé : plus de 20 demandes en attente", async () => {
    for (let i = 0; i < 20; i++) {
      db.seed(`users/s${i}`, { prenom: "S", nom: "T" });
      await ask(id, `s${i}`);
    }
    await code("resource-exhausted", ask(id, "bob"));
  });
});

describe("acceptation et refus", () => {
  let id;
  beforeEach(async () => {
    id = await publish({ seats: 2 });
    await ask(id, "bob");
    await ask(id, "carl");
    await ask(id, "dina");
  });

  test("autorisé : accepter consomme les places, met à jour les miroirs, pas de FULL tant qu'il reste une place", async () => {
    const r = await decide(id, "bob", "ACCEPT");
    assert.equal(r.seatsLeft, 1);
    assert.equal(ride(id).status, RIDE.OPEN);
    assert.equal(ride(id).pendingCount, 2);
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.ACCEPTED);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).status, REQ.ACCEPTED);
    assert.equal(db.get(`users/driver/rideInbox/${id}_bob`).status, REQ.ACCEPTED);
  });

  test("la dernière place fait passer le trajet à FULL", async () => {
    await decide(id, "bob", "ACCEPT");
    await decide(id, "carl", "ACCEPT");
    assert.equal(ride(id).seatsLeft, 0);
    assert.equal(ride(id).status, RIDE.FULL);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).rideStatus, RIDE.OPEN);
    assert.equal(db.get(`users/carl/rideBookings/${id}`).rideStatus, RIDE.FULL);
  });

  test("autorisé : refuser ne consomme aucune place", async () => {
    await decide(id, "bob", "REFUSE");
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.REFUSED);
    assert.equal(ride(id).seatsLeft, 2);
    assert.equal(ride(id).pendingCount, 2);
  });

  test("refusé : un autre étudiant, le passager lui-même, ou un admin qui n'est pas le conducteur", async () => {
    await code("permission-denied", decide(id, "bob", "ACCEPT", "carl"));
    await code("permission-denied", decide(id, "bob", "ACCEPT", "bob"));
    await code("permission-denied", h.respondToRequest(admin("root"), { rideId: id, passengerId: "bob", decision: "ACCEPT" }));
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.PENDING);
    assert.equal(ride(id).seatsLeft, 2);
  });

  test("refusé : décision invalide, demande inexistante, non connecté", async () => {
    await code("invalid-argument", decide(id, "bob", "MAYBE"));
    await code("invalid-argument", decide(id, "bob", undefined));
    await code("not-found", decide(id, "zoe", "ACCEPT"));
    await code("unauthenticated", h.respondToRequest(null, { rideId: id, passengerId: "bob", decision: "ACCEPT" }));
  });

  test("refusé : transitions interdites (déjà acceptée / refusée / annulée)", async () => {
    await decide(id, "bob", "ACCEPT");
    await code("failed-precondition", decide(id, "bob", "ACCEPT"));
    await code("failed-precondition", decide(id, "bob", "REFUSE"));
    await decide(id, "carl", "REFUSE");
    await code("failed-precondition", decide(id, "carl", "ACCEPT"));
    await h.cancelRideRequest(user("dina"), { rideId: id });
    await code("failed-precondition", decide(id, "dina", "ACCEPT"));
  });

  test("refusé : accepter plus que les places restantes", async () => {
    db.seed("users/frank", { prenom: "F", nom: "G" });
    await ask(id, "frank", { seats: 2 });
    await decide(id, "bob", "ACCEPT");                         // il reste 1 place
    await code("resource-exhausted", decide(id, "frank", "ACCEPT"));
    assert.equal(ride(id).seatsLeft, 1);
    assert.equal(db.get(`rides/${id}/requests/frank`).status, REQ.PENDING);
  });

  test("refusé : accepter sur un trajet complet", async () => {
    await decide(id, "bob", "ACCEPT");
    await decide(id, "carl", "ACCEPT");
    await code("resource-exhausted", decide(id, "dina", "ACCEPT"));
    assert.equal(ride(id).seatsLeft, 0);
  });

  test("concurrence : 3 acceptations simultanées pour 2 places → exactement 2 réussissent, jamais de dépassement", async () => {
    const r = await Promise.allSettled([decide(id, "bob", "ACCEPT"), decide(id, "carl", "ACCEPT"), decide(id, "dina", "ACCEPT")]);
    assert.equal(r.filter((x) => x.status === "fulfilled").length, 2);
    assert.equal(r.filter((x) => x.status === "rejected")[0].reason.code, "resource-exhausted");
    assert.equal(ride(id).seatsLeft, 0);
    assert.equal(ride(id).status, RIDE.FULL);
    const accepted = ["bob", "carl", "dina"].filter((p) => db.get(`rides/${id}/requests/${p}`).status === REQ.ACCEPTED);
    assert.equal(accepted.length, 2);
  });

  test("concurrence : accepter deux fois la même demande en même temps ne consomme qu'une fois les places", async () => {
    const r = await Promise.allSettled([decide(id, "bob", "ACCEPT"), decide(id, "bob", "ACCEPT")]);
    assert.equal(r.filter((x) => x.status === "fulfilled").length, 1);
    assert.equal(ride(id).seatsLeft, 1);
  });

  test("concurrence : accepter et annuler en même temps reste cohérent", async () => {
    await Promise.allSettled([decide(id, "bob", "ACCEPT"), h.cancelRideRequest(user("bob"), { rideId: id })]);
    const status = db.get(`rides/${id}/requests/bob`).status;
    const expected = status === REQ.ACCEPTED ? 1 : 2;
    assert.equal(ride(id).seatsLeft, expected);
    assert.ok([REQ.ACCEPTED, REQ.CANCELLED].includes(status));
  });

  test("refusé : accepter après le départ", async () => {
    clock = T0 + 25 * H;
    await code("failed-precondition", decide(id, "bob", "ACCEPT"));
  });

  test("refusé : répondre sur un trajet annulé ou terminé", async () => {
    await h.cancelRide(user("driver"), { rideId: id });
    await code("failed-precondition", decide(id, "bob", "ACCEPT"));
  });
});

describe("annulation d'une réservation par le passager", () => {
  let id;
  beforeEach(async () => {
    id = await publish({ seats: 2 });
    await ask(id, "bob");
    await ask(id, "carl", { seats: 1 });
    await decide(id, "bob", "ACCEPT");
    await decide(id, "carl", "ACCEPT");          // FULL
  });

  test("autorisé : annuler une réservation acceptée rend la place et rouvre le trajet FULL → OPEN", async () => {
    assert.equal(ride(id).status, RIDE.FULL);
    const r = await h.cancelRideRequest(user("bob"), { rideId: id });
    assert.equal(r.seatsLeft, 1);
    assert.equal(ride(id).status, RIDE.OPEN);
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.CANCELLED);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).status, REQ.CANCELLED);
    assert.equal(db.get(`users/driver/rideInbox/${id}_bob`).status, REQ.CANCELLED);
  });

  test("autorisé : annuler une demande en attente ne touche pas aux places", async () => {
    await h.cancelRideRequest(user("bob"), { rideId: id });
    await ask(id, "dina");
    const before = ride(id).seatsLeft;
    await h.cancelRideRequest(user("dina"), { rideId: id });
    assert.equal(ride(id).seatsLeft, before);
    assert.equal(ride(id).pendingCount, 0);
  });

  test("la place libérée peut être reprise par un autre passager", async () => {
    await h.cancelRideRequest(user("bob"), { rideId: id });
    await ask(id, "dina");
    await decide(id, "dina", "ACCEPT");
    assert.equal(ride(id).status, RIDE.FULL);
  });

  test("jamais plus de places libres que de places publiées (annulation répétée)", async () => {
    await h.cancelRideRequest(user("bob"), { rideId: id });
    await h.cancelRideRequest(user("carl"), { rideId: id });
    assert.equal(ride(id).seatsLeft, 2);
    await code("failed-precondition", h.cancelRideRequest(user("bob"), { rideId: id }));
    assert.equal(ride(id).seatsLeft, 2);
  });

  test("concurrence : annuler deux fois la même réservation ne rend qu'une fois la place", async () => {
    const r = await Promise.allSettled([h.cancelRideRequest(user("bob"), { rideId: id }), h.cancelRideRequest(user("bob"), { rideId: id })]);
    assert.equal(r.filter((x) => x.status === "fulfilled").length, 1);
    assert.equal(ride(id).seatsLeft, 1);
  });

  test("refusé : annuler la réservation d'un autre, sans réservation, ou non connecté", async () => {
    await code("failed-precondition", h.cancelRideRequest(user("eve"), { rideId: id }));
    await code("unauthenticated", h.cancelRideRequest(null, { rideId: id }));
    await code("not-found", h.cancelRideRequest(user("bob"), { rideId: "inconnu" }));
    assert.equal(ride(id).seatsLeft, 0);      // rien n'a bougé
  });

  test("refusé : annuler après le départ ou sur un trajet terminé / annulé", async () => {
    clock = T0 + 25 * H;
    await code("failed-precondition", h.cancelRideRequest(user("bob"), { rideId: id }));
    await h.completeRide(user("driver"), { rideId: id });
    await code("failed-precondition", h.cancelRideRequest(user("bob"), { rideId: id }));
  });
});

describe("annulation et clôture par le conducteur", () => {
  let id;
  beforeEach(async () => {
    id = await publish({ seats: 3 });
    await ask(id, "bob");
    await ask(id, "carl");
    await ask(id, "dina");
    await decide(id, "bob", "ACCEPT");
    await decide(id, "carl", "REFUSE");
  });

  test("annuler : trajet CANCELLED, demandes ouvertes annulées partout, refusées inchangées", async () => {
    await h.cancelRide(user("driver"), { rideId: id });
    assert.equal(ride(id).status, RIDE.CANCELLED);
    assert.equal(ride(id).pendingCount, 0);
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.CANCELLED);     // acceptée → annulée
    assert.equal(db.get(`rides/${id}/requests/dina`).status, REQ.CANCELLED);    // en attente → annulée
    assert.equal(db.get(`rides/${id}/requests/carl`).status, REQ.REFUSED);      // inchangée
    for (const p of ["bob", "dina"]) {
      assert.equal(db.get(`users/${p}/rideBookings/${id}`).status, REQ.CANCELLED);
      assert.equal(db.get(`users/${p}/rideBookings/${id}`).rideStatus, RIDE.CANCELLED);
      assert.equal(db.get(`users/driver/rideInbox/${id}_${p}`).status, REQ.CANCELLED);
    }
    assert.equal(db.get(`users/carl/rideBookings/${id}`).status, REQ.REFUSED);
  });

  test("un admin peut annuler un trajet (modération), même après le départ", async () => {
    clock = T0 + 25 * H;
    await h.cancelRide(admin("root"), { rideId: id });
    assert.equal(ride(id).status, RIDE.CANCELLED);
  });

  test("refusé : annuler par un autre étudiant, un passager ou un non-connecté", async () => {
    await code("permission-denied", h.cancelRide(user("eve"), { rideId: id }));
    await code("permission-denied", h.cancelRide(user("bob"), { rideId: id }));
    await code("unauthenticated", h.cancelRide(null, { rideId: id }));
    await code("not-found", h.cancelRide(user("driver"), { rideId: "inconnu" }));
    assert.equal(ride(id).status, RIDE.OPEN);
  });

  test("refusé : le conducteur ne peut plus annuler après le départ (il doit terminer)", async () => {
    clock = T0 + 25 * H;
    await code("failed-precondition", h.cancelRide(user("driver"), { rideId: id }));
  });

  test("refusé : annuler deux fois, ou annuler un trajet terminé", async () => {
    await h.cancelRide(user("driver"), { rideId: id });
    await code("failed-precondition", h.cancelRide(user("driver"), { rideId: id }));
    const done = await publish({ departureAtMillis: T0 + H });
    clock = T0 + 2 * H;
    await h.completeRide(user("driver"), { rideId: done });
    await code("failed-precondition", h.cancelRide(user("driver"), { rideId: done }));
  });

  test("terminer : seulement après le départ ; passagers acceptés conservés, autres demandes annulées", async () => {
    await code("failed-precondition", h.completeRide(user("driver"), { rideId: id }));     // trop tôt
    clock = T0 + 25 * H;
    await h.completeRide(user("driver"), { rideId: id });
    assert.equal(ride(id).status, RIDE.COMPLETED);
    assert.equal(db.get(`rides/${id}/requests/bob`).status, REQ.ACCEPTED);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).rideStatus, RIDE.COMPLETED);
    assert.equal(db.get(`users/bob/rideBookings/${id}`).status, REQ.ACCEPTED);
    assert.equal(db.get(`rides/${id}/requests/dina`).status, REQ.CANCELLED);
  });

  test("refusé : terminer par un autre, par un admin non conducteur, ou deux fois", async () => {
    clock = T0 + 25 * H;
    await code("permission-denied", h.completeRide(user("eve"), { rideId: id }));
    await code("permission-denied", h.completeRide(admin("root"), { rideId: id }));
    await h.completeRide(user("driver"), { rideId: id });
    await code("failed-precondition", h.completeRide(user("driver"), { rideId: id }));
  });

  test("un trajet terminé ou annulé est terminal : plus aucune demande, acceptation ni annulation", async () => {
    clock = T0 + 25 * H;
    await h.completeRide(user("driver"), { rideId: id });
    await code("failed-precondition", ask(id, "eve"));
    await code("failed-precondition", decide(id, "dina", "ACCEPT"));
    await code("failed-precondition", h.cancelRide(user("driver"), { rideId: id }));
  });
});

describe("invariants et tables de transitions", () => {
  test("tables : les états terminaux n'ont aucune sortie ; pas de saut interdit", () => {
    assert.deepEqual(RIDE_TRANSITIONS.CANCELLED, []);
    assert.deepEqual(RIDE_TRANSITIONS.COMPLETED, []);
    assert.ok(!RIDE_TRANSITIONS.OPEN.includes("OPEN"));
    assert.deepEqual(REQ_TRANSITIONS.REFUSED, []);
    assert.deepEqual(REQ_TRANSITIONS.CANCELLED, []);
    assert.ok(!REQ_TRANSITIONS.ACCEPTED.includes("REFUSED"));
    assert.ok(!REQ_TRANSITIONS.ACCEPTED.includes("PENDING"));
  });

  test("scénario aléatoire : 0 ≤ places libres ≤ places, FULL ⇔ 0 place, places = total − acceptées", async () => {
    let seed = 12345;
    const rnd = (n) => { seed = (seed * 1103515245 + 12345) % 2147483648; return seed % n; };
    const id = await publish({ seats: 4 });
    const people = ["bob", "carl", "dina", "eve"];
    for (let step = 0; step < 120; step++) {
      const p = people[rnd(people.length)];
      const op = rnd(4);
      try {
        if (op === 0) await ask(id, p, { seats: 1 + rnd(2) });
        else if (op === 1) await decide(id, p, rnd(3) ? "ACCEPT" : "REFUSE");
        else if (op === 2) await h.cancelRideRequest(user(p), { rideId: id });
        else await Promise.allSettled([decide(id, p, "ACCEPT"), decide(id, people[(people.indexOf(p) + 1) % 4], "ACCEPT")]);
      } catch (e) { assert.ok(e.code, "erreur non maîtrisée : " + e.message); }
      const r = ride(id);
      const acceptedSeats = people.map((q) => db.get(`rides/${id}/requests/${q}`))
        .filter((x) => x && x.status === REQ.ACCEPTED).reduce((s, x) => s + x.seats, 0);
      const pending = people.filter((q) => db.get(`rides/${id}/requests/${q}`)?.status === REQ.PENDING).length;
      assert.ok(r.seatsLeft >= 0 && r.seatsLeft <= r.seats, `seatsLeft hors bornes (${r.seatsLeft})`);
      assert.equal(r.seatsLeft, r.seats - acceptedSeats, "places incohérentes avec les réservations acceptées");
      assert.equal(r.status === RIDE.FULL, r.seatsLeft === 0, "FULL doit valoir exactement 0 place");
      assert.equal(r.pendingCount, pending, "compteur de demandes en attente incohérent");
    }
  });
});
