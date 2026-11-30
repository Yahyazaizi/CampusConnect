package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/** Messages d'erreur Firebase Auth en français (version pure, testable sans Firebase). */
public final class AuthErrors {
    private AuthErrors() {}

    public static final String GENERIC = "Une erreur est survenue. Réessaie dans un instant.";
    public static final String NETWORK = "Pas de connexion internet. Vérifie ton réseau et réessaie.";
    public static final String BAD_CREDENTIALS = "Email ou mot de passe incorrect.";

    public static String fromCode(@Nullable String code) {
        if (code == null) return GENERIC;
        switch (code) {
            case "ERROR_INVALID_EMAIL": return "Adresse email invalide.";
            case "ERROR_WRONG_PASSWORD":
            case "ERROR_INVALID_CREDENTIAL":
            case "ERROR_USER_NOT_FOUND": return BAD_CREDENTIALS;
            case "ERROR_EMAIL_ALREADY_IN_USE": return "Un compte existe déjà avec cette adresse email.";
            case "ERROR_WEAK_PASSWORD": return "Mot de passe trop faible : 8 caractères, avec lettres et chiffres.";
            case "ERROR_USER_DISABLED": return "Ce compte a été désactivé. Contacte l'administration.";
            case "ERROR_TOO_MANY_REQUESTS": return "Trop de tentatives. Patiente quelques minutes avant de réessayer.";
            case "ERROR_NETWORK_REQUEST_FAILED": return NETWORK;
            case "ERROR_OPERATION_NOT_ALLOWED": return "La connexion par email n'est pas activée pour cette application.";
            case "ERROR_REQUIRES_RECENT_LOGIN": return "Pour cette action, reconnecte-toi puis réessaie.";
            case "ERROR_USER_TOKEN_EXPIRED":
            case "ERROR_INVALID_USER_TOKEN": return "Session expirée. Reconnecte-toi.";
            default: return GENERIC;
        }
    }
}
