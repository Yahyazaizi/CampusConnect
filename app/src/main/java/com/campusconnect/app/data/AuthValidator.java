package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Validation des formulaires de connexion / inscription. Résultat : champ -> message (map vide = valide). */
public final class AuthValidator {
    private AuthValidator() {}

    /**
     * Domaines acceptés pour l'email étudiant à l'INSCRIPTION (ex. List.of("emsi-edu.ma")).
     * Liste vide = toute adresse valide est acceptée. Jamais appliqué à la connexion
     * (les comptes existants doivent pouvoir se connecter).
     */
    public static final List<String> allowedEmailDomains = Collections.emptyList();

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+'-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern NAME = Pattern.compile("^\\p{L}[\\p{L} '’.-]*$");

    @Nullable
    public static String validateEmail(String email) {
        return validateEmail(email, Collections.<String>emptyList());
    }

    @Nullable
    public static String validateEmail(String email, List<String> domains) {
        String e = Texts.trim(email);
        if (e.isEmpty()) return "L'email est obligatoire.";
        if (!EMAIL.matcher(e).matches()) return "Adresse email invalide.";
        if (!domains.isEmpty()) {
            int at = e.indexOf('@');
            String domain = (at < 0 ? e : e.substring(at + 1)).toLowerCase(Locale.ROOT);
            boolean any = false;
            for (String d : domains) {
                String dl = d.toLowerCase(Locale.ROOT);
                if (domain.equals(dl) || domain.endsWith("." + dl)) { any = true; break; }
            }
            if (!any) return "Utilise ton email étudiant (@" + domains.get(0) + ").";
        }
        return null;
    }

    @Nullable
    public static String validateName(String value, String label) {
        String v = Texts.trim(value);
        if (v.isEmpty()) return label + " obligatoire.";
        if (v.length() < 2) return label + " trop court (2 caractères minimum).";
        if (v.length() > 60) return label + " trop long (60 caractères maximum).";
        if (!NAME.matcher(v).matches()) return label + " : lettres, espaces, apostrophes et tirets uniquement.";
        return null;
    }

    @Nullable
    public static String validateNewPassword(String password) {
        if (password.isEmpty()) return "Le mot de passe est obligatoire.";
        if (password.length() < 8) return "8 caractères minimum.";
        if (password.length() > 128) return "128 caractères maximum.";
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) letter = true;
            if (Character.isDigit(c)) digit = true;
        }
        if (!letter) return "Ajoute au moins une lettre.";
        if (!digit) return "Ajoute au moins un chiffre.";
        return null;
    }

    public static Map<String, String> validateLogin(String email, String password) {
        Map<String, String> errors = new LinkedHashMap<>();
        String e = validateEmail(email);
        if (e != null) errors.put(Fields.EMAIL, e);
        if (password.isEmpty()) errors.put(Fields.PASSWORD, "Le mot de passe est obligatoire.");
        return errors;
    }

    public static Map<String, String> validateRegister(String nom, String prenom, String email,
                                                       String password, String confirm, String filiere) {
        return validateRegister(nom, prenom, email, password, confirm, filiere, allowedEmailDomains);
    }

    public static Map<String, String> validateRegister(String nom, String prenom, String email,
                                                       String password, String confirm, String filiere,
                                                       List<String> domains) {
        Map<String, String> errors = new LinkedHashMap<>();
        String v;
        if ((v = validateName(nom, "Nom")) != null) errors.put(Fields.NOM, v);
        if ((v = validateName(prenom, "Prénom")) != null) errors.put(Fields.PRENOM, v);
        if ((v = validateEmail(email, domains)) != null) errors.put(Fields.EMAIL, v);
        if ((v = validateNewPassword(password)) != null) errors.put(Fields.PASSWORD, v);
        if (!errors.containsKey(Fields.PASSWORD) && !confirm.equals(password)) {
            errors.put(Fields.CONFIRM, "Les mots de passe ne correspondent pas.");
        }
        if (Texts.trim(filiere).length() > 40) errors.put(Fields.FILIERE, "40 caractères maximum.");
        return errors;
    }

    public static Map<String, String> validateReset(String email) {
        Map<String, String> errors = new LinkedHashMap<>();
        String e = validateEmail(email);
        if (e != null) errors.put(Fields.EMAIL, e);
        return errors;
    }
}
