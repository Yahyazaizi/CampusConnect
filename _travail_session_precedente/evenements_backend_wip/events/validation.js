"use strict";

const { HttpsError } = require("firebase-functions/v2/https");
const C = require("./config");

const MIN = 60_000;

function text(v) {
  return typeof v === "string" ? v.trim().replace(/\s+/g, " ") : "";
}

/**
 * Valide les données d'un nouvel événement envoyées par le client. Ne fait confiance à rien :
 * les champs gérés par le serveur (organisateur, compteurs, statut) ne sont jamais lus depuis la requête.
 * Lève HttpsError("invalid-argument") avec le détail champ par champ.
 */
function validateNewEvent(data, nowMs) {
  const d = data && typeof data === "object" ? data : {};
  const errors = {};

  const title = text(d.title);
  if (!title) errors.title = "Le titre est obligatoire.";
  else if (title.length > 120) errors.title = "Le titre ne doit pas dépasser 120 caractères.";

  // La description garde ses retours à la ligne
  const description = typeof d.description === "string" ? d.description.trim() : "";
  if (description.length > 2000) errors.description = "La description ne doit pas dépasser 2000 caractères.";

  const location = text(d.location);
  if (!location) errors.location = "Le lieu est obligatoire.";
  else if (location.length > 120) errors.location = "Le lieu ne doit pas dépasser 120 caractères.";

  const capacity = d.capacity;
  if (!Number.isInteger(capacity) || capacity < 1 || capacity > C.MAX_CAPACITY) {
    errors.capacity = `La capacité doit être un entier entre 1 et ${C.MAX_CAPACITY}.`;
  }

  const startMs = d.startMillis;
  if (!Number.isSafeInteger(startMs)) errors.startMillis = "La date de début est invalide.";
  else if (startMs <= nowMs) errors.startMillis = "La date de début doit être dans le futur.";

  let endMs = null;
  if (d.endMillis !== undefined && d.endMillis !== null) {
    endMs = d.endMillis;
    if (!Number.isSafeInteger(endMs)) errors.endMillis = "La date de fin est invalide.";
    else if (Number.isSafeInteger(startMs) && endMs <= startMs) errors.endMillis = "La fin doit être après le début.";
    else if (Number.isSafeInteger(startMs) && endMs - startMs > C.MAX_DURATION_MIN * MIN) {
      errors.endMillis = "Un événement ne peut pas durer plus de 7 jours.";
    }
  }

  if (Object.keys(errors).length > 0) {
    throw new HttpsError("invalid-argument", Object.values(errors)[0], { fields: errors });
  }
  return { title, description, location, capacity, startMs, endMs };
}

module.exports = { validateNewEvent };
