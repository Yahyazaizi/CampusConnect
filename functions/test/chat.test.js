// Tests de la messagerie privée : ouverture, résumé / non-lus, expéditeur, idempotence, annuaire. Cas autorisés ET refusés.
const { test, describe, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const { makeChatHandlers, conversationId, directoryEntry, normalizeName } = require("../chat");
const { FakeFirestore, Timestamp } = require("./fakeFirestore");

const T0 = Date.UTC(2026, 10, 1, 10, 0, 0);
let db, h;
const user = (uid) => ({ uid, token: {} });
const me = (name) => ({ name, photoUrl: "" });

async function code(status, promise) {
  await assert.rejects(promise, (e) => {
    assert.equal(e.code, status, `attendu ${status}, reçu ${e.code} (${e.message})`);
    return true;
  });
}
const open = (uid, other) => h.openConversation(user(uid), { otherUid: other }, me(`Moi ${uid}`));
const addMsg = (cid, id, m) => db.seed(`conversations/${cid}/messages/${id}`, { createdAt: Timestamp.fromMillis(T0), ...m });

beforeEach(() => {
  db = new FakeFirestore();
  h = makeChatHandlers({ db, Timestamp, now: () => T0 });
  db.seed("directory/alice", { name: "Alice Martin", photoUrl: "pa" });
  db.seed("directory/bob", { name: "Bob Durand", photoUrl: "" });
});

describe("identifiant et ouverture", () => {
  test("identifiant trié, symétrique ; uids invalides ou identiques refusés", () => {
    assert.equal(conversationId("bob", "alice"), "alice_bob");
    assert.equal(conversationId("alice", "bob"), "alice_bob");
    for (const [a, b] of [["a", "a"], ["a_b", "c"], ["a/b", "c"], ["a", ""], ["a", undefined]]) {
      assert.throws(() => conversationId(a, b), (e) => e.code === "invalid-argument");
    }
  });

  test("autorisé : création avec participants contrôlés, non-lus à 0, puis réouverture sans doublon", async () => {
    assert.deepEqual(await open("bob", "alice"), { conversationId: "alice_bob", created: true });
    const c = db.get("conversations/alice_bob");
    assert.deepEqual(c.participants, ["alice", "bob"]);
    assert.deepEqual(c.unread, { alice: 0, bob: 0 });
    assert.equal(c.createdBy, "bob");
    assert.equal(c.lastMessageAt, null);
    assert.equal(c.members.alice.name, "Alice Martin");
    assert.equal(c.members.bob.name, "Moi bob");
    assert.deepEqual(await open("alice", "bob"), { conversationId: "alice_bob", created: false });
    assert.equal(db.get("conversations/alice_bob").createdBy, "bob");
  });

  test("refusé : non connecté, soi-même, inconnu, identifiant invalide", async () => {
    await code("unauthenticated", h.openConversation(null, { otherUid: "alice" }));
    await code("invalid-argument", open("bob", "bob"));
    await code("not-found", open("bob", "ghost"));
    await code("invalid-argument", open("bob", "x/../y"));
    await code("invalid-argument", h.openConversation(user("bob"), {}));
  });

  test("ouvertures simultanées : une seule conversation", async () => {
    const rs = await Promise.all([open("bob", "alice"), open("bob", "alice"), h.openConversation(user("alice"), { otherUid: "bob" }, me("A"))]);
    assert.equal(rs.filter((r) => r.created).length, 1);
    assert.equal(db.list("conversations/").length, 1);
  });

  test("conversation existante incohérente : refusée", async () => {
    db.seed("conversations/alice_bob", { participants: ["alice", "mallory"] });
    await code("failed-precondition", open("bob", "alice"));
  });
});

describe("messages : résumé, non-lus, expéditeur", () => {
  beforeEach(async () => { await open("bob", "alice"); });

  test("résumé, non-lu du destinataire, expéditeur à 0, aperçu tronqué", async () => {
    addMsg("alice_bob", "m1", { senderId: "bob", text: "  Salut\n  Alice " + "x".repeat(300) });
    const r = await h.applyMessage("alice_bob", "m1");
    assert.equal(r.status, "OK"); assert.equal(r.recipientId, "alice"); assert.equal(r.senderName, "Moi bob");
    assert.ok(r.preview.startsWith("Salut Alice") && r.preview.length === 120);
    const c = db.get("conversations/alice_bob");
    assert.deepEqual(c.unread, { alice: 1, bob: 0 });
    assert.equal(c.lastMessageSenderId, "bob");
    assert.equal(c.lastMessageAt.toMillis(), T0);
    addMsg("alice_bob", "m2", { senderId: "bob", text: "ok ?" });
    await h.applyMessage("alice_bob", "m2");
    assert.equal(db.get("conversations/alice_bob").unread.alice, 2);
    addMsg("alice_bob", "m3", { senderId: "alice", text: "oui" });
    await h.applyMessage("alice_bob", "m3");
    assert.deepEqual(db.get("conversations/alice_bob").unread, { alice: 0, bob: 1 });
  });

  test("rejeu de la fonction : message compté une seule fois", async () => {
    addMsg("alice_bob", "m1", { senderId: "bob", text: "a" });
    await h.applyMessage("alice_bob", "m1");
    assert.equal((await h.applyMessage("alice_bob", "m1")).status, "DUPLICATE");
    const rs = await Promise.all([1, 2, 3].map(() => h.applyMessage("alice_bob", "m1")));
    assert.ok(rs.every((r) => r.status === "DUPLICATE"));
    assert.equal(db.get("conversations/alice_bob").unread.alice, 1);
  });

  test("refusé : expéditeur non participant -> message supprimé, compteurs intacts", async () => {
    addMsg("alice_bob", "evil", { senderId: "mallory", text: "psst" });
    assert.equal((await h.applyMessage("alice_bob", "evil")).status, "REJECTED");
    assert.equal(db.get("conversations/alice_bob/messages/evil"), undefined);
    assert.deepEqual(db.get("conversations/alice_bob").unread, { alice: 0, bob: 0 });
    assert.equal(db.get("conversations/alice_bob").lastMessageAt, null);
  });

  test("refusé : texte vide / trop long / non texte, conversation absente ; message disparu : GONE", async () => {
    addMsg("alice_bob", "empty", { senderId: "bob", text: "   " });
    addMsg("alice_bob", "huge", { senderId: "bob", text: "x".repeat(2001) });
    addMsg("alice_bob", "num", { senderId: "bob", text: 5 });
    for (const id of ["empty", "huge", "num"]) assert.equal((await h.applyMessage("alice_bob", id)).status, "REJECTED");
    addMsg("ghost_zed", "m", { senderId: "ghost", text: "hi" });
    assert.equal((await h.applyMessage("ghost_zed", "m")).status, "REJECTED");
    assert.equal(db.get("conversations/ghost_zed/messages/m"), undefined);
    assert.equal((await h.applyMessage("alice_bob", "none")).status, "GONE");
  });
});

const GOOD = (uid) => `https://firebasestorage.googleapis.com/v0/b/campus.firebasestorage.app/o/profile_photos%2F${uid}%2Favatar.jpg?alt=media&token=abc-123`;
describe("annuaire : photoUrl (sécurité)", () => {
  test("seul l'avatar Storage du compte lui-même passe ; tout le reste est vidé", () => {
    const { safePhotoUrl } = require("../chat");
    assert.equal(safePhotoUrl(GOOD("zed"), "zed"), GOOD("zed"));
    for (const bad of [
      "https://evil.example/pixel.gif?u=1", "http://firebasestorage.googleapis.com/v0/b/b/o/profile_photos%2Fzed%2Favatar.jpg",
      GOOD("other"), GOOD("zed").replace("avatar.jpg", "x.svg"), GOOD("zed") + "#<script>", "javascript:alert(1)",
      "https://firebasestorage.googleapis.com.evil.io/v0/b/b/o/profile_photos%2Fzed%2Favatar.jpg", "x".repeat(1001), 5, null,
    ]) assert.equal(safePhotoUrl(bad, "zed"), "", String(bad).slice(0, 60));
    assert.equal(safePhotoUrl(GOOD("zed"), undefined), "");
    assert.equal(directoryEntry({ name: "Zed", photoUrl: "https://evil.example/p.gif" }, "zed").photoUrl, "");
  });
});

describe("annuaire", () => {
  test("nom, recherche normalisée, aucune donnée sensible", () => {
    const e = directoryEntry({ prenom: "Éloïse", nom: "Benali", email: "x@y.z", fcmToken: "SECRETFCM", filiere: "3IIR", anneeEtude: 3, photoUrl: GOOD("zed"), role: "ADMIN" }, "zed");
    assert.deepEqual(e, { name: "Éloïse Benali", nameLower: "eloise benali", filiere: "3IIR", anneeEtude: 3, photoUrl: GOOD("zed") });
    assert.ok(!JSON.stringify(e).includes("x@y.z") && !JSON.stringify(e).includes("SECRETFCM"));
    assert.equal(directoryEntry({ name: "Ancien Profil" }).name, "Ancien Profil");
    assert.equal(directoryEntry({}), null);
    assert.equal(directoryEntry(null), null);
    assert.equal(normalizeName("  ÉLOÏSE   Ben-Ali "), "eloise ben-ali");
  });
});
