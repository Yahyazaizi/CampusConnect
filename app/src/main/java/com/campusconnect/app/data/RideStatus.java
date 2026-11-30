package com.campusconnect.app.data;

// Logique pure du module covoiturage (testable sans Android ni Firebase).
// Les vraies règles (droits, transitions, places) sont appliquées par functions/rides.js et firestore.rules.
public final class RideStatus {
    private RideStatus() {}

    public static final String OPEN = "OPEN";
    public static final String FULL = "FULL";
    public static final String CANCELLED = "CANCELLED";
    public static final String COMPLETED = "COMPLETED";
}
