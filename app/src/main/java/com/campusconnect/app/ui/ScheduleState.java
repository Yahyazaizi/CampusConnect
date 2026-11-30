package com.campusconnect.app.ui;

import java.util.Objects;

/** État de l'emploi du temps : chargement, erreur ou données prêtes (≈ sealed interface Kotlin). */
public sealed interface ScheduleState permits ScheduleState.Loading, ScheduleState.Error, ScheduleState.Ready {
    final class Loading implements ScheduleState {
        public static final Loading INSTANCE = new Loading();
        private Loading() { }
        @Override public String toString() { return "Loading"; }
    }

    final class Error implements ScheduleState {
        private final String message;
        public Error(String message) { this.message = message; }
        public String getMessage() { return message; }
        @Override public boolean equals(Object o) { return o instanceof Error && Objects.equals(message, ((Error) o).message); }
        @Override public int hashCode() { return Objects.hashCode(message); }
    }

    final class Ready implements ScheduleState {
        private final ScheduleData data;
        public Ready(ScheduleData data) { this.data = data; }
        public ScheduleData getData() { return data; }
        @Override public boolean equals(Object o) { return o instanceof Ready && data.equals(((Ready) o).data); }
        @Override public int hashCode() { return data.hashCode(); }
    }
}
