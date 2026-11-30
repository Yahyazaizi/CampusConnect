package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/** Libellés du covoiturage (anciennes fonctions de niveau fichier de RideLogic.kt). */
public final class RideLabels {
    private RideLabels() {}

    /** Contribution aux frais de route : 0 = gratuit. La devise est affichée à un seul endroit. */
    public static final String RIDE_CURRENCY = "MAD";

    /** Libellé d'une demande ou réservation. */
    public static String requestStatusLabel(String status) {
        switch (status) {
            case RequestStatus.PENDING: return "En attente";
            case RequestStatus.ACCEPTED: return "Acceptée";
            case RequestStatus.REFUSED: return "Refusée";
            case RequestStatus.CANCELLED: return "Annulée";
            default: return status;
        }
    }

    public static String contributionLabel(int contribution) {
        return contribution <= 0 ? "Gratuit" : contribution + " " + RIDE_CURRENCY;
    }

    /** Mêmes messages d'erreur que pour les événements (codes des Cloud Functions). */
    public static String rideActionMessage(@Nullable String code, @Nullable String serverMessage) {
        return EventMessages.eventActionMessage(code, serverMessage);
    }
}
