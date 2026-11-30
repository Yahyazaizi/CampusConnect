package com.campusconnect.app.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.storage.StorageException

/** Traduit n'importe quelle exception Firebase en message français. */
fun Throwable.toFrenchMessage(): String = when (this) {
    is FirebaseNetworkException -> AuthErrors.NETWORK
    is FirebaseTooManyRequestsException -> AuthErrors.fromCode("ERROR_TOO_MANY_REQUESTS")
    is FirebaseAuthException -> AuthErrors.fromCode(errorCode)
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Action non autorisée."
        FirebaseFirestoreException.Code.UNAVAILABLE -> AuthErrors.NETWORK
        else -> AuthErrors.GENERIC
    }
    is FirebaseFunctionsException -> {
        // Les messages métier renvoyés par nos fonctions sont en français et sans détail sensible.
        val serverMsg = message?.takeIf { it.isNotBlank() && it != code.name }
        when (code) {
            FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Session expirée : reconnecte-toi."
            FirebaseFunctionsException.Code.UNAVAILABLE,
            FirebaseFunctionsException.Code.DEADLINE_EXCEEDED -> AuthErrors.NETWORK
            FirebaseFunctionsException.Code.PERMISSION_DENIED,
            FirebaseFunctionsException.Code.ALREADY_EXISTS,
            FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED,
            FirebaseFunctionsException.Code.FAILED_PRECONDITION,
            FirebaseFunctionsException.Code.INVALID_ARGUMENT -> serverMsg ?: "Action refusée."
            FirebaseFunctionsException.Code.NOT_FOUND -> serverMsg ?: "Cette fonctionnalité n'est pas disponible pour le moment."
            else -> AuthErrors.GENERIC
        }
    }
    is StorageException -> when (errorCode) {
        StorageException.ERROR_NOT_AUTHORIZED -> "Envoi de la photo non autorisé (taille max 2 Mo, image uniquement)."
        StorageException.ERROR_RETRY_LIMIT_EXCEEDED -> AuthErrors.NETWORK
        else -> "Échec de l'envoi de la photo."
    }
    else -> AuthErrors.GENERIC
}
