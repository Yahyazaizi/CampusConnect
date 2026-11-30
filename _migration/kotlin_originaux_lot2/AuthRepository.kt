package com.campusconnect.app.data

import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.messaging.messaging
import java.util.Date
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class AuthRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore
) {
    val currentUser get() = auth.currentUser

    /** UID de l'utilisateur connecté (null = déconnecté). Réagit aux connexions, déconnexions et révocations. */
    fun authState(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    suspend fun login(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim().lowercase(), password).await()
    }

    suspend fun register(nom: String, prenom: String, email: String, password: String, filiere: String) {
        // Le verrou empêche ensureProfile() (déclenché par l'écouteur d'authentification)
        // de créer le profil en même temps que nous.
        profileLock.withLock {
            val mail = email.trim().lowercase()
            val result = auth.createUserWithEmailAndPassword(mail, password).await()
            val user = result.user ?: error("Création du compte impossible")
            runCatching { user.getIdToken(true).await() }
            val n = nom.trim()
            val p = prenom.trim()
            val full = "$p $n"
            runCatching {
                user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(full).build()).await()
            }
            // Si cette écriture échoue (hors ligne), ensureProfile() recréera le profil à la prochaine ouverture.
            runCatching {
                db.collection("users").document(user.uid).set(
                    userProfile(
                        uid = user.uid, name = full, nom = n, prenom = p, email = mail,
                        filiere = filiere.trim(),
                        role = Role.ETUDIANT.name,   // refusé par les règles si autre chose
                        createdAt = Timestamp.now()
                    )
                ).await()
            }
            runCatching { user.sendEmailVerification().await() }
        }
    }

    suspend fun sendPasswordReset(email: String) {
        try {
            auth.sendPasswordResetEmail(email.trim().lowercase()).await()
        } catch (e: FirebaseAuthInvalidUserException) {
            // On ne révèle pas si un compte existe pour cette adresse.
        }
    }

    suspend fun sendEmailVerification() {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    /** Recharge l'utilisateur depuis le serveur et renvoie true si l'email est vérifié. */
    suspend fun reloadUser(): Boolean {
        val user = auth.currentUser ?: return false
        user.reload().await()
        return auth.currentUser?.isEmailVerified == true
    }

    /**
     * Rôle lu dans le Custom Claim `role` du jeton (posé côté serveur uniquement).
     * Ne lit JAMAIS le champ `role` de Firestore pour décider d'une autorisation.
     */
    suspend fun roleFromClaims(forceRefresh: Boolean): Role {
        val user = auth.currentUser ?: return Role.ETUDIANT
        val token = user.getIdToken(forceRefresh).await()
        return Role.from(token.claims["role"] as? String)
    }

    /** À appeler quand une session démarre (connexion ou reprise au lancement). Ne lève jamais d'erreur. */
    suspend fun onSessionStarted() {
        validateSession()
        if (auth.currentUser == null) return
        runCatching { ensureProfile() }
        refreshToken()
    }

    /** Déconnecte si le compte a été supprimé/désactivé ; conserve la session si on est simplement hors ligne. */
    private suspend fun validateSession() {
        val user = auth.currentUser ?: return
        try {
            user.reload().await()
        } catch (e: FirebaseAuthInvalidUserException) {
            auth.signOut()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // hors ligne ou erreur temporaire : on garde la session
        }
    }

    /**
     * Crée le profil s'il manque et complète les anciens profils (migration sans perte, voir ProfileMigration).
     * Idempotent : ne fait rien si le profil est déjà complet.
     */
    suspend fun ensureProfile() {
        profileLock.withLock {
            val user = auth.currentUser ?: return
            val ref = db.collection("users").document(user.uid)
            val snap = ref.get().await()
            val patch = ProfileMigration.patchFor(
                if (snap.exists()) snap.data.orEmpty() else emptyMap(),   // existing
                user.uid,
                user.email.orEmpty(),
                user.displayName.orEmpty(),
                user.metadata?.creationTimestamp                           // creationMillis
            )
            if (patch.isEmpty()) return
            if (snap.exists()) ref.update(patch).await() else ref.set(patch).await()
        }
    }

    /** Enregistre le token FCM. Un échec ici ne doit pas bloquer la session. */
    private suspend fun refreshToken() {
        runCatching {
            val uid = auth.currentUser?.uid ?: return
            val token = Firebase.messaging.token.await()
            db.collection("users").document(uid).update("fcmToken", token).await()
            Firebase.messaging.subscribeToTopic("announcements").await()
        }
    }

    /**
     * Déconnexion. SÉCURITÉ : le token FCM est retiré du profil et invalidé AVANT la fermeture de session, sinon les
     * notifications de messages privés du compte précédent continueraient d'arriver sur cet appareil (compte suivant).
     * Chaque étape a un délai maximal (hors ligne, une écriture Firestore reste en attente) et n'empêche jamais la déconnexion.
     */
    suspend fun logout() {
        val uid = auth.currentUser?.uid
        runCatching { withTimeoutOrNull(3_000) { Firebase.messaging.unsubscribeFromTopic("announcements").await() } }
        if (uid != null) {
            runCatching { withTimeoutOrNull(3_000) { db.collection("users").document(uid).update("fcmToken", FieldValue.delete()).await() } }
        }
        runCatching { withTimeoutOrNull(3_000) { Firebase.messaging.deleteToken().await() } }
        auth.signOut()
    }

    private companion object {
        val profileLock = Mutex()
    }
}
