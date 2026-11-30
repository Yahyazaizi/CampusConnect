// Tests des règles Firestore (émulateur). Lancer : cd firestore-tests && npm install && npm test
// Nécessite Java (émulateur Firestore). Le rôle ADMIN est simulé par un Custom Claim : { role: "ADMIN" }.
const { test, describe, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");
const { initializeTestEnvironment, assertFails, assertSucceeds } = require("@firebase/rules-unit-testing");
const { doc, getDoc, getDocs, setDoc, updateDoc, addDoc, deleteDoc, collection, query, where, Timestamp, serverTimestamp, deleteField } = require("firebase/firestore");

let env;
const GOOD_PHOTO = (uid) => `https://firebasestorage.googleapis.com/v0/b/demo.firebasestorage.app/o/profile_photos%2F${uid}%2Favatar.jpg?alt=media&token=t-1`;

const legacyProfile = { uid: "alice", name: "Alice Martin", email: "alice@mail.com", filiere: "3IIR", fcmToken: "t" };
const fullProfile = (uid, extra = {}) => ({
  uid, name: "Alice Martin", nom: "Martin", prenom: "Alice", email: `${uid}@mail.com`, filiere: "3IIR",
  anneeEtude: 3, groupe: "G1", photoUrl: "", role: "ETUDIANT", createdAt: Timestamp.now(), fcmToken: "", ...extra,
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId: "demo-campusconnect",
    firestore: { rules: fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8") },
  });
});
after(async () => env.cleanup());
beforeEach(async () => env.clearFirestore());

const seed = (fn) => env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
const student = (uid = "alice") => env.authenticatedContext(uid, { email: `${uid}@mail.com` }).firestore();
const admin = (uid = "root") => env.authenticatedContext(uid, { role: "ADMIN" }).firestore();
const anonymous = () => env.unauthenticatedContext().firestore();

describe("profils : rôle", () => {
  test("un étudiant peut créer son profil avec le rôle ETUDIANT", async () => {
    await assertSucceeds(setDoc(doc(student(), "users/alice"), fullProfile("alice")));
  });

  test("un étudiant ne peut pas créer son profil avec le rôle ADMIN", async () => {
    await assertFails(setDoc(doc(student(), "users/alice"), fullProfile("alice", { role: "ADMIN" })));
  });

  test("un étudiant ne peut pas se promouvoir ADMIN", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice")));
    await assertFails(updateDoc(doc(student(), "users/alice"), { role: "ADMIN" }));
  });

  test("un étudiant ne peut pas modifier son rôle même avec d'autres champs valides", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice")));
    await assertFails(updateDoc(doc(student(), "users/alice"), { nom: "Nouveau", role: "ADMIN" }));
  });

  test("un champ role: ADMIN dans le document ne donne aucun droit (seul le claim compte)", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice", { role: "ADMIN" })));
    await assertFails(addDoc(collection(student(), "announcements"), { title: "t", body: "b" }));
  });

  test("SÉCURITÉ : un admin ne peut plus modifier un profil (ni son rôle) depuis un client : seule la Cloud Function setUserRole le fait", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice")));
    await assertFails(updateDoc(doc(admin(), "users/alice"), { role: "ADMIN" }));
    await assertFails(updateDoc(doc(admin(), "users/alice"), { nom: "Renommé par un admin" }));
    await assertFails(updateDoc(doc(admin(), "users/alice"), { photoUrl: "https://evil.example/x.gif" }));
  });
});

describe("profils : modification", () => {
  beforeEach(async () => seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice"))));

  test("le propriétaire peut modifier nom, prénom, filière, année, groupe", async () => {
    await assertSucceeds(updateDoc(doc(student(), "users/alice"), {
      nom: "Durand", prenom: "Léa", name: "Léa Durand", filiere: "2IIR", anneeEtude: 2, groupe: "G4",
    }));
  });

  test("le propriétaire peut enregistrer sa photo (URL Storage de SON avatar) et son token FCM", async () => {
    await assertSucceeds(updateDoc(doc(student(), "users/alice"), { photoUrl: GOOD_PHOTO("alice"), fcmToken: "abc" }));
  });

  test("SÉCURITÉ : photoUrl externe, d'un autre compte, ou autre fichier → refusée", async () => {
    const ref = doc(student(), "users/alice");
    for (const bad of ["https://x/y.jpg", "https://evil.example/pixel.gif?u=alice", GOOD_PHOTO("bob"), GOOD_PHOTO("alice").replace("avatar.jpg", "x.svg"),
      "http://firebasestorage.googleapis.com/v0/b/b/o/profile_photos%2Falice%2Favatar.jpg"]) {
      await assertFails(updateDoc(ref, { photoUrl: bad }));
    }
    await assertSucceeds(updateDoc(ref, { photoUrl: "" }));
  });

  test("SÉCURITÉ : un ancien profil avec une photoUrl non conforme reste modifiable tant qu'il ne la change pas", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice", { photoUrl: "https://ancien.example/p.jpg" })));
    await assertSucceeds(updateDoc(doc(student(), "users/alice"), { nom: "Durand" }));
  });

  test("SÉCURITÉ : champs inconnus, token FCM démesuré, e-mail d'un autre compte → refusés", async () => {
    const ref = doc(student(), "users/alice");
    await assertFails(updateDoc(ref, { isVerified: true }));
    await assertFails(updateDoc(ref, { bio: "x".repeat(900000) }));
    await assertFails(updateDoc(ref, { fcmToken: "t".repeat(513) }));
    await assertFails(setDoc(doc(student("bob"), "users/bob"), fullProfile("bob", { email: "alice@mail.com" })));
    await assertFails(setDoc(doc(student("bob"), "users/bob"), fullProfile("bob", { bonus: 1 })));
    await assertSucceeds(updateDoc(ref, { fcmToken: deleteField() }));   // déconnexion : suppression du token
  });

  test("valeurs invalides refusées", async () => {
    const ref = doc(student(), "users/alice");
    await assertFails(updateDoc(ref, { anneeEtude: 12 }));
    await assertFails(updateDoc(ref, { anneeEtude: "3" }));
    await assertFails(updateDoc(ref, { nom: "x".repeat(61) }));
    await assertFails(updateDoc(ref, { groupe: "g".repeat(21) }));
  });

  test("uid, email et createdAt sont immuables", async () => {
    const ref = doc(student(), "users/alice");
    await assertFails(updateDoc(ref, { uid: "bob" }));
    await assertFails(updateDoc(ref, { email: "autre@mail.com" }));
    await assertFails(updateDoc(ref, { createdAt: Timestamp.fromMillis(1) }));
  });

  test("un étudiant ne peut ni lire ni modifier le profil d'un autre", async () => {
    await seed((db) => setDoc(doc(db, "users/bob"), fullProfile("bob")));
    await assertFails(getDoc(doc(student("alice"), "users/bob")));
    await assertFails(updateDoc(doc(student("alice"), "users/bob"), { nom: "Hack" }));
  });

  test("un admin peut lire n'importe quel profil", async () => {
    await assertSucceeds(getDoc(doc(admin(), "users/alice")));
  });

  test("personne ne supprime un profil, ni anonyme n'y accède", async () => {
    await assertFails(deleteDoc(doc(student(), "users/alice")));
    await assertFails(deleteDoc(doc(admin(), "users/alice")));
    await assertFails(getDoc(doc(anonymous(), "users/alice")));
  });
});

describe("migration des anciens profils", () => {
  beforeEach(async () => seed((db) => setDoc(doc(db, "users/alice"), legacyProfile)));

  test("le propriétaire peut compléter son ancien profil (rôle ETUDIANT, createdAt, nouveaux champs)", async () => {
    await assertSucceeds(updateDoc(doc(student(), "users/alice"), {
      prenom: "Alice", nom: "Martin", anneeEtude: 0, groupe: "", photoUrl: "", role: "ETUDIANT", createdAt: Timestamp.now(),
    }));
  });

  test("la migration ne permet pas de s'attribuer ADMIN", async () => {
    await assertFails(updateDoc(doc(student(), "users/alice"), { role: "ADMIN", createdAt: Timestamp.now() }));
  });

  test("l'ancien profil reste lisible par son propriétaire", async () => {
    await assertSucceeds(getDoc(doc(student(), "users/alice")));
  });
});

describe("contenu administré", () => {
  test("FAQ : écriture réservée aux admins", async () => {
    await assertFails(setDoc(doc(student(), "faq/f1"), { question: "q", answer: "a" }));
    await assertFails(setDoc(doc(admin(), "faq/f1"), { question: "q", answer: "a" }));   // via adminSaveContent (journalisé)
  });

  test("chat : un étudiant ne peut pas supprimer de message, un admin oui", async () => {
    await seed((db) => setDoc(doc(db, "rooms/general/messages/m1"), { senderId: "alice", text: "salut" }));
    await assertFails(deleteDoc(doc(student("alice"), "rooms/general/messages/m1")));
    await assertSucceeds(deleteDoc(doc(admin(), "rooms/general/messages/m1")));
  });
});

const course = (extra = {}) => ({
  course: "Mathématiques", teacher: "Prof. Démo", room: "A1", day: "Lundi", start: "08:30", end: "10:30",
  group: "", filiere: "3IIR", anneeEtude: 3, demo: true, ...extra,
});
const exam = (extra = {}) => ({
  title: "Examen de démo", type: "EXAMEN", date: "2026-12-15", start: "09:00", end: "11:00", room: "B2",
  filiere: "3IIR", anneeEtude: 3, group: "", description: "", demo: true, ...extra,
});

describe("emploi du temps", () => {
  test("lecture pour tout connecté, refusée aux anonymes", async () => {
    await seed((db) => setDoc(doc(db, "schedule/c1"), course()));
    await assertSucceeds(getDoc(doc(student(), "schedule/c1")));
    await assertFails(getDoc(doc(anonymous(), "schedule/c1")));
  });

  test("un étudiant ne peut ni créer, ni modifier, ni supprimer un cours", async () => {
    await seed((db) => setDoc(doc(db, "schedule/c1"), course()));
    await assertFails(setDoc(doc(student(), "schedule/c2"), course()));
    await assertFails(updateDoc(doc(student(), "schedule/c1"), { room: "Z9" }));
    await assertFails(deleteDoc(doc(student(), "schedule/c1")));
  });

  test("un admin peut créer, modifier et supprimer un cours valide", async () => {
    await assertSucceeds(setDoc(doc(admin(), "schedule/c1"), course()));
    await assertSucceeds(setDoc(doc(admin(), "schedule/c1"), course({ room: "B3" })));
    await assertFails(deleteDoc(doc(admin(), "schedule/c1")));   // via adminDeleteContent
  });

  test("un admin ne peut pas écrire un cours invalide (jour, heure, ordre, matière)", async () => {
    const ref = (id) => doc(admin(), `schedule/${id}`);
    await assertFails(setDoc(ref("a"), course({ day: "Funday" })));
    await assertFails(setDoc(ref("b"), course({ start: "25:00" })));
    await assertFails(setDoc(ref("c"), course({ start: "10:30", end: "08:30" })));
    await assertFails(setDoc(ref("d"), course({ start: "8h30" })));
    await assertFails(setDoc(ref("e"), course({ course: "" })));
    await assertFails(setDoc(ref("f"), course({ anneeEtude: 9 })));
  });

  test("examens : lecture pour tous, écriture admin avec données valides", async () => {
    await assertFails(setDoc(doc(student(), "exams/x1"), exam()));
    await assertSucceeds(setDoc(doc(admin(), "exams/x1"), exam()));
    await assertSucceeds(getDoc(doc(student(), "exams/x1")));
    await assertSucceeds(setDoc(doc(admin(), "exams/x2"), exam({ start: "", end: "" })));   // toute la journée
    await assertFails(setDoc(doc(admin(), "exams/x3"), exam({ date: "15/12/2026" })));
    await assertFails(setDoc(doc(admin(), "exams/x4"), exam({ type: "AUTRE" })));
    await assertFails(setDoc(doc(admin(), "exams/x5"), exam({ start: "09:00", end: "" })));
    await assertFails(setDoc(doc(admin(), "exams/x6"), exam({ start: "11:00", end: "09:00" })));
  });
});

const newAnnouncement = (uid = "root", extra = {}) => ({
  title: "Fermeture exceptionnelle", body: "Le campus sera fermé lundi.", category: "SCOLARITE", priority: "NORMALE",
  createdAt: serverTimestamp(), authorId: uid, authorName: "Admin", ...extra,
});
const inFuture = () => Timestamp.fromMillis(Date.now() + 7 * 24 * 3600 * 1000);
const inPast = () => Timestamp.fromMillis(Date.now() - 24 * 3600 * 1000);

describe("annonces", () => {
  test("lecture pour tout connecté, refusée aux anonymes", async () => {
    await seed((db) => setDoc(doc(db, "announcements/a1"), { title: "t", body: "b", createdAt: Timestamp.now() }));
    await assertSucceeds(getDoc(doc(student(), "announcements/a1")));
    await assertFails(getDoc(doc(anonymous(), "announcements/a1")));
  });

  test("un étudiant ne peut ni publier, ni modifier, ni supprimer", async () => {
    await seed((db) => setDoc(doc(db, "announcements/a1"), { title: "t", body: "b", createdAt: Timestamp.now(), authorId: "root" }));
    await assertFails(addDoc(collection(student("alice"), "announcements"), newAnnouncement("alice")));
    await assertFails(updateDoc(doc(student("alice"), "announcements/a1"), { title: "piraté", updatedAt: serverTimestamp() }));
    await assertFails(deleteDoc(doc(student("alice"), "announcements/a1")));
  });

  test("un champ role: ADMIN dans le profil ne permet pas de publier", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice", { role: "ADMIN" })));
    await assertFails(addDoc(collection(student("alice"), "announcements"), newAnnouncement("alice")));
  });

  test("un admin peut publier une annonce valide (auteur = lui-même, date serveur)", async () => {
    await assertSucceeds(addDoc(collection(admin("root"), "announcements"), newAnnouncement("root")));
    await assertSucceeds(addDoc(collection(admin("root"), "announcements"), newAnnouncement("root", { priority: "URGENTE", category: "EXAMENS", expiresAt: inFuture() })));
  });

  test("un admin ne peut pas publier au nom d'un autre, ni avec une date antidatée", async () => {
    const col = () => collection(admin("root"), "announcements");
    await assertFails(addDoc(col(), newAnnouncement("root", { authorId: "autre" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { createdAt: Timestamp.fromMillis(1) })));
  });

  test("champs invalides refusés à la publication", async () => {
    const col = () => collection(admin("root"), "announcements");
    await assertFails(addDoc(col(), newAnnouncement("root", { title: "" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { title: "t".repeat(121) })));
    await assertFails(addDoc(col(), newAnnouncement("root", { body: "" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { body: "b".repeat(5001) })));
    await assertFails(addDoc(col(), newAnnouncement("root", { category: "PIRATE" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { priority: "MEGA" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { expiresAt: inPast() })));
    await assertFails(addDoc(col(), newAnnouncement("root", { expiresAt: "demain" })));
    await assertFails(addDoc(col(), newAnnouncement("root", { champInconnu: 1 })));
  });

  test("un admin peut modifier : date de publication et auteur restent inchangés", async () => {
    await seed((db) => setDoc(doc(db, "announcements/a1"), {
      title: "t", body: "b", category: "GENERAL", priority: "NORMALE", createdAt: Timestamp.fromMillis(1000), authorId: "root", authorName: "Admin",
    }));
    const ref = () => doc(admin("autreadmin"), "announcements/a1");
    await assertSucceeds(updateDoc(ref(), { title: "nouveau", priority: "URGENTE", updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref(), { createdAt: Timestamp.now(), updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref(), { authorId: "autreadmin", updatedAt: serverTimestamp() }));
    await assertFails(updateDoc(ref(), { title: "sans updatedAt" }));
    await assertFails(updateDoc(ref(), { category: "PIRATE", updatedAt: serverTimestamp() }));
  });

  test("ancienne annonce sans auteur : l'admin qui la modifie la signe", async () => {
    await seed((db) => setDoc(doc(db, "announcements/old"), { title: "Ancienne", body: "Texte", createdAt: Timestamp.fromMillis(1000) }));
    const ref = () => doc(admin("root"), "announcements/old");
    await assertFails(updateDoc(ref(), { title: "Modifiée", updatedAt: serverTimestamp() }));   // auteur non renseigné
    await assertSucceeds(updateDoc(ref(), { title: "Modifiée", updatedAt: serverTimestamp(), authorId: "root", authorName: "Admin" }));
  });

  test("on peut retirer l'expiration, mais pas la fixer dans le passé", async () => {
    await seed((db) => setDoc(doc(db, "announcements/a1"), {
      title: "t", body: "b", createdAt: Timestamp.fromMillis(1000), authorId: "root", expiresAt: inPast(),
    }));
    const ref = () => doc(admin("root"), "announcements/a1");
    await assertFails(updateDoc(ref(), { expiresAt: Timestamp.fromMillis(Date.now() - 1000), updatedAt: serverTimestamp() }));
    await assertSucceeds(updateDoc(ref(), { expiresAt: deleteField(), updatedAt: serverTimestamp() }));
  });

  test("seul un admin supprime une annonce", async () => {
    await seed((db) => setDoc(doc(db, "announcements/a1"), { title: "t", body: "b", createdAt: Timestamp.now() }));
    await assertFails(deleteDoc(doc(student(), "announcements/a1")));
    await assertFails(deleteDoc(doc(admin(), "announcements/a1")));   // via adminDeleteContent
  });
});

describe("annonces lues / favoris", () => {
  const state = (db, uid, id) => doc(db, `users/${uid}/announcementStates/${id}`);

  test("un utilisateur lit et écrit ses propres états", async () => {
    await assertSucceeds(setDoc(state(student("alice"), "alice", "a1"), { read: true, readAt: serverTimestamp() }));
    await assertSucceeds(setDoc(state(student("alice"), "alice", "a1"), { favorite: true }, { merge: true }));
    await assertSucceeds(getDoc(state(student("alice"), "alice", "a1")));
  });

  test("personne, pas même un admin, ne lit ou n'écrit les états d'un autre", async () => {
    await seed((db) => setDoc(state(db, "bob", "a1"), { read: true }));
    await assertFails(getDoc(state(student("alice"), "bob", "a1")));
    await assertFails(setDoc(state(student("alice"), "bob", "a1"), { read: false }));
    await assertFails(getDoc(state(admin("root"), "bob", "a1")));
    await assertFails(getDoc(state(anonymous(), "bob", "a1")));
  });

  test("champs inattendus ou mal typés refusés", async () => {
    await assertFails(setDoc(state(student("alice"), "alice", "a1"), { read: "oui" }));
    await assertFails(setDoc(state(student("alice"), "alice", "a1"), { favorite: 1 }));
    await assertFails(setDoc(state(student("alice"), "alice", "a1"), { read: true, role: "ADMIN" }));
  });
});

// ---------------------------------------------------------------------------------------------
// Événements, inscriptions, QR et présences
// ---------------------------------------------------------------------------------------------
const newEvent = (uid = "orga", extra = {}) => {
  const start = Date.now() + 7 * 24 * 3600e3;
  return {
    title: "Hackathon", description: "48 h de code", location: "Amphi A",
    date: Timestamp.fromMillis(start), endsAt: Timestamp.fromMillis(start + 4 * 3600e3),
    capacity: 30, organizerId: uid, organizerName: "Orga",
    createdAt: serverTimestamp(), registeredCount: 0, ...extra,
  };
};
const storedEvent = (extra = {}) => ({ ...newEvent("orga"), createdAt: Timestamp.now(), ...extra });
const seedEvent = (id = "e1", extra = {}) => seed((db) => setDoc(doc(db, `events/${id}`), storedEvent(extra)));
const seedRegistration = (uid = "alice", eventId = "e1") =>
  seed(async (db) => {
    await setDoc(doc(db, `events/${eventId}/registrations/${uid}`), {
      uid, eventId, userName: "Alice", status: "REGISTERED", registeredAt: Timestamp.now(), attendedAt: null, qrTokenHash: "h",
    });
    await setDoc(doc(db, `users/${uid}/eventRegistrations/${eventId}`), {
      eventId, eventTitle: "Hackathon", status: "REGISTERED", registeredAt: Timestamp.now(), attendedAt: null,
    });
  });

describe("événements : lecture et création", () => {
  test("lecture pour tout connecté, refusée aux anonymes", async () => {
    await seedEvent();
    await assertSucceeds(getDoc(doc(student(), "events/e1")));
    await assertFails(getDoc(doc(anonymous(), "events/e1")));
  });

  test("un étudiant ne peut pas créer d'événement (même avec role: ADMIN dans son profil)", async () => {
    await seed((db) => setDoc(doc(db, "users/alice"), fullProfile("alice", { role: "ADMIN" })));
    await assertFails(setDoc(doc(student("alice"), "events/e1"), newEvent("alice")));
  });

  test("un admin crée un événement valide : organisateur = lui, date serveur, compteur à 0", async () => {
    await assertSucceeds(setDoc(doc(admin("orga"), "events/e1"), newEvent("orga")));
  });

  test("un admin ne peut pas créer au nom d'un autre, antidater ou fixer le compteur", async () => {
    const db = admin("orga");
    await assertFails(setDoc(doc(db, "events/a"), newEvent("orga", { organizerId: "autre" })));
    await assertFails(setDoc(doc(db, "events/b"), newEvent("orga", { createdAt: Timestamp.fromMillis(1) })));
    await assertFails(setDoc(doc(db, "events/c"), newEvent("orga", { registeredCount: 5 })));
  });

  test("données invalides refusées : capacité, dates, titre, champs inconnus, ancienne liste attendees", async () => {
    const db = admin("orga");
    const past = Timestamp.fromMillis(Date.now() - 3600e3);
    const bad = [
      { capacity: 0 }, { capacity: 10001 }, { capacity: "30" }, { capacity: undefined },
      { title: "" }, { title: "t".repeat(121) },
      { date: past },
      { endsAt: Timestamp.fromMillis(1) },
      { endsAt: undefined },
      { vip: true },
      { attendees: ["alice"] },
    ];
    for (const [i, patch] of bad.entries()) {
      const data = newEvent("orga", patch);
      for (const k of Object.keys(data)) if (data[k] === undefined) delete data[k];
      await assertFails(setDoc(doc(db, `events/bad${i}`), data));
    }
  });
});

describe("événements : modification et suppression", () => {
  beforeEach(async () => seedEvent("e1", { registeredCount: 5 }));
  const upd = (patch) => ({ ...patch, updatedAt: serverTimestamp() });

  test("un étudiant ne peut rien modifier : ni s'inscrire via attendees, ni toucher au compteur", async () => {
    const ref = doc(student("alice"), "events/e1");
    await assertFails(updateDoc(ref, { attendees: ["alice"] }));
    await assertFails(updateDoc(ref, { registeredCount: 0 }));
    await assertFails(updateDoc(ref, { capacity: 1000 }));
    await assertFails(updateDoc(ref, { title: "piraté" }));
  });

  test("un admin peut modifier titre, lieu, description, capacité (≥ inscrits)", async () => {
    const ref = doc(admin("orga"), "events/e1");
    await assertSucceeds(updateDoc(ref, upd({ title: "Nouveau titre", location: "Amphi B", capacity: 50 })));
    await assertSucceeds(updateDoc(ref, upd({ capacity: 5 })));
  });

  test("un admin ne peut pas descendre la capacité sous le nombre d'inscrits", async () => {
    await assertFails(updateDoc(doc(admin("orga"), "events/e1"), upd({ capacity: 4 })));
  });

  test("organisateur, compteur et date de création sont immuables, même pour un admin", async () => {
    const ref = doc(admin("orga"), "events/e1");
    await assertFails(updateDoc(ref, upd({ organizerId: "autre" })));
    await assertFails(updateDoc(ref, upd({ registeredCount: 0 })));
    await assertFails(updateDoc(ref, upd({ createdAt: Timestamp.fromMillis(1) })));
    await assertFails(updateDoc(ref, upd({ attendees: ["alice"] })));
  });

  test("la modification exige updatedAt posé par le serveur", async () => {
    await assertFails(updateDoc(doc(admin("orga"), "events/e1"), { title: "sans updatedAt" }));
    await assertFails(updateDoc(doc(admin("orga"), "events/e1"), { title: "x", updatedAt: Timestamp.fromMillis(1) }));
  });

  test("ancien événement sans organisateur : l'admin qui le modifie l'adopte, pas pour un autre", async () => {
    await seed((db) => setDoc(doc(db, "events/old"), {
      title: "Ancien", description: "", location: "Salle 1", date: Timestamp.fromMillis(Date.now() + 86400e3), attendees: ["x"],
    }));
    await assertFails(updateDoc(doc(admin("root"), "events/old"), upd({ organizerId: "quelquun-d-autre" })));
    await assertFails(updateDoc(doc(admin("root"), "events/old"), upd({ title: "sans organisateur" })));
    await assertSucceeds(updateDoc(doc(admin("root"), "events/old"), upd({ organizerId: "root", organizerName: "Root", capacity: 40, endsAt: Timestamp.fromMillis(Date.now() + 90000e3) })));
  });

  test("suppression : refusée aux étudiants et si des inscrits existent ; admin OK sans inscrit", async () => {
    await assertFails(deleteDoc(doc(student("alice"), "events/e1")));
    await assertFails(deleteDoc(doc(admin("orga"), "events/e1")));      // 5 inscrits
    await seedEvent("vide", { registeredCount: 0 });
    await assertFails(deleteDoc(doc(student("alice"), "events/vide")));
    await assertFails(deleteDoc(doc(admin("orga"), "events/vide")));   // via adminDeleteContent
  });
});

describe("inscriptions, présences et QR : jamais écrits par le client", () => {
  beforeEach(async () => {
    await seedEvent("e1");
    await seedRegistration("alice");
  });

  test("un étudiant ne peut pas s'inscrire lui-même (création directe du document d'inscription)", async () => {
    await assertFails(setDoc(doc(student("bob"), "events/e1/registrations/bob"), {
      uid: "bob", eventId: "e1", status: "REGISTERED", registeredAt: Timestamp.now(),
    }));
    await assertFails(setDoc(doc(student("bob"), "users/bob/eventRegistrations/e1"), { eventId: "e1", status: "REGISTERED" }));
  });

  test("un étudiant ne peut ni modifier ni supprimer son inscription, ni se déclarer présent", async () => {
    await assertFails(updateDoc(doc(student("alice"), "events/e1/registrations/alice"), { attendedAt: Timestamp.now() }));
    await assertFails(updateDoc(doc(student("alice"), "users/alice/eventRegistrations/e1"), { attendedAt: Timestamp.now() }));
    await assertFails(deleteDoc(doc(student("alice"), "users/alice/eventRegistrations/e1")));
    await assertFails(setDoc(doc(student("alice"), "events/e1/checkins/alice"), { uid: "alice", scannedBy: "alice", scannedAt: Timestamp.now() }));
  });

  test("même un admin n'écrit pas les inscriptions ni les pointages directement (fonctions uniquement)", async () => {
    await assertFails(setDoc(doc(admin("orga"), "events/e1/registrations/zoe"), { uid: "zoe", status: "REGISTERED" }));
    await assertFails(updateDoc(doc(admin("orga"), "events/e1/registrations/alice"), { attendedAt: Timestamp.now() }));
    await assertFails(setDoc(doc(admin("orga"), "events/e1/checkins/alice"), { uid: "alice", scannedBy: "orga" }));
  });

  test("liste des participants : lisible par un admin, pas par un étudiant (même le sien ni celui d'un autre)", async () => {
    await assertSucceeds(getDoc(doc(admin("orga"), "events/e1/registrations/alice")));
    await assertSucceeds(getDocs(collection(admin("orga"), "events/e1/registrations")));
    await assertFails(getDoc(doc(student("alice"), "events/e1/registrations/alice")));
    await assertFails(getDocs(collection(student("bob"), "events/e1/registrations")));
    await assertFails(getDoc(doc(anonymous(), "events/e1/registrations/alice")));
  });

  test("journal de pointage : lisible par un admin seulement", async () => {
    await seed((db) => setDoc(doc(db, "events/e1/checkins/alice"), { uid: "alice", scannedBy: "orga", scannedAt: Timestamp.now() }));
    await assertSucceeds(getDoc(doc(admin("orga"), "events/e1/checkins/alice")));
    await assertFails(getDoc(doc(student("alice"), "events/e1/checkins/alice")));
  });

  test("historique personnel : lisible par son propriétaire seulement", async () => {
    await assertSucceeds(getDoc(doc(student("alice"), "users/alice/eventRegistrations/e1")));
    await assertSucceeds(getDocs(collection(student("alice"), "users/alice/eventRegistrations")));
    await assertFails(getDoc(doc(student("bob"), "users/alice/eventRegistrations/e1")));
    await assertFails(getDocs(collection(student("bob"), "users/alice/eventRegistrations")));
    await assertFails(getDoc(doc(admin("orga"), "users/alice/eventRegistrations/e1")));
    await assertFails(getDoc(doc(anonymous(), "users/alice/eventRegistrations/e1")));
  });

  test("jetons QR (qrTokens) : aucun accès client, ni lecture ni écriture, admin compris", async () => {
    await seed((db) => setDoc(doc(db, "qrTokens/abc"), { eventId: "e1", uid: "alice", status: "ACTIVE" }));
    for (const db of [student("alice"), student("bob"), admin("orga"), anonymous()]) {
      await assertFails(getDoc(doc(db, "qrTokens/abc")));
      await assertFails(setDoc(doc(db, "qrTokens/forge"), { eventId: "e1", uid: "alice", status: "ACTIVE" }));
      await assertFails(updateDoc(doc(db, "qrTokens/abc"), { status: "ACTIVE" }));
      await assertFails(deleteDoc(doc(db, "qrTokens/abc")));
    }
  });
});

// ---------------------------------------------------------------------------------------------
// Covoiturage : aucune écriture client ; coordonnées privées réservées au conducteur et aux passagers acceptés
// ---------------------------------------------------------------------------------------------
const publicRide = (extra = {}) => ({
  driverId: "driver", driverName: "Alice M.", driverFiliere: "3IIR", fromCity: "Marrakech", toCity: "Casablanca",
  departureAt: Timestamp.fromMillis(Date.now() + 86400e3), seats: 3, seatsLeft: 3, pendingCount: 0, contribution: 50,
  description: "", status: "OPEN", createdAt: Timestamp.now(), updatedAt: Timestamp.now(), ...extra,
});
const seedRide = (id = "r1", extra = {}) =>
  seed(async (db) => {
    await setDoc(doc(db, `rides/${id}`), publicRide(extra));
    await setDoc(doc(db, `rides/${id}/private/contact`), { meetingPoint: "Parking B, porte 2", contact: "06 00 00 00 00" });
  });
const seedBooking = (uid, rideId, status, rideStatus = "OPEN") =>
  seed((db) => setDoc(doc(db, `users/${uid}/rideBookings/${rideId}`), {
    rideId, driverName: "Alice M.", fromCity: "Marrakech", toCity: "Casablanca", seats: 1, status, rideStatus,
  }));

describe("covoiturage : trajets publics", () => {
  beforeEach(async () => seedRide());

  test("lecture pour tout connecté (document public), refusée aux anonymes", async () => {
    await assertSucceeds(getDoc(doc(student("bob"), "rides/r1")));
    await assertSucceeds(getDocs(collection(student("bob"), "rides")));
    await assertFails(getDoc(doc(anonymous(), "rides/r1")));
  });

  test("un étudiant ne peut pas publier un trajet directement (même avec driverId = lui)", async () => {
    await assertFails(addDoc(collection(student("bob"), "rides"), publicRide({ driverId: "bob" })));
    await assertFails(setDoc(doc(student("bob"), "rides/mien"), publicRide({ driverId: "bob" })));
  });

  test("un étudiant ne peut ni s'ajouter comme passager, ni changer les places, ni l'état", async () => {
    const ref = doc(student("bob"), "rides/r1");
    await assertFails(updateDoc(ref, { passengers: ["bob"] }));
    await assertFails(updateDoc(ref, { seatsLeft: 0 }));
    await assertFails(updateDoc(ref, { seatsLeft: 99 }));
    await assertFails(updateDoc(ref, { status: "COMPLETED" }));
    await assertFails(updateDoc(ref, { contribution: 0 }));
  });

  test("même le conducteur ne modifie pas son trajet directement (il passe par les fonctions)", async () => {
    const ref = doc(student("driver"), "rides/r1");
    await assertFails(updateDoc(ref, { seatsLeft: 10 }));
    await assertFails(updateDoc(ref, { status: "CANCELLED" }));
    await assertFails(deleteDoc(ref));
  });

  test("ni un admin n'écrit directement (modération = fonction cancelRide)", async () => {
    await assertFails(updateDoc(doc(admin("root"), "rides/r1"), { status: "CANCELLED" }));
    await assertFails(deleteDoc(doc(admin("root"), "rides/r1")));
    await assertFails(setDoc(doc(admin("root"), "rides/nouveau"), publicRide()));
  });

  test("suppression refusée à tous", async () => {
    await assertFails(deleteDoc(doc(student("driver"), "rides/r1")));
    await assertFails(deleteDoc(doc(student("bob"), "rides/r1")));
  });
});

describe("covoiturage : coordonnées privées", () => {
  const priv = (db) => doc(db, "rides/r1/private/contact");
  beforeEach(async () => seedRide());

  test("le conducteur lit le rendez-vous précis et le contact", async () => {
    await assertSucceeds(getDoc(priv(student("driver"))));
  });

  test("un passager ACCEPTÉ le lit (trajet ouvert, complet ou terminé)", async () => {
    for (const rideStatus of ["OPEN", "FULL", "COMPLETED"]) {
      await seedBooking("bob", "r1", "ACCEPTED", rideStatus);
      await assertSucceeds(getDoc(priv(student("bob"))));
    }
  });

  test("refusé : demande en attente, refusée ou annulée", async () => {
    for (const status of ["PENDING", "REFUSED", "CANCELLED"]) {
      await seedBooking("bob", "r1", status);
      await assertFails(getDoc(priv(student("bob"))));
    }
  });

  test("refusé : passager accepté mais trajet annulé", async () => {
    await seedBooking("bob", "r1", "ACCEPTED", "CANCELLED");
    await assertFails(getDoc(priv(student("bob"))));
  });

  test("refusé : étudiant sans réservation, autre conducteur, admin, anonyme", async () => {
    await assertFails(getDoc(priv(student("carl"))));
    await assertFails(getDoc(priv(student("autre-conducteur"))));
    await assertFails(getDoc(priv(admin("root"))));
    await assertFails(getDoc(priv(anonymous())));
  });

  test("refusé : la réservation d'un AUTRE ne donne aucun droit", async () => {
    await seedBooking("bob", "r1", "ACCEPTED");
    await assertFails(getDoc(priv(student("carl"))));
  });

  test("écriture refusée à tous, conducteur compris ; les coordonnées ne fuient pas par une requête de liste", async () => {
    await assertFails(setDoc(priv(student("driver")), { meetingPoint: "x", contact: "y" }));
    await assertFails(setDoc(priv(student("bob")), { meetingPoint: "x", contact: "y" }));
    await assertFails(getDocs(collection(student("carl"), "rides/r1/private")));
  });

  test("le document public du trajet ne contient aucune coordonnée", async () => {
    const snap = await assertSucceeds(getDoc(doc(student("carl"), "rides/r1")));
    const text = JSON.stringify(snap.data());
    assert.ok(!text.includes("Parking") && !text.includes("06 00"));
  });
});

describe("covoiturage : demandes, réservations et demandes reçues", () => {
  beforeEach(async () => {
    await seedRide();
    await seed(async (db) => {
      await setDoc(doc(db, "rides/r1/requests/bob"), { rideId: "r1", passengerId: "bob", status: "PENDING", seats: 1 });
      await setDoc(doc(db, "users/driver/rideInbox/r1_bob"), { rideId: "r1", passengerId: "bob", passengerName: "Bob D.", status: "PENDING", seats: 1 });
    });
    await seedBooking("bob", "r1", "PENDING");
  });

  test("demandes canoniques : jamais accessibles aux clients (ni lecture ni écriture)", async () => {
    for (const db of [student("bob"), student("driver"), admin("root"), anonymous()]) {
      await assertFails(getDoc(doc(db, "rides/r1/requests/bob")));
      await assertFails(setDoc(doc(db, "rides/r1/requests/zoe"), { status: "ACCEPTED" }));
    }
    await assertFails(updateDoc(doc(student("bob"), "rides/r1/requests/bob"), { status: "ACCEPTED" }));
  });

  test("un passager ne peut pas se déclarer ACCEPTÉ en écrivant sa réservation (ce qui lui ouvrirait les coordonnées)", async () => {
    await assertFails(updateDoc(doc(student("bob"), "users/bob/rideBookings/r1"), { status: "ACCEPTED", rideStatus: "OPEN" }));
    await assertFails(setDoc(doc(student("carl"), "users/carl/rideBookings/r1"), { status: "ACCEPTED", rideStatus: "OPEN" }));
    await assertFails(getDoc(doc(student("carl"), "rides/r1/private/contact")));
  });

  test("mes réservations : lisibles par leur propriétaire seulement", async () => {
    await assertSucceeds(getDoc(doc(student("bob"), "users/bob/rideBookings/r1")));
    await assertSucceeds(getDocs(collection(student("bob"), "users/bob/rideBookings")));
    await assertFails(getDoc(doc(student("carl"), "users/bob/rideBookings/r1")));
    await assertFails(getDocs(collection(student("carl"), "users/bob/rideBookings")));
    await assertFails(getDoc(doc(admin("root"), "users/bob/rideBookings/r1")));
    await assertFails(deleteDoc(doc(student("bob"), "users/bob/rideBookings/r1")));
  });

  test("demandes reçues : lisibles par le conducteur seulement, jamais modifiables", async () => {
    await assertSucceeds(getDoc(doc(student("driver"), "users/driver/rideInbox/r1_bob")));
    await assertSucceeds(getDocs(collection(student("driver"), "users/driver/rideInbox")));
    await assertFails(getDoc(doc(student("bob"), "users/driver/rideInbox/r1_bob")));
    await assertFails(getDoc(doc(admin("root"), "users/driver/rideInbox/r1_bob")));
    await assertFails(updateDoc(doc(student("driver"), "users/driver/rideInbox/r1_bob"), { status: "ACCEPTED" }));
    await assertFails(updateDoc(doc(student("bob"), "users/driver/rideInbox/r1_bob"), { status: "ACCEPTED" }));
    await assertFails(setDoc(doc(student("bob"), "users/driver/rideInbox/r1_faux"), { passengerId: "bob" }));
  });
});

describe("assistant IA : historique, quota et services", () => {
  const chat = { title: "t", lang: "fr", messages: [{ role: "user", text: "q", at: 1 }] };
  beforeEach(async () => seed(async (db) => {
    await setDoc(doc(db, "users/alice/assistantChats/c1"), chat);
    await setDoc(doc(db, "aiUsage/alice"), { day: "2026-11-10", count: 3, lastAt: 1 });
    await setDoc(doc(db, "adminServices/s1"), { name: "Scolarité", topics: ["administratif"] });
  }));

  test("le propriétaire lit et supprime son historique", async () => {
    await assertSucceeds(getDoc(doc(student("alice"), "users/alice/assistantChats/c1")));
    await assertSucceeds(deleteDoc(doc(student("alice"), "users/alice/assistantChats/c1")));
  });
  test("un autre étudiant ou un admin ne lit pas l'historique d'autrui", async () => {
    await assertFails(getDoc(doc(student("bob"), "users/alice/assistantChats/c1")));
    await assertFails(getDoc(doc(admin(), "users/alice/assistantChats/c1")));
    await assertFails(getDoc(doc(anonymous(), "users/alice/assistantChats/c1")));
  });
  test("aucun client ne peut créer ou modifier une conversation (fausses réponses impossibles)", async () => {
    await assertFails(setDoc(doc(student("alice"), "users/alice/assistantChats/c2"), chat));
    await assertFails(updateDoc(doc(student("alice"), "users/alice/assistantChats/c1"), { title: "x" }));
    await assertFails(setDoc(doc(admin(), "users/alice/assistantChats/c3"), chat));
  });
  test("le quota (aiUsage) est inaccessible aux clients, même admin", async () => {
    await assertFails(getDoc(doc(student("alice"), "aiUsage/alice")));
    await assertFails(setDoc(doc(student("alice"), "aiUsage/alice"), { day: "x", count: 0, lastAt: 0 }));
    await assertFails(setDoc(doc(admin(), "aiUsage/alice"), { count: 0 }));
  });
  test("les services administratifs : lecture pour tout connecté, écriture admin seulement", async () => {
    await assertSucceeds(getDoc(doc(student("alice"), "adminServices/s1")));
    await assertFails(getDoc(doc(anonymous(), "adminServices/s1")));
    await assertFails(setDoc(doc(student("alice"), "adminServices/s2"), { name: "x" }));
    await assertFails(setDoc(doc(admin(), "adminServices/s2"), { name: "Examens", topics: ["examens"] }));   // via adminSaveContent
  });
});

describe("messagerie privée", () => {
  const conv = (extra = {}) => ({
    type: "PRIVATE", participants: ["alice", "bob"], members: { alice: { name: "Alice" }, bob: { name: "Bob" } },
    unread: { alice: 0, bob: 2 }, lastMessageText: "salut", lastMessageSenderId: "alice", lastMessageAt: Timestamp.now(),
    createdBy: "alice", createdAt: Timestamp.now(), ...extra,
  });
  const msg = (extra = {}) => ({ senderId: "alice", text: "Bonjour", createdAt: serverTimestamp(), ...extra });
  beforeEach(async () => {
    await seed(async (db) => {
      await setDoc(doc(db, "conversations/alice_bob"), conv());
      await setDoc(doc(db, "conversations/alice_bob/messages/m1"), { senderId: "alice", text: "salut", createdAt: Timestamp.now() });
      await setDoc(doc(db, "directory/alice"), { name: "Alice", nameLower: "alice" });
    });
  });

  test("lecture de la conversation : participants seulement (pas un tiers, pas un admin, pas un anonyme)", async () => {
    await assertSucceeds(getDoc(doc(student("alice"), "conversations/alice_bob")));
    await assertSucceeds(getDoc(doc(student("bob"), "conversations/alice_bob")));
    await assertFails(getDoc(doc(student("carl"), "conversations/alice_bob")));
    await assertFails(getDoc(doc(admin(), "conversations/alice_bob")));
    await assertFails(getDoc(doc(anonymous(), "conversations/alice_bob")));
  });
  test("liste : array-contains sur soi OK ; lister les conversations des autres refusé", async () => {
    await assertSucceeds(getDocs(query(collection(student("alice"), "conversations"), where("participants", "array-contains", "alice"))));
    await assertFails(getDocs(query(collection(student("carl"), "conversations"), where("participants", "array-contains", "alice"))));
    await assertFails(getDocs(collection(student("alice"), "conversations")));
  });
  test("messages : lecture réservée aux participants", async () => {
    await assertSucceeds(getDoc(doc(student("bob"), "conversations/alice_bob/messages/m1")));
    await assertFails(getDoc(doc(student("carl"), "conversations/alice_bob/messages/m1")));
    await assertFails(getDoc(doc(admin(), "conversations/alice_bob/messages/m1")));
    await assertFails(getDoc(doc(anonymous(), "conversations/alice_bob/messages/m1")));
    await assertSucceeds(getDocs(collection(student("alice"), "conversations/alice_bob/messages")));
    await assertFails(getDocs(collection(student("carl"), "conversations/alice_bob/messages")));
  });
  test("messages : un participant écrit sous sa propre identité, texte valide, horodatage serveur", async () => {
    await assertSucceeds(addDoc(collection(student("alice"), "conversations/alice_bob/messages"), msg()));
    await assertSucceeds(addDoc(collection(student("bob"), "conversations/alice_bob/messages"), msg({ senderId: "bob" })));
  });
  test("messages refusés : usurpation, non-participant, admin non participant, anonyme", async () => {
    await assertFails(addDoc(collection(student("alice"), "conversations/alice_bob/messages"), msg({ senderId: "bob" })));
    await assertFails(addDoc(collection(student("carl"), "conversations/alice_bob/messages"), msg({ senderId: "carl" })));
    await assertFails(addDoc(collection(admin("root"), "conversations/alice_bob/messages"), msg({ senderId: "root" })));
    await assertFails(addDoc(collection(anonymous(), "conversations/alice_bob/messages"), msg({ senderId: "alice" })));
  });
  test("messages refusés : texte vide, trop long, non texte, champ en trop, date falsifiée", async () => {
    const c = () => collection(student("alice"), "conversations/alice_bob/messages");
    await assertFails(addDoc(c(), msg({ text: "" })));
    await assertFails(addDoc(c(), msg({ text: "x".repeat(2001) })));
    await assertFails(addDoc(c(), msg({ text: 42 })));
    await assertFails(addDoc(c(), msg({ counted: true })));
    await assertFails(addDoc(c(), msg({ createdAt: Timestamp.fromMillis(0) })));
    await assertSucceeds(addDoc(c(), msg({ text: "x".repeat(2000) })));
  });
  test("messages : ni modification ni suppression, même par l'auteur ou un admin", async () => {
    await assertFails(updateDoc(doc(student("alice"), "conversations/alice_bob/messages/m1"), { text: "modifié" }));
    await assertFails(deleteDoc(doc(student("alice"), "conversations/alice_bob/messages/m1")));
    await assertFails(deleteDoc(doc(admin(), "conversations/alice_bob/messages/m1")));
  });
  test("écriture dans une conversation inexistante refusée (aucun message orphelin)", async () => {
    await assertFails(addDoc(collection(student("alice"), "conversations/alice_zed/messages"), msg()));
  });
  test("création de conversation interdite aux clients (aucune auto-adhésion, aucun faux participant)", async () => {
    await assertFails(setDoc(doc(student("alice"), "conversations/alice_carl"), conv({ participants: ["alice", "carl"] })));
    await assertFails(setDoc(doc(student("carl"), "conversations/alice_carl"), conv({ participants: ["alice", "carl"] })));
    await assertFails(setDoc(doc(admin(), "conversations/alice_carl"), conv({ participants: ["alice", "carl"] })));
  });
  test("rejoindre arbitrairement : impossible d'ajouter un participant ni de modifier le résumé", async () => {
    await assertFails(updateDoc(doc(student("carl"), "conversations/alice_bob"), { participants: ["alice", "bob", "carl"] }));
    await assertFails(updateDoc(doc(student("alice"), "conversations/alice_bob"), { participants: ["alice", "bob", "carl"] }));
    await assertFails(updateDoc(doc(student("alice"), "conversations/alice_bob"), { lastMessageText: "faux" }));
    await assertFails(updateDoc(doc(student("alice"), "conversations/alice_bob"), { members: { alice: { name: "X" } } }));
    await assertFails(deleteDoc(doc(student("alice"), "conversations/alice_bob")));
  });
  test("non-lus : on remet à zéro SON compteur seulement", async () => {
    await assertSucceeds(updateDoc(doc(student("bob"), "conversations/alice_bob"), { "unread.bob": 0 }));
    await assertFails(updateDoc(doc(student("bob"), "conversations/alice_bob"), { "unread.bob": 5 }));
    await assertFails(updateDoc(doc(student("bob"), "conversations/alice_bob"), { "unread.alice": 0 }));
    await assertFails(updateDoc(doc(student("bob"), "conversations/alice_bob"), { "unread.bob": 0, "unread.alice": 9 }));
    await assertFails(updateDoc(doc(student("carl"), "conversations/alice_bob"), { "unread.carl": 0 }));
  });
  test("annuaire : lecture pour tout connecté, aucune écriture client", async () => {
    await assertSucceeds(getDoc(doc(student("carl"), "directory/alice")));
    await assertFails(getDoc(doc(anonymous(), "directory/alice")));
    await assertFails(setDoc(doc(student("carl"), "directory/carl"), { name: "Carl", nameLower: "carl" }));
    await assertFails(setDoc(doc(admin(), "directory/alice"), { name: "X" }));
    await assertFails(updateDoc(doc(student("alice"), "directory/alice"), { name: "Autre" }));
  });
  test("salon général : conservé (lecture/écriture) mais aucun autre salon public possible", async () => {
    await assertSucceeds(addDoc(collection(student("alice"), "rooms/general/messages"), { senderId: "alice", senderName: "Alice", text: "hello", createdAt: Timestamp.now() }));
    await assertSucceeds(getDocs(collection(student("alice"), "rooms/general/messages")));
    await assertFails(addDoc(collection(student("alice"), "rooms/secret/messages"), { senderId: "alice", senderName: "Alice", text: "x", createdAt: Timestamp.now() }));
    await assertFails(addDoc(collection(student("alice"), "rooms/general/messages"), { senderId: "bob", senderName: "Bob", text: "x", createdAt: Timestamp.now() }));
    await assertFails(addDoc(collection(student("alice"), "rooms/general/messages"), { senderId: "alice", text: "x", isAdmin: true }));
    // SÉCURITÉ : date libre (antidatage / message épinglé) et nom démesuré refusés
    const room = () => collection(student("alice"), "rooms/general/messages");
    await assertFails(addDoc(room(), { senderId: "alice", senderName: "Alice", text: "x", createdAt: Timestamp.fromMillis(Date.UTC(3000, 0, 1)) }));
    await assertFails(addDoc(room(), { senderId: "alice", senderName: "Alice", text: "x", createdAt: Timestamp.fromMillis(Date.now() - 3 * 3600e3) }));
    await assertFails(addDoc(room(), { senderId: "alice", senderName: "A".repeat(81), text: "x", createdAt: Timestamp.now() }));
    await assertFails(addDoc(room(), { senderId: "alice", senderName: "Alice", text: "x", createdAt: "2026-01-01" }));
    await seed((db) => setDoc(doc(db, "rooms/secret/messages/m"), { senderId: "x", text: "t" }));
    await assertFails(getDoc(doc(student("alice"), "rooms/secret/messages/m")));
  });
});


describe("espace administrateur", () => {
  beforeEach(async () => {
    await seed(async (db) => {
      await setDoc(doc(db, "adminAuditLogs/l1"), { at: Timestamp.now(), actorUid: "root", action: "ROLE_CHANGED", targetType: "user", targetId: "bob", details: { to: "ADMIN" } });
      await setDoc(doc(db, "faqCategories/c1"), { name: "Inscription", order: 1 });
      await setDoc(doc(db, "faq/f1"), { question: "q", answer: "a" });
      await setDoc(doc(db, "adminServices/s1"), { name: "Scolarité", topics: ["administratif"] });
      await setDoc(doc(db, "announcements/a1"), { title: "t", body: "b", createdAt: Timestamp.now() });
      await setDoc(doc(db, "users/bob"), fullProfile("bob"));
    });
  });
  test("journal d'audit : lecture admin seulement ; aucune écriture, même admin ; non modifiable", async () => {
    await assertSucceeds(getDoc(doc(admin(), "adminAuditLogs/l1")));
    await assertSucceeds(getDocs(query(collection(admin(), "adminAuditLogs"))));
    await assertFails(getDoc(doc(student("alice"), "adminAuditLogs/l1")));
    await assertFails(getDocs(collection(student("alice"), "adminAuditLogs")));
    await assertFails(getDoc(doc(anonymous(), "adminAuditLogs/l1")));
    await assertFails(setDoc(doc(admin(), "adminAuditLogs/l2"), { action: "X" }));
    await assertFails(addDoc(collection(admin(), "adminAuditLogs"), { action: "X" }));
    await assertFails(updateDoc(doc(admin(), "adminAuditLogs/l1"), { action: "EFFACE" }));
    await assertFails(deleteDoc(doc(admin(), "adminAuditLogs/l1")));
    await assertFails(setDoc(doc(student("alice"), "adminAuditLogs/l2"), { action: "X" }));
  });
  test("contenus administratifs : lecture pour tout connecté, écriture refusée à tous les clients (même admin)", async () => {
    for (const path of ["faq/f1", "faqCategories/c1", "adminServices/s1"]) {
      await assertSucceeds(getDoc(doc(student("alice"), path)));
      await assertFails(getDoc(doc(anonymous(), path)));
      await assertFails(updateDoc(doc(admin(), path), { name: "x" }));
      await assertFails(deleteDoc(doc(admin(), path)));
      await assertFails(updateDoc(doc(student("alice"), path), { name: "x" }));
    }
    await assertFails(setDoc(doc(admin(), "faqCategories/c2"), { name: "Nouvelle", order: 2 }));
  });
  test("suppressions de contenu : refusées aux clients, y compris admin (passage obligé par la fonction journalisée)", async () => {
    await assertFails(deleteDoc(doc(admin(), "announcements/a1")));
    await assertFails(deleteDoc(doc(student("alice"), "announcements/a1")));
  });
  test("élévation de privilèges impossible depuis le client : ni rôle dans le profil, ni lecture des autres profils", async () => {
    await assertFails(updateDoc(doc(student("bob"), "users/bob"), { role: "ADMIN" }));
    await assertFails(setDoc(doc(student("alice"), "users/alice"), fullProfile("alice", { role: "ADMIN" })));
    await assertFails(getDoc(doc(student("alice"), "users/bob")));
    await assertSucceeds(getDoc(doc(admin(), "users/bob")));
    await assertFails(setDoc(doc(student("alice"), "roles/alice"), { role: "ADMIN" }));
  });
});
