package com.campusconnect.app.data;

import java.util.Objects;

/** Jeton de QR code émis par le serveur (le jeton n'est jamais stocké sur l'appareil au-delà de l'affichage). */
public final class QrTicket {
    private final String token;
    private final long expiresAtMillis;

    public QrTicket(String token, long expiresAtMillis) {
        this.token = token;
        this.expiresAtMillis = expiresAtMillis;
    }

    public String getToken() { return token; }
    public long getExpiresAtMillis() { return expiresAtMillis; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof QrTicket)) return false;
        QrTicket that = (QrTicket) o;
        return expiresAtMillis == that.expiresAtMillis && Objects.equals(token, that.token);
    }

    @Override public int hashCode() { return Objects.hash(token, expiresAtMillis); }

    @Override public String toString() { return "QrTicket(token=" + token + ", expiresAtMillis=" + expiresAtMillis + ")"; }
}
