// Espace administrateur : statistiques réelles, rôles, suppressions et contenus administratifs, journal d'audit.
// RÈGLES :
//  * Le rôle est vérifié ICI à chaque appel, depuis le jeton (Custom Claim `role`), jamais depuis un paramètre client.
//  * Chaque opération sensible écrit son entrée de journal (adminAuditLogs) DANS LA MÊME TRANSACTION que la modification :
//    pas de modification sans trace. Le journal ne contient ni jeton, ni mot de passe, ni e-mail, ni contenu des documents.
//  * Aucune statistique n'est inventée : une valeur impossible à lire vaut null (« indisponible »), une lecture plafonnée est
//    signalée dans `partial`.
const { HttpsError } = require("firebase-functions/v2/https");

const ROLES = ["ETUDIANT", "ADMIN"];
const PAGE_DEFAULT = 20;
const PAGE_MAX = 50;
const STATS_CAP = 1000;
const ID_RE = /^[A-Za-z0-9_-]{1,128}$/;
const TOPICS = ["inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif"];
const SECRET_KEY = /token|secret|password|passwd|mot.?de.?passe|api.?key|fcm|authorization|credential|email|phone|contact/i;

const bad = (m) => new HttpsError("invalid-argument", m);
const ms = (v) => (v && typeof v.toMillis === "function" ? v.toMillis() : typeof v === "number" ? v : null);

function requireAdmin(auth) {
  if (!auth?.uid) throw new HttpsError("unauthenticated", "Connexion requise.");
  if (auth.token?.role !== "ADMIN") throw new HttpsError("permission-denied", "Réservé aux administrateurs.");
  return auth.uid;
}

/** Détails de journal : valeurs simples et courtes uniquement, jamais de champ sensible. */
function safeDetails(details) {
  const out = {};
  for (const [k, v] of Object.entries(details ?? {})) {
    if (SECRET_KEY.test(k)) continue;
    if (typeof v === "string") out[k] = v.slice(0, 120);
    else if (typeof v === "number" || typeof v === "boolean") out[k] = v;
  }
  return out;
}

const str = (v, label, { max, min = 0, required = false } = {}) => {
  if (v === undefined || v === null || v === "") {
    if (required) throw bad(`${label} : obligatoire.`);
    return undefined;
  }
  if (typeof v !== "string") throw bad(`${label} : texte attendu.`);
  const t = v.trim();
  if (required && t.length === 0) throw bad(`${label} : obligatoire.`);
  if (t.length < min || t.length > max) throw bad(`${label} : ${max} caractères maximum.`);
  return t.length ? t : undefined;
};

// Contenus administrés par callable (champs autorisés uniquement : tout autre champ est ignoré)
const CONTENT = {
  faq: {
    collection: "faq", label: "question",
    clean(d) {
      const out = { question: str(d.question, "Question", { max: 300, required: true }), answer: str(d.answer, "Réponse", { max: 2000, required: true }) };
      if (d.lang !== undefined && !["fr", "ar"].includes(d.lang)) throw bad("Langue : fr ou ar.");
      if (d.topic !== undefined && d.topic !== "" && !TOPICS.includes(d.topic)) throw bad("Thème inconnu.");
      if (d.categoryId !== undefined && d.categoryId !== "" && !ID_RE.test(String(d.categoryId))) throw bad("Catégorie invalide.");
      if (d.lang) out.lang = d.lang;
      if (d.topic) out.topic = d.topic;
      if (d.categoryId) out.categoryId = d.categoryId;
      return out;
    },
  },
  adminService: {
    collection: "adminServices", label: "name",
    clean(d) {
      const out = { name: str(d.name, "Nom", { max: 80, required: true }) };
      const nameAr = str(d.nameAr, "Nom (arabe)", { max: 80 }); if (nameAr) out.nameAr = nameAr;
      const email = str(d.email, "E-mail du service", { max: 120 });
      if (email) { if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) throw bad("E-mail du service invalide."); out.email = email; }
      const phone = str(d.phone, "Téléphone du service", { max: 30 });
      if (phone) { if (!/^[0-9+() .-]{4,30}$/.test(phone)) throw bad("Téléphone du service invalide."); out.phone = phone; }
      const hours = str(d.hours, "Horaires", { max: 80 }); if (hours) out.hours = hours;
      const location = str(d.location, "Lieu", { max: 120 }); if (location) out.location = location;
      const topics = d.topics ?? [];
      if (!Array.isArray(topics) || topics.length > 6 || topics.some((t) => !TOPICS.includes(t))) throw bad("Thèmes invalides.");
      out.topics = [...new Set(topics)];
      return out;
    },
  },
  category: {
    collection: "faqCategories", label: "name",
    clean(d) {
      const order = d.order ?? 0;
      if (!Number.isInteger(order) || order < 0 || order > 999) throw bad("Ordre : entier entre 0 et 999.");
      return { name: str(d.name, "Nom", { max: 40, required: true }), order };
    },
  },
};

// Suppressions : liste blanche + garde-fous
const DELETABLE = {
  announcements: { label: "title" },
  events: { label: "title", guard: (d) => (Number.isInteger(d.registeredCount) && d.registeredCount > 0 ? "Des étudiants sont inscrits : annule d'abord les inscriptions." : null) },
  schedule: { label: "course" },
  exams: { label: "course" },
  faq: { label: "question" },
  adminServices: { label: "name" },
  faqCategories: { label: "name", usedBy: { collection: "faq", field: "categoryId", message: "Des questions utilisent encore cette catégorie." } },
};

function makeAdminHandlers({ db, authSdk, Timestamp, now, pageQuery }) {
  const ts = (t) => Timestamp.fromMillis(t);

  /**
   * Rôle ADMIN exigé dans le jeton PUIS relu dans Firebase Auth : un jeton d'ID reste valide jusqu'à 1 h, donc un admin
   * rétrogradé ou un compte désactivé garderait sinon ses droits. Si Auth est injoignable, on refuse (fermé par défaut).
   */
  async function assertAdmin(auth) {
    const uid = requireAdmin(auth);
    let record;
    try { record = await authSdk.getUser(uid); } catch (e) { throw new HttpsError("unavailable", "Vérification des droits impossible, réessaie."); }
    if (record.disabled || record.customClaims?.role !== "ADMIN") throw new HttpsError("permission-denied", "Réservé aux administrateurs.");
    return uid;
  }
  const auditRef = () => db.collection("adminAuditLogs").doc();
  const logTx = (tx, uid, action, targetType, targetId, details) =>
    tx.set(auditRef(), { at: ts(now()), actorUid: uid, action, targetType, targetId: String(targetId ?? ""), details: safeDetails(details) });

  async function countDocs(col, filter) {
    const snap = await db.collection(col).limit(STATS_CAP).get();
    const docs = snap.docs.map((d) => d.data());
    return { total: filter ? docs.filter(filter).length : docs.length, partial: snap.size >= STATS_CAP, docs };
  }

  async function dashboard(auth) {
    await assertAdmin(auth);
    const t = now();
    const stats = {}; const unavailable = []; const partial = [];
    const safe = async (key, fn) => {
      try { const { value, isPartial } = await fn(); stats[key] = value; if (isPartial) partial.push(key); } catch (e) { stats[key] = null; unavailable.push(key); }
    };
    await safe("users", async () => { const r = await countDocs("users"); return { value: { total: r.total, admins: r.docs.filter((d) => d.role === "ADMIN").length }, isPartial: r.partial }; });
    await safe("announcements", async () => {
      const r = await countDocs("announcements");
      return { value: { total: r.total, urgent: r.docs.filter((d) => d.priority === "URGENTE").length, expired: r.docs.filter((d) => ms(d.expiresAt) !== null && ms(d.expiresAt) <= t).length }, isPartial: r.partial };
    });
    await safe("events", async () => {
      const r = await countDocs("events");
      return {
        value: { total: r.total, upcoming: r.docs.filter((d) => ms(d.date) !== null && ms(d.date) >= t).length, registrations: r.docs.reduce((s, d) => s + (Number.isInteger(d.registeredCount) ? d.registeredCount : 0), 0) },
        isPartial: r.partial,
      };
    });
    await safe("schedule", async () => { const c = await countDocs("schedule"); const e = await countDocs("exams"); return { value: { courses: c.total, exams: e.total }, isPartial: c.partial || e.partial }; });
    await safe("rides", async () => {
      const r = await countDocs("rides");
      const by = (s) => r.docs.filter((d) => d.status === s).length;
      return { value: { total: r.total, open: by("OPEN"), full: by("FULL"), completed: by("COMPLETED"), cancelled: by("CANCELLED"), pendingRequests: r.docs.reduce((s, d) => s + (Number.isInteger(d.pendingCount) ? d.pendingCount : 0), 0) }, isPartial: r.partial };
    });
    await safe("content", async () => {
      const f = await countDocs("faq"); const s = await countDocs("adminServices"); const c = await countDocs("faqCategories");
      return { value: { faq: f.total, services: s.total, categories: c.total }, isPartial: f.partial || s.partial || c.partial };
    });
    await safe("audit", async () => { const r = await countDocs("adminAuditLogs"); return { value: { total: r.total, last7Days: r.docs.filter((d) => ms(d.at) !== null && ms(d.at) >= t - 7 * 864e5).length }, isPartial: r.partial }; });
    return { generatedAt: t, stats, partial, unavailable };
  }

  /** Changement de rôle : seul un ADMIN peut l'appeler ; jamais sur soi-même pour se rétrograder ; trace obligatoire. */
  async function setUserRole(auth, data) {
    const actor = await assertAdmin(auth);
    const { uid, role } = data ?? {};
    if (typeof uid !== "string" || !ID_RE.test(uid) || !ROLES.includes(role)) throw bad("uid (string) et role (ETUDIANT | ADMIN) sont obligatoires.");
    if (uid === actor && role !== "ADMIN") throw new HttpsError("failed-precondition", "Tu ne peux pas retirer ton propre rôle administrateur.");
    let record;
    try { record = await authSdk.getUser(uid); } catch (e) { throw new HttpsError("not-found", "Utilisateur introuvable."); }
    const before = record.customClaims?.role === "ADMIN" ? "ADMIN" : "ETUDIANT";
    if (before === role) return { uid, role, changed: false };
    await authSdk.setCustomUserClaims(uid, { role });
    if (role !== "ADMIN" && typeof authSdk.revokeRefreshTokens === "function") await authSdk.revokeRefreshTokens(uid); // perte des droits immédiate
    await db.runTransaction(async (tx) => {
      tx.set(db.doc(`users/${uid}`), { role }, { merge: true });
      logTx(tx, actor, "ROLE_CHANGED", "user", uid, { from: before, to: role });
    });
    return { uid, role, changed: true };
  }

  async function deleteContent(auth, data) {
    const actor = await assertAdmin(auth);
    const { collection, id } = data ?? {};
    const rule = typeof collection === "string" && Object.hasOwn(DELETABLE, collection) ? DELETABLE[collection] : null;
    if (!rule || typeof id !== "string" || !ID_RE.test(id)) throw bad("Suppression non autorisée pour cette ressource.");
    return db.runTransaction(async (tx) => {
      const snap = await tx.get(db.doc(`${collection}/${id}`));
      let using = null;
      if (rule.usedBy) using = await tx.get(db.collection(rule.usedBy.collection).where(rule.usedBy.field, "==", id).limit(1));
      if (!snap.exists) throw new HttpsError("not-found", "Élément introuvable.");
      const d = snap.data();
      const blocked = rule.guard?.(d) ?? (using && !using.empty ? rule.usedBy.message : null);
      if (blocked) throw new HttpsError("failed-precondition", blocked);
      tx.delete(db.doc(`${collection}/${id}`));
      logTx(tx, actor, "CONTENT_DELETED", collection, id, { label: d[rule.label] ?? "" });
      return { deleted: true };
    });
  }

  async function saveContent(auth, data) {
    const actor = await assertAdmin(auth);
    const spec = typeof data?.kind === "string" && Object.hasOwn(CONTENT, data.kind) ? CONTENT[data.kind] : null;
    if (!spec) throw bad("Type de contenu inconnu.");
    const id = data.id ?? null;
    if (id !== null && (typeof id !== "string" || !ID_RE.test(id))) throw bad("Identifiant invalide.");
    const clean = spec.clean(data.data ?? {});
    return db.runTransaction(async (tx) => {
      const ref = id ? db.doc(`${spec.collection}/${id}`) : db.collection(spec.collection).doc();
      const old = id ? await tx.get(ref) : null;
      const catSnap = data.kind === "faq" && clean.categoryId ? await tx.get(db.doc(`faqCategories/${clean.categoryId}`)) : null;
      if (id && !old.exists) throw new HttpsError("not-found", "Élément introuvable.");
      if (catSnap && !catSnap.exists) throw bad("Catégorie introuvable.");
      const t = ts(now());
      const created = !id;
      tx.set(ref, created ? { ...clean, createdAt: t, createdBy: actor, updatedAt: t } : { ...old.data(), ...clean, updatedAt: t, updatedBy: actor });
      logTx(tx, actor, created ? "CONTENT_CREATED" : "CONTENT_UPDATED", spec.collection, ref.id, { label: clean[spec.label] ?? "" });
      return { id: ref.id, created };
    });
  }

  async function listUsers(auth, data) {
    await assertAdmin(auth);
    const size = Number.isInteger(data?.pageSize) && data.pageSize >= 1 ? Math.min(data.pageSize, PAGE_MAX) : PAGE_DEFAULT;
    const search = typeof data?.search === "string" ? data.search.trim().toLowerCase().slice(0, 60) : "";
    const after = typeof data?.after === "string" && data.after.length <= 200 ? data.after : null;
    const docs = await pageQuery({ collection: "users", orderBy: "email", prefix: search || null, after, limit: size });
    const users = docs.map((d) => ({
      uid: d.id, name: String(d.data().name ?? ""), email: String(d.data().email ?? ""), role: d.data().role === "ADMIN" ? "ADMIN" : "ETUDIANT", filiere: String(d.data().filiere ?? ""),
    }));
    return { users, next: docs.length === size ? users[users.length - 1].email : null };
  }

  /** Consultation des demandes d'un trajet : noms publics et statuts seulement (jamais contact, rendez-vous précis, uid). */
  async function rideOverview(auth, data) {
    const actor = await assertAdmin(auth);
    const rideId = data?.rideId;
    if (typeof rideId !== "string" || !ID_RE.test(rideId)) throw bad("Trajet invalide.");
    return db.runTransaction(async (tx) => {
      const ride = await tx.get(db.doc(`rides/${rideId}`));
      const reqs = await tx.get(db.collection(`rides/${rideId}/requests`));
      if (!ride.exists) throw new HttpsError("not-found", "Trajet introuvable.");
      const r = ride.data();
      logTx(tx, actor, "RIDE_REQUESTS_VIEWED", "rides", rideId, { requests: reqs.size });
      return {
        ride: { id: rideId, fromCity: r.fromCity ?? "", toCity: r.toCity ?? "", status: r.status ?? "", seats: r.seats ?? null, seatsLeft: r.seatsLeft ?? null, driverName: r.driverName ?? "" },
        requests: reqs.docs.map((q) => ({ passengerName: String(q.data().passengerName ?? ""), status: q.data().status ?? "", seats: q.data().seats ?? 1, createdAt: ms(q.data().createdAt) })),
      };
    });
  }

  async function eventAttendance(auth, data) {
    await assertAdmin(auth);
    const eventId = data?.eventId;
    if (typeof eventId !== "string" || !ID_RE.test(eventId)) throw bad("Événement invalide.");
    return db.runTransaction(async (tx) => {
      const ev = await tx.get(db.doc(`events/${eventId}`));
      const snap = await tx.get(db.collection(`events/${eventId}/registrations`));
      if (!ev.exists) throw new HttpsError("not-found", "Événement introuvable.");
      const regs = snap.docs.slice(0, STATS_CAP).map((d) => d.data());
      const attended = regs.filter((r) => r.attendedAt).length;
      const cancelled = regs.filter((r) => r.status === "CANCELLED").length;
      const active = regs.length - cancelled;
      return { registered: active, attended, cancelled, notYetPresent: Math.max(0, active - attended), rate: active > 0 ? attended / active : null, partial: snap.size > STATS_CAP };
    });
  }

  return { dashboard, setUserRole, deleteContent, saveContent, listUsers, rideOverview, eventAttendance };
}

/** Pagination réelle par curseur (e-mail) avec recherche par préfixe. */
function makePageQuery(db) {
  return async ({ collection, orderBy, prefix, after, limit }) => {
    let q = db.collection(collection).orderBy(orderBy);
    if (prefix) q = q.where(orderBy, ">=", prefix).where(orderBy, "<=", prefix + "\uf8ff");
    if (after) q = q.startAfter(after);
    return (await q.limit(limit).get()).docs;
  };
}

module.exports = { makeAdminHandlers, makePageQuery, requireAdmin, safeDetails, DELETABLE, CONTENT, ROLES, PAGE_MAX, STATS_CAP, TOPICS };
