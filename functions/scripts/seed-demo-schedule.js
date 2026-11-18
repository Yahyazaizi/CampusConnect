// Données de DÉMONSTRATION pour l'emploi du temps. Ce ne sont PAS les horaires officiels d'un établissement.
// Tout est repérable : ids « demo_… », champ demo=true, matières préfixées « [DÉMO] », enseignants fictifs.
//
// Usage (depuis functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle-service.json node scripts/seed-demo-schedule.js          # ajoute la démo
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle-service.json node scripts/seed-demo-schedule.js --clear  # supprime la démo
//
// Le script refuse d'écrire si la collection contient déjà des données non-démo (sauf --force).
const { initializeApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

const args = process.argv.slice(2);
const clear = args.includes("--clear");
const force = args.includes("--force");

const p = (n) => String(n).padStart(2, "0");
const iso = (d) => `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
const inDays = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return d; };

const course = (id, c, teacher, room, day, start, end, extra = {}) => [
  `demo_${id}`,
  { course: `[DÉMO] ${c}`, teacher, room, day, start, end, group: "", filiere: "DEMO", anneeEtude: 1, demo: true, ...extra },
];

const COURSES = [
  course("c1", "Mathématiques", "Prof. Démo A", "Salle D1", "Lundi", "08:30", "10:30"),
  course("c2", "Programmation", "Prof. Démo B", "Labo D2", "Lundi", "10:45", "12:45", { group: "G1" }),
  course("c3", "Programmation", "Prof. Démo B", "Labo D3", "Lundi", "10:45", "12:45", { group: "G2" }),
  course("c4", "Réseaux", "Prof. Démo C", "Salle D1", "Mardi", "09:00", "11:00"),
  course("c5", "Anglais", "Prof. Démo D", "Salle D4", "Mercredi", "14:00", "16:00"),
  course("c6", "Bases de données", "Prof. Démo E", "Salle D2", "Jeudi", "08:30", "10:30"),
  course("c7", "Projet", "Prof. Démo A", "Salle D1", "Vendredi", "10:00", "12:00"),
];

const EXAMS = [
  [
    "demo_x1",
    { title: "[DÉMO] Examen de Mathématiques", type: "EXAMEN", date: iso(inDays(14)), start: "09:00", end: "11:00",
      room: "Amphi D", filiere: "DEMO", anneeEtude: 1, group: "", description: "Donnée de démonstration.", demo: true },
  ],
  [
    "demo_x2",
    { title: "[DÉMO] Journée portes ouvertes", type: "EVENEMENT", date: iso(inDays(7)), start: "", end: "",
      room: "", filiere: "", anneeEtude: 0, group: "", description: "Événement fictif de démonstration.", demo: true },
  ],
];

(async () => {
  initializeApp();
  const db = getFirestore();

  if (clear) {
    const batch = db.batch();
    for (const col of ["schedule", "exams"]) {
      const snap = await db.collection(col).where("demo", "==", true).get();
      snap.forEach((d) => batch.delete(d.ref));
      console.log(`${col} : ${snap.size} document(s) de démo supprimé(s)`);
    }
    await batch.commit();
    return;
  }

  if (!force) {
    for (const col of ["schedule", "exams"]) {
      const real = (await db.collection(col).get()).docs.filter((d) => d.get("demo") !== true);
      if (real.length > 0) {
        console.error(`« ${col} » contient déjà ${real.length} document(s) non-démo : rien n'est écrit (utilise --force pour ignorer).`);
        process.exit(1);
      }
    }
  }

  const batch = db.batch();
  COURSES.forEach(([id, data]) => batch.set(db.collection("schedule").doc(id), data));
  EXAMS.forEach(([id, data]) => batch.set(db.collection("exams").doc(id), data));
  await batch.commit();
  console.log(`OK : ${COURSES.length} cours et ${EXAMS.length} examens/événements de DÉMO écrits (filière « DEMO », année 1).`);
  console.log("Dans l'app, mets le filtre sur la filière DEMO pour les voir, ou vide les filtres.");
})().catch((e) => { console.error(e.message); process.exit(1); });
