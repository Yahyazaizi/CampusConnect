"use strict";

// Firestore en mémoire, juste assez fidèle pour tester la logique transactionnelle sans émulateur.
// Comportements reproduits :
//  - transactions optimistes : si un document lu a changé avant la validation, la transaction est rejouée (5 essais, comme Firestore) ;
//  - « toutes les lectures avant toutes les écritures » (sinon erreur, comme Firestore) ;
//  - update() d'un document inexistant = erreur ; set(..., { merge: true }) le crée ;
//  - chaque lecture transactionnelle cède la main (setImmediate) : deux transactions lancées ensemble s'entrelacent vraiment.

const crypto = require("node:crypto");

const tick = () => new Promise((resolve) => setImmediate(resolve));

// Copie profonde des objets simples et tableaux ; les autres valeurs (Timestamp…) sont immuables et gardées telles quelles
function clone(v) {
  if (Array.isArray(v)) return v.map(clone);
  if (v && Object.getPrototypeOf(v) === Object.prototype) {
    return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, clone(x)]));
  }
  return v;
}

class DocRef {
  constructor(db, path) {
    this.db = db;
    this.path = path;
    this.id = path.split("/").pop();
  }
  collection(name) { return new CollectionRef(this.db, `${this.path}/${name}`); }
  async get() { return this.db._snapshot(this); }
  async set(data, opts) { this.db._commit([{ op: "set", ref: this, data: clone(data), merge: !!opts?.merge }]); }
  async update(data) { this.db._commit([{ op: "update", ref: this, data: clone(data) }]); }
}

class CollectionRef {
  constructor(db, path) { this.db = db; this.path = path; }
  doc(id = crypto.randomBytes(10).toString("hex")) { return new DocRef(this.db, `${this.path}/${id}`); }
}

class Tx {
  constructor(db) {
    this.db = db;
    this.reads = new Map(); // chemin -> version au moment de la lecture
    this.writes = [];
  }
  async get(ref) {
    if (this.writes.length > 0) {
      throw new Error("Firestore transactions require all reads to be executed before all writes.");
    }
    await tick();
    const entry = this.db.docs.get(ref.path);
    if (!this.reads.has(ref.path)) this.reads.set(ref.path, entry ? entry.version : 0);
    return this.db._snapshot(ref);
  }
  set(ref, data, opts) { this.writes.push({ op: "set", ref, data: clone(data), merge: !!opts?.merge }); return this; }
  update(ref, data) { this.writes.push({ op: "update", ref, data: clone(data) }); return this; }
}

class FakeFirestore {
  constructor() {
    this.docs = new Map(); // chemin -> { data, version }
    this.clock = 0;
    this.stats = { commits: 0, retries: 0 };
  }

  collection(name) { return new CollectionRef(this, name); }

  _snapshot(ref) {
    const entry = this.docs.get(ref.path);
    return { id: ref.id, ref, exists: !!entry, data: () => (entry ? clone(entry.data) : undefined) };
  }

  // Applique un lot d'écritures de façon atomique (tout ou rien)
  _commit(writes) {
    const staged = new Map(this.docs);
    for (const w of writes) {
      const current = staged.get(w.ref.path);
      if (w.op === "update") {
        if (!current) throw new Error(`NOT_FOUND: No document to update: ${w.ref.path}`);
        staged.set(w.ref.path, { data: { ...current.data, ...w.data }, version: ++this.clock });
      } else {
        const base = w.merge && current ? current.data : {};
        staged.set(w.ref.path, { data: { ...base, ...w.data }, version: ++this.clock });
      }
    }
    this.docs = staged;
    this.stats.commits++;
  }

  async runTransaction(fn, { maxAttempts = 5 } = {}) {
    for (let attempt = 0; attempt < maxAttempts; attempt++) {
      const tx = new Tx(this);
      const result = await fn(tx); // une exception annule la transaction : aucune écriture appliquée
      const conflict = [...tx.reads].some(([path, v]) => (this.docs.get(path)?.version ?? 0) !== v);
      if (conflict) {
        this.stats.retries++;
        continue;
      }
      if (tx.writes.length > 0) this._commit(tx.writes);
      return result;
    }
    throw new Error("ABORTED: too much contention on these documents.");
  }

  // --- Aides de test ---
  data(path) { const e = this.docs.get(path); return e ? clone(e.data) : undefined; }
  paths(prefix = "") { return [...this.docs.keys()].filter((p) => p.startsWith(prefix)).sort(); }
  /** Photographie complète de la base (pour vérifier qu'un refus n'a rien écrit). */
  dump() { return JSON.stringify([...this.docs.entries()].map(([p, e]) => [p, e.version, e.data]).sort()); }
}

module.exports = { FakeFirestore };
