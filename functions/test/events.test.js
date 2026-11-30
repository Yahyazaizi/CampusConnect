// Tests des fonctions d'événements (inscription, annulation, QR, pointage) : cas autorisés ET refusés.
// Lancer : cd functions && npm install && npm test
const { test, describe, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const { makeHandlers, sha256, TOKEN_RE } = require("../events");
const { FakeFirestore, Timestamp } = require("./fakeFirestore");

const H = 3600e3;
const T0 = Date.UTC(2026, 10, 10, 8, 0, 0);       // « maintenant » du test
let db, clock, h, seq;

const student = (uid) => ({ uid, token: { email: `${uid}@mail.com` } });
const admin = (uid = "orga") => ({ uid, token: { role: "ADMIN", email: `${uid}@mail.com` } });
// Un document « role: ADMIN » ne compte pas : seul le claim du jeton.
const fakeAdmin = (uid) => ({ uid, token: {} });

const makeEvent = (id, extra = {}) =>
  db.seed(`events/${id}`, {
    title: "Hackathon", description: "d", location: "Amphi A", organizerId: "orga", organizerName: "Orga",
    capacity: 2, registeredCount: 0,
    date: Timestamp.fromMillis(T0 + 24 * H), endsAt: Timestamp.fromMillis(T0 + 30 * H), ...extra,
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
  seq = 0;
  h = makeHandlers({
    db, Timestamp, now: () => clock,
    // jetons réellement aléatoires, comme en production
    randomBytes: (n) => crypto.randomBytes(n),
  });
  makeEvent("e1");
  db.seed("users/alice", { name: "Alice Martin" });
  db.seed("users/bob", { name: "Bob Durand" });
  db.seed("users/carl", { name: "Carl Petit" });
});

const reg = (uid, eventId = "e1") => h.registerForEvent(student(uid), { eventId });
const getToken = async (uid, eventId = "e1") => (await h.issueEventQrToken(student(uid), { eventId })).token;
const scan = (token, who = admin(), eventId = "e1") => h.checkInAttendee(who, { eventId, token });
const goToEventTime = () => { clock = T0 + 24 * H + 10 * 60e3; };   // 10 min après le début

describe("inscription", () => {
  test("autorisé : un étudiant s'inscrit, compteur et historique mis à jour", async () => {
    const r = await reg("alice");
    assert.equal(r.status, "REGISTERED");
    assert.equal(db.get("events/e1").registeredCount, 1);
    assert.equal(db.get("events/e1/registrations/alice").userName, "Alice Martin");
    assert.equal(db.get("users/alice/eventRegistrations/e1").status, "REGISTERED");
    assert.equal(db.get("users/alice/eventRegistrations/e1").eventTitle, "Hackathon");
    assert.equal(db.get("users/alice/eventRegistrations/e1").eventEndsAt.toMillis(), T0 + 30 * H);
  });

  test("refusé : non connecté", async () => {
    await code("unauthenticated", h.registerForEvent(null, { eventId: "e1" }));
  });

  test("refusé : identifiant d'événement invalide ou inexistant", async () => {
    await code("invalid-argument", h.registerForEvent(student("alice"), { eventId: "../x" }));
    await code("invalid-argument", h.registerForEvent(student("alice"), {}));
    await code("not-found", h.registerForEvent(student("alice"), { eventId: "inconnu" }));
  });

  test("refusé : double inscription (le compteur ne bouge pas)", async () => {
    await reg("alice");
    await code("already-exists", reg("alice"));
    assert.equal(db.get("events/e1").registeredCount, 1);
  });

  test("refusé : événement complet", async () => {
    await reg("alice");
    await reg("bob");
    await code("resource-exhausted", reg("carl"));
    assert.equal(db.get("events/e1").registeredCount, 2);
    assert.equal(db.get("events/e1/registrations/carl"), undefined);
  });

  test("concurrence : 3 inscriptions simultanées pour 2 places → exactement 2 réussissent", async () => {
    const results = await Promise.allSettled([reg("alice"), reg("bob"), reg("carl")]);
    assert.equal(results.filter((r) => r.status === "fulfilled").length, 2);
    const refused = results.filter((r) => r.status === "rejected");
    assert.equal(refused.length, 1);
    assert.equal(refused[0].reason.code, "resource-exhausted");
    assert.equal(db.get("events/e1").registeredCount, 2);
  });

  test("concurrence : le même étudiant qui double-clique n'est inscrit qu'une fois", async () => {
    const results = await Promise.allSettled([reg("alice"), reg("alice"), reg("alice")]);
    assert.equal(results.filter((r) => r.status === "fulfilled").length, 1);
    assert.equal(db.get("events/e1").registeredCount, 1);
  });

  test("refusé : inscriptions closes une fois l'événement commencé", async () => {
    goToEventTime();
    await code("failed-precondition", reg("alice"));
  });

  test("autorisé : ancien événement sans capacité = illimité", async () => {
    db.seed("events/old", { title: "Ancien", date: Timestamp.fromMillis(T0 + H), attendees: ["x"] });
    for (const u of ["alice", "bob", "carl"]) await reg(u, "old");
    assert.equal(db.get("events/old").registeredCount, 3);
  });
});

describe("annulation", () => {
  test("autorisé : annuler libère la place, puis se réinscrire", async () => {
    await reg("alice");
    await reg("bob");
    await code("resource-exhausted", reg("carl"));
    const r = await h.cancelEventRegistration(student("alice"), { eventId: "e1" });
    assert.equal(r.registeredCount, 1);
    assert.equal(db.get("users/alice/eventRegistrations/e1").status, "CANCELLED");
    await reg("carl");                       // la place libérée est reprise
    await code("resource-exhausted", reg("alice"));   // alice ne peut plus se réinscrire : complet
  });

  test("autorisé : se réinscrire après annulation (si de la place)", async () => {
    await reg("alice");
    await h.cancelEventRegistration(student("alice"), { eventId: "e1" });
    await reg("alice");
    assert.equal(db.get("events/e1").registeredCount, 1);
    assert.equal(db.get("events/e1/registrations/alice").status, "REGISTERED");
  });

  test("refusé : annuler sans inscription ou deux fois", async () => {
    await code("failed-precondition", h.cancelEventRegistration(student("alice"), { eventId: "e1" }));
    await reg("alice");
    await h.cancelEventRegistration(student("alice"), { eventId: "e1" });
    await code("failed-precondition", h.cancelEventRegistration(student("alice"), { eventId: "e1" }));
    assert.equal(db.get("events/e1").registeredCount, 0);   // jamais négatif
  });

  test("refusé : annuler après le début ou après le pointage", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    goToEventTime();
    await code("failed-precondition", h.cancelEventRegistration(student("alice"), { eventId: "e1" }));
    await scan(tok);
    await code("failed-precondition", h.cancelEventRegistration(student("alice"), { eventId: "e1" }));
  });

  test("annuler révoque le QR : il ne permet plus de pointer", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    await h.cancelEventRegistration(student("alice"), { eventId: "e1" });
    goToEventTime();
    await code("failed-precondition", scan(tok));
    assert.equal(db.get(`qrTokens/${sha256(tok)}`).status, "REVOKED");
  });
});

describe("génération du QR", () => {
  test("le jeton est aléatoire, de 192 bits, et seul son hash est stocké", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    assert.match(tok, TOKEN_RE);
    assert.equal(Buffer.from(tok, "base64url").length, 24);
    assert.equal(db.list("qrTokens/").length, 1);
    assert.ok(!JSON.stringify([...db.docs.values()]).includes(tok), "le jeton en clair ne doit être stocké nulle part");
    const doc = db.get(`qrTokens/${sha256(tok)}`);
    assert.equal(doc.uid, "alice");
    assert.equal(doc.eventId, "e1");
    assert.equal(doc.status, "ACTIVE");
  });

  test("le jeton ne contient ni uid, ni id d'événement, ni nom", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    // (« e1 » retiré : 2 caractères apparaissent par hasard dans ~2 % des jetons aléatoires → test instable)
    for (const secret of ["alice", "Alice", "Martin", "mail.com"]) assert.ok(!tok.includes(secret));
  });

  test("deux émissions donnent deux jetons différents ; l'ancien est révoqué", async () => {
    await reg("alice");
    const a = await getToken("alice");
    const b = await getToken("alice");
    assert.notEqual(a, b);
    assert.equal(db.get(`qrTokens/${sha256(a)}`).status, "REVOKED");
    assert.equal(db.get(`qrTokens/${sha256(b)}`).status, "ACTIVE");
  });

  test("refusé : sans inscription, après annulation, après pointage, événement terminé", async () => {
    makeEvent("e1", { capacity: 10 });
    await code("failed-precondition", h.issueEventQrToken(student("alice"), { eventId: "e1" }));   // sans inscription

    await reg("alice");
    await reg("bob");
    await reg("carl");
    const aliceTok = await getToken("alice");

    await h.cancelEventRegistration(student("bob"), { eventId: "e1" });                            // avant le début
    await code("failed-precondition", h.issueEventQrToken(student("bob"), { eventId: "e1" }));     // après annulation

    goToEventTime();
    await scan(aliceTok);
    await code("failed-precondition", h.issueEventQrToken(student("alice"), { eventId: "e1" }));   // après pointage

    clock = T0 + 30 * H + 3 * H;                                                                   // fin + 3 h
    await code("failed-precondition", h.issueEventQrToken(student("carl"), { eventId: "e1" }));    // événement terminé
  });

  test("refusé : non connecté", async () => {
    await code("unauthenticated", h.issueEventQrToken(null, { eventId: "e1" }));
  });
});

describe("pointage : cas autorisé", () => {
  test("l'organisateur pointe un étudiant inscrit pendant la fenêtre ; le nom est renvoyé", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    goToEventTime();
    const r = await scan(tok);
    assert.equal(r.attendeeName, "Alice Martin");
    const rg = db.get("events/e1/registrations/alice");
    assert.equal(rg.checkedInBy, "orga");
    assert.ok(rg.attendedAt);
    assert.ok(db.get("users/alice/eventRegistrations/e1").attendedAt);
    assert.equal(db.get(`qrTokens/${sha256(tok)}`).status, "USED");
    assert.equal(db.get("events/e1/checkins/alice").scannedBy, "orga");
  });

  test("le pointage est possible 1 h avant le début et peu après la fin", async () => {
    await reg("alice");
    await reg("bob");
    const a = await getToken("alice");
    const b = await getToken("bob");
    clock = T0 + 23 * H;
    await scan(a);
    clock = T0 + 31 * H;
    await scan(b);
  });
});

describe("pointage : rôle relu en direct", () => {
  test("organisateur rétrogradé (jeton encore ADMIN) → refus ; Auth injoignable → refus", async () => {
    await reg("alice");
    const tok = await getToken("alice");
    goToEventTime();
    const mk = (isAdminNow) => makeHandlers({ db, FieldValue: undefined, Timestamp, now: () => clock, randomBytes: require("node:crypto").randomBytes, isAdminNow });
    await code("permission-denied", mk(async () => false).checkInAttendee(admin(), { eventId: "e1", token: tok }));
    await code("permission-denied", mk(async () => { throw new Error("auth down"); }).checkInAttendee(admin(), { eventId: "e1", token: tok }));
    const ok = await mk(async () => true).checkInAttendee(admin(), { eventId: "e1", token: tok });
    assert.ok(ok.scannedAtMillis);
  });
});

describe("pointage : cas refusés", () => {
  let tok;
  beforeEach(async () => {
    await reg("alice");
    tok = await getToken("alice");
    goToEventTime();
  });

  test("non connecté", async () => {
    await code("unauthenticated", h.checkInAttendee(null, { eventId: "e1", token: tok }));
  });

  test("un étudiant (sans claim ADMIN) ne peut pas pointer", async () => {
    await code("permission-denied", scan(tok, student("bob")));
    await code("permission-denied", scan(tok, fakeAdmin("orga")));
    assert.equal(db.get("events/e1/registrations/alice").attendedAt, null);
  });

  test("un admin qui n'est PAS l'organisateur de l'événement ne peut pas pointer", async () => {
    await code("permission-denied", scan(tok, admin("autre-admin")));
    assert.equal(db.get(`qrTokens/${sha256(tok)}`).status, "ACTIVE");
  });

  test("un étudiant ne peut pas se pointer lui-même", async () => {
    await code("permission-denied", scan(tok, student("alice")));
  });

  test("jeton mal formé, vide, ou contenu d'un ancien format de QR", async () => {
    await code("invalid-argument", scan("event:e1:alice"));
    await code("invalid-argument", scan(""));
    await code("invalid-argument", scan(undefined));
    await code("invalid-argument", scan("a".repeat(31)));
    await code("invalid-argument", scan("a".repeat(33)));
    await code("invalid-argument", scan("../".repeat(11)));
  });

  test("jeton inconnu (deviné) : aucun effet", async () => {
    const guessed = crypto.randomBytes(24).toString("base64url");
    await code("not-found", scan(guessed));
    assert.equal(db.get("events/e1/registrations/alice").attendedAt, null);
  });

  test("événement inexistant ou identifiant invalide", async () => {
    await code("not-found", scan(tok, admin(), "zzz"));
    await code("invalid-argument", scan(tok, admin(), "a/b"));
  });

  test("QR d'un autre événement", async () => {
    makeEvent("e2");
    await code("failed-precondition", scan(tok, admin(), "e2"));
    assert.equal(db.get(`qrTokens/${sha256(tok)}`).status, "ACTIVE");
  });

  test("rejeu : le même QR ne marche qu'une fois", async () => {
    await scan(tok);
    await code("already-exists", scan(tok));
  });

  test("scans simultanés du même QR : un seul pointage", async () => {
    const results = await Promise.allSettled([scan(tok), scan(tok), scan(tok)]);
    assert.equal(results.filter((r) => r.status === "fulfilled").length, 1);
    for (const r of results.filter((x) => x.status === "rejected")) assert.equal(r.reason.code, "already-exists");
    assert.equal(db.list("events/e1/checkins/").length, 1);
  });

  test("double pointage : un nouveau QR n'est plus délivré, et un ancien jeton ne rouvre rien", async () => {
    await scan(tok);
    await code("failed-precondition", h.issueEventQrToken(student("alice"), { eventId: "e1" }));
    await code("already-exists", scan(tok));
  });

  test("ancien QR (remplacé par un nouveau) refusé ; le nouveau fonctionne", async () => {
    const fresh = await getToken("alice");
    await code("failed-precondition", scan(tok));
    await scan(fresh);
  });

  test("inscription annulée puis refaite : l'ancien QR est mort", async () => {
    clock = T0;     // avant le début pour pouvoir annuler
    await h.cancelEventRegistration(student("alice"), { eventId: "e1" });
    await reg("alice");
    goToEventTime();
    await code("failed-precondition", scan(tok));
  });

  test("jeton forgé qui pointerait vers l'inscription d'un autre (réutilisation de l'uid) : refusé", async () => {
    // Un attaquant ne peut pas créer de doc qrTokens (règles) ; on simule quand même une incohérence interne.
    clock = T0;                       // bob doit s'inscrire avant le début
    await reg("bob");
    const bobTok = await getToken("bob");
    goToEventTime();
    const alice = db.get("events/e1/registrations/alice");
    db.seed("events/e1/registrations/alice", { ...alice, qrTokenHash: sha256(bobTok) });   // incohérence
    await code("failed-precondition", scan(tok));
  });

  test("hors fenêtre : trop tôt ou trop tard", async () => {
    clock = T0;                         // 24 h avant : fermé
    await code("failed-precondition", scan(tok));
    clock = T0 + 30 * H + 2 * H + 1;    // après fin + 2 h : fermé (et jeton expiré)
    await code("failed-precondition", scan(tok));
    assert.equal(db.get("events/e1/registrations/alice").attendedAt, null);
  });

  test("jeton expiré", async () => {
    const doc = db.get(`qrTokens/${sha256(tok)}`);
    db.seed(`qrTokens/${sha256(tok)}`, { ...doc, expiresAt: Timestamp.fromMillis(clock - 1) });
    await code("failed-precondition", scan(tok));
  });

  test("étudiant désinscrit (inscription CANCELLED en base) : refusé", async () => {
    const r = db.get("events/e1/registrations/alice");
    db.seed("events/e1/registrations/alice", { ...r, status: "CANCELLED" });
    await code("failed-precondition", scan(tok));
  });
});

describe("événements anciens (sans endsAt)", () => {
  test("durée supposée de 3 h : pointage possible pendant l'événement", async () => {
    db.seed("events/old", { title: "Ancien", organizerId: "orga", date: Timestamp.fromMillis(T0 + H) });
    await reg("alice", "old");
    const tok = await getToken("alice", "old");
    clock = T0 + 2 * H;
    await scan(tok, admin(), "old");
  });

  test("événement sans organizerId : personne ne peut pointer", async () => {
    db.seed("events/old", { title: "Ancien", date: Timestamp.fromMillis(T0 + H) });
    await reg("alice", "old");
    const tok = await getToken("alice", "old");
    clock = T0 + 2 * H;
    await code("permission-denied", scan(tok, admin("orga"), "old"));
  });
});
