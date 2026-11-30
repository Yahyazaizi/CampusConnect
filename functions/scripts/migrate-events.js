// Migration NON DESTRUCTIVE des anciens événements (title, description, location, date, attendees) vers le nouveau modèle.
//  - organizerId / organizerName : l'administrateur indiqué devient organisateur (seul lui pourra pointer les présences) ;
//  - registeredCount : nombre d'inscrits ; les anciens « attendees » sont convertis en vraies inscriptions
//    (events/{id}/registrations/{uid} + historique users/{uid}/eventRegistrations/{id}), sans écraser l'existant ;
//  - capacity : fixée seulement si --capacity=N est donné et que l'événement n'en a pas.
// La liste « attendees » d'origine est conservée telle quelle. L'app fonctionne aussi sans migration pour les événements
// sans inscrits (capacité illimitée), mais le pointage exige un organisateur.
//
// Usage (depuis functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=cle.json node scripts/migrate-events.js <uidAdmin> "Nom Admin"                 # simulation
//   GOOGLE_APPLICATION_CREDENTIALS=cle.json node scripts/migrate-events.js <uidAdmin> "Nom Admin" --apply --capacity=100
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const args = process.argv.slice(2).filter((a) => !a.startsWith("--"));
const flags = process.argv.slice(2).filter((a) => a.startsWith("--"));
const apply = flags.includes("--apply");
const capFlag = flags.find((f) => f.startsWith("--capacity="));
const capacity = capFlag ? Number(capFlag.split("=")[1]) : null;
const [adminUid, adminName = "Administration"] = args;

if (!adminUid || (capFlag && !(Number.isInteger(capacity) && capacity >= 1 && capacity <= 10000))) {
  console.error('Usage : node scripts/migrate-events.js <uidAdmin> "Nom" [--apply] [--capacity=N (1..10000)]');
  process.exit(1);
}

(async () => {
  initializeApp();
  const db = getFirestore();
  const snap = await db.collection("events").get();
  let touched = 0;
  for (const doc of snap.docs) {
    const d = doc.data();
    const attendees = Array.isArray(d.attendees) ? [...new Set(d.attendees.filter((u) => typeof u === "string" && u))] : [];
    const patch = {};
    if (!d.organizerId) { patch.organizerId = adminUid; patch.organizerName = adminName.slice(0, 80); }
    if (!Number.isInteger(d.registeredCount)) patch.registeredCount = attendees.length;
    if (capacity && !Number.isInteger(d.capacity)) patch.capacity = Math.max(capacity, attendees.length);
    const regsToCreate = [];
    for (const uid of attendees) {
      const ref = doc.ref.collection("registrations").doc(uid);
      if (!(await ref.get()).exists) regsToCreate.push(uid);
    }
    if (!Object.keys(patch).length && !regsToCreate.length) continue;
    touched++;
    console.log(`${apply ? "MAJ" : "à mettre à jour"} ${doc.id} (${d.title ?? "?"}) :`, patch, `+ ${regsToCreate.length} inscription(s) à convertir`);
    if (!apply) continue;
    const batch = db.batch();
    if (Object.keys(patch).length) batch.update(doc.ref, patch);
    for (const uid of regsToCreate) {
      const user = await db.collection("users").doc(uid).get();
      const u = user.exists ? user.data() : {};
      const name = (u.name || `${u.prenom || ""} ${u.nom || ""}`.trim() || "Étudiant").slice(0, 80);
      const at = Timestamp.now();
      batch.set(doc.ref.collection("registrations").doc(uid), {
        uid, eventId: doc.id, userName: name, status: "REGISTERED", registeredAt: at,
        cancelledAt: null, attendedAt: null, checkedInBy: null, qrTokenHash: null,
      });
      batch.set(db.collection("users").doc(uid).collection("eventRegistrations").doc(doc.id), {
        eventId: doc.id, eventTitle: d.title ?? "", eventDate: d.date ?? null, eventEndsAt: d.endsAt ?? null,
        eventLocation: d.location ?? "", status: "REGISTERED", registeredAt: at, cancelledAt: null, attendedAt: null,
      });
    }
    await batch.commit();   // max ~250 inscriptions par événement (limite de 500 écritures par lot)
  }
  console.log(`${snap.size} événement(s) lu(s), ${touched} ${apply ? "mis à jour" : "à mettre à jour (relance avec --apply)"}.`);
})().catch((e) => { console.error(e.message); process.exit(1); });
