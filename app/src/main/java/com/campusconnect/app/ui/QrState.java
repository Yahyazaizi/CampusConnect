package com.campusconnect.app.ui;

import java.util.Objects;

/** État du QR code de l'étudiant (≈ sealed interface Kotlin : Idle / Loading / Ready / Failed). */
public sealed interface QrState permits QrState.Idle, QrState.Loading, QrState.Ready, QrState.Failed {
    final class Idle implements QrState {
        public static final Idle INSTANCE = new Idle();
        private Idle() { }
        @Override public String toString() { return "Idle"; }
    }

    final class Loading implements QrState {
        public static final Loading INSTANCE = new Loading();
        private Loading() { }
        @Override public String toString() { return "Loading"; }
    }

    /** payload = contenu du QR (préfixe + jeton aléatoire). Il n'est ni journalisé ni conservé. */
    final class Ready implements QrState {
        private final String payload;
        public Ready(String payload) { this.payload = payload; }
        public String getPayload() { return payload; }
        @Override public boolean equals(Object o) { return o instanceof Ready && Objects.equals(payload, ((Ready) o).payload); }
        @Override public int hashCode() { return Objects.hashCode(payload); }
        @Override public String toString() { return "Ready"; } // le jeton n'est jamais journalisé
    }

    final class Failed implements QrState {
        private final String message;
        public Failed(String message) { this.message = message; }
        public String getMessage() { return message; }
        @Override public boolean equals(Object o) { return o instanceof Failed && Objects.equals(message, ((Failed) o).message); }
        @Override public int hashCode() { return Objects.hashCode(message); }
    }
}
