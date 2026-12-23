const admin = require("firebase-admin");

const ROLES = ["ETUDIANT", "ADMIN"];
const PAGE_DEFAULT = 20;
const PAGE_MAX = 50;
const STATS_CAP = 1000;
const ID_RE = /^[A-Za-z0-9_-]{1,128}$/;
const TOPICS = ["inscription", "emploi_du_temps", "absences", "examens", "evenements", "administratif"];
const SECRET_KEY = /token|secret|password|passwd|mot.?de.?passe|api.?key|fcm|authorization|credential|email|phone|contact/i;

const bad = (msg) => {
  const err = new Error(msg);
  err.code = "INVALID_ARGUMENT";
  return err;
};

const notFound = (msg) => {
  const err = new Error(msg);
  err.code = "NOT_FOUND";
  return err;
};

const permissionDenied = (msg) => {
  const err = new Error(msg);
  err.code = "PERMISSION_DENIED";
  return err;
};

const failedPrecondition = (msg) => {
  const err = new Error(msg);
  err.code = "FAILED_PRECONDITION";
  return err;
};

const ms = (v) => (v && typeof v.toMillis === "function" ? v.toMillis() : typeof v === "number" ? v : null);

async function assertAdmin(req) {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw permissionDenied("Connexion requise.");
  }
  const token = authHeader.split("Bearer ")[1];
  let decodedToken;
  try {
    decodedToken = await admin.auth().verifyIdToken(token, true);
  } catch (e) {
    throw permissionDenied("Session expirée ou jeton révoqué.");
  }

  const uid = decodedToken.uid;
  let record;
  try {
    record = await admin.auth().getUser(uid);
  } catch (e) {
    throw permissionDenied("Vérification des droits impossible.");
  }

  if (record.disabled || record.customClaims?.role !== "ADMIN") {
    throw permissionDenied("Réservé aux administrateurs.");
  }
  return uid;
}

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

const DELETABLE = {
  announcements: { label: "title" },
  events: { label: "title", guard: (d) => (Number.isInteger(d.registeredCount) && d.registeredCount > 0 ? "Des étudiants sont inscrits : annule d'abord les inscriptions." : null) },
  schedule: { label: "course" },
  exams: { label: "course" },
  faq: { label: "question" },
  adminServices: { label: "name" },
  faqCategories: { label: "name", usedBy: { collection: "faq", field: "categoryId", message: "Des questions utilisent encore cette catégorie." } },
};

const db = admin.firestore();
const authSdk = admin.auth();
const Timestamp = admin.firestore.Timestamp;
const now = () => Date.now();
const ts = (t) => Timestamp.fromMillis(t);
const auditRef = () => db.collection("adminAuditLogs").doc();
const logTx = (tx, uid, action, targetType, targetId, details) =>
  tx.set(auditRef(), { at: ts(now()), actorUid: uid, action, targetType, targetId: String(targetId ?? ""), details: safeDetails(details) });

async function countDocs(col, filter) {
  const snap = await db.collection(col).limit(STATS_CAP).get();
  const docs = snap.docs.map((d) => d.data());
  return { total: filter ? docs.filter(filter).length : docs.length, partial: snap.size >= STATS_CAP, docs };
}

async function getDashboard(req, res) {
  try {
    await assertAdmin(req);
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
    res.json({ generatedAt: t, stats, partial, unavailable });
  } catch (e) {
    res.status(403).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function listUsers(req, res) {
  try {
    const actor = await assertAdmin(req);
    const data = req.body ?? {};
    const size = Number.isInteger(data.pageSize) && data.pageSize >= 1 ? Math.min(data.pageSize, PAGE_MAX) : PAGE_DEFAULT;
    const search = typeof data.search === "string" ? data.search.trim().toLowerCase().slice(0, 60) : "";
    const after = typeof data.after === "string" && data.after.length <= 200 ? data.after : null;

    let q = db.collection("users").orderBy("email");
    if (search) q = q.where("email", ">=", search).where("email", "<=", search + "\uf8ff");
    if (after) q = q.startAfter(after);
    const snap = await q.limit(size).get();
    const docs = snap.docs;

    const users = docs.map((d) => ({
      uid: d.id, name: String(d.data().name ?? ""), email: String(d.data().email ?? ""), role: d.data().role === "ADMIN" ? "ADMIN" : "ETUDIANT", filiere: String(d.data().filiere ?? ""),
    }));
    res.json({ users, next: docs.length === size ? users[users.length - 1].email : null });
  } catch (e) {
    res.status(403).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function setUserRole(req, res) {
  try {
    const actor = await assertAdmin(req);
    const { uid, role } = req.body ?? {};
    if (typeof uid !== "string" || !ID_RE.test(uid) || !ROLES.includes(role)) {
      throw bad("uid (string) et role (ETUDIANT | ADMIN) sont obligatoires.");
    }
    if (uid === actor && role !== "ADMIN") {
      throw failedPrecondition("Tu ne peux pas retirer ton propre rôle administrateur.");
    }
    let record;
    try { record = await authSdk.getUser(uid); } catch (e) { throw notFound("Utilisateur introuvable."); }
    const before = record.customClaims?.role === "ADMIN" ? "ADMIN" : "ETUDIANT";
    if (before === role) {
      return res.json({ uid, role, changed: false });
    }
    const claims = { ...(record.customClaims || {}), role };
    await authSdk.setCustomUserClaims(uid, claims);
    if (role !== "ADMIN" && typeof authSdk.revokeRefreshTokens === "function") {
      await authSdk.revokeRefreshTokens(uid);
    }
    await db.runTransaction(async (tx) => {
      tx.set(db.doc(`users/${uid}`), { role }, { merge: true });
      logTx(tx, actor, "ROLE_CHANGED", "user", uid, { from: before, to: role });
    });
    res.json({ uid, role, changed: true });
  } catch (e) {
    const status = e.code === "NOT_FOUND" ? 404 : e.code === "FAILED_PRECONDITION" ? 400 : 403;
    res.status(status).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function deleteContent(req, res) {
  try {
    const actor = await assertAdmin(req);
    const { collection, id } = req.body ?? {};
    const rule = typeof collection === "string" && Object.hasOwn(DELETABLE, collection) ? DELETABLE[collection] : null;
    if (!rule || typeof id !== "string" || !ID_RE.test(id)) {
      throw bad("Suppression non autorisée pour cette ressource.");
    }
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(db.doc(`${collection}/${id}`));
      let using = null;
      if (rule.usedBy) using = await tx.get(db.collection(rule.usedBy.collection).where(rule.usedBy.field, "==", id).limit(1));
      if (!snap.exists) throw notFound("Élément introuvable.");
      const d = snap.data();
      const blocked = rule.guard?.(d) ?? (using && !using.empty ? rule.usedBy.message : null);
      if (blocked) throw failedPrecondition(blocked);
      tx.delete(db.doc(`${collection}/${id}`));
      logTx(tx, actor, "CONTENT_DELETED", collection, id, { label: d[rule.label] ?? "" });
    });
    res.json({ deleted: true });
  } catch (e) {
    const status = e.code === "NOT_FOUND" ? 404 : e.code === "FAILED_PRECONDITION" ? 400 : 403;
    res.status(status).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function saveContent(req, res) {
  try {
    const actor = await assertAdmin(req);
    const data = req.body ?? {};
    const spec = typeof data.kind === "string" && Object.hasOwn(CONTENT, data.kind) ? CONTENT[data.kind] : null;
    if (!spec) throw bad("Type de contenu inconnu.");
    const id = data.id ?? null;
    if (id !== null && (typeof id !== "string" || !ID_RE.test(id))) throw bad("Identifiant invalide.");
    const clean = spec.clean(data.data ?? {});
    const result = await db.runTransaction(async (tx) => {
      const ref = id ? db.doc(`${spec.collection}/${id}`) : db.collection(spec.collection).doc();
      const old = id ? await tx.get(ref) : null;
      const catSnap = data.kind === "faq" && clean.categoryId ? await tx.get(db.doc(`faqCategories/${clean.categoryId}`)) : null;
      if (id && !old.exists) throw notFound("Élément introuvable.");
      if (catSnap && !catSnap.exists) throw bad("Catégorie introuvable.");
      const t = ts(now());
      const created = !id;
      tx.set(ref, created ? { ...clean, createdAt: t, createdBy: actor, updatedAt: t } : { ...old.data(), ...clean, updatedAt: t, updatedBy: actor });
      logTx(tx, actor, created ? "CONTENT_CREATED" : "CONTENT_UPDATED", spec.collection, ref.id, { label: clean[spec.label] ?? "" });
      return { id: ref.id, created };
    });
    res.json(result);
  } catch (e) {
    const status = e.code === "NOT_FOUND" ? 404 : 403;
    res.status(status).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function rideOverview(req, res) {
  try {
    const actor = await assertAdmin(req);
    const rideId = req.body?.rideId;
    if (typeof rideId !== "string" || !ID_RE.test(rideId)) throw bad("Trajet invalide.");
    const result = await db.runTransaction(async (tx) => {
      const ride = await tx.get(db.doc(`rides/${rideId}`));
      const reqs = await tx.get(db.collection(`rides/${rideId}/requests`));
      if (!ride.exists) throw notFound("Trajet introuvable.");
      const r = ride.data();
      logTx(tx, actor, "RIDE_REQUESTS_VIEWED", "rides", rideId, { requests: reqs.size });
      return {
        ride: { id: rideId, fromCity: r.fromCity ?? "", toCity: r.toCity ?? "", status: r.status ?? "", seats: r.seats ?? null, seatsLeft: r.seatsLeft ?? null, driverName: r.driverName ?? "" },
        requests: reqs.docs.map((q) => ({ passengerName: String(q.data().passengerName ?? ""), status: q.data().status ?? "", seats: q.data().seats ?? 1, createdAt: ms(q.data().createdAt) })),
      };
    });
    res.json(result);
  } catch (e) {
    const status = e.code === "NOT_FOUND" ? 404 : 403;
    res.status(status).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function eventAttendance(req, res) {
  try {
    await assertAdmin(req);
    const eventId = req.body?.eventId;
    if (typeof eventId !== "string" || !ID_RE.test(eventId)) throw bad("Événement invalide.");
    const result = await db.runTransaction(async (tx) => {
      const ev = await tx.get(db.doc(`events/${eventId}`));
      const snap = await tx.get(db.collection(`events/${eventId}/registrations`));
      if (!ev.exists) throw notFound("Événement introuvable.");
      const regs = snap.docs.slice(0, STATS_CAP).map((d) => d.data());
      const attended = regs.filter((r) => r.attendedAt).length;
      const cancelled = regs.filter((r) => r.status === "CANCELLED").length;
      const active = regs.length - cancelled;
      return { registered: active, attended, cancelled, notYetPresent: Math.max(0, active - attended), rate: active > 0 ? attended / active : null, partial: snap.size > STATS_CAP };
    });
    res.json(result);
  } catch (e) {
    const status = e.code === "NOT_FOUND" ? 404 : 403;
    res.status(status).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

async function listAuditLogs(req, res) {
  try {
    await assertAdmin(req);
    const cursorMs = req.query.cursor ? Number(req.query.cursor) : null;
    const size = 25;
    let q = db.collection("adminAuditLogs").orderBy("at", "desc");
    if (cursorMs && !isNaN(cursorMs)) {
      q = q.startAfter(Timestamp.fromMillis(cursorMs));
    }
    const snap = await q.limit(size).get();
    const docs = snap.docs;
    const entries = docs.map((d) => ({
      id: d.id,
      at: ms(d.data().at),
      actorUid: d.data().actorUid ?? "",
      action: d.data().action ?? "",
      targetType: d.data().targetType ?? "",
      targetId: d.data().targetId ?? "",
      details: d.data().details ?? {},
    }));
    const last = docs.length > 0 ? ms(docs[docs.length - 1].data().at) : null;
    res.json({ entries, cursor: last, hasMore: docs.length === size });
  } catch (e) {
    res.status(403).json({ error: e.message, code: e.code || "PERMISSION_DENIED" });
  }
}

module.exports = {
  getDashboard,
  listUsers,
  setUserRole,
  deleteContent,
  saveContent,
  rideOverview,
  eventAttendance,
  listAuditLogs,
};
