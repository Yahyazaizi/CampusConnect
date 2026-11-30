package com.campusconnect.app.ui;

import com.campusconnect.app.data.Course;
import com.campusconnect.app.data.ExamEntry;
import com.campusconnect.app.data.ExamItem;
import com.campusconnect.app.data.ScheduleItem;
import java.util.List;
import java.util.Objects;

/** Données prêtes à afficher. invalidCourses / invalidExams : entrées ignorées car illisibles ou incohérentes. */
public final class ScheduleData {
    private final List<Course> courses;
    private final List<ExamEntry> exams;
    private final List<ScheduleItem> invalidCourses;
    private final List<ExamItem> invalidExams;
    private final int skippedDocs;
    private final List<ScheduleItem> rawCourses;

    public ScheduleData(List<Course> courses, List<ExamEntry> exams, List<ScheduleItem> invalidCourses,
                        List<ExamItem> invalidExams, int skippedDocs, List<ScheduleItem> rawCourses) {
        this.courses = courses;
        this.exams = exams;
        this.invalidCourses = invalidCourses;
        this.invalidExams = invalidExams;
        this.skippedDocs = skippedDocs;
        this.rawCourses = rawCourses;
    }

    public List<Course> getCourses() { return courses; }
    public List<ExamEntry> getExams() { return exams; }
    public List<ScheduleItem> getInvalidCourses() { return invalidCourses; }
    public List<ExamItem> getInvalidExams() { return invalidExams; }
    public int getSkippedDocs() { return skippedDocs; }
    public List<ScheduleItem> getRawCourses() { return rawCourses; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ScheduleData)) return false;
        ScheduleData d = (ScheduleData) o;
        return skippedDocs == d.skippedDocs && courses.equals(d.courses) && exams.equals(d.exams)
                && invalidCourses.equals(d.invalidCourses) && invalidExams.equals(d.invalidExams) && rawCourses.equals(d.rawCourses);
    }

    @Override public int hashCode() { return Objects.hash(courses, exams, invalidCourses, invalidExams, skippedDocs, rawCourses); }
}
