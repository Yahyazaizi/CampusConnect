package com.campusconnect.app.data;

// Logique pure du module événements (testable sans Android ni Firebase).
// Ne sert qu'à l'AFFICHAGE : les vraies règles sont appliquées par les Cloud Functions (functions/events.js) et firestore.rules.
public final class RegistrationStatus {
    private RegistrationStatus() {}

    public static final String REGISTERED = "REGISTERED";
    public static final String CANCELLED = "CANCELLED";
}
