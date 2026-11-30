package com.campusconnect.app.data;

import java.util.Objects;

/** Cours dont le jour et les heures ont été lus avec succès. */
public final class Course {
    private final ScheduleItem item;
    private final Weekday day;
    private final int startMin;
    private final int endMin;

    public Course(ScheduleItem item, Weekday day, int startMin, int endMin) {
        this.item = item;
        this.day = day;
        this.startMin = startMin;
        this.endMin = endMin;
    }

    public ScheduleItem getItem() { return item; }
    public Weekday getDay() { return day; }
    public int getStartMin() { return startMin; }
    public int getEndMin() { return endMin; }

    public String timeRange() {
        return Hhmm.format(startMin) + " \u2013 " + Hhmm.format(endMin);
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Course that = (Course) o;
        return Objects.equals(item, that.item) && Objects.equals(day, that.day) && Objects.equals(startMin, that.startMin) && Objects.equals(endMin, that.endMin);
    }

    @Override public int hashCode() { return Objects.hash(item, day, startMin, endMin); }

    @Override public String toString() {
        return "Course(" + "item=" + item + ", " + "day=" + day + ", " + "startMin=" + startMin + ", " + "endMin=" + endMin + ")";
    }
}
