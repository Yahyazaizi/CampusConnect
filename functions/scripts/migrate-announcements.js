// Migration NON DESTRUCTIVE des anciennes annonces (title, body, createdAt) vers le nouveau modèle.
// Ajoute seulement les champs manquants (category=GENERAL, priority=NORMALE, authorName="Administration").
// Ne supprime ni ne modifie aucune annonce, aucun champ existant. L'app fonctionne aussi SANS cette migration
// (les valeurs par défaut sont appliquées à la lecture) : elle sert à uniformiser les données.
//
// Usage (depuis functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-announcements.js          # simulation
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle.json node scripts/migrate-announcements.js --apply  # écrit
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

const apply = process.argv.includes("--apply");

(async () => {
  initializeApp();
  const db = getFirestore();
  const snap = await db.collection("announcements").get();
  let touched = 0;
  let batch = db.batch();
  let inBatch = 0;
  for (const doc of snap.docs) {
    const d = doc.data();
    const patch = {};
    if (d.category == null) patch.category = "GENERAL";
    if (d.priority == null) patch.priority = "NORMALE";
    if (d.authorName == null) patch.authorName = "Administration";
    if (Object.keys(patch).length === 0) continue;
    touched++;
    console.log(`${apply ? "MAJ" : "à mettre à jour"} ${doc.id} :`, patch);
    if (apply) {
      batch.update(doc.ref, patch);
      if (++inBatch === 400) { await batch.commit(); batch = db.batch(); inBatch = 0; }
    }
  }
  if (apply && inBatch > 0) await batch.commit();
  console.log(`${snap.size} annonce(s) lue(s), ${touched} ${apply ? "mise(s) à jour" : "à mettre à jour (relance avec --apply)"}.`);
})().catch((e) => { console.error(e.message); process.exit(1); });
