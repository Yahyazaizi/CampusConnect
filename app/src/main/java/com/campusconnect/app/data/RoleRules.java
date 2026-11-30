package com.campusconnect.app.data;

import androidx.annotation.Nullable;

public final class RoleRules {
    private RoleRules() {}

    /** Contrôle de confort avant l'appel ; le serveur refuse de toute façon l'auto-rétrogradation. */
    @Nullable
    public static String validate(String actorUid, String targetUid, Role newRole, Role current) {
        if (Texts.isBlank(targetUid)) return "Utilisateur invalide.";
        if (newRole == current) return "Cet utilisateur a déjà ce rôle.";
        if (actorUid.equals(targetUid) && newRole != Role.ADMIN) return "Tu ne peux pas retirer ton propre rôle administrateur.";
        return null;
    }

    public static String confirmation(String name, Role newRole) {
        switch (newRole) {
            case ADMIN: return "Donner les droits administrateur à " + name + " ? Il pourra gérer tous les contenus et les rôles.";
            default: return "Retirer les droits administrateur à " + name + " ? Sa session actuelle sera fermée.";
        }
    }
}
