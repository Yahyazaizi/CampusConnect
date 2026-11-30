package com.campusconnect.app.data

/** Opération en cours : certains codes d'erreur Firebase n'ont pas le même sens selon le contexte. */
enum class AuthAction { LOGIN, REGISTER, PASSWORD_RESET, EMAIL_VERIFICATION, SESSION }

/**
 * Erreur d'authentification déjà traduite en français, prête à être affichée.
 * [AuthRepository] convertit toutes les exceptions Firebase en [AuthException] : le ViewModel et
 * l'interface n'ont ainsi jamais besoin de connaître les types d'erreur de Firebase.
 */
class AuthException(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause)

/**
 * Traduction des codes d'erreur Firebase Authentication (`FirebaseAuthException.errorCode`).
 * Aucune dépendance à Firebase : on travaille sur le code sous forme de texte, donc testable en JVM pur.
 */
object AuthErrors {

    const val NETWORK = "Connexion impossible. Vérifie ta connexion Internet puis réessaie."
    const val UNKNOWN = "Une erreur est survenue. Réessaie dans un instant."
    const val FORM_INVALID = "Vérifie les champs du formulaire."
    const val SESSION_EXPIRED = "Ta session a expiré. Reconnecte-toi."
    const val BAD_CREDENTIALS = "Email ou mot de passe incorrect."
    const val TOO_MANY_REQUESTS = "Trop de tentatives. Patiente quelques minutes avant de réessayer."
    const val CONFIG =
        "Configuration Firebase incorrecte (google-services.json, clé API ou App Check). " +
            "Vérifie le projet dans la console Firebase."

    /**
     * @param code valeur de `FirebaseAuthException.errorCode` (ex. `ERROR_WRONG_PASSWORD`), ou null si inconnue.
     */
    fun fromCode(code: String?, action: AuthAction): String = when (code) {
        // Mauvais identifiants. Les anciens projets renvoient WRONG_PASSWORD / USER_NOT_FOUND, les récents
        // (protection contre l'énumération d'emails) renvoient INVALID_CREDENTIAL : même message dans tous
        // les cas, pour ne jamais révéler si un compte existe.
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> BAD_CREDENTIALS
        "ERROR_USER_NOT_FOUND" ->
            if (action == AuthAction.LOGIN) BAD_CREDENTIALS else "Ce compte n'existe plus. Crée un nouveau compte."

        "ERROR_INVALID_EMAIL" -> "Adresse email invalide."
        "ERROR_MISSING_EMAIL" -> "L'adresse email est obligatoire."
        "ERROR_USER_DISABLED" -> "Ce compte a été désactivé. Contacte l'administration de ton université."
        "ERROR_EMAIL_ALREADY_IN_USE" ->
            "Un compte existe déjà avec cette adresse email. Connecte-toi ou réinitialise ton mot de passe."
        "ERROR_WEAK_PASSWORD" ->
            "Mot de passe trop faible. Utilise au moins ${AuthConfig.MIN_PASSWORD_LENGTH} caractères, " +
                "avec des lettres et des chiffres."

        "ERROR_TOO_MANY_REQUESTS" -> TOO_MANY_REQUESTS
        "ERROR_QUOTA_EXCEEDED" -> "Le service est momentanément saturé. Réessaie plus tard."
        "ERROR_NETWORK_REQUEST_FAILED" -> NETWORK

        "ERROR_REQUIRES_RECENT_LOGIN" -> "Pour des raisons de sécurité, reconnecte-toi puis réessaie."
        "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN" -> SESSION_EXPIRED

        // Réglages de la console Firebase
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "La connexion par email et mot de passe n'est pas activée dans la console Firebase."
        "ERROR_ADMIN_RESTRICTED_OPERATION" -> "Les inscriptions sont désactivées pour le moment."

        // Problèmes de configuration du projet (clé API, empreinte, App Check…)
        "ERROR_INVALID_API_KEY", "ERROR_APP_NOT_AUTHORIZED", "ERROR_API_NOT_AVAILABLE", "ERROR_INTERNAL_ERROR" -> CONFIG

        null -> UNKNOWN
        // Code inattendu : on l'affiche pour faciliter le diagnostic (il ne contient aucune donnée personnelle)
        else -> "$UNKNOWN (code : $code)"
    }
}
