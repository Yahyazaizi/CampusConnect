package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.LocalDate;
import java.util.Objects;

/** onlyWithSeats : true masque les trajets complets ; maxContribution : null = pas de limite, 0 = gratuits seulement. */
public final class RideQuery {
    private final String from;
    private final String to;
    @Nullable private final LocalDate date;
    private final boolean onlyWithSeats;
    @Nullable private final Integer maxContribution;

    public RideQuery() {
        this.from = "";
        this.to = "";
        this.date = null;
        this.onlyWithSeats = true;
        this.maxContribution = null;
    }

    public RideQuery(String from, String to, @Nullable LocalDate date, boolean onlyWithSeats, @Nullable Integer maxContribution) {
        this.from = from;
        this.to = to;
        this.date = date;
        this.onlyWithSeats = onlyWithSeats;
        this.maxContribution = maxContribution;
    }

    public RideQuery(String from) {
        this(from, "", null, true, null);
    }

    public RideQuery(String from, String to) {
        this(from, to, null, true, null);
    }

    public RideQuery(String from, String to, @Nullable LocalDate date) {
        this(from, to, date, true, null);
    }

    public RideQuery(String from, String to, @Nullable LocalDate date, boolean onlyWithSeats) {
        this(from, to, date, onlyWithSeats, null);
    }

    public String getFrom() { return from; }
    public String getTo() { return to; }
    @Nullable public LocalDate getDate() { return date; }
    public boolean getOnlyWithSeats() { return onlyWithSeats; }
    @Nullable public Integer getMaxContribution() { return maxContribution; }

    public boolean isDefault() {
        return Texts.isBlank(from) && Texts.isBlank(to) && date == null && onlyWithSeats && maxContribution == null;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        RideQuery that = (RideQuery) o;
        return Objects.equals(from, that.from) && Objects.equals(to, that.to) && Objects.equals(date, that.date) && Objects.equals(onlyWithSeats, that.onlyWithSeats) && Objects.equals(maxContribution, that.maxContribution);
    }

    @Override public int hashCode() { return Objects.hash(from, to, date, onlyWithSeats, maxContribution); }

    @Override public String toString() {
        return "RideQuery(" + "from=" + from + ", " + "to=" + to + ", " + "date=" + date + ", " + "onlyWithSeats=" + onlyWithSeats + ", " + "maxContribution=" + maxContribution + ")";
    }
}
