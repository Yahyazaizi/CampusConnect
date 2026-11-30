package com.campusconnect.app.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class ProfileRepository(
    private val auth: FirebaseAuth = Firebase.auth,
    private val db: FirebaseFirestore = Firebase.firestore,
    private val storage: FirebaseStorage = Firebase.storage
) {
    private val uid get() = auth.currentUser?.uid.orEmpty()

    /** Profil de l'utilisateur connecté, en temps réel (null si absent). */
    fun profile(): Flow<UserProfile?> = callbackFlow {
        val id = uid
        if (id.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val registration = db.collection("users").document(id)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.toObject(UserProfile::class.java))
            }
        awaitClose { registration.remove() }
    }

    /**
     * Met à jour uniquement les champs modifiables. `role`, `uid`, `email` et `createdAt`
     * ne sont jamais envoyés (et les règles Firestore les refuseraient de toute façon).
     */
    suspend fun updateProfile(nom: String, prenom: String, filiere: String, anneeEtude: Int, groupe: String) {
        val id = uid.takeIf { it.isNotBlank() } ?: error("Non connecté")
        val full = "${prenom.trim()} ${nom.trim()}"
        db.collection("users").document(id).update(
            mapOf(
                "nom" to nom.trim(),
                "prenom" to prenom.trim(),
                "name" to full,
                "filiere" to filiere.trim(),
                "anneeEtude" to anneeEtude,
                "groupe" to groupe.trim()
            )
        ).await()
        runCatching {
            auth.currentUser?.updateProfile(
                UserProfileChangeRequest.Builder().setDisplayName(full).build()
            )?.await()
        }
    }

    /** Envoie la photo (JPEG déjà compressé) dans Firebase Storage et enregistre son URL dans le profil. */
    suspend fun uploadPhoto(jpeg: ByteArray) {
        val id = uid.takeIf { it.isNotBlank() } ?: error("Non connecté")
        val ref = storage.reference.child("profile_photos/$id/avatar.jpg")
        ref.putBytes(jpeg, storageMetadata { contentType = "image/jpeg" }).await()
        val url = ref.downloadUrl.await().toString()
        db.collection("users").document(id).update("photoUrl", url).await()
    }

    suspend fun loadPhoto(url: String): Bitmap? {
        if (url.isBlank()) return null
        val bytes = storage.getReferenceFromUrl(url).getBytes(MAX_PHOTO_BYTES).await()
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private companion object {
        const val MAX_PHOTO_BYTES = 3L * 1024 * 1024
    }
}
