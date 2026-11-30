package com.campusconnect.app.data;

import java.util.Objects;

/** Configuration de l'URL de base : jamais d'appel réseau si elle n'est pas valide. */
public sealed interface RestConfig permits RestConfig.NotConfigured, RestConfig.Invalid, RestConfig.Ready {

    /** Aucune URL configurée (singleton). */
    final class NotConfigured implements RestConfig {
        public static final NotConfigured INSTANCE = new NotConfigured();

        private NotConfigured() {}

        @Override public String toString() { return "NotConfigured"; }
    }

    final class Invalid implements RestConfig {
        private final String reason;

        public Invalid(String reason) { this.reason = reason; }

        public String getReason() { return reason; }

        @Override public boolean equals(Object o) {
            return this == o || (o instanceof Invalid && Objects.equals(reason, ((Invalid) o).reason));
        }

        @Override public int hashCode() { return Objects.hash(reason); }

        @Override public String toString() { return "Invalid(reason=" + reason + ")"; }
    }

    final class Ready implements RestConfig {
        private final String baseUrl;

        public Ready(String baseUrl) { this.baseUrl = baseUrl; }

        public String getBaseUrl() { return baseUrl; }

        @Override public boolean equals(Object o) {
            return this == o || (o instanceof Ready && Objects.equals(baseUrl, ((Ready) o).baseUrl));
        }

        @Override public int hashCode() { return Objects.hash(baseUrl); }

        @Override public String toString() { return "Ready(baseUrl=" + baseUrl + ")"; }
    }
}
