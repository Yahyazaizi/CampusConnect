package com.campusconnect.app.data;

import java.util.Locale;

/** Rôles de l'application. Valeur par défaut (claim absent ou inconnu) : ETUDIANT. */
public enum Role {
    ETUDIANT,
    ADMIN;

    public static Role from(String raw) {
        String key = raw == null ? null : Texts.trim(raw).toUpperCase(Locale.ROOT);
        for (Role r : values()) if (r.name().equals(key)) return r;
        return ETUDIANT;
    }
}
