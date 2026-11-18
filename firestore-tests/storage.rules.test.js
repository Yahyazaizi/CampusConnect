// Tests des règles Storage (émulateur Firestore + Storage). Lancer : cd firestore-tests && npm install && npm test
const { test, describe, before, after } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { ref, uploadBytes, getBytes, deleteObject } = require("firebase/storage");

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-campusconnect",
    storage: { rules: fs.readFileSync(path.join(__dirname, "..", "storage.rules"), "utf8") },
  });
});
after(async () => env.cleanup());

const as = (uid) => env.authenticatedContext(uid).storage();
const anon = () => env.unauthenticatedContext().storage();
const bytes = (n = 10) => new Uint8Array(n);
const put = (st, p, type = "image/jpeg", n = 10) => uploadBytes(ref(st, p), bytes(n), { contentType: type });

describe("Storage : photos de profil", () => {
  test("le propriétaire peut envoyer avatar.jpg (JPEG, PNG, WebP < 2 Mo)", async () => {
    for (const t of ["image/jpeg", "image/png", "image/webp"]) await assertSucceeds(put(as("alice"), "profile_photos/alice/avatar.jpg", t));
  });
  test("refus : dossier d'un autre, anonyme", async () => {
    await assertFails(put(as("mallory"), "profile_photos/alice/avatar.jpg"));
    await assertFails(put(anon(), "profile_photos/alice/avatar.jpg"));
  });
  test("SÉCURITÉ : SVG, HTML, PDF et type absent refusés", async () => {
    for (const t of ["image/svg+xml", "text/html", "application/pdf", "image/gif"]) await assertFails(put(as("alice"), "profile_photos/alice/avatar.jpg", t));
  });
  test("SÉCURITÉ : autre nom de fichier ou sous-dossier refusés", async () => {
    await assertFails(put(as("alice"), "profile_photos/alice/pwn.html"));
    await assertFails(put(as("alice"), "profile_photos/alice/x/avatar.jpg"));
  });
  test("taille : 2 Mo ou plus refusés", async () => {
    await assertFails(put(as("alice"), "profile_photos/alice/avatar.jpg", "image/jpeg", 2 * 1024 * 1024));
    await assertSucceeds(put(as("alice"), "profile_photos/alice/avatar.jpg", "image/jpeg", 2 * 1024 * 1024 - 1));
  });
  test("lecture : connectés seulement ; suppression : propriétaire seulement", async () => {
    await env.withSecurityRulesDisabled(async (ctx) => put(ctx.storage(), "profile_photos/alice/avatar.jpg"));
    await assertSucceeds(getBytes(ref(as("bob"), "profile_photos/alice/avatar.jpg")));
    await assertFails(getBytes(ref(anon(), "profile_photos/alice/avatar.jpg")));
    await assertFails(deleteObject(ref(as("bob"), "profile_photos/alice/avatar.jpg")));
    await assertSucceeds(deleteObject(ref(as("alice"), "profile_photos/alice/avatar.jpg")));
  });
  test("SÉCURITÉ : tout le reste du bucket est refusé", async () => {
    await assertFails(put(as("alice"), "public/leak.jpg"));
    await assertFails(getBytes(ref(as("alice"), "autre/fichier.jpg")));
  });
});
