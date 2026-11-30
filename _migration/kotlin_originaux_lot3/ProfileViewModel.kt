package com.campusconnect.app.ui

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.AuthRepository
import com.campusconnect.app.data.FieldErrors
import com.campusconnect.app.data.ProfileRepository
import com.campusconnect.app.data.ProfileValidator
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.UserProfile
import com.campusconnect.app.data.toFrenchMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileViewModel(
    private val profiles: ProfileRepository = ProfileRepository(),
    private val auth: AuthRepository = AuthRepository()
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = profiles.profile()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Rôle issu du Custom Claim du jeton : jamais du champ Firestore ni d'un état modifiable par l'utilisateur. */
    var role by mutableStateOf(Role.ETUDIANT)
        private set
    var saving by mutableStateOf(false)
        private set
    var uploading by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var fieldErrors by mutableStateOf<FieldErrors>(emptyMap())
        private set
    var photo by mutableStateOf<ImageBitmap?>(null)
        private set

    private var photoLoadedFor: String? = null

    init {
        refreshRole()
    }

    /** Relit le jeton depuis le serveur (utile juste après un changement de rôle par un administrateur). */
    fun refreshRole() {
        viewModelScope.launch {
            role = runCatching { auth.roleFromClaims(forceRefresh = true) }
                .getOrElse { runCatching { auth.roleFromClaims(false) }.getOrDefault(Role.ETUDIANT) }
        }
    }

    fun save(nom: String, prenom: String, filiere: String, annee: String, groupe: String) {
        if (saving) return
        message = null
        error = null
        val errors = ProfileValidator.validate(nom, prenom, filiere, annee, groupe)
        fieldErrors = errors
        if (errors.isNotEmpty()) return
        val anneeInt = ProfileValidator.parseAnnee(annee) ?: return
        viewModelScope.launch {
            saving = true
            try {
                profiles.updateProfile(nom, prenom, filiere, anneeInt, groupe)
                message = "Profil enregistré ✅"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toFrenchMessage()
            } finally {
                saving = false
            }
        }
    }

    fun uploadPhoto(context: Context, uri: Uri) {
        if (uploading) return
        message = null
        error = null
        val appContext = context.applicationContext
        viewModelScope.launch {
            uploading = true
            try {
                val jpeg = withContext(Dispatchers.IO) { ImageUtils.compressToJpeg(appContext, uri) }
                if (jpeg == null) {
                    error = "Impossible de lire cette image."
                } else {
                    profiles.uploadPhoto(jpeg)
                    photoLoadedFor = null   // force le rechargement
                    message = "Photo mise à jour ✅"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.toFrenchMessage()
            } finally {
                uploading = false
            }
        }
    }

    /** Télécharge la photo de profil (une fois par URL, sauf après un nouvel envoi). */
    fun loadPhoto(url: String, force: Boolean = false) {
        if (url.isBlank()) {
            photo = null
            photoLoadedFor = null
            return
        }
        if (!force && photoLoadedFor == url && photo != null) return
        photoLoadedFor = url
        viewModelScope.launch {
            photo = runCatching { profiles.loadPhoto(url)?.asImageBitmap() }.getOrNull() ?: photo
        }
    }

    fun clearMessages() {
        message = null
        error = null
        fieldErrors = emptyMap()
    }
}
