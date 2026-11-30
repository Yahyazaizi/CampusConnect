package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

public final class ResolvedExams {
    private final List<ExamEntry> valid;
    private final List<ExamItem> invalid;

    public ResolvedExams(List<ExamEntry> valid, List<ExamItem> invalid) {
        this.valid = valid;
        this.invalid = invalid;
    }

    public List<ExamEntry> getValid() { return valid; }
    public List<ExamItem> getInvalid() { return invalid; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ResolvedExams that = (ResolvedExams) o;
        return Objects.equals(valid, that.valid) && Objects.equals(invalid, that.invalid);
    }

    @Override public int hashCode() { return Objects.hash(valid, invalid); }

    @Override public String toString() {
        return "ResolvedExams(" + "valid=" + valid + ", " + "invalid=" + invalid + ")";
    }
}
