const express = require("express");
const cors = require("cors");
const admin = require("firebase-admin");

// Initialisation de Firebase Admin SDK
if (!admin.apps.length) {
  if (process.env.FIREBASE_SERVICE_ACCOUNT) {
    try {
      const serviceAccount = JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT);
      admin.initializeApp({
        credential: admin.credential.cert(serviceAccount),
      });
      console.log("Firebase Admin SDK initialisé avec succès.");
    } catch (e) {
      console.error("ERREUR : Impossible de parser FIREBASE_SERVICE_ACCOUNT.", e);
    }
  }
}

const app = express();
app.use(cors());
app.use(express.json({ limit: "10kb" }));

const adminController = require("./controllers/adminController");

app.get("/api/admin/dashboard", adminController.getDashboard);
app.post("/api/admin/users", adminController.listUsers);
app.post("/api/admin/role", adminController.setUserRole);
app.post("/api/admin/content", adminController.saveContent);
app.post("/api/admin/delete", adminController.deleteContent);
app.post("/api/admin/ride-overview", adminController.rideOverview);
app.post("/api/admin/event-attendance", adminController.eventAttendance);
app.get("/api/admin/audit", adminController.listAuditLogs);

app.get("/", (req, res) => {
  res.send("CampusConnect Admin Backend is running.");
});

// Mode local ou serveur persistant
if (process.env.NODE_ENV !== "production" && !process.env.VERCEL) {
  const PORT = process.env.PORT || 3000;
  app.listen(PORT, () => {
    console.log(`Serveur admin démarré sur le port ${PORT}`);
  });
}

// Export pour Vercel (Serverless)
module.exports = app;
