// Tests de l'espace administrateur : accès autorisés ET refusés, statistiques réelles, journal d'audit, élévation de privilèges.
const { test, describe, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { makeAdminHandlers, safeDetails, STATS_CAP, DELETABLE } = require("../admin");
const { FakeFirestore, Timestamp } = require("./fakeFirestore");

const T = Date.UTC(2026, 10, 10, 8, 0, 0);
const DAY = 864e5;
let db, claims, revoked, h;

const admin = (uid = "root") => ({ uid, token: { role: "ADMIN" } });
const student = (uid = "alice") => ({ uid, token: { role: "ETUDIANT" } });

async function code(status, promise) {
  await assert.rejects(promise, (e) => { assert.equal(e.code, status, `attendu ${status}, reçu ${e.code} (${e.message})`); return true; });
}

function build(fakeDb = db) {
  const authSdk = {
    getUser: async (uid) => { if (!(uid in claims)) throw new Error("not found"); return { uid, customClaims: claims[uid] }; },
    setCustomUserClaims: async (uid, c) => { claims[uid] = c; },
    revokeRefreshTokens: async (uid) => { revoked.push(uid); },
  };
  const pageQuery = async ({ collection, orderBy, prefix, after, limit }) => {
    let docs = fakeDb.list(`${collection}/`).filter((k) => !k.slice(collection.length + 1).includes("/"))
      .map((k) => ({ id: k.split("/").pop(), data: () => fakeDb.get(k) }))
      .sort((a, b) => String(a.data()[orderBy]).localeCompare(String(b.data()[orderBy])));
    if (prefix) docs = docs.filter((d) => String(d.data()[orderBy]).startsWith(prefix));
    if (after) docs = docs.filter((d) => String(d.data()[orderBy]) > after);
    return docs.slice(0, limit);
  };
  return makeAdminHandlers({ db: fakeDb, authSdk, Timestamp, now: () => T, pageQuery });
}
const audits = () => db.list("adminAuditLogs/").map((k) => db.get(k));

beforeEach(() => {
  db = new FakeFirestore(); claims = { root: { role: "ADMIN" }, alice: {}, bob: {}, orga: { role: "ADMIN" } }; revoked = [];
  h = build();
  db.seed("users/root", { name: "Root", email: "root@u.ma", role: "ADMIN", fcmToken: "SECRET-TOKEN" });
  db.seed("users/alice", { name: "Alice Martin", email: "alice@u.ma", role: "ETUDIANT", filiere: "3IIR", fcmToken: "SECRET-TOKEN-2" });
  db.seed("users/bob", { name: "Bob", email: "bob@u.ma" });
});

describe("accès : tout est refusé sans le claim ADMIN", () => {
  const calls = [
    ["dashboard", () => []], ["setUserRole", () => [{ uid: "bob", role: "ADMIN" }]], ["deleteContent", () => [{ collection: "faq", id: "f1" }]],
    ["saveContent", () => [{ kind: "category", data: { name: "X" } }]], ["listUsers", () => [{}]], ["rideOverview", () => [{ rideId: "r1" }]],
    ["eventAttendance", () => [{ eventId: "e1" }]],
  ];
  for (const [name, args] of calls) {
    test(`${name} : non connecté → unauthenticated`, async () => { await code("unauthenticated", h[name](null, ...args())); });
    test(`${name} : étudiant → permission-denied`, async () => { await code("permission-denied", h[name](student(), ...args())); });
    test(`${name} : rôle absent, minuscule ou invalide → permission-denied`, async () => {
      for (const token of [{}, { role: "admin" }, { role: "Admin " }, { role: true }, { admin: true }, { roles: ["ADMIN"] }]) {
        await code("permission-denied", h[name]({ uid: "x", token }, ...args()));
      }
    });
  }
  test("le champ users.role du profil ne donne AUCUN droit : seul le claim du jeton compte", async () => {
    db.seed("users/mallory", { role: "ADMIN" });
    await code("permission-denied", h.dashboard({ uid: "mallory", token: {} }));
    await code("permission-denied", h.setUserRole({ uid: "mallory", token: {} }, { uid: "mallory", role: "ADMIN" }));
  });
  test("un refus ne modifie rien et n'écrit aucune trace", async () => {
    db.seed("faq/f1", { question: "Q", answer: "R" });
    await code("permission-denied", h.deleteContent(student(), { collection: "faq", id: "f1" }));
    await code("permission-denied", h.saveContent(student(), { kind: "faq", data: { question: "Q2", answer: "R2" } }));
    await code("permission-denied", h.setUserRole(student("bob"), { uid: "bob", role: "ADMIN" }));
    assert.ok(db.get("faq/f1")); assert.equal(db.list("faq/").length, 1);
    assert.deepEqual(claims.bob, {}); assert.equal(audits().length, 0);
  });
});

describe("élévation de privilèges", () => {
  test("un étudiant ne peut pas se promouvoir ni promouvoir un autre", async () => {
    await code("permission-denied", h.setUserRole(student("bob"), { uid: "bob", role: "ADMIN" }));
    await code("permission-denied", h.setUserRole(student("bob"), { uid: "alice", role: "ADMIN" }));
    assert.deepEqual(claims.bob, {}); assert.deepEqual(claims.alice, {});
  });
  test("un admin promeut un étudiant : claim posé, profil fusionné (autres champs conservés), trace sans e-mail", async () => {
    const r = await h.setUserRole(admin(), { uid: "alice", role: "ADMIN" });
    assert.deepEqual(r, { uid: "alice", role: "ADMIN", changed: true });
    assert.deepEqual(claims.alice, { role: "ADMIN" });
    assert.equal(db.get("users/alice").role, "ADMIN"); assert.equal(db.get("users/alice").filiere, "3IIR");
    const [a] = audits();
    assert.equal(a.action, "ROLE_CHANGED"); assert.equal(a.actorUid, "root"); assert.equal(a.targetId, "alice");
    assert.deepEqual(a.details, { from: "ETUDIANT", to: "ADMIN" });
    assert.ok(!JSON.stringify(a).includes("@u.ma"));
  });
  test("rétrogradation : claim retiré et sessions révoquées pour perdre les droits tout de suite", async () => {
    await h.setUserRole(admin(), { uid: "orga", role: "ETUDIANT" });
    assert.deepEqual(claims.orga, { role: "ETUDIANT" }); assert.deepEqual(revoked, ["orga"]);
  });
  test("pas d'auto-rétrogradation, rôle ou uid invalides, utilisateur inconnu", async () => {
    await code("failed-precondition", h.setUserRole(admin(), { uid: "root", role: "ETUDIANT" }));
    for (const bad of [{ uid: "alice", role: "SUPERADMIN" }, { uid: "alice", role: "admin" }, { uid: "", role: "ADMIN" }, { uid: "../x", role: "ADMIN" }, { role: "ADMIN" }, null, { uid: 5, role: "ADMIN" }]) {
      await code("invalid-argument", h.setUserRole(admin(), bad));
    }
    await code("not-found", h.setUserRole(admin(), { uid: "inconnu", role: "ADMIN" }));
    assert.deepEqual(claims.root, { role: "ADMIN" }); assert.equal(audits().length, 0);
  });
  test("même rôle : aucun changement ni trace", async () => {
    const r = await h.setUserRole(admin(), { uid: "orga", role: "ADMIN" });
    assert.equal(r.changed, false); assert.equal(audits().length, 0); assert.deepEqual(revoked, []);
  });
});

describe("tableau de bord : données réelles uniquement", () => {
  test("base vide : des zéros, jamais de valeurs inventées", async () => {
    const r = await build(new FakeFirestore()).dashboard(admin());
    assert.equal(r.generatedAt, T);
    assert.deepEqual(r.stats.users, { total: 0, admins: 0 });
    assert.deepEqual(r.stats.events, { total: 0, upcoming: 0, registrations: 0 });
    assert.deepEqual(r.stats.rides, { total: 0, open: 0, full: 0, completed: 0, cancelled: 0, pendingRequests: 0 });
    assert.deepEqual(r.unavailable, []); assert.deepEqual(r.partial, []);
  });
  test("compte exactement ce qui est stocké", async () => {
    db.seed("announcements/a1", { title: "A", priority: "URGENTE" });
    db.seed("announcements/a2", { title: "B", priority: "NORMALE", expiresAt: Timestamp.fromMillis(T - DAY) });
    db.seed("announcements/a3", { title: "C", expiresAt: Timestamp.fromMillis(T + DAY) });
    db.seed("events/e1", { title: "E1", date: Timestamp.fromMillis(T + DAY), registeredCount: 4 });
    db.seed("events/e2", { title: "E2", date: Timestamp.fromMillis(T - DAY), registeredCount: 6 });
    db.seed("events/e3", { title: "E3", date: Timestamp.fromMillis(T + 2 * DAY) });
    db.seed("schedule/c1", { course: "Maths" }); db.seed("exams/x1", { course: "Maths" }); db.seed("exams/x2", { course: "Info" });
    db.seed("rides/r1", { status: "OPEN", pendingCount: 2 }); db.seed("rides/r2", { status: "FULL", pendingCount: 0 }); db.seed("rides/r3", { status: "CANCELLED" });
    db.seed("faq/f1", { question: "Q" }); db.seed("adminServices/s1", { name: "S" });
    db.seed("adminAuditLogs/l1", { at: Timestamp.fromMillis(T - DAY) }); db.seed("adminAuditLogs/l2", { at: Timestamp.fromMillis(T - 30 * DAY) });
    const { stats } = await h.dashboard(admin());
    assert.deepEqual(stats.users, { total: 3, admins: 1 });
    assert.deepEqual(stats.announcements, { total: 3, urgent: 1, expired: 1 });
    assert.deepEqual(stats.events, { total: 3, upcoming: 2, registrations: 10 });
    assert.deepEqual(stats.schedule, { courses: 1, exams: 2 });
    assert.deepEqual(stats.rides, { total: 3, open: 1, full: 1, completed: 0, cancelled: 1, pendingRequests: 2 });
    assert.deepEqual(stats.content, { faq: 1, services: 1, categories: 0 });
    assert.deepEqual(stats.audit, { total: 2, last7Days: 1 });
  });
  test("une lecture impossible vaut null et est signalée, les autres statistiques restent valides", async () => {
    const broken = new FakeFirestore();
    broken.seed("events/e1", { date: Timestamp.fromMillis(T + DAY), registeredCount: 2 });
    const original = broken.collection.bind(broken);
    broken.collection = (p) => { if (p === "rides") throw new Error("lecture refusée"); return original(p); };
    const r = await build(broken).dashboard(admin());
    assert.equal(r.stats.rides, null); assert.deepEqual(r.unavailable, ["rides"]);
    assert.equal(r.stats.events.total, 1);
  });
  test("lecture plafonnée : signalée « partielle », pas présentée comme exacte", async () => {
    const big = new FakeFirestore();
    for (let i = 0; i < STATS_CAP; i++) big.seed(`faq/f${i}`, { question: "Q" });
    const r = await build(big).dashboard(admin());
    assert.equal(r.stats.content.faq, STATS_CAP); assert.ok(r.partial.includes("content"));
  });
});

describe("suppressions", () => {
  test("suppression + trace dans la même transaction, sans contenu du document", async () => {
    db.seed("announcements/a1", { title: "Fermeture exceptionnelle", body: "texte long confidentiel" });
    const r = await h.deleteContent(admin(), { collection: "announcements", id: "a1" });
    assert.deepEqual(r, { deleted: true }); assert.equal(db.get("announcements/a1"), undefined);
    const [a] = audits();
    assert.deepEqual([a.action, a.targetType, a.targetId, a.actorUid], ["CONTENT_DELETED", "announcements", "a1", "root"]);
    assert.deepEqual(a.details, { label: "Fermeture exceptionnelle" }); assert.ok(!JSON.stringify(a).includes("confidentiel"));
  });
  test("chaque ressource de la liste blanche est supprimable", async () => {
    for (const col of Object.keys(DELETABLE)) { db.seed(`${col}/z1`, { title: "t", course: "c", question: "q", name: "n" }); await h.deleteContent(admin(), { collection: col, id: "z1" }); assert.equal(db.get(`${col}/z1`), undefined, col); }
  });
  test("événement avec inscrits refusé ; sans inscrit accepté", async () => {
    db.seed("events/e1", { title: "E", registeredCount: 3 }); db.seed("events/e2", { title: "E2", registeredCount: 0 });
    await code("failed-precondition", h.deleteContent(admin(), { collection: "events", id: "e1" }));
    assert.ok(db.get("events/e1")); assert.equal(audits().length, 0);
    await h.deleteContent(admin(), { collection: "events", id: "e2" }); assert.equal(db.get("events/e2"), undefined);
  });
  test("catégorie encore utilisée refusée", async () => {
    db.seed("faqCategories/c1", { name: "Inscription" }); db.seed("faq/f1", { question: "Q", categoryId: "c1" });
    await code("failed-precondition", h.deleteContent(admin(), { collection: "faqCategories", id: "c1" }));
    db.seed("faq/f1", { question: "Q" });
    await h.deleteContent(admin(), { collection: "faqCategories", id: "c1" });
  });
  test("collections hors liste blanche, identifiants invalides, éléments absents", async () => {
    for (const c of ["users", "rides", "adminAuditLogs", "conversations", "qrTokens", "", undefined, "__proto__"]) {
      db.seed("users/u9", { name: "x" });
      await code("invalid-argument", h.deleteContent(admin(), { collection: c, id: "u9" }));
    }
    assert.ok(db.get("users/u9"));
    await code("invalid-argument", h.deleteContent(admin(), { collection: "faq", id: "../x" }));
    await code("invalid-argument", h.deleteContent(admin(), null));
    await code("not-found", h.deleteContent(admin(), { collection: "faq", id: "nope" }));
  });
  test("le journal d'audit ne peut être ni supprimé ni modifié par les fonctions admin", async () => {
    db.seed("adminAuditLogs/l1", { action: "X" });
    await code("invalid-argument", h.deleteContent(admin(), { collection: "adminAuditLogs", id: "l1" }));
    await code("invalid-argument", h.saveContent(admin(), { kind: "adminAuditLogs", id: "l1", data: {} }));
    assert.ok(db.get("adminAuditLogs/l1"));
  });
});

describe("catégories et contenus administratifs", () => {
  test("création et modification : champs validés, horodatage et auteur posés par le serveur", async () => {
    const c = await h.saveContent(admin(), { kind: "category", data: { name: "  Inscription ", order: 2 } });
    assert.equal(c.created, true); assert.deepEqual([db.get(`faqCategories/${c.id}`).name, db.get(`faqCategories/${c.id}`).order], ["Inscription", 2]);
    assert.equal(db.get(`faqCategories/${c.id}`).createdBy, "root");
    const f = await h.saveContent(admin(), { kind: "faq", data: { question: "Comment m'inscrire ?", answer: "Au bureau 12.", lang: "fr", topic: "inscription", categoryId: c.id } });
    const u = await h.saveContent(admin(), { kind: "faq", id: f.id, data: { question: "Comment m'inscrire ?", answer: "En ligne." } });
    assert.equal(u.created, false); assert.equal(db.get(`faq/${f.id}`).answer, "En ligne."); assert.equal(db.get(`faq/${f.id}`).createdBy, "root"); assert.equal(db.get(`faq/${f.id}`).updatedBy, "root");
    assert.deepEqual(audits().map((a) => a.action).sort(), ["CONTENT_CREATED", "CONTENT_CREATED", "CONTENT_UPDATED"]);
  });
  test("champs inconnus ignorés : aucun moyen d'écrire role, createdBy ou un autre champ protégé", async () => {
    const r = await h.saveContent(admin(), { kind: "faq", data: { question: "Q", answer: "R", role: "ADMIN", createdBy: "pirate", isAdmin: true } });
    const d = db.get(`faq/${r.id}`);
    assert.equal(d.role, undefined); assert.equal(d.isAdmin, undefined); assert.equal(d.createdBy, "root");
  });
  test("le journal ne reçoit ni e-mail ni téléphone d'un service", async () => {
    await h.saveContent(admin(), { kind: "adminService", data: { name: "Scolarité", email: "scolarite@u.ma", phone: "+212 5 24 00 00 00", hours: "9h-16h", topics: ["inscription", "inscription", "examens"] } });
    const [a] = audits(); assert.deepEqual(a.details, { label: "Scolarité" });
    assert.ok(!JSON.stringify(a).includes("scolarite@u.ma") && !JSON.stringify(a).includes("212"));
    const saved = db.get(db.list("adminServices/")[0]); assert.deepEqual(saved.topics, ["inscription", "examens"]);
  });
  test("validations refusées", async () => {
    const bad = [
      { kind: "faq", data: { question: "", answer: "R" } }, { kind: "faq", data: { question: "Q" } }, { kind: "faq", data: { question: "Q", answer: "R", lang: "en" } },
      { kind: "faq", data: { question: "Q", answer: "R", topic: "cuisine" } }, { kind: "faq", data: { question: "x".repeat(301), answer: "R" } },
      { kind: "faq", data: { question: 5, answer: "R" } }, { kind: "faq", data: { question: "Q", answer: "R", categoryId: "../x" } },
      { kind: "adminService", data: { name: "S", email: "pas-un-email" } }, { kind: "adminService", data: { name: "S", phone: "<script>" } },
      { kind: "adminService", data: { name: "S", topics: ["inconnu"] } }, { kind: "adminService", data: { name: "S", topics: "inscription" } }, { kind: "adminService", data: { name: " " } },
      { kind: "category", data: { name: "x".repeat(41) } }, { kind: "category", data: { name: "A", order: -1 } }, { kind: "category", data: { name: "A", order: 1.5 } },
      { kind: "users", data: { role: "ADMIN" } }, { kind: undefined }, null, { kind: "faq", id: "../../users/root", data: { question: "Q", answer: "R" } },
    ];
    for (const b of bad) await code("invalid-argument", h.saveContent(admin(), b));
    assert.equal(audits().length, 0);
  });
  test("catégorie de question inexistante, élément à modifier introuvable", async () => {
    await code("invalid-argument", h.saveContent(admin(), { kind: "faq", data: { question: "Q", answer: "R", categoryId: "fantome" } }));
    await code("not-found", h.saveContent(admin(), { kind: "faq", id: "fantome", data: { question: "Q", answer: "R" } }));
  });
});

describe("utilisateurs, covoiturage, présences", () => {
  test("liste paginée : champs minimaux, jamais de jeton FCM, curseur, recherche par préfixe, taille bornée", async () => {
    const r = await h.listUsers(admin(), { pageSize: 2 });
    assert.deepEqual(r.users.map((u) => u.email), ["alice@u.ma", "bob@u.ma"]); assert.equal(r.next, "bob@u.ma");
    assert.deepEqual(Object.keys(r.users[0]).sort(), ["email", "filiere", "name", "role", "uid"]);
    assert.ok(!JSON.stringify(r).includes("SECRET"));
    const p2 = await h.listUsers(admin(), { pageSize: 2, after: r.next }); assert.deepEqual(p2.users.map((u) => u.uid), ["root"]); assert.equal(p2.next, null);
    assert.deepEqual((await h.listUsers(admin(), { search: " BOB" })).users.map((u) => u.uid), ["bob"]);
    assert.equal((await h.listUsers(admin(), { pageSize: 99999 })).users.length, 3);
    assert.equal((await h.listUsers(admin(), { pageSize: -4 })).users.length, 3);
    assert.equal((await h.listUsers(admin(), { search: "zzz" })).users.length, 0);
  });
  test("rôle affiché : seulement ADMIN ou ETUDIANT (valeur inconnue → ETUDIANT)", async () => {
    db.seed("users/weird", { email: "w@u.ma", role: "SUPERADMIN" });
    assert.equal((await h.listUsers(admin(), { search: "w@" })).users[0].role, "ETUDIANT");
  });
  test("demandes de covoiturage : noms et statuts seulement, ni uid passager, ni contact, ni rendez-vous ; consultation journalisée", async () => {
    db.seed("rides/r1", { fromCity: "Marrakech", toCity: "Rabat", status: "OPEN", seats: 3, seatsLeft: 2, driverName: "Sara B.", driverId: "drv", meetingPoint: "SECRET-LIEU" });
    db.seed("rides/r1/requests/p1", { passengerId: "p1", passengerName: "Karim L.", status: "PENDING", seats: 1, message: "mon tél 0600000000", createdAt: Timestamp.fromMillis(T) });
    const r = await h.rideOverview(admin(), { rideId: "r1" });
    assert.equal(r.requests.length, 1); assert.deepEqual(Object.keys(r.requests[0]).sort(), ["createdAt", "passengerName", "seats", "status"]);
    const json = JSON.stringify(r); for (const s of ["p1", "SECRET-LIEU", "0600000000", "drv"]) assert.ok(!json.includes(s), s);
    assert.equal(audits()[0].action, "RIDE_REQUESTS_VIEWED");
    await code("not-found", h.rideOverview(admin(), { rideId: "nope" }));
    await code("invalid-argument", h.rideOverview(admin(), { rideId: "../x" }));
  });
  test("présences d'un événement : comptes réels, taux null s'il n'y a aucun inscrit", async () => {
    db.seed("events/e1", { title: "E" }); db.seed("events/e2", { title: "E2" });
    db.seed("events/e1/registrations/a", { status: "REGISTERED", attendedAt: Timestamp.fromMillis(T) });
    db.seed("events/e1/registrations/b", { status: "REGISTERED", attendedAt: null });
    db.seed("events/e1/registrations/c", { status: "CANCELLED", attendedAt: null });
    db.seed("events/e1/registrations/d", { status: "REGISTERED", attendedAt: null });
    assert.deepEqual(await h.eventAttendance(admin(), { eventId: "e1" }), { registered: 3, attended: 1, cancelled: 1, notYetPresent: 2, rate: 1 / 3, partial: false });
    assert.equal((await h.eventAttendance(admin(), { eventId: "e2" })).rate, null);
    await code("not-found", h.eventAttendance(admin(), { eventId: "nope" }));
  });
});

describe("journal : aucune donnée sensible", () => {
  test("safeDetails retire jetons, mots de passe, e-mails, téléphones, objets", () => {
    assert.deepEqual(safeDetails({ label: "x".repeat(500), n: 3, ok: true, fcmToken: "t", password: "p", apiKey: "k", email: "a@b", phone: "1", contactInfo: "c", nested: { a: 1 }, list: [1] }),
      { label: "x".repeat(120), n: 3, ok: true });
    assert.deepEqual(safeDetails(null), {});
  });
});

describe("clés de prototype", () => {
  test("« __proto__ », « constructor », « toString » ne sont ni une ressource ni un type de contenu", async () => {
    for (const k of ["__proto__", "constructor", "toString", "hasOwnProperty"]) {
      await code("invalid-argument", h.deleteContent(admin(), { collection: k, id: "x" }));
      await code("invalid-argument", h.saveContent(admin(), { kind: k, data: {} }));
    }
  });
});

describe("sécurité : rôle relu dans Firebase Auth (jeton valide jusqu'à 1 h)", () => {
  const ops = {
    dashboard: () => h.dashboard(admin()),
    listUsers: () => h.listUsers(admin(), {}),
    setUserRole: () => h.setUserRole(admin(), { uid: "bob", role: "ADMIN" }),
    deleteContent: () => h.deleteContent(admin(), { collection: "faq", id: "x" }),
    saveContent: () => h.saveContent(admin(), { kind: "faq", data: { question: "q", answer: "r" } }),
    rideOverview: () => h.rideOverview(admin(), { rideId: "r1" }),
    eventAttendance: () => h.eventAttendance(admin(), { eventId: "e1" }),
  };
  for (const [name, call] of Object.entries(ops)) {
    test(`${name} : admin rétrogradé (jeton encore ADMIN) → refusé, rien d'écrit`, async () => {
      claims.root = {};
      await code("permission-denied", call());
      assert.equal(audits().length, 0);
    });
    test(`${name} : Firebase Auth injoignable → refus (fermé par défaut)`, async () => {
      delete claims.root;                        // le faux getUser lève une erreur
      await code("unavailable", call());
    });
  }
  test("compte désactivé → refusé", async () => {
    const authSdk = { getUser: async (uid) => ({ uid, disabled: true, customClaims: { role: "ADMIN" } }) };
    const hh = makeAdminHandlers({ db, authSdk, Timestamp, now: () => T, pageQuery: async () => [] });
    await code("permission-denied", hh.dashboard(admin()));
  });
});
