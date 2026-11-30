package com.campusconnect.app.data;

public enum EventPhase {
    UPCOMING("À venir"),
    ONGOING("En cours"),
    PAST("Terminé");

    private final String label;

    EventPhase(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
