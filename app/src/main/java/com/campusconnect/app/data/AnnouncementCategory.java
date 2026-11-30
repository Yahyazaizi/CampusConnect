package com.campusconnect.app.data;

import java.util.Locale;

public enum AnnouncementCategory {
    GENERAL("Général"),
    SCOLARITE("Scolarité"),
    EXAMENS("Examens"),
    EVENEMENTS("Événements"),
    VIE_CAMPUS("Vie du campus"),
    STAGES("Stages et emploi");

    private final String label;

    AnnouncementCategory(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }

    /** Valeur inconnue ou vide (ancienne annonce) -> GENERAL. */
    public static AnnouncementCategory from(String raw) {
        String key = raw == null ? null : Texts.trim(raw).toUpperCase(Locale.ROOT);
        for (AnnouncementCategory c : values()) if (c.name().equals(key)) return c;
        return GENERAL;
    }
}
