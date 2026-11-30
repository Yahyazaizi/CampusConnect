package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Les constantes de temps doivent rester identiques à celles de functions/events.js. */
public final class EventEngine {
    private EventEngine() {}

    public static final long DEFAULT_DURATION_MS = 3 * 3_600_000L;
    public static final long CHECKIN_OPENS_BEFORE_MS = 2 * 3_600_000L;
    public static final long CHECKIN_CLOSES_AFTER_MS = 2 * 3_600_000L;
    public static final int MAX_CAPACITY = 10_000;

    public static long startMillis(Event e) {
        return e.getDate().toDate().getTime();
    }

    /** Fin de l'événement ; sans `endsAt` valide (ancien événement) : début + 3 h. */
    public static long endMillis(Event e) {
        long start = startMillis(e);
        Long end = e.getEndsAt() != null ? e.getEndsAt().toDate().getTime() : null;
        return (end != null && end > start) ? end : start + DEFAULT_DURATION_MS;
    }

    public static EventPhase phase(Event e, long now) {
        if (now < startMillis(e)) return EventPhase.UPCOMING;
        if (now <= endMillis(e)) return EventPhase.ONGOING;
        return EventPhase.PAST;
    }

    /** À venir ou en cours, du plus proche au plus lointain. */
    public static List<Event> upcoming(List<Event> events, long now) {
        List<Event> out = new ArrayList<>();
        for (Event e : events) if (phase(e, now) != EventPhase.PAST) out.add(e);
        Collections.sort(out, new Comparator<Event>() {
            @Override public int compare(Event a, Event b) { return Long.compare(startMillis(a), startMillis(b)); }
        });
        return out;
    }

    /** Terminés, du plus récent au plus ancien. */
    public static List<Event> past(List<Event> events, long now) {
        List<Event> out = new ArrayList<>();
        for (Event e : events) if (phase(e, now) == EventPhase.PAST) out.add(e);
        Collections.sort(out, new Comparator<Event>() {
            @Override public int compare(Event a, Event b) { return Long.compare(startMillis(b), startMillis(a)); }
        });
        return out;
    }

    public static boolean isFull(Event e) {
        return e.getCapacity() != null && e.getRegisteredCount() >= e.getCapacity();
    }

    /** Places restantes ; null = capacité illimitée. */
    @Nullable
    public static Integer seatsLeft(Event e) {
        return e.getCapacity() == null ? null : Math.max(0, e.getCapacity() - e.getRegisteredCount());
    }

    public static boolean isRegistered(@Nullable EventRegistration reg) {
        return reg != null && RegistrationStatus.REGISTERED.equals(reg.getStatus());
    }

    public static boolean hasAttended(@Nullable EventRegistration reg) {
        return isRegistered(reg) && reg.getAttendedAt() != null;
    }

    /** Raison pour laquelle l'inscription est impossible (null = possible). */
    @Nullable
    public static String registerBlockReason(Event e, @Nullable EventRegistration reg, long now) {
        if (isRegistered(reg)) return "Tu es déjà inscrit.";
        if (now >= startMillis(e)) return "Les inscriptions sont closes.";
        if (isFull(e)) return "Cet événement est complet.";
        return null;
    }

    public static boolean canRegister(Event e, @Nullable EventRegistration reg, long now) {
        return registerBlockReason(e, reg, now) == null;
    }

    /** Annulation possible avant le début, tant que la présence n'est pas enregistrée. */
    public static boolean canCancel(Event e, @Nullable EventRegistration reg, long now) {
        return isRegistered(reg) && !hasAttended(reg) && now < startMillis(e);
    }

    /** QR affichable : inscription active, pas encore pointé, événement pas fini depuis plus de 2 h. */
    public static boolean canShowQr(Event e, @Nullable EventRegistration reg, long now) {
        return isRegistered(reg) && !hasAttended(reg) && now <= endMillis(e) + CHECKIN_CLOSES_AFTER_MS;
    }

    public static long checkInOpensAt(Event e) {
        return startMillis(e) - CHECKIN_OPENS_BEFORE_MS;
    }

    public static long checkInClosesAt(Event e) {
        return endMillis(e) + CHECKIN_CLOSES_AFTER_MS;
    }

    public static boolean isCheckInOpen(Event e, long now) {
        return now >= checkInOpensAt(e) && now <= checkInClosesAt(e);
    }

    /** Affichage seulement : le serveur vérifie réellement l'organisateur (claim ADMIN + organizerId). */
    public static boolean isOrganizer(Event e, @Nullable String uid) {
        return uid != null && !uid.isEmpty() && e.getOrganizerId().equals(uid);
    }

    /** Fin de l'événement d'après l'historique personnel (sans fin connue : début + 3 h ; sans date : null). */
    @Nullable
    public static Long registrationEndMillis(EventRegistration reg) {
        if (reg.getEventDate() == null) return null;
        long start = reg.getEventDate().toDate().getTime();
        Long end = reg.getEventEndsAt() != null ? reg.getEventEndsAt().toDate().getTime() : null;
        return (end != null && end > start) ? end : start + DEFAULT_DURATION_MS;
    }

    /**
     * Statut affiché dans l'historique. endMillis = fin de l'événement (idéalement lue sur l'événement lui-même,
     * sinon sur l'historique). Une présence enregistrée prime ; « Absent » seulement une fois l'événement terminé.
     */
    public static String historyLabel(EventRegistration reg, @Nullable Long endMillis, long now) {
        if (RegistrationStatus.CANCELLED.equals(reg.getStatus())) return "Inscription annulée";
        if (reg.getAttendedAt() != null) return "Présent";
        if (endMillis != null && now > endMillis) return "Absent";
        return "Inscrit";
    }

    /** Libellé de capacité : « 12 / 30 inscrits » ou « 12 inscrit(s) » (capacité illimitée). */
    public static String capacityLabel(Event e) {
        if (e.getCapacity() != null) return e.getRegisteredCount() + " / " + e.getCapacity() + " inscrits";
        return e.getRegisteredCount() + " inscrit(s)";
    }
}
