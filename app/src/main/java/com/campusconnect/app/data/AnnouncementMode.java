package com.campusconnect.app.data;

public enum AnnouncementMode {
    ALL("Toutes"),
    UNREAD("Non lues"),
    FAVORITES("Favoris");

    private final String label;

    AnnouncementMode(String label) {
        this.label = label;
    }

    public String getLabel() { return label; }
}
