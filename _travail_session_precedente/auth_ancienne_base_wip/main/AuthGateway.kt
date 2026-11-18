package com.campusconnect.app.data

import kotlinx.coroutines.flow.Flow

/**
 * Contrat du dépôt d'authentification. [AuthRepository] l'implémente avec Firebase ;
 * les tests du ViewModel utilisent une version factice. Toutes les erreurs remontent en [AuthException].
 */
interface AuthGateway {

    /**
     * État de la session : émet à l'abonnement (utilisateur sauvegardé ou null), puis à chaque
     * connexion / déconnexion, y compris une déconnexion forcée (compte supprimé, jeton révoqué).
     */
    val session: Flow<SessionUser?>

    suspend fun login(email: String, password: String)

    /** Crée le compte, le profil `users/{uid}` et envoie l'email de vérification. Jamais de mot de passe dans Firestore. */
    suspend fun register(firstName: String, lastName: String, email: String, password: String, filiere: String)

    /** Répond toujours par un succès si l'email est bien formé, qu'un compte existe ou non (pas de fuite d'information). */
    suspend fun sendPasswordReset(email: String)

    suspend fun sendEmailVerification()

    /** Recharge l'utilisateur depuis Firebase (pour savoir si l'email vient d'être vérifié). Null si déconnecté. */
    suspend fun refreshSession(): SessionUser?

    /** À appeler quand une session s'ouvre : répare le profil Firestore manquant, enregistre le jeton FCM. Ne lève jamais d'erreur. */
    suspend fun onSessionStarted()

    fun logout()
}
