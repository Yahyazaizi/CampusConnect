package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/** Retour visuel du scanner. */
public final class ScanFeedbacks {
    private ScanFeedbacks() {}

    public static ScanFeedback success(String attendeeName) {
        return new ScanFeedback(ScanKind.SUCCESS, "Présence validée", attendeeName);
    }

    public static ScanFeedback notAnEventQr() {
        return new ScanFeedback(ScanKind.ERROR, "QR code non reconnu", "Ce n'est pas un QR code de présence CampusConnect.");
    }

    private static String or(@Nullable String serverMessage, String fallback) {
        return serverMessage != null ? serverMessage : fallback;
    }

    /** code = nom du code d'erreur Firebase Functions (ALREADY_EXISTS, PERMISSION_DENIED…). */
    public static ScanFeedback fromError(@Nullable String code, @Nullable String serverMessage) {
        if (code == null) return new ScanFeedback(ScanKind.ERROR, "Erreur", "Une erreur est survenue. Réessaie.");
        switch (code) {
            case "ALREADY_EXISTS": return new ScanFeedback(ScanKind.WARNING, "Déjà pointé", or(serverMessage, "Ce QR code a déjà été utilisé."));
            case "PERMISSION_DENIED": return new ScanFeedback(ScanKind.ERROR, "Accès refusé", or(serverMessage, "Tu n'es pas l'organisateur de cet événement."));
            case "NOT_FOUND": return new ScanFeedback(ScanKind.ERROR, "QR code inconnu", or(serverMessage, "Ce QR code n'existe pas."));
            case "FAILED_PRECONDITION":
            case "INVALID_ARGUMENT": return new ScanFeedback(ScanKind.ERROR, "QR code refusé", or(serverMessage, "Ce QR code n'est pas valable."));
            case "UNAVAILABLE":
            case "DEADLINE_EXCEEDED":
                return new ScanFeedback(ScanKind.ERROR, "Pas de connexion", "Impossible de vérifier ce QR code. Réessaie dès que le réseau revient.");
            case "UNAUTHENTICATED": return new ScanFeedback(ScanKind.ERROR, "Session expirée", "Reconnecte-toi puis réessaie.");
            default: return new ScanFeedback(ScanKind.ERROR, "Erreur", "Une erreur est survenue. Réessaie.");
        }
    }
}
