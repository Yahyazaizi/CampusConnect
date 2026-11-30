package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.firebase.storage.StorageException;

/** Traduit n'importe quelle exception Firebase en message français. */
public final class FirebaseErrors {
    private FirebaseErrors() {}

    public static String toFrenchMessage(Throwable t) {
        if (t instanceof FirebaseNetworkException) return AuthErrors.NETWORK;
        if (t instanceof FirebaseTooManyRequestsException) return AuthErrors.fromCode("ERROR_TOO_MANY_REQUESTS");
        if (t instanceof FirebaseAuthException) return AuthErrors.fromCode(((FirebaseAuthException) t).getErrorCode());
        if (t instanceof FirebaseFirestoreException) {
            switch (((FirebaseFirestoreException) t).getCode()) {
                case PERMISSION_DENIED: return "Action non autorisée.";
                case UNAVAILABLE: return AuthErrors.NETWORK;
                default: return AuthErrors.GENERIC;
            }
        }
        if (t instanceof FirebaseFunctionsException) {
            FirebaseFunctionsException e = (FirebaseFunctionsException) t;
            // Les messages métier renvoyés par nos fonctions sont en français et sans détail sensible.
            String message = e.getMessage();
            @Nullable String serverMsg = (message != null && Texts.isNotBlank(message) && !message.equals(e.getCode().name())) ? message : null;
            switch (e.getCode()) {
                case UNAUTHENTICATED: return "Session expirée : reconnecte-toi.";
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED: return AuthErrors.NETWORK;
                case PERMISSION_DENIED:
                case ALREADY_EXISTS:
                case RESOURCE_EXHAUSTED:
                case FAILED_PRECONDITION:
                case INVALID_ARGUMENT: return serverMsg != null ? serverMsg : "Action refusée.";
                case NOT_FOUND: return serverMsg != null ? serverMsg : "Cette fonctionnalité n'est pas disponible pour le moment.";
                default: return AuthErrors.GENERIC;
            }
        }
        if (t instanceof StorageException) {
            int code = ((StorageException) t).getErrorCode();
            if (code == StorageException.ERROR_NOT_AUTHORIZED) return "Envoi de la photo non autorisé (taille max 2 Mo, image uniquement).";
            if (code == StorageException.ERROR_RETRY_LIMIT_EXCEEDED) return AuthErrors.NETWORK;
            return "Échec de l'envoi de la photo.";
        }
        return AuthErrors.GENERIC;
    }
}
