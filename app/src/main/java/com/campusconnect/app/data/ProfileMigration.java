package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Migration des anciens profils (qui n'avaient que uid, name, email, filiere, fcmToken).
 * Ne renvoie QUE les champs manquants : rien n'est jamais écrasé ni supprimé.
 */
public final class ProfileMigration {
    private ProfileMigration() {}

    private static final Pattern SPACES = Pattern.compile("\\s+");

    /** « Prénom Nom Composé » -> (prénom, nom). Heuristique pour les anciens profils : 1er mot = prénom. */
    public static Tuple2<String, String> splitName(String full) {
        List<String> parts = new ArrayList<>();
        for (String p : SPACES.split(Texts.trim(full), -1)) if (!p.isEmpty()) parts.add(p);
        switch (parts.size()) {
            case 0: return new Tuple2<>("", "");
            case 1: return new Tuple2<>(parts.get(0), "");
            default: return new Tuple2<>(parts.get(0), String.join(" ", parts.subList(1, parts.size())));
        }
    }

    public static Map<String, Object> patchFor(Map<String, Object> existing, String uid, String email,
                                               String displayName, @Nullable Long creationMillis) {
        Map<String, Object> patch = new LinkedHashMap<>();

        String baseName;
        Object existingName = existing.get("name");
        if (existingName instanceof String && Texts.isNotBlank((String) existingName)) {
            baseName = (String) existingName;
        } else if (Texts.isNotBlank(displayName)) {
            baseName = displayName;
        } else {
            int at = email.indexOf('@');
            baseName = at < 0 ? email : email.substring(0, at);
        }
        Tuple2<String, String> guess = splitName(baseName);

        if (missing(existing, "uid")) patch.put("uid", uid);
        if (missing(existing, "email") && Texts.isNotBlank(email)) patch.put("email", email);
        if (missing(existing, "name")) patch.put("name", baseName);
        if (missing(existing, "prenom")) patch.put("prenom", guess.getFirst());
        if (missing(existing, "nom")) patch.put("nom", guess.getSecond());
        if (missing(existing, "filiere")) patch.put("filiere", "");
        if (missing(existing, "anneeEtude")) patch.put("anneeEtude", 0);
        if (missing(existing, "groupe")) patch.put("groupe", "");
        if (missing(existing, "photoUrl")) patch.put("photoUrl", "");
        if (missing(existing, "role")) patch.put("role", Role.ETUDIANT.name());   // jamais ADMIN : voir règles + claims
        if (missing(existing, "createdAt")) {
            patch.put("createdAt", new Date(creationMillis != null ? creationMillis : System.currentTimeMillis()));
        }
        return patch;
    }

    private static boolean missing(Map<String, Object> existing, String key) {
        return existing.get(key) == null;
    }
}
