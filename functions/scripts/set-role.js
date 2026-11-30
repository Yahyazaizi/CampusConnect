// Attribue un rôle (Custom Claim) à un utilisateur. Sert à créer le PREMIER administrateur.
//
// Usage (depuis le dossier functions/, après « npm install ») :
//   GOOGLE_APPLICATION_CREDENTIALS=/chemin/cle-service.json node scripts/set-role.js <email|uid> <ETUDIANT|ADMIN>
//
// La clé de compte de service (Console Firebase > Paramètres > Comptes de service) donne tous les droits :
// ne la versionne jamais et supprime-la après usage.
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore } = require("firebase-admin/firestore");

const [target, role] = process.argv.slice(2);
if (!target || !["ETUDIANT", "ADMIN"].includes(role)) {
  console.error("Usage: node scripts/set-role.js <email|uid> <ETUDIANT|ADMIN>");
  process.exit(1);
}

(async () => {
  initializeApp();
  const auth = getAuth();
  const user = target.includes("@") ? await auth.getUserByEmail(target) : await auth.getUser(target);
  await auth.setCustomUserClaims(user.uid, { role });
  await getFirestore().collection("users").doc(user.uid).set({ role }, { merge: true });
  console.log(`OK : ${user.email ?? user.uid} (${user.uid}) -> ${role}. L'utilisateur doit se reconnecter ou actualiser son jeton.`);
})().catch((e) => {
  console.error(e.message);
  process.exit(1);
});
