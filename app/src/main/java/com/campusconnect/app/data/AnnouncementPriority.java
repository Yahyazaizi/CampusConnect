package com.campusconnect.app.data;

import java.util.Locale;

public enum AnnouncementPriority {
    NORMALE("Normale", 0),
    IMPORTANTE("Importante", 1),
    URGENTE("Urgente", 2);

    private final String label;
    private final int rank;

    AnnouncementPriority(String label, int rank) {
        this.label = label;
        this.rank = rank;
    }

    public String getLabel() { return label; }
    public int getRank() { return rank; }

    public static AnnouncementPriority from(String raw) {
        String key = raw == null ? null : Texts.trim(raw).toUpperCase(Locale.ROOT);
        for (AnnouncementPriority p : values()) if (p.name().equals(key)) return p;
        return NORMALE;
    }
}
