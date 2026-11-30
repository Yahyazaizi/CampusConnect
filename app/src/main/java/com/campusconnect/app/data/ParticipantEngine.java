package com.campusconnect.app.data;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ParticipantEngine {
    private ParticipantEngine() {}

    public static boolean isActive(EventParticipant p) {
        return RegistrationStatus.REGISTERED.equals(p.getStatus());
    }

    public static boolean isPresent(EventParticipant p) {
        return isActive(p) && p.getAttendedAt() != null;
    }

    public static ParticipantSummary summary(List<EventParticipant> list) {
        int registered = 0;
        int present = 0;
        int cancelled = 0;
        for (EventParticipant p : list) {
            if (isActive(p)) registered++;
            if (isPresent(p)) present++;
            if (!isActive(p)) cancelled++;
        }
        return new ParticipantSummary(registered, present, cancelled);
    }

    /** Tri : alphabétique (sans tenir compte de la casse) ; les annulés en dernier. */
    public static List<EventParticipant> filter(List<EventParticipant> list, ParticipantFilter filter) {
        List<EventParticipant> kept = new ArrayList<>();
        for (EventParticipant p : list) {
            boolean keep;
            switch (filter) {
                case PRESENT: keep = isPresent(p); break;
                case ABSENT: keep = isActive(p) && !isPresent(p); break;
                case CANCELLED: keep = !isActive(p); break;
                default: keep = true;
            }
            if (keep) kept.add(p);
        }
        Collections.sort(kept, new Comparator<EventParticipant>() {
            @Override public int compare(EventParticipant a, EventParticipant b) {
                int c = Boolean.compare(!isActive(a), !isActive(b));
                return c != 0 ? c : a.getUserName().toLowerCase(Locale.ROOT).compareTo(b.getUserName().toLowerCase(Locale.ROOT));
            }
        });
        return kept;
    }
}
