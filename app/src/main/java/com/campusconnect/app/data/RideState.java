package com.campusconnect.app.data;

/** États affichés d'un trajet : disponible, complet, annulé, terminé. */
public enum RideState {
    AVAILABLE("Disponible"),
    FULL("Complet"),
    CANCELLED("Annulé"),
    COMPLETED("Terminé");

    private final String label;

    RideState(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
