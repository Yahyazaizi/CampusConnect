'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { createChatService, buildPublicProfile, shouldSyncPublicProfile, cleanText, preview, LIMITS, CONV_ID_RE, AppError } = require('../lib/chat-core');
const { FakeFirestore } = require('./fake-firestore');

const NOW = new Date('2026-11-01T10:00:00Z');
let clock; let seq; let notified;

function setup({ notifyImpl } = {}) {
  const db = new FakeFirestore();
  clock = new Date(NOW); seq = 0; notified = [];
  const svc = createChatService({
    db, now: () => new Date(clock), newId: () => `auto${++seq}`,
    hash: (t) => crypto.createHash('sha256').update(t).digest('hex'),
    notify: notifyImpl || (async (n) => { notified.push(n); }),
  });
  for (const u of ['alice', 'bob', 'carl']) db.seed(`users/${u}`, { uid: u, email: `${u}@mail.com` });
  return { db, svc };
}
const code = async (p) => { try { await p; } catch (e) { assert.ok(e instanceof AppError, String(e)); return e.code; } return 'NO_ERROR'; };
const open = async (svc, uid, otherUid) => (await svc.openConversation({ uid, otherUid })).conversationId;
const send = (svc, uid, conversationId, text, extra = {}) => svc.sendMessage({ uid, senderName: uid.toUpperCase(), conversationId, text, ...extra });

// ───────────── Ouverture ─────────────
test('ouverture : identifiant identique quel que soit celui qui ouvre, participants triés et fixés', async () => {
  const { svc, db } = setup();
  const a = await svc.openConversation({ uid: 'alice', otherUid: 'bob' });
  const b = await svc.openConversation({ uid: 'bob', otherUid: 'alice' });
  assert.equal(a.conversationId, b.conversationId);
  assert.equal(a.created, true); assert.equal(b.created, false);
  assert.match(a.conversationId, CONV_ID_RE);
  const c = db.get(`conversations/${a.conversationId}`);
  assert.deepEqual(c.participants, ['alice', 'bob']);
  assert.equal(c.createdBy, 'alice');
  assert.deepEqual(c.unread, { alice: 0, bob: 0 });
  assert.equal(c.lastMessageAt, null);
});
test('ouverture : conversations distinctes pour des paires distinctes', async () => {
  const { svc } = setup();
  const ids = new Set([await open(svc, 'alice', 'bob'), await open(svc, 'alice', 'carl'), await open(svc, 'bob', 'carl')]);
  assert.equal(ids.size, 3);
});
test('ouverture refusée : soi-même, inconnu, id invalide, non connecté', async () => {
  const { svc } = setup();
  assert.equal(await code(svc.openConversation({ uid: 'alice', otherUid: 'alice' })), 'invalid-argument');
  assert.equal(await code(svc.openConversation({ uid: 'alice', otherUid: 'fantome' })), 'not-found');
  assert.equal(await code(svc.openConversation({ uid: 'alice', otherUid: '../x' })), 'invalid-argument');
  assert.equal(await code(svc.openConversation({ uid: 'alice', otherUid: 42 })), 'invalid-argument');
  assert.equal(await code(svc.openConversation({ uid: null, otherUid: 'bob' })), 'unauthenticated');
});
test('ouvertures parallèles : une seule conversation créée', async () => {
  const { svc } = setup();
  const res = await Promise.all([svc.openConversation({ uid: 'alice', otherUid: 'bob' }), svc.openConversation({ uid: 'bob', otherUid: 'alice' }), svc.openConversation({ uid: 'alice', otherUid: 'bob' })]);
  assert.equal(res.filter((r) => r.created).length, 1);
  assert.equal(new Set(res.map((r) => r.conversationId)).size, 1);
});
test('une troisième personne ne rejoint jamais une conversation : participants jamais modifiés', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  await send(svc, 'alice', id, 'salut');
  assert.equal(await code(send(svc, 'carl', id, 'intrus')), 'permission-denied');
  assert.equal(await code(svc.markRead({ uid: 'carl', conversationId: id })), 'permission-denied');
  assert.deepEqual(db.get(`conversations/${id}`).participants, ['alice', 'bob']);
});

// ───────────── Envoi ─────────────
test('envoi : message, résumé, compteur du destinataire seulement', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  clock = new Date(NOW.getTime() + 5000);
  const r = await send(svc, 'alice', id, '  Bonjour Bob  ');
  const m = db.get(`conversations/${id}/messages/${r.messageId}`);
  assert.deepEqual(Object.keys(m).sort(), ['createdAt', 'senderId', 'text']);
  assert.equal(m.senderId, 'alice'); assert.equal(m.text, 'Bonjour Bob');
  const c = db.get(`conversations/${id}`);
  assert.equal(c.lastMessageText, 'Bonjour Bob'); assert.equal(c.lastSenderId, 'alice');
  assert.equal(c.lastMessageAt.getTime(), clock.getTime());
  assert.deepEqual(c.unread, { alice: 0, bob: 1 });
  await send(svc, 'bob', id, 'Salut');
  assert.deepEqual(db.get(`conversations/${id}`).unread, { alice: 1, bob: 0 }); // répondre = avoir lu
});
test("l'expéditeur vient de l'authentification : un senderId fourni est ignoré", async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  const r = await svc.sendMessage({ uid: 'alice', senderId: 'bob', sender: 'bob', conversationId: id, text: 'usurpation ?' });
  assert.equal(db.get(`conversations/${id}/messages/${r.messageId}`).senderId, 'alice');
});
test('envoi refusé : non participant ou conversation inexistante (même erreur), id invalide, non connecté', async () => {
  const { svc } = setup();
  const id = await open(svc, 'alice', 'bob');
  const ghost = svc.conversationIdFor('alice', 'carl');
  assert.equal(await code(send(svc, 'carl', id, 'x')), 'permission-denied');
  assert.equal(await code(send(svc, 'alice', ghost, 'x')), 'permission-denied'); // pas d'oracle d'existence
  assert.equal(await code(send(svc, 'alice', 'general', 'x')), 'invalid-argument');
  assert.equal(await code(send(svc, 'alice', '../../rooms/general', 'x')), 'invalid-argument');
  assert.equal(await code(svc.sendMessage({ uid: null, conversationId: id, text: 'x' })), 'unauthenticated');
});
test('texte invalide : vide, espaces, non texte, trop long, caractères de contrôle ; limite exacte acceptée', async () => {
  const { svc } = setup();
  const id = await open(svc, 'alice', 'bob');
  for (const t of ['', '   \n ', null, 42, { a: 1 }, 'x'.repeat(LIMITS.TEXT_MAX + 1), 'a\u0000b', 'a\u0007b']) {
    assert.equal(await code(send(svc, 'alice', id, t)), 'invalid-argument', JSON.stringify(t));
  }
  assert.ok((await send(svc, 'alice', id, 'x'.repeat(LIMITS.TEXT_MAX))).messageId);
  assert.ok((await send(svc, 'alice', id, 'ligne 1\nligne 2\tok')).messageId);
  assert.equal(cleanText('a\r\nb'), 'a\nb');
});
test('aperçu : une ligne, tronqué à 120 caractères', () => {
  assert.equal(preview('a\n\n  b   c'), 'a b c');
  const p = preview('é'.repeat(300));
  assert.equal([...p].length, LIMITS.PREVIEW_MAX);
  assert.ok(p.endsWith('…'));
});
test('envoi idempotent avec clientId : pas de doublon ni de double compteur', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  const first = await send(svc, 'alice', id, 'une fois', { clientId: 'client-1234567' });
  const again = await send(svc, 'alice', id, 'une fois', { clientId: 'client-1234567' });
  assert.equal(first.duplicate, false); assert.equal(again.duplicate, true);
  assert.equal(first.messageId, again.messageId);
  assert.equal(db.get(`conversations/${id}`).unread.bob, 1);
  assert.equal(notified.length, 1);
  const msgs = [...db.data.keys()].filter((k) => k.startsWith(`conversations/${id}/messages/`));
  assert.equal(msgs.length, 1);
});
test('clientId : un autre participant ne peut pas bloquer mon envoi en réutilisant le même identifiant', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  await send(svc, 'bob', id, 'premier', { clientId: 'meme-id-123456' });
  const r = await send(svc, 'alice', id, 'le mien passe', { clientId: 'meme-id-123456' });
  assert.equal(r.duplicate, false);
  assert.equal(db.get(`conversations/${id}/messages/${r.messageId}`).senderId, 'alice');
  assert.equal(await code(send(svc, 'alice', id, 'x', { clientId: 'court' })), 'invalid-argument');
  assert.equal(await code(send(svc, 'alice', id, 'x', { clientId: '../../x/y/z/zzz' })), 'invalid-argument');
});
test('envois parallèles : tous comptés, aucun message perdu', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  await Promise.all(Array.from({ length: 25 }, (_, i) => send(svc, 'alice', id, `m${i}`)));
  assert.equal(db.get(`conversations/${id}`).unread.bob, 25);
  assert.equal([...db.data.keys()].filter((k) => k.includes('/messages/')).length, 25);
});

// ───────────── Non lus ─────────────
test('marquer comme lu : seulement mon compteur', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  await send(svc, 'alice', id, 'a'); await send(svc, 'bob', id, 'b'); await send(svc, 'bob', id, 'c');
  assert.deepEqual(db.get(`conversations/${id}`).unread, { alice: 2, bob: 0 });
  const r = await svc.markRead({ uid: 'alice', conversationId: id });
  assert.deepEqual([r.unread, r.changed], [0, true]);
  assert.deepEqual(db.get(`conversations/${id}`).unread, { alice: 0, bob: 0 });
  const again = await svc.markRead({ uid: 'alice', conversationId: id });
  assert.equal(again.changed, false);
});
test('compteurs jamais négatifs ni NaN, même sur un document ancien sans unread', async () => {
  const { svc, db } = setup();
  const id = svc.conversationIdFor('alice', 'bob');
  db.seed(`conversations/${id}`, { type: 'DIRECT', participants: ['alice', 'bob'], createdBy: 'alice' });
  await send(svc, 'alice', id, 'hello');
  assert.deepEqual(db.get(`conversations/${id}`).unread, { alice: 0, bob: 1 });
  assert.equal((await svc.markRead({ uid: 'bob', conversationId: id })).changed, true);
});

// ───────────── Notifications ─────────────
test('notification : destinataire seulement, aperçu et nom fournis par le serveur', async () => {
  const { svc } = setup();
  const id = await open(svc, 'alice', 'bob');
  await send(svc, 'alice', id, 'Tu viens demain ?');
  assert.equal(notified.length, 1);
  assert.deepEqual(notified[0], { recipientUid: 'bob', conversationId: id, senderId: 'alice', senderName: 'ALICE', preview: 'Tu viens demain ?' });
});
test('un échec de notification (FCM non configuré) ne bloque ni n’annule le message', async () => {
  const { svc, db } = setup({ notifyImpl: async () => { throw new Error('FCM indisponible'); } });
  const id = await open(svc, 'alice', 'bob');
  const r = await send(svc, 'alice', id, 'quand même');
  assert.equal(db.get(`conversations/${id}/messages/${r.messageId}`).text, 'quand même');
});
test('pas de notification quand le message est refusé', async () => {
  const { svc } = setup();
  const id = await open(svc, 'alice', 'bob');
  await code(send(svc, 'carl', id, 'x')); await code(send(svc, 'alice', id, ''));
  assert.equal(notified.length, 0);
});

// ───────────── Confidentialité ─────────────
test('les messages privés ne sont écrits que sous conversations/{id}/messages', async () => {
  const { svc, db } = setup();
  const id = await open(svc, 'alice', 'bob');
  await send(svc, 'alice', id, 'SECRET-123'); await send(svc, 'bob', id, 'SECRET-456');
  for (const [path, value] of db.data) {
    if (JSON.stringify(value).includes('SECRET-')) {
      assert.ok(path.startsWith(`conversations/${id}`), `fuite dans ${path}`);
    }
  }
  assert.ok(![...db.data.keys()].some((k) => k.startsWith('rooms/') || k.startsWith('publicProfiles/')));
});

// ───────────── Annuaire ─────────────
test('annuaire : champs minimaux, jamais e-mail / nom complet / rôle / token', () => {
  const p = buildPublicProfile({ prenom: 'Salma', nom: 'Benali', name: 'Salma Benali', email: 's@mail.com', role: 'ADMIN', fcmToken: 'tok', filiere: ' 3IIR ', photoUrl: 'https://firebasestorage.example/a.jpg', anneeEtude: 3 });
  assert.deepEqual(p, { displayName: 'Salma B.', filiere: '3IIR', photoUrl: 'https://firebasestorage.example/a.jpg', searchName: 'salma b' });
  assert.ok(!JSON.stringify(p).includes('Benali') && !JSON.stringify(p).includes('@'));
});
test('annuaire : photo http ou javascript refusée, profil ancien accepté', () => {
  assert.equal(buildPublicProfile({ name: 'Ali Zaid', photoUrl: 'http://x/y.jpg' }).photoUrl, '');
  assert.equal(buildPublicProfile({ name: 'Ali Zaid', photoUrl: 'javascript:alert(1)' }).photoUrl, '');
  assert.deepEqual(buildPublicProfile({ name: 'Ali Zaid' }), { displayName: 'Ali Z.', filiere: '', photoUrl: '', searchName: 'ali z' });
  assert.equal(buildPublicProfile(null).displayName, 'Étudiant');
  assert.equal(buildPublicProfile({ prenom: 'Éric', nom: 'Étienne' }).searchName, 'eric e');
});
test('annuaire : resynchronisation seulement si un champ public change', () => {
  const u = { prenom: 'A', nom: 'B', filiere: 'X', fcmToken: 't1' };
  assert.equal(shouldSyncPublicProfile(null, u), true);
  assert.equal(shouldSyncPublicProfile(u, { ...u, fcmToken: 't2' }), false);
  assert.equal(shouldSyncPublicProfile(u, { ...u, filiere: 'Y' }), true);
  assert.equal(shouldSyncPublicProfile(u, { ...u, photoUrl: 'https://p/x' }), true);
  assert.equal(shouldSyncPublicProfile(u, null), false);
});
