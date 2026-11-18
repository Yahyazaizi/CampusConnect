"use strict";

const crypto = require("node:crypto");
const { TOKEN_PREFIX, TOKEN_BYTES } = require("./config");

// 32 octets en base64url sans « = » = exactement 43 caractères
const TOKEN_BODY = /^[A-Za-z0-9_-]{43}$/;

/** Jeton de billet : 256 bits issus du générateur cryptographique du système. Impossible à deviner. */
function generateToken(randomBytes = crypto.randomBytes) {
  return randomBytes(TOKEN_BYTES).toString("base64url");
}

/** Texte encodé dans le QR code : un préfixe de version + le jeton, rien d'autre (aucune donnée personnelle). */
function toQrPayload(token) {
  return TOKEN_PREFIX + token;
}

/** Extrait le jeton d'un contenu de QR code, ou null si le format n'est pas strictement respecté. */
function parseQrPayload(raw) {
  if (typeof raw !== "string") return null;
  const text = raw.trim();
  if (!text.startsWith(TOKEN_PREFIX)) return null;
  const body = text.slice(TOKEN_PREFIX.length);
  return TOKEN_BODY.test(body) ? body : null;
}

/**
 * Seule l'empreinte SHA-256 du jeton est stockée (tickets/{empreinte}) : une fuite de la base ne révèle
 * aucun billet utilisable. Le jeton ayant 256 bits d'entropie, un hachage rapide suffit (pas de sel nécessaire).
 */
function hashToken(token) {
  return crypto.createHash("sha256").update(token, "utf8").digest("hex");
}

module.exports = { generateToken, toQrPayload, parseQrPayload, hashToken };
