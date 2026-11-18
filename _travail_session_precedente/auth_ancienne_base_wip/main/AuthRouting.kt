package com.campusconnect.app.data

/** Utilisateur connecté, réduit à ce dont l'application a besoin (aucun type Firebase ici). */
data class SessionUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean
)

/** Écran à afficher selon l'état d'authentification. */
enum class AuthDestination {
    /** Firebase n'a pas encore indiqué s'il existe une session sauvegardée. */
    LOADING,

    /** Personne n'est connecté : connexion / inscription / mot de passe oublié. */
    SIGN_IN,

    /** Connecté, mais l'email doit être vérifié avant d'entrer. */
    VERIFY_EMAIL,

    /** Connecté : écrans privés de l'application. */
    MAIN
}

object AuthRouting {

    /**
     * @param sessionResolved faux tant que la première réponse de Firebase n'est pas arrivée
     * @param user utilisateur connecté, ou null
     * @param requireVerifiedEmail `true` : un email non vérifié ne peut pas entrer dans l'application
     * @param verificationNoticePending `true` juste après l'inscription : on montre l'écran de vérification
     *   une fois (même si elle reste facultative) jusqu'à ce que l'utilisateur choisisse de continuer
     */
    fun destination(
        sessionResolved: Boolean,
        user: SessionUser?,
        requireVerifiedEmail: Boolean,
        verificationNoticePending: Boolean
    ): AuthDestination = when {
        !sessionResolved -> AuthDestination.LOADING
        user == null -> AuthDestination.SIGN_IN
        !user.emailVerified && (requireVerifiedEmail || verificationNoticePending) -> AuthDestination.VERIFY_EMAIL
        else -> AuthDestination.MAIN
    }
}
