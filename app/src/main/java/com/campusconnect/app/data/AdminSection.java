package com.campusconnect.app.data;

import androidx.annotation.Nullable;

public enum AdminSection {
    DASHBOARD("Tableau de bord", "📊"),
    ANNOUNCEMENTS("Annonces", "📢"),
    EVENTS("Événements et présences", "🎟️"),
    COURSES("Emploi du temps : cours", "🗓️"),
    EXAMS("Emploi du temps : examens", "📝"),
    RIDES("Covoiturage (consultation)", "🚗"),
    CONTENT("Catégories et contenus administratifs", "🗂️"),
    USERS("Utilisateurs et rôles", "👥"),
    AUDIT("Journal d'audit", "🧾");

    private final String title;
    private final String emoji;

    AdminSection(String title, String emoji) {
        this.title = title;
        this.emoji = emoji;
    }

    public String getTitle() { return title; }
    public String getEmoji() { return emoji; }

    /** Collection Firestore lue en direct ; null pour les sections alimentées par une fonction serveur. */
    @Nullable
    public String getCollection() {
        switch (this) {
            case ANNOUNCEMENTS: return "announcements";
            case EVENTS: return "events";
            case COURSES: return "schedule";
            case EXAMS: return "exams";
            case RIDES: return "rides";
            default: return null;
        }
    }

    /** Suppression proposée (collections acceptées par la fonction adminDeleteContent). */
    public boolean getDeletable() {
        return this == ANNOUNCEMENTS || this == EVENTS || this == COURSES || this == EXAMS;
    }
}
