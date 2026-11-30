// Mini Firestore en mémoire pour tester les transactions SANS émulateur.
// Reproduit les règles qui comptent ici :
//  * toutes les lectures d'une transaction AVANT les écritures (sinon Firestore lève une erreur) ;
//  * verrouillage optimiste : si un document lu a changé avant le commit, la transaction est rejouée.
// Limite : ce n'est pas Firestore. Les règles de sécurité sont testées à part (firestore-tests, émulateur).
class Timestamp {
  constructor(ms) { this.ms = ms; }
  static fromMillis(ms) { return new Timestamp(ms); }
  toMillis() { return this.ms; }
}

// structuredClone perdrait la classe Timestamp (donc toMillis) : clonage maison, Timestamp immuable partagé.
function clone(v) {
  if (v instanceof Timestamp) return v;
  if (Array.isArray(v)) return v.map(clone);
  if (v && typeof v === "object") return Object.fromEntries(Object.entries(v).map(([k, x]) => [k, clone(x)]));
  return v;
}

class FakeFirestore {
  constructor() { this.docs = new Map(); this.versions = new Map(); }

  collection(path) { return new CollectionRef(this, path); }
  doc(path) { return new DocRef(this, path); }

  // --- accès direct pour les tests ---
  seed(path, data) { this._write(path, clone(data)); }
  get(path) { return this.docs.has(path) ? this.docs.get(path) : undefined; }
  list(prefix) { return [...this.docs.keys()].filter((k) => k.startsWith(prefix)); }
  _write(path, data) {
    this.docs.set(path, data);
    this.versions.set(path, (this.versions.get(path) || 0) + 1);
    const col = `col:${path.slice(0, path.lastIndexOf("/"))}`;           // version de la collection parente (protège les requêtes)
    this.versions.set(col, (this.versions.get(col) || 0) + 1);
  }
  _touch(path) {
    this.versions.set(path, (this.versions.get(path) || 0) + 1);
    const col = `col:${path.slice(0, path.lastIndexOf("/"))}`;
    this.versions.set(col, (this.versions.get(col) || 0) + 1);
  }
  _query(path, filters, lim) {
    let docs = [...this.docs.keys()]
      .filter((k) => k.startsWith(`${path}/`) && !k.slice(path.length + 1).includes("/"))
      .map((k) => ({ id: k.split("/").pop(), ref: new DocRef(this, k), _data: this.docs.get(k) }))
      .filter((d) => filters.every(([f, op, v]) => (op === "in" ? v.includes(d._data[f]) : d._data[f] === v)));
    if (lim) docs = docs.slice(0, lim);
    return docs.map((d) => ({ id: d.id, ref: d.ref, exists: true, data: () => clone(d._data) }));
  }

  async runTransaction(fn) {
    for (let attempt = 0; attempt < 25; attempt++) {
      const tx = new Tx(this);
      const result = await fn(tx);
      if (tx.reads.every(([p, v]) => (this.versions.get(p) || 0) === v)) {   // commit atomique (synchrone)
        for (const w of tx.writes) w();
        return result;
      }
    }
    throw new Error("transaction: trop de conflits");
  }
}

let autoId = 0;
class QueryRef {
  constructor(db, path, filters = [], lim = 0) { this.db = db; this.path = path; this.filters = filters; this.lim = lim; }
  where(f, op, v) { return new QueryRef(this.db, this.path, [...this.filters, [f, op, v]], this.lim); }
  limit(n) { return new QueryRef(this.db, this.path, this.filters, n); }
  async get() { const docs = this.db._query(this.path, this.filters, this.lim); return { docs, size: docs.length, empty: docs.length === 0 }; }
}
class CollectionRef extends QueryRef {
  constructor(db, path) { super(db, path); }
  doc(id) { return new DocRef(this.db, `${this.path}/${id ?? `auto${String(++autoId).padStart(6, "0")}`}`); }
}

class DocRef {
  constructor(db, path) { this.db = db; this.path = path; this.id = path.split("/").pop(); }
  collection(name) { return new CollectionRef(this.db, `${this.path}/${name}`); }
}

class Tx {
  constructor(db) { this.db = db; this.reads = []; this.writes = []; this.hasWritten = false; }
  async get(ref) {
    if (this.hasWritten) throw new Error("Firestore transactions require all reads to be executed before all writes.");
    await new Promise((r) => setImmediate(r));   // laisse d'autres transactions s'intercaler
    if (ref instanceof QueryRef) {
      this.reads.push([`col:${ref.path}`, this.db.versions.get(`col:${ref.path}`) || 0]);
      const docs = this.db._query(ref.path, ref.filters, ref.lim);
      return { docs, size: docs.length, empty: docs.length === 0 };
    }
    this.reads.push([ref.path, this.db.versions.get(ref.path) || 0]);
    const data = this.db.docs.get(ref.path);
    return { exists: data !== undefined, id: ref.id, data: () => (data === undefined ? undefined : clone(data)) };
  }
  set(ref, data, opts) { this.hasWritten = true; this.writes.push(() => this.db._write(ref.path, clone(opts?.merge ? { ...(this.db.docs.get(ref.path) ?? {}), ...data } : data))); return this; }
  delete(ref) {
    this.hasWritten = true;
    this.writes.push(() => { this.db.docs.delete(ref.path); this.db._touch(ref.path); });
    return this;
  }
  update(ref, patch) {
    if (!patch || Object.keys(patch).length === 0) throw new Error("Update() requires at least one field (comme Firestore)");
    this.hasWritten = true;
    const self = this;
    this.writes.push(() => {
      const cur = self.db.docs.get(ref.path);
      if (cur === undefined) throw new Error(`update sur un document inexistant : ${ref.path}`);
      self.db._write(ref.path, { ...cur, ...clone(patch) });
    });
    return this;
  }
}

module.exports = { FakeFirestore, Timestamp };
