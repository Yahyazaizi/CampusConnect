// Messagerie privée : conversations à deux participants, résumé / non-lus et annuaire minimal.
//
//  directory/{uid}                          annuaire (nom, filière, année, photo) — écrit par le serveur uniquement
//  conversations/{uid1}_{uid2}              uids triés : une seule conversation par paire
//      participants [uid1, uid2], members {uid: {name, photoUrl}}, unread {uid: n},
//      lastMessageText / lastMessageSenderId / lastMessageAt, createdBy, createdAt
//  conversations/{id}/messages/{messageId}  senderId, text, createdAt (écrits par le client : règles Firestore)
//
// Les conversations ne sont créées QUE par openConversation (liste de participants contrôlée). La logique est
// injectée (db, horloge) pour être testée sans émulateur (voir test/chat.test.js).
const { HttpsError } = require("firebase-functions/v2/https");

const UID_RE = /^[A-Za-z0-9]{1,128}$/;   // pas de "_" : l'identifiant uid1_uid2 reste non ambigu
const PREVIEW_MAX = 120;
const TEXT_MAX = 2000;

/** Minuscules sans accents : identique à MessagingLogic.normalize côté Android (recherche par préfixe). */
function normalizeName(s) {
  return String(s || "").normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

/**
 * URL de photo acceptée dans l'annuaire (lisible par tous) : uniquement l'avatar Firebase Storage de CE compte.
 * Toute autre URL (suivi par pixel externe, texte injecté, avatar d'un autre) est remplacée par « ».
 */
function safePhotoUrl(url, uid) {
  if (typeof url !== "string" || url.length > 1000 || !uid || !UID_RE.test(uid)) return "";
  return new RegExp(`^https://firebasestorage\\.googleapis\\.com/v0/b/[A-Za-z0-9._-]+/o/profile_photos%2F${uid}%2Favatar\\.jpg(\\?[A-Za-z0-9=&._%-]*)?$`).test(url) ? url : "";
}

/** Entrée d'annuaire d'après un profil users/{uid}. Ni e-mail ni token. null = profil inutilisable. */
function directoryEntry(user, uid) {
  const u = user || {};
  const name = ([u.prenom, u.nom].filter(Boolean).join(" ") || u.name || "").trim().slice(0, 100);
  if (!name) return null;
  return {
    name, nameLower: normalizeName(name),
    filiere: String(u.filiere || "").slice(0, 40),
    anneeEtude: Number.isInteger(u.anneeEtude) ? u.anneeEtude : 0,
    photoUrl: safePhotoUrl(u.photoUrl, uid),
  };
}

function conversationId(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || !UID_RE.test(a) || !UID_RE.test(b)) {
    throw new HttpsError("invalid-argument", "Identifiant utilisateur invalide.");
  }
  if (a === b) throw new HttpsError("invalid-argument", "Tu ne peux pas écrire à toi-même.");
  return a < b ? `${a}_${b}` : `${b}_${a}`;
}

function makeChatHandlers(deps) {
  const { db, Timestamp, now } = deps;
  const ts = (ms) => Timestamp.fromMillis(ms);
  const convRef = (id) => db.doc(`conversations/${id}`);

  function requireUid(auth) {
    if (!auth || typeof auth.uid !== "string" || !auth.uid) throw new HttpsError("unauthenticated", "Connecte-toi pour continuer.");
    return auth.uid;
  }

  /** Crée ou ouvre la conversation avec data.otherUid. L'identité de l'appelant vient du jeton ; son nom, du serveur. */
  async function openConversation(auth, data, self = {}) {
    const uid = requireUid(auth);
    const otherUid = data?.otherUid;
    const id = conversationId(uid, otherUid);
    return db.runTransaction(async (tx) => {
      const convSnap = await tx.get(convRef(id));
      const otherSnap = await tx.get(db.doc(`directory/${otherUid}`));
      if (!otherSnap.exists) throw new HttpsError("not-found", "Utilisateur introuvable.");
      const o = otherSnap.data();
      const members = {
        [uid]: { name: self.name || "Étudiant", photoUrl: self.photoUrl || "" },
        [otherUid]: { name: o.name || "Étudiant", photoUrl: o.photoUrl || "" },
      };
      if (convSnap.exists) {
        const c = convSnap.data();
        if (!Array.isArray(c.participants) || !c.participants.includes(uid) || !c.participants.includes(otherUid)) {
          throw new HttpsError("failed-precondition", "Conversation incohérente.");
        }
        tx.update(convRef(id), { members });   // rafraîchit noms et avatars
        return { conversationId: id, created: false };
      }
      tx.set(convRef(id), {
        type: "PRIVATE", participants: [uid, otherUid].sort(), members,
        unread: { [uid]: 0, [otherUid]: 0 },
        lastMessageText: null, lastMessageSenderId: null, lastMessageAt: null,
        createdBy: uid, createdAt: ts(now()),
      });
      return { conversationId: id, created: true };
    });
  }

  /**
   * Déclenché à la création d'un message : met à jour le résumé et le non-lu du destinataire.
   * Idempotent (un message n'est compté qu'une fois, même si la fonction est rejouée) ; revérifie l'expéditeur :
   * un message dont l'expéditeur n'est pas participant (ou au texte invalide) est supprimé.
   */
  async function applyMessage(conversationIdArg, messageId) {
    const msgRef = db.doc(`conversations/${conversationIdArg}/messages/${messageId}`);
    return db.runTransaction(async (tx) => {
      const convSnap = await tx.get(convRef(conversationIdArg));
      const msgSnap = await tx.get(msgRef);
      if (!msgSnap.exists) return { status: "GONE" };
      const m = msgSnap.data();
      if (!convSnap.exists) { tx.delete(msgRef); return { status: "REJECTED" }; }
      const c = convSnap.data();
      const parts = Array.isArray(c.participants) ? c.participants : [];
      const textOk = typeof m.text === "string" && m.text.trim().length > 0 && m.text.length <= TEXT_MAX;
      if (parts.length !== 2 || !parts.includes(m.senderId) || !textOk) { tx.delete(msgRef); return { status: "REJECTED" }; }
      if (m.counted === true) return { status: "DUPLICATE" };
      const recipientId = parts.find((p) => p !== m.senderId);
      const unread = { ...(c.unread || {}) };
      unread[recipientId] = (Number.isFinite(unread[recipientId]) ? unread[recipientId] : 0) + 1;
      unread[m.senderId] = 0;   // l'expéditeur a forcément tout lu
      const at = m.createdAt || ts(now());
      const preview = m.text.trim().replace(/\s+/g, " ").slice(0, PREVIEW_MAX);
      tx.update(convRef(conversationIdArg), { lastMessageText: preview, lastMessageSenderId: m.senderId, lastMessageAt: at, unread });
      tx.update(msgRef, { counted: true });
      const senderName = c.members?.[m.senderId]?.name || "Nouveau message";
      return { status: "OK", recipientId, senderId: m.senderId, senderName, preview, conversationId: conversationIdArg };
    });
  }

  return { openConversation, applyMessage };
}

module.exports = {
  safePhotoUrl, makeChatHandlers, conversationId, directoryEntry, normalizeName, UID_RE, PREVIEW_MAX, TEXT_MAX };
