package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.LocalDate;
import java.util.Objects;

public final class ExamEntry {
    private final ExamItem item;
    private final LocalDate date;
    @Nullable private final Integer startMin;
    @Nullable private final Integer endMin;

    public ExamEntry(ExamItem item, LocalDate date, @Nullable Integer startMin, @Nullable Integer endMin) {
        this.item = item;
        this.date = date;
        this.startMin = startMin;
        this.endMin = endMin;
    }

    public ExamItem getItem() { return item; }
    public LocalDate getDate() { return date; }
    @Nullable public Integer getStartMin() { return startMin; }
    @Nullable public Integer getEndMin() { return endMin; }

    public String timeRange() {
        if (startMin == null || endMin == null) return "Toute la journée";
        return Hhmm.format(startMin) + " \u2013 " + Hhmm.format(endMin);
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ExamEntry that = (ExamEntry) o;
        return Objects.equals(item, that.item) && Objects.equals(date, that.date) && Objects.equals(startMin, that.startMin) && Objects.equals(endMin, that.endMin);
    }

    @Override public int hashCode() { return Objects.hash(item, date, startMin, endMin); }

    @Override public String toString() {
        return "ExamEntry(" + "item=" + item + ", " + "date=" + date + ", " + "startMin=" + startMin + ", " + "endMin=" + endMin + ")";
    }
}
