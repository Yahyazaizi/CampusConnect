package com.campusconnect.app.data;

// Logique pure de l'espace administrateur (testable sans Android ni Firebase).
// SÉCURITÉ : ne sert qu'à l'AFFICHAGE. Les droits sont vérifiés par les Cloud Functions (functions/admin.js) et firestore.rules.
public final class AdminAccess {
    private AdminAccess() {}

    /** Affiche ou masque l'espace admin. Aucun droit par défaut : tout rôle inconnu est un étudiant. */
    public static boolean canEnter(Role role) {
        return Permissions.has(role, Permission.ACCESS_ADMIN_SPACE);
    }
}
