package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class Attendance {
    private final long registered;
    private final long attended;
    private final long cancelled;
    @Nullable private final Double rate;
    private final boolean partial;

    public Attendance(long registered, long attended, long cancelled, @Nullable Double rate, boolean partial) {
        this.registered = registered;
        this.attended = attended;
        this.cancelled = cancelled;
        this.rate = rate;
        this.partial = partial;
    }

    public long getRegistered() { return registered; }
    public long getAttended() { return attended; }
    public long getCancelled() { return cancelled; }
    @Nullable public Double getRate() { return rate; }
    public boolean getPartial() { return partial; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Attendance that = (Attendance) o;
        return Objects.equals(registered, that.registered) && Objects.equals(attended, that.attended) && Objects.equals(cancelled, that.cancelled) && Objects.equals(rate, that.rate) && Objects.equals(partial, that.partial);
    }

    @Override public int hashCode() { return Objects.hash(registered, attended, cancelled, rate, partial); }

    @Override public String toString() {
        return "Attendance(" + "registered=" + registered + ", " + "attended=" + attended + ", " + "cancelled=" + cancelled + ", " + "rate=" + rate + ", " + "partial=" + partial + ")";
    }
}
