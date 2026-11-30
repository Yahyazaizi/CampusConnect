package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

/** Résultat de l'analyse d'une date (jj/mm/aaaa) et d'une heure (hh:mm) saisies. */
public final class ParsedStart {
    @Nullable private final Long millis;
    @Nullable private final String dateError;
    @Nullable private final String timeError;

    public ParsedStart(@Nullable Long millis, @Nullable String dateError, @Nullable String timeError) {
        this.millis = millis;
        this.dateError = dateError;
        this.timeError = timeError;
    }

    @Nullable public Long getMillis() { return millis; }
    @Nullable public String getDateError() { return dateError; }
    @Nullable public String getTimeError() { return timeError; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ParsedStart that = (ParsedStart) o;
        return Objects.equals(millis, that.millis) && Objects.equals(dateError, that.dateError) && Objects.equals(timeError, that.timeError);
    }

    @Override public int hashCode() { return Objects.hash(millis, dateError, timeError); }

    @Override public String toString() {
        return "ParsedStart(" + "millis=" + millis + ", " + "dateError=" + dateError + ", " + "timeError=" + timeError + ")";
    }
}
