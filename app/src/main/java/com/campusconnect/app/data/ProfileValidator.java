package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Validation du formulaire de profil. */
public final class ProfileValidator {
    private ProfileValidator() {}

    private static final Pattern GROUP = Pattern.compile("^[\\p{L}\\p{N} _-]+$");

    /** Année d'étude : vide = non renseignée (0), sinon entier de 1 à 7 ; null si invalide. */
    @Nullable
    public static Integer parseAnnee(String raw) {
        String t = Texts.trim(raw);
        if (t.isEmpty()) return 0;
        Integer n = Texts.toIntOrNull(t);
        if (n == null) return null;
        return (n >= 1 && n <= 7) ? n : null;
    }

    public static Map<String, String> validate(String nom, String prenom, String filiere, String anneeEtude, String groupe) {
        Map<String, String> errors = new LinkedHashMap<>();
        String v;
        if ((v = AuthValidator.validateName(nom, "Nom")) != null) errors.put(Fields.NOM, v);
        if ((v = AuthValidator.validateName(prenom, "Prénom")) != null) errors.put(Fields.PRENOM, v);
        if (Texts.trim(filiere).length() > 40) errors.put(Fields.FILIERE, "40 caractères maximum.");
        if (parseAnnee(anneeEtude) == null) errors.put(Fields.ANNEE, "Entre 1 et 7 (ou laisse vide).");
        String g = Texts.trim(groupe);
        if (g.length() > 20) errors.put(Fields.GROUPE, "20 caractères maximum.");
        else if (!g.isEmpty() && !GROUP.matcher(g).matches()) errors.put(Fields.GROUPE, "Lettres, chiffres, espaces, _ et - uniquement.");
        return errors;
    }
}
