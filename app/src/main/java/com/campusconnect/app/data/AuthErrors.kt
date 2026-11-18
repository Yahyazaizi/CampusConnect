package com.campusconnect.app.data

/** Messages d'erreur Firebase Auth en français (version pure, testable sans Firebase). */
object AuthErrors {
    const val GENERIC = "Une erreur est survenue. Réessaie dans un instant."
    const val NETWORK = "Pas de connexion internet. Vérifie ton réseau et réessaie."
    const val BAD_CREDENTIALS = "Email ou mot de passe incorrect."

    fun fromCode(code: String?): String = when (code) {
        "ERROR_INVALID_EMAIL" -> "Adresse email invalide."
        "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND" -> BAD_CREDENTIALS
        "ERROR_EMAIL_ALREADY_IN_USE" -> "Un compte existe déjà avec cette adresse email."
        "ERROR_WEAK_PASSWORD" -> "Mot de passe trop faible : 8 caractères, avec lettres et chiffres."
        "ERROR_USER_DISABLED" -> "Ce compte a été désactivé. Contacte l'administration."
        "ERROR_TOO_MANY_REQUESTS" -> "Trop de tentatives. Patiente quelques minutes avant de réessayer."
        "ERROR_NETWORK_REQUEST_FAILED" -> NETWORK
        "ERROR_OPERATION_NOT_ALLOWED" -> "La connexion par email n'est pas activée pour cette application."
        "ERROR_REQUIRES_RECENT_LOGIN" -> "Pour cette action, reconnecte-toi puis réessaie."
        "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" -> "Session expirée. Reconnecte-toi."
        else -> GENERIC
    }
}
