package com.campusconnect.app.data;

import androidx.annotation.Nullable;

public final class EventMessages {
    private EventMessages() {}

    /** Message d'erreur en français pour inscription / annulation / affichage du QR. */
    public static String eventActionMessage(@Nullable String code, @Nullable String serverMessage) {
        if (code == null) return "Une erreur est survenue. Réessaie.";
        switch (code) {
            case "UNAVAILABLE":
            case "DEADLINE_EXCEEDED": return "Connexion impossible. Vérifie ton réseau et réessaie.";
            case "UNAUTHENTICATED": return "Session expirée : reconnecte-toi.";
            case "NOT_FOUND":
            case "ALREADY_EXISTS":
            case "PERMISSION_DENIED":
            case "RESOURCE_EXHAUSTED":
            case "FAILED_PRECONDITION":
            case "INVALID_ARGUMENT":
                return (serverMessage != null && Texts.isNotBlank(serverMessage)) ? serverMessage : "Action refusée.";
            default: return "Une erreur est survenue. Réessaie.";
        }
    }
}
