package com.campusconnect.app.data;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Politique d'autorisations côté application. Sert UNIQUEMENT à adapter l'interface (afficher/masquer).
 * La vraie sécurité est dans firestore.rules / storage.rules (Custom Claim `role`) :
 * un client modifié qui ignorerait ce fichier serait quand même refusé par le serveur.
 */
public final class Permissions {
    private Permissions() {}

    private static final Set<Permission> STUDENT = Collections.unmodifiableSet(EnumSet.of(
            Permission.EDIT_OWN_PROFILE, Permission.SEND_MESSAGE, Permission.JOIN_EVENT));

    private static final Set<Permission> ADMIN;

    static {
        EnumSet<Permission> admin = EnumSet.copyOf(STUDENT);
        admin.addAll(EnumSet.of(
                Permission.PUBLISH_ANNOUNCEMENT, Permission.MANAGE_EVENTS, Permission.MODERATE_CHAT,
                Permission.VIEW_ALL_PROFILES, Permission.MANAGE_ROLES, Permission.ACCESS_ADMIN_SPACE));
        ADMIN = Collections.unmodifiableSet(admin);
    }

    public static boolean has(Role role, Permission permission) {
        switch (role) {
            case ETUDIANT: return STUDENT.contains(permission);
            case ADMIN: return ADMIN.contains(permission);
            default: return false;
        }
    }
}
