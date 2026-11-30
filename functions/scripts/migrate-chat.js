// Migration NON DESTRUCTIVE vers les conversations privées.
//  1. Annuaire : crée directory/{uid} (nom, filière, année, photo) pour chaque profil existant — sans e-mail ni token.
//     (Les nouveaux profils sont ensuite synchronisés par la fonction syncDirectory.)
//  2. Audit du salon : compte les messages de rooms/*/messages. Le salon « general » reste TEL QUEL (historique
//     conservé, affiché dans l'app comme « Salon général »). Aucun message n'est supprimé, déplacé ni modifié ;
//     un autre salon éventuel est seulement signalé (les règles n'autorisent plus que « general »).
//
// Usage (depuis functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-chat.js          # simulation
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-chat.js --apply  # écrit l'annuaire
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { directoryEntry } = require("../chat");

const apply = process.argv.includes("--apply");

(async () => {
  initializeApp();
  const db = getFirestore();

  const users = await db.collection("users").get();
  let created = 0, skipped = 0, batch = db.batch(), inBatch = 0;
  for (const u of users.docs) {
    const entry = directoryEntry(u.data(), u.id);
    if (!entry) { skipped++; console.log(`ignoré (aucun nom) : ${u.id}`); continue; }
    created++;
    if (!apply) continue;
    batch.set(db.collection("directory").doc(u.id), entry);
    if (++inBatch === 400) { await batch.commit(); batch = db.batch(); inBatch = 0; }
  }
  if (apply && inBatch > 0) await batch.commit();
  console.log(`Annuaire : ${users.size} profil(s), ${created} entrée(s) ${apply ? "écrite(s)" : "à écrire (relance avec --apply)"}, ${skipped} ignoré(s).`);

  const rooms = new Map();
  for (const m of (await db.collectionGroup("messages").get()).docs) {
    const parts = m.ref.path.split("/");
    if (parts[0] !== "rooms") continue;
    const r = rooms.get(parts[1]) ?? { total: 0, incomplete: 0 };
    r.total++;
    const d = m.data();
    if (typeof d.senderId !== "string" || typeof d.text !== "string" || !d.createdAt) r.incomplete++;
    rooms.set(parts[1], r);
  }
  for (const [room, r] of rooms) {
    console.log(`Salon « ${room} » : ${r.total} message(s)${r.incomplete ? `, ${r.incomplete} incomplet(s)` : ""}${room === "general" ? " — conservé" : " — NON visible dans l'app (seul « general » est lisible)"}.`);
  }
  if (rooms.size === 0) console.log("Aucun message de salon trouvé.");
})().catch((e) => { console.error(e.message); process.exit(1); });
