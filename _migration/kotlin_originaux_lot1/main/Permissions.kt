package com.campusconnect.app.data

/** Rôles de l'application. Valeur par défaut (claim absent ou inconnu) : ETUDIANT. */
enum class Role {
    ETUDIANT, ADMIN;

    companion object {
        fun from(raw: String?): Role =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: ETUDIANT
    }
}

enum class Permission {
    EDIT_OWN_PROFILE,
    SEND_MESSAGE,
    JOIN_EVENT,
    PUBLISH_ANNOUNCEMENT,
    MANAGE_EVENTS,
    MODERATE_CHAT,
    VIEW_ALL_PROFILES,
    MANAGE_ROLES,
    ACCESS_ADMIN_SPACE
}

/**
 * Politique d'autorisations côté application. Sert UNIQUEMENT à adapter l'interface (afficher/masquer).
 * La vraie sécurité est dans firestore.rules / storage.rules (Custom Claim `role`) :
 * un client modifié qui ignorerait ce fichier serait quand même refusé par le serveur.
 */
object Permissions {
    private val student = setOf(
        Permission.EDIT_OWN_PROFILE, Permission.SEND_MESSAGE, Permission.JOIN_EVENT
    )
    private val admin = student + setOf(
        Permission.PUBLISH_ANNOUNCEMENT, Permission.MANAGE_EVENTS, Permission.MODERATE_CHAT,
        Permission.VIEW_ALL_PROFILES, Permission.MANAGE_ROLES, Permission.ACCESS_ADMIN_SPACE
    )

    fun has(role: Role, permission: Permission): Boolean =
        when (role) {
            Role.ETUDIANT -> permission in student
            Role.ADMIN -> permission in admin
        }
}
