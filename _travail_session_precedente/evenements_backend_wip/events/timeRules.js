"use strict";

const C = require("./config");

const MIN = 60_000;

/**
 * Horaires dérivés d'un document événement (date = début ; endDate facultative).
 * Retourne null si la date de début est absente ou illisible.
 */
function eventTimes(ev) {
  const startMs = ev?.date?.toMillis?.();
  if (!Number.isFinite(startMs)) return null;
  const endMs = ev.endDate?.toMillis?.() ?? startMs + C.DEFAULT_DURATION_MIN * MIN;
  return {
    startMs,
    endMs,
    registrationClosesAt: startMs - C.REGISTRATION_CLOSES_BEFORE_START_MIN * MIN,
    cancellationClosesAt: startMs - C.CANCELLATION_CLOSES_BEFORE_START_MIN * MIN,
    checkInOpensAt: startMs - C.CHECKIN_OPENS_BEFORE_START_MIN * MIN,
    checkInClosesAt: endMs + C.CHECKIN_CLOSES_AFTER_END_MIN * MIN,
  };
}

module.exports = { eventTimes };
