package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.AuthRepository
import com.campusconnect.app.data.AuthValidator
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.toFrenchMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AuthViewModel(private val repo: AuthRepository = AuthRepository()) : ViewModel() {
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var info by mutableStateOf<String?>(null)
        private set
    var fieldErrors by mutableStateOf<FieldErrors>(emptyMap())
        private set

    /** UID de la session active (null = déconnecté). Piloté par l'écouteur Firebase, pas par l'interface. */
    var uid by mutableStateOf(repo.currentUser?.uid)
        private set
    var emailVerified by mutableStateOf(repo.currentUser?.isEmailVerified == true)
        private set

    val loggedIn: Boolean get() = uid != null

    init {
        viewModelScope.launch {
            repo.authState().collectLatest { newUid ->
                uid = newUid
                error = null
                info = null
                if (newUid != null) {
                    runCatching { repo.onSessionStarted() }   // sécurise le démarrage de session contre tout crash non intercepté
                    emailVerified = repo.currentUser?.isEmailVerified == true
                } else {
                    emailVerified = false
                }
            }
        }
    }

    fun login(email: String, password: String) {
        if (!validate(AuthValidator.validateLogin(email, password))) return
        submit { repo.login(email, password) }
    }

    fun register(nom: String, prenom: String, email: String, password: String, confirm: String, filiere: String) {
        if (!validate(AuthValidator.validateRegister(nom, prenom, email, password, confirm, filiere))) return
        submit { repo.register(nom, prenom, email, password, filiere) }
    }

    fun sendPasswordReset(email: String) {
        if (!validate(AuthValidator.validateReset(email))) return
        submit(
            success = "Si un compte existe pour cette adresse, un email de réinitialisation vient d'être envoyé."
        ) { repo.sendPasswordReset(email) }
    }

    fun resendVerification() =
        submit(success = "Email de vérification envoyé. Pense à regarder tes courriers indésirables.") {
            repo.sendEmailVerification()
        }

    fun refreshVerification() = submit {
        emailVerified = repo.reloadUser()
        if (!emailVerified) info = "Email pas encore vérifié."
    }

    fun logout() {
        viewModelScope.launch { runCatching { repo.logout() } }   // retire le token FCM puis ferme la session
        uid = null   // l'écouteur confirmera ; on ferme l'accès aux écrans privés immédiatement
    }

    fun clearMessages() {
        error = null
        info = null
        fieldErrors = emptyMap()
    }

    private fun validate(errors: FieldErrors): Boolean {
        fieldErrors = errors
        error = null
        info = null
        return errors.isEmpty()
    }

    private fun submit(success: String? = null, block: suspend () -> Unit) {
        if (loading) return
        viewModelScope.launch {
            loading = true
            error = null
            try {
                block()
                if (success != null) info = success
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toFrenchMessage()
            } finally {
                loading = false
            }
        }
    }
}
