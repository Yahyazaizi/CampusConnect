package com.campusconnect.app.data;

import java.util.Objects;

public final class ParticipantSummary {
    private final int registered;
    private final int present;
    private final int cancelled;

    public ParticipantSummary(int registered, int present, int cancelled) {
        this.registered = registered;
        this.present = present;
        this.cancelled = cancelled;
    }

    public int getRegistered() { return registered; }
    public int getPresent() { return present; }
    public int getCancelled() { return cancelled; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ParticipantSummary that = (ParticipantSummary) o;
        return Objects.equals(registered, that.registered) && Objects.equals(present, that.present) && Objects.equals(cancelled, that.cancelled);
    }

    @Override public int hashCode() { return Objects.hash(registered, present, cancelled); }

    @Override public String toString() {
        return "ParticipantSummary(" + "registered=" + registered + ", " + "present=" + present + ", " + "cancelled=" + cancelled + ")";
    }
}
