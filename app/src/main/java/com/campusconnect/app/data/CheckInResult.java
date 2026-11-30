package com.campusconnect.app.data;

import java.util.Objects;

public final class CheckInResult {
    private final String attendeeName;
    private final long scannedAtMillis;

    public CheckInResult(String attendeeName, long scannedAtMillis) {
        this.attendeeName = attendeeName;
        this.scannedAtMillis = scannedAtMillis;
    }

    public String getAttendeeName() { return attendeeName; }
    public long getScannedAtMillis() { return scannedAtMillis; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CheckInResult)) return false;
        CheckInResult that = (CheckInResult) o;
        return scannedAtMillis == that.scannedAtMillis && Objects.equals(attendeeName, that.attendeeName);
    }

    @Override public int hashCode() { return Objects.hash(attendeeName, scannedAtMillis); }

    @Override public String toString() { return "CheckInResult(attendeeName=" + attendeeName + ", scannedAtMillis=" + scannedAtMillis + ")"; }
}
