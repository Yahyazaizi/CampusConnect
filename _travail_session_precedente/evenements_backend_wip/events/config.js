"use strict";

// Réglages métier du module « événements et pointage ». Durées en minutes.
module.exports = Object.freeze({
  // Fenêtre de pointage : de (début - 120 min) à (fin + 120 min)
  CHECKIN_OPENS_BEFORE_START_MIN: 120,
  CHECKIN_CLOSES_AFTER_END_MIN: 120,
  // Durée supposée d'un événement sans heure de fin
  DEFAULT_DURATION_MIN: 120,
  // Inscription et annulation possibles jusqu'au début de l'événement
  REGISTRATION_CLOSES_BEFORE_START_MIN: 0,
  CANCELLATION_CLOSES_BEFORE_START_MIN: 0,
  // Limites de validation à la création
  MAX_CAPACITY: 5000,
  MAX_DURATION_MIN: 7 * 24 * 60,
  // Jeton de billet : 32 octets aléatoires (256 bits) -> 43 caractères base64url
  TOKEN_PREFIX: "CC1:",
  TOKEN_BYTES: 32,
});
