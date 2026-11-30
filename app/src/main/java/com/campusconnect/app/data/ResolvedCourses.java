package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

public final class ResolvedCourses {
    private final List<Course> valid;
    private final List<ScheduleItem> invalid;

    public ResolvedCourses(List<Course> valid, List<ScheduleItem> invalid) {
        this.valid = valid;
        this.invalid = invalid;
    }

    public List<Course> getValid() { return valid; }
    public List<ScheduleItem> getInvalid() { return invalid; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ResolvedCourses that = (ResolvedCourses) o;
        return Objects.equals(valid, that.valid) && Objects.equals(invalid, that.invalid);
    }

    @Override public int hashCode() { return Objects.hash(valid, invalid); }

    @Override public String toString() {
        return "ResolvedCourses(" + "valid=" + valid + ", " + "invalid=" + invalid + ")";
    }
}
