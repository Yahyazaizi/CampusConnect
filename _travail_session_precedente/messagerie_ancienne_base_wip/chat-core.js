'use strict';
/**
 * Coeur des conversations privées. Aucune dépendance Firebase : db / now / newId / hash / notify sont injectés
 * (voir index.js pour la version réelle, test/fake-firestore.js pour les tests).
 *
 * Modèle (les clients ne peuvent RIEN écrire : tout passe par ces fonctions) :
 *  conversations/{convId}                 participants[] (2 uid triés, fixés à la création), résumé du dernier message,
 *                                         unread{uid: n}, createdBy. convId = "d_" + sha256(uid1 + "\n" + uid2) : une seule
 *                                         conversation par paire, même identifiant quel que soit celui qui l'ouvre.
 *  conversations/{convId}/messages/{id}   senderId (= uid authentifié, jamais fourni par le client), text, createdAt (serveur)
 *  publicProfiles/{uid}                   annuaire minimal : « Prénom N. », filière, photo, searchName (copie de users)
 * Les messages privés ne sont JAMAIS écrits ailleurs (ni dans rooms/, ni dans publicProfiles/).
 */
const { AppError } = require('./events-core');
const { publicName, normalizeCity } = require('./rides-core');

const LIMITS = Object.freeze({ TEXT_MAX: 1000, PREVIEW_MAX: 120, FILIERE_MAX: 40, PHOTO_URL_MAX: 1000 });

const ID_RE = /^[A-Za-z0-9_-]{1,128}$/;
const CLIENT_ID_RE = /^[A-Za-z0-9_-]{8,64}$/;
const CONV_ID_RE = /^d_[0-9a-f]{32}$/;
// Caractères de contrôle interdits (on garde la tabulation et le retour à la ligne)
const CONTROL_RE = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/;

const requireAuth = (uid) => { if (!uid || typeof uid !== 'string') throw new AppError('unauthenticated', 'Connexion requise.'); };
const requireUid = (uid) => { if (typeof uid !== 'string' || !ID_RE.test(uid)) throw new AppError('invalid-argument', 'Utilisateur invalide.'); };
const requireConvId = (id) => { if (typeof id !== 'string' || !CONV_ID_RE.test(id)) throw new AppError('invalid-argument', 'Conversation invalide.'); };

function cleanText(value) {
  if (typeof value !== 'string') throw new AppError('invalid-argument', 'Message : texte attendu.');
  const text = value.replace(/\r\n/g, '\n').trim();
  if (text.length === 0) throw new AppError('invalid-argument', 'Le message est vide.');
  if ([...text].length > LIMITS.TEXT_MAX) throw new AppError('invalid-argument', `Message trop long (${LIMITS.TEXT_MAX} caractères maximum).`);
  if (CONTROL_RE.test(text)) throw new AppError('invalid-argument', 'Le message contient des caractères non autorisés.');
  return text;
}

/** Aperçu d'une ligne pour la liste des conversations et la notification. */
function preview(text) {
  const oneLine = text.replace(/\s+/g, ' ').trim();
  const chars = [...oneLine];
  return chars.length > LIMITS.PREVIEW_MAX ? chars.slice(0, LIMITS.PREVIEW_MAX - 1).join('') + '…' : oneLine;
}

/** Annuaire minimal copié depuis users/{uid} : jamais d'e-mail, de nom complet, de rôle ni de token FCM. */
function buildPublicProfile(user) {
  const u = user || {};
  const displayName = publicName(u);
  const photo = typeof u.photoUrl === 'string' && /^https:\/\//.test(u.photoUrl) ? u.photoUrl.slice(0, LIMITS.PHOTO_URL_MAX) : '';
  return {
    displayName,
    filiere: String(u.filiere ?? '').trim().slice(0, LIMITS.FILIERE_MAX),
    photoUrl: photo,
    searchName: normalizeCity(displayName),
  };
}

/** Évite de réécrire l'annuaire quand seul fcmToken (ou un autre champ privé) change. */
function shouldSyncPublicProfile(before, after) {
  if (!after) return false;
  if (!before) return true;
  const a = buildPublicProfile(before);
  const b = buildPublicProfile(after);
  return a.displayName !== b.displayName || a.filiere !== b.filiere || a.photoUrl !== b.photoUrl;
}

function createChatService({ db, now, newId, hash, notify = async () => {} }) {
  const convRef = (id) => db.doc(`conversations/${id}`);
  const msgRef = (id, mid) => db.doc(`conversations/${id}/messages/${mid}`);
  const conversationIdFor = (a, b) => 'd_' + hash([a, b].sort().join('\n')).slice(0, 32);

  const isParticipant = (snap, uid) =>
    snap.exists && Array.isArray(snap.data().participants) && snap.data().participants.includes(uid);
  // Même erreur pour « n'existe pas » et « pas participant » : aucun moyen de deviner l'existence d'une conversation.
  const denied = () => new AppError('permission-denied', 'Conversation inaccessible.');

  /** Crée la conversation privée avec [otherUid] si elle n'existe pas, sinon la retrouve. */
  async function openConversation({ uid, otherUid }) {
    requireAuth(uid); requireUid(otherUid);
    if (uid === otherUid) throw new AppError('invalid-argument', 'Tu ne peux pas écrire à toi-même.');
    const id = conversationIdFor(uid, otherUid);
    return db.runTransaction(async (tx) => {
      const cSnap = await tx.get(convRef(id));
      const uSnap = await tx.get(db.doc(`users/${otherUid}`));
      if (cSnap.exists) return { conversationId: id, created: false };
      if (!uSnap.exists) throw new AppError('not-found', 'Utilisateur introuvable.');
      const t = now();
      tx.set(convRef(id), {
        type: 'DIRECT', participants: [uid, otherUid].sort(), createdBy: uid,
        lastMessageText: '', lastMessageAt: null, lastSenderId: '',
        unread: { [uid]: 0, [otherUid]: 0 }, createdAt: t, updatedAt: t,
      });
      return { conversationId: id, created: true };
    });
  }

  /**
   * Envoie un message. L'expéditeur est TOUJOURS l'uid authentifié (aucun paramètre senderId n'existe).
   * clientId (facultatif) rend l'envoi idempotent : un renvoi après erreur réseau ne crée pas de doublon.
   */
  async function sendMessage({ uid, senderName, conversationId, text, clientId }) {
    requireAuth(uid); requireConvId(conversationId);
    const clean = cleanText(text);
    if (clientId !== undefined && clientId !== null && (typeof clientId !== 'string' || !CLIENT_ID_RE.test(clientId))) {
      throw new AppError('invalid-argument', 'Identifiant de message invalide.');
    }
    // L'identifiant dépend de l'expéditeur : un autre participant ne peut pas « réserver » le clientId de quelqu'un.
    const messageId = clientId ? 'm_' + hash(`${uid}:${clientId}`).slice(0, 32) : newId();
    const sent = await db.runTransaction(async (tx) => {
      const cSnap = await tx.get(convRef(conversationId));
      const mSnap = await tx.get(msgRef(conversationId, messageId));
      if (!isParticipant(cSnap, uid)) throw denied();
      if (mSnap.exists) return { duplicate: true, recipients: [] };
      const conv = cSnap.data();
      const recipients = conv.participants.filter((p) => p !== uid);
      const t = now();
      const unread = { ...(conv.unread || {}) };
      for (const r of recipients) unread[r] = (typeof unread[r] === 'number' ? unread[r] : 0) + 1;
      unread[uid] = 0; // l'expéditeur a forcément lu ce qui précède
      tx.set(msgRef(conversationId, messageId), { senderId: uid, text: clean, createdAt: t });
      tx.update(convRef(conversationId), {
        lastMessageText: preview(clean), lastMessageAt: t, lastSenderId: uid, unread, updatedAt: t,
      });
      return { duplicate: false, recipients };
    });
    // Notification APRÈS validation de la transaction ; un échec FCM n'annule jamais l'envoi.
    await Promise.allSettled(sent.recipients.map((recipientUid) =>
      notify({ recipientUid, conversationId, senderId: uid, senderName: String(senderName || 'Étudiant'), preview: preview(clean) })));
    return { messageId, duplicate: sent.duplicate };
  }

  /** Remet à zéro mon compteur de messages non lus. */
  async function markRead({ uid, conversationId }) {
    requireAuth(uid); requireConvId(conversationId);
    return db.runTransaction(async (tx) => {
      const cSnap = await tx.get(convRef(conversationId));
      if (!isParticipant(cSnap, uid)) throw denied();
      const conv = cSnap.data();
      if (!(typeof conv.unread?.[uid] === 'number' && conv.unread[uid] > 0)) return { unread: 0, changed: false };
      tx.update(convRef(conversationId), { unread: { ...conv.unread, [uid]: 0 } });
      return { unread: 0, changed: true };
    });
  }

  return { openConversation, sendMessage, markRead, conversationIdFor };
}

module.exports = {
  createChatService, buildPublicProfile, shouldSyncPublicProfile, cleanText, preview,
  LIMITS, CONV_ID_RE, AppError,
};
