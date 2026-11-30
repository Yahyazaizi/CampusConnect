package com.campusconnect.app.data;

public enum ParticipantFilter {
    ALL("Tous"),
    PRESENT("Présents"),
    ABSENT("Absents"),
    CANCELLED("Annulés");

    private final String label;

    ParticipantFilter(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
