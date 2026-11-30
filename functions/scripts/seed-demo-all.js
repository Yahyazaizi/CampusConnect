// Données de DÉMONSTRATION globales pour l'application CampusConnect.
// Crée ou met à jour des utilisateurs de démo (1 admin, 5 étudiants) et des contenus de démo
// (annonces, événements, cours, examens, FAQ, covoiturages, conversations et messages).
// Tout est repérable : IDs « demo_… », champ `demo: true`, emails « *.demo@campusconnect.test ».
//
// Usage (depuis functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle-service.json node scripts/seed-demo-all.js          # ajoute / met à jour la démo
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle-service.json node scripts/seed-demo-all.js --clear  # supprime uniquement les données de démo et les utilisateurs demo

const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, Timestamp } = require("firebase-admin/firestore");

const args = process.argv.slice(2);
const clear = args.includes("--clear");

const p = (n) => String(n).padStart(2, "0");
const iso = (d) => `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
const inDays = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return d; };

(async () => {
  initializeApp();
  const auth = getAuth();
  const db = getFirestore();

  if (clear) {
    console.log("Suppression des données de démo et des utilisateurs demo...");

    // 1. Supprimer les utilisateurs Auth *.demo@campusconnect.test
    let pageToken;
    do {
      const listUsersResult = await auth.listUsers(1000, pageToken);
      for (const userRecord of listUsersResult.users) {
        if (userRecord.email && userRecord.email.endsWith(".demo@campusconnect.test")) {
          const uid = userRecord.uid;
          await auth.deleteUser(uid);
          console.log(`Utilisateur Auth supprimé : ${userRecord.email} (${uid})`);

          // Supprimer documents users/{uid} et directory/{uid}
          await db.collection("users").doc(uid).delete();
          await db.collection("directory").doc(uid).delete();

          // Supprimer subcollections eventRegistrations, rideBookings, rideInbox, announcementStates
          const subCols = ["eventRegistrations", "rideBookings", "rideInbox", "announcementStates"];
          for (const col of subCols) {
            const snap = await db.collection("users").doc(uid).collection(col).get();
            const batch = db.batch();
            snap.forEach(d => batch.delete(d.ref));
            await batch.commit();
          }
        }
      }
      pageToken = listUsersResult.pageToken;
    } while (pageToken);

    // 2. Supprimer les documents Firestore avec demo == true ou id commençant par demo_
    const collections = ["announcements", "events", "schedule", "exams", "faq", "rides", "conversations"];
    for (const col of collections) {
      const snap = await db.collection(col).where("demo", "==", true).get();
      let batch = db.batch();
      let count = 0;
      for (const doc of snap.docs) {
        // Supprimer subcollections si events ou rides ou conversations
        if (col === "events") {
          const regs = await doc.ref.collection("registrations").get();
          regs.forEach(r => batch.delete(r.ref));
        } else if (col === "rides") {
          const priv = await doc.ref.collection("private").get();
          priv.forEach(p => batch.delete(p.ref));
        } else if (col === "conversations") {
          const msgs = await doc.ref.collection("messages").get();
          msgs.forEach(m => batch.delete(m.ref));
        }

        batch.delete(doc.ref);
        count++;
        if (count >= 400) {
          await batch.commit();
          batch = db.batch();
          count = 0;
        }
      }
      if (count > 0) {
        await batch.commit();
      }
      console.log(`Collection ${col} : documents de démo supprimés.`);
    }

    console.log("Nettoyage de démo terminé avec succès.");
    return;
  }

  // --- CRÉATION / MISE À JOUR DES UTILISATEURS ---
  const demoPassword = process.env.DEMO_PASSWORD;
  if (!demoPassword) {
    console.error("Erreur : la variable d'environnement DEMO_PASSWORD est requise.");
    console.error("Exemple : DEMO_PASSWORD=MonMotDePasse GOOGLE_APPLICATION_CREDENTIALS=... node scripts/seed-demo-all.js");
    process.exit(1);
  }

  console.log("Création / mise à jour des utilisateurs de démo...");

  const usersConfig = [
    {
      email: "yahyazaizi@gmail.com",
      password: process.env.YAHYA_PASSWORD || "yahya2006",
      name: "Yahya Zaizi",
      nom: "Zaizi",
      prenom: "Yahya",
      role: "ADMIN",
      filiere: "ADMIN",
      anneeEtude: 0,
      groupe: ""
    },
    {
      email: "admin.demo@campusconnect.test",
      password: demoPassword,
      name: "Admin Démo",
      nom: "Démo",
      prenom: "Admin",
      role: "ADMIN",
      filiere: "ADMIN",
      anneeEtude: 0,
      groupe: ""
    },
    {
      email: "etudiant1.demo@campusconnect.test",
      password: demoPassword,
      name: "Étudiant Un Démo",
      nom: "Démo",
      prenom: "Étudiant 1",
      role: "ETUDIANT",
      filiere: "DEMO",
      anneeEtude: 1,
      groupe: "G1"
    },
    {
      email: "etudiant2.demo@campusconnect.test",
      password: demoPassword,
      name: "Étudiant Deux Démo",
      nom: "Démo",
      prenom: "Étudiant 2",
      role: "ETUDIANT",
      filiere: "DEMO",
      anneeEtude: 1,
      groupe: "G1"
    },
    {
      email: "etudiant3.demo@campusconnect.test",
      password: demoPassword,
      name: "Étudiant Trois Démo",
      nom: "Démo",
      prenom: "Étudiant 3",
      role: "ETUDIANT",
      filiere: "DEMO",
      anneeEtude: 2,
      groupe: "G2"
    },
    {
      email: "etudiant4.demo@campusconnect.test",
      password: demoPassword,
      name: "Étudiant Quatre Démo",
      nom: "Démo",
      prenom: "Étudiant 4",
      role: "ETUDIANT",
      filiere: "DEMO",
      anneeEtude: 2,
      groupe: "G2"
    },
    {
      email: "etudiant5.demo@campusconnect.test",
      password: demoPassword,
      name: "Étudiant Cinq Démo",
      nom: "Démo",
      prenom: "Étudiant 5",
      role: "ETUDIANT",
      filiere: "DEMO",
      anneeEtude: 3,
      groupe: "G3"
    }
  ];

  const createdAccounts = [];
  const userMap = {}; // email -> uid

  for (const cfg of usersConfig) {
    let uid;
    try {
      const existingUser = await auth.getUserByEmail(cfg.email);
      uid = existingUser.uid;
      await auth.updateUser(uid, {
        password: cfg.password || "Demo@12345",
        emailVerified: true,
        displayName: cfg.name
      });
      console.log(`Utilisateur Auth mis à jour : ${cfg.email} (${uid})`);
    } catch (e) {
      const newUser = await auth.createUser({
        email: cfg.email,
        password: cfg.password || "Demo@12345",
        emailVerified: true,
        displayName: cfg.name
      });
      uid = newUser.uid;
      console.log(`Utilisateur Auth créé : ${cfg.email} (${uid})`);
    }

    // Custom claims
    await auth.setCustomUserClaims(uid, { role: cfg.role });

    // Firestore users/{uid}
    const userProfile = {
      uid,
      name: cfg.name,
      nom: cfg.nom,
      prenom: cfg.prenom,
      email: cfg.email,
      filiere: cfg.filiere,
      anneeEtude: cfg.anneeEtude,
      groupe: cfg.groupe,
      photoUrl: "",
      role: cfg.role,
      createdAt: Timestamp.now(),
      fcmToken: ""
    };
    await db.collection("users").doc(uid).set(userProfile, { merge: true });

    // Firestore directory/{uid}
    const directoryEntry = {
      uid,
      name: cfg.name,
      nameLower: cfg.name.toLowerCase(),
      filiere: cfg.filiere,
      anneeEtude: cfg.anneeEtude,
      photoUrl: ""
    };
    await db.collection("directory").doc(uid).set(directoryEntry, { merge: true });

    userMap[cfg.email] = { uid, ...cfg };
    createdAccounts.push({ email: cfg.email, role: cfg.role, name: cfg.name, password: cfg.password || "Demo@12345" });
  }

  const adminUid = userMap["yahyazaizi@gmail.com"]?.uid || userMap["admin.demo@campusconnect.test"]?.uid;
  const student1Uid = userMap["etudiant1.demo@campusconnect.test"].uid;
  const student2Uid = userMap["etudiant2.demo@campusconnect.test"].uid;
  const student3Uid = userMap["etudiant3.demo@campusconnect.test"].uid;
  const student4Uid = userMap["etudiant4.demo@campusconnect.test"].uid;
  const student5Uid = userMap["etudiant5.demo@campusconnect.test"].uid;

  // --- DONNÉES DE DÉMO ---
  console.log("Écriture des données de démo...");
  const batch = db.batch();

  // 1. Announcements (5 annonces)
  const announcements = [
    {
      id: "demo_ann_1",
      title: "[DÉMO] Bienvenue sur CampusConnect !",
      body: "Bienvenue dans l'application de démonstration CampusConnect. Explorez les fonctionnalités !",
      category: "GENERAL",
      priority: "NORMALE",
      createdAt: Timestamp.now(),
      updatedAt: null,
      expiresAt: Timestamp.fromDate(inDays(30)),
      authorId: adminUid,
      authorName: "Admin Démo",
      demo: true
    },
    {
      id: "demo_ann_2",
      title: "[DÉMO] Inscriptions aux examens",
      body: "Les inscriptions pour la session de rattrapage ouvrent la semaine prochaine.",
      category: "EXAMENS",
      priority: "IMPORTANTE",
      createdAt: Timestamp.now(),
      updatedAt: null,
      expiresAt: Timestamp.fromDate(inDays(15)),
      authorId: adminUid,
      authorName: "Admin Démo",
      demo: true
    },
    {
      id: "demo_ann_3",
      title: "[DÉMO] Maintenance réseau",
      body: "Interruption des services Wi-Fi ce samedi de 02h à 04h du matin.",
      category: "SCOLARITE",
      priority: "URGENTE",
      createdAt: Timestamp.now(),
      updatedAt: null,
      expiresAt: Timestamp.fromDate(inDays(7)),
      authorId: adminUid,
      authorName: "Admin Démo",
      demo: true
    },
    {
      id: "demo_ann_4",
      title: "[DÉMO] Conférence IA & Campus",
      body: "Venez assister à notre conférence sur l'intelligence artificielle appliquée à l'éducation.",
      category: "EVENEMENTS",
      priority: "NORMALE",
      createdAt: Timestamp.now(),
      updatedAt: null,
      expiresAt: Timestamp.fromDate(inDays(20)),
      authorId: adminUid,
      authorName: "Admin Démo",
      demo: true
    },
    {
      id: "demo_ann_5",
      title: "[DÉMO] Offres de stages d'été",
      body: "De nouvelles offres de stages sont disponibles dans l'onglet Stages. Postulez dès maintenant !",
      category: "STAGES",
      priority: "IMPORTANTE",
      createdAt: Timestamp.now(),
      updatedAt: null,
      expiresAt: Timestamp.fromDate(inDays(45)),
      authorId: adminUid,
      authorName: "Admin Démo",
      demo: true
    }
  ];
  announcements.forEach(a => {
    const ref = db.collection("announcements").doc(a.id);
    batch.set(ref, a, { merge: true });
  });

  // 2. Events (4 événements)
  const events = [
    {
      id: "demo_evt_1",
      title: "[DÉMO] Hackathon CampusConnect 2025",
      description: "24h de code pour inventer le campus de demain.",
      location: "Bâtiment A - Amphi Principal",
      date: Timestamp.fromDate(inDays(3)),
      endsAt: Timestamp.fromDate(inDays(3)),
      capacity: 50,
      registeredCount: 3,
      organizerId: adminUid,
      organizerName: "Admin Démo",
      createdAt: Timestamp.now(),
      updatedAt: null,
      demo: true
    },
    {
      id: "demo_evt_2",
      title: "[DÉMO] Tournoi de Football Inter-filières",
      description: "Venez encourager votre équipe sur le terrain synthétique.",
      location: "Terrain de sport",
      date: Timestamp.fromDate(inDays(5)),
      endsAt: Timestamp.fromDate(inDays(5)),
      capacity: 40,
      registeredCount: 2,
      organizerId: adminUid,
      organizerName: "Admin Démo",
      createdAt: Timestamp.now(),
      updatedAt: null,
      demo: true
    },
    {
      id: "demo_evt_3",
      title: "[DÉMO] Atelier CV et Entretiens",
      description: "Préparez votre insertion professionnelle avec des professionnels.",
      location: "Salle de Conférence B",
      date: Timestamp.fromDate(inDays(8)),
      endsAt: Timestamp.fromDate(inDays(8)),
      capacity: 30,
      registeredCount: 1,
      organizerId: adminUid,
      organizerName: "Admin Démo",
      createdAt: Timestamp.now(),
      updatedAt: null,
      demo: true
    },
    {
      id: "demo_evt_4",
      title: "[DÉMO] Soirée d'intégration",
      description: "Soirée musicale et buffet pour célébrer la rentrée.",
      location: "Cafétéria centrale",
      date: Timestamp.fromDate(inDays(12)),
      endsAt: Timestamp.fromDate(inDays(12)),
      capacity: 100,
      registeredCount: 4,
      organizerId: adminUid,
      organizerName: "Admin Démo",
      createdAt: Timestamp.now(),
      updatedAt: null,
      demo: true
    }
  ];

  events.forEach(e => {
    const ref = db.collection("events").doc(e.id);
    batch.set(ref, e, { merge: true });
  });

  // Registrations for events
  const registrationsData = [
    { eventId: "demo_evt_1", uids: [student1Uid, student2Uid, student3Uid] },
    { eventId: "demo_evt_2", uids: [student1Uid, student4Uid] },
    { eventId: "demo_evt_3", uids: [student2Uid] },
    { eventId: "demo_evt_4", uids: [student1Uid, student2Uid, student3Uid, student5Uid] }
  ];

  for (const reg of registrationsData) {
    const ev = events.find(e => e.id === reg.eventId);
    for (const uid of reg.uids) {
      const studentCfg = Object.values(userMap).find(u => u.uid === uid);
      const studentName = studentCfg ? studentCfg.name : "Étudiant";
      const at = Timestamp.now();

      // events/{eventId}/registrations/{uid}
      const regRef = db.collection("events").doc(reg.eventId).collection("registrations").doc(uid);
      batch.set(regRef, {
        id: uid,
        uid,
        userName: studentName,
        status: "REGISTERED",
        registeredAt: at,
        cancelledAt: null,
        attendedAt: null
      }, { merge: true });

      // users/{uid}/eventRegistrations/{eventId}
      const userRegRef = db.collection("users").doc(uid).collection("eventRegistrations").doc(reg.eventId);
      batch.set(userRegRef, {
        id: reg.eventId,
        eventTitle: ev.title,
        eventDate: ev.date,
        eventEndsAt: ev.endsAt,
        eventLocation: ev.location,
        status: "REGISTERED",
        registeredAt: at,
        cancelledAt: null,
        attendedAt: null
      }, { merge: true });
    }
  }

  // 3. Schedule & Exams (reuse seed-demo-schedule logic)
  const courses = [
    ["demo_c1", { course: "[DÉMO] Mathématiques", teacher: "Prof. Démo A", room: "Salle D1", day: "Lundi", start: "08:30", end: "10:30", group: "", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c2", { course: "[DÉMO] Programmation", teacher: "Prof. Démo B", room: "Labo D2", day: "Lundi", start: "10:45", end: "12:45", group: "G1", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c3", { course: "[DÉMO] Programmation", teacher: "Prof. Démo B", room: "Labo D3", day: "Lundi", start: "10:45", end: "12:45", group: "G2", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c4", { course: "[DÉMO] Réseaux", teacher: "Prof. Démo C", room: "Salle D1", day: "Mardi", start: "09:00", end: "11:00", group: "", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c5", { course: "[DÉMO] Anglais", teacher: "Prof. Démo D", room: "Salle D4", day: "Mercredi", start: "14:00", end: "16:00", group: "", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c6", { course: "[DÉMO] Bases de données", teacher: "Prof. Démo E", room: "Salle D2", day: "Jeudi", start: "08:30", end: "10:30", group: "", filiere: "DEMO", anneeEtude: 1, demo: true }],
    ["demo_c7", { course: "[DÉMO] Projet", teacher: "Prof. Démo A", room: "Salle D1", day: "Vendredi", start: "10:00", end: "12:00", group: "", filiere: "DEMO", anneeEtude: 1, demo: true }]
  ];
  courses.forEach(([id, data]) => {
    batch.set(db.collection("schedule").doc(id), data, { merge: true });
  });

  const exams = [
    ["demo_x1", { title: "[DÉMO] Examen de Mathématiques", type: "EXAMEN", date: iso(inDays(14)), start: "09:00", end: "11:00", room: "Amphi D", filiere: "DEMO", anneeEtude: 1, group: "", description: "Donnée de démonstration.", demo: true }],
    ["demo_x2", { title: "[DÉMO] Journée portes ouvertes", type: "EVENEMENT", date: iso(inDays(7)), start: "", end: "", room: "", filiere: "", anneeEtude: 0, group: "", description: "Événement fictif de démonstration.", demo: true }]
  ];
  exams.forEach(([id, data]) => {
    batch.set(db.collection("exams").doc(id), data, { merge: true });
  });

  // 4. FAQ (7 items)
  const faqItems = [
    ["demo_faq_1", { question: "Comment faire ma réinscription ?", answer: "La réinscription se fait sur le portail de la scolarité du 1er au 30 septembre.", topic: "inscription", validated: true, demo: true }],
    ["demo_faq_2", { question: "Où trouver mon emploi du temps ?", answer: "Dans l'onglet Emploi du temps. N'oubliez pas de sélectionner votre filière et votre groupe.", topic: "emploi_du_temps", validated: true, demo: true }],
    ["demo_faq_3", { question: "Comment m'inscrire à un événement ?", answer: "Rendez-vous dans la section Événements, sélectionnez l'événement souhaité et cliquez sur 'S'inscrire'.", topic: "evenements", validated: true, demo: true }],
    ["demo_faq_4", { question: "Comment utiliser le covoiturage ?", answer: "Consultez l'onglet Covoiturage pour trouver ou proposer un trajet entre étudiants.", topic: "administratif", validated: true, demo: true }],
    ["demo_faq_5", { question: "Comment contacter l'administration ?", answer: "Utilisez l'assistant IA ou consultez la liste des services administratifs.", topic: "administratif", validated: true, demo: true }],
    ["demo_faq_6", { question: "Quand sont les examens du semestre ?", answer: "Le calendrier des examens est affiché au secrétariat et dans l'application.", topic: "examens", validated: true, demo: true }],
    ["demo_faq_7", { question: "Comment justifier une absence ?", answer: "Déposez un certificat médical au secrétariat sous 48 h.", topic: "absences", validated: true, demo: true }]
  ];
  faqItems.forEach(([id, data]) => {
    batch.set(db.collection("faq").doc(id), data, { merge: true });
  });

  // 5. Rides (3 covoiturages)
  const ridesData = [
    {
      id: "demo_ride_1",
      driverId: student1Uid,
      driverName: "Étudiant 1 D.",
      driverFiliere: "DEMO",
      fromCity: "Paris",
      toCity: "Campus",
      departureAt: Timestamp.fromDate(inDays(1)),
      seats: 3,
      seatsLeft: 2,
      pendingCount: 0,
      contribution: 5,
      description: "Trajet quotidien matin",
      status: "OPEN",
      createdAt: Timestamp.now(),
      demo: true,
      privateDetails: { meetingPoint: "Place de la République", contact: "+33601020304" }
    },
    {
      id: "demo_ride_2",
      driverId: student2Uid,
      driverName: "Étudiant 2 D.",
      driverFiliere: "DEMO",
      fromCity: "Campus",
      toCity: "Lyon",
      departureAt: Timestamp.fromDate(inDays(4)),
      seats: 4,
      seatsLeft: 4,
      pendingCount: 0,
      contribution: 20,
      description: "Retour weekend Lyon",
      status: "OPEN",
      createdAt: Timestamp.now(),
      demo: true,
      privateDetails: { meetingPoint: "Parking principal", contact: "+33602030405" }
    },
    {
      id: "demo_ride_3",
      driverId: student3Uid,
      driverName: "Étudiant 3 D.",
      driverFiliere: "DEMO",
      fromCity: "Marseille",
      toCity: "Campus",
      departureAt: Timestamp.fromDate(inDays(6)),
      seats: 2,
      seatsLeft: 1,
      pendingCount: 0,
      contribution: 15,
      description: "Covoit sympa",
      status: "OPEN",
      createdAt: Timestamp.now(),
      demo: true,
      privateDetails: { meetingPoint: "Gare Saint-Charles", contact: "+33603040506" }
    }
  ];

  for (const r of ridesData) {
    const { privateDetails, ...rideDoc } = r;
    const rideRef = db.collection("rides").doc(r.id);
    batch.set(rideRef, rideDoc, { merge: true });

    const privRef = rideRef.collection("private").doc("contact");
    batch.set(privRef, privateDetails, { merge: true });
  }

  // 6. Conversations & Messages (2 conversations)
  const conversationsData = [
    {
      participants: [student1Uid, student2Uid],
      members: {
        [student1Uid]: { name: "Étudiant 1 Démo", photoUrl: "" },
        [student2Uid]: { name: "Étudiant 2 Démo", photoUrl: "" }
      },
      messages: [
        { senderId: student1Uid, text: "Salut ! Tu as révisé le cours de maths ?" },
        { senderId: student2Uid, text: "Salut oui, c'est assez corsé sur les intégrales !" },
        { senderId: student1Uid, text: "On se fait une session de révision ce soir ?" }
      ]
    },
    {
      participants: [student3Uid, student4Uid],
      members: {
        [student3Uid]: { name: "Étudiant 3 Démo", photoUrl: "" },
        [student4Uid]: { name: "Étudiant 4 Démo", photoUrl: "" }
      },
      messages: [
        { senderId: student3Uid, text: "Bonjour, tu participes au hackathon ?" },
        { senderId: student4Uid, text: "Oui carrément, on fait équipe ?" }
      ]
    }
  ];

  for (const cData of conversationsData) {
    const sortedParticipants = [...cData.participants].sort();
    const convId = sortedParticipants.join("_");
    const lastMsg = cData.messages[cData.messages.length - 1];

    const convRef = db.collection("conversations").doc(convId);
    batch.set(convRef, {
      id: convId,
      type: "PRIVATE",
      participants: sortedParticipants,
      members: cData.members,
      unread: { [sortedParticipants[0]]: 0, [sortedParticipants[1]]: 1 },
      lastMessageText: lastMsg.text,
      lastMessageSenderId: lastMsg.senderId,
      lastMessageAt: Timestamp.now(),
      createdBy: sortedParticipants[0],
      createdAt: Timestamp.now(),
      demo: true
    }, { merge: true });

    for (let i = 0; i < cData.messages.length; i++) {
      const msg = cData.messages[i];
      const msgRef = convRef.collection("messages").doc(`demo_msg_${convId}_${i + 1}`);
      batch.set(msgRef, {
        id: `demo_msg_${convId}_${i + 1}`,
        senderId: msg.senderId,
        text: msg.text,
        createdAt: Timestamp.now(),
        demo: true
      }, { merge: true });
    }
  }

  await batch.commit();

  console.log("\n=== DONNÉES DE DÉMO CRÉÉES AVEC SUCCÈS ===");
  console.log("Liste des comptes créés / mis à jour :");
  createdAccounts.forEach(acc => {
    console.log(` - Email : ${acc.email} | Rôle : ${acc.role} | Nom : ${acc.name} | Mot de passe : ${acc.password}`);
  });
  console.log("\nTous les comptes ont emailVerified = true. Vous pouvez vous connecter immédiatement.");

})().catch((e) => {
  console.error("Erreur lors du seeding :", e);
  process.exit(1);
});
