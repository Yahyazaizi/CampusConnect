package com.campusconnect.app.data;

public enum ReplyStatus {
    ANSWER,
    NO_SOURCE,
    EMPTY_ANSWER;

    /** Valeur inconnue ou absente : null. */
    public static ReplyStatus from(Object raw) {
        if (raw == null) return null;
        String s = raw.toString();
        for (ReplyStatus r : values()) if (r.name().equals(s)) return r;
        return null;
    }
}
