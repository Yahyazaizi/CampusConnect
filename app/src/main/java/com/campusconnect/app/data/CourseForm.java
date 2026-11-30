package com.campusconnect.app.data;

import java.util.Objects;

public final class CourseForm {
    private final String id;
    private final String course;
    private final String teacher;
    private final String room;
    private final String day;
    private final String start;
    private final String end;
    private final String group;
    private final String filiere;
    private final String annee;
    private final boolean demo;

    public CourseForm() {
        this.id = "";
        this.course = "";
        this.teacher = "";
        this.room = "";
        this.day = "";
        this.start = "";
        this.end = "";
        this.group = "";
        this.filiere = "";
        this.annee = "";
        this.demo = false;
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start, String end, String group, String filiere, String annee, boolean demo) {
        this.id = id;
        this.course = course;
        this.teacher = teacher;
        this.room = room;
        this.day = day;
        this.start = start;
        this.end = end;
        this.group = group;
        this.filiere = filiere;
        this.annee = annee;
        this.demo = demo;
    }

    public CourseForm(String id) {
        this(id, "", "", "", "", "", "", "", "", "", false);
    }

    public CourseForm(String id, String course) {
        this(id, course, "", "", "", "", "", "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher) {
        this(id, course, teacher, "", "", "", "", "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room) {
        this(id, course, teacher, room, "", "", "", "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day) {
        this(id, course, teacher, room, day, "", "", "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start) {
        this(id, course, teacher, room, day, start, "", "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start, String end) {
        this(id, course, teacher, room, day, start, end, "", "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start, String end, String group) {
        this(id, course, teacher, room, day, start, end, group, "", "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start, String end, String group, String filiere) {
        this(id, course, teacher, room, day, start, end, group, filiere, "", false);
    }

    public CourseForm(String id, String course, String teacher, String room, String day, String start, String end, String group, String filiere, String annee) {
        this(id, course, teacher, room, day, start, end, group, filiere, annee, false);
    }

    public String getId() { return id; }
    public String getCourse() { return course; }
    public String getTeacher() { return teacher; }
    public String getRoom() { return room; }
    public String getDay() { return day; }
    public String getStart() { return start; }
    public String getEnd() { return end; }
    public String getGroup() { return group; }
    public String getFiliere() { return filiere; }
    public String getAnnee() { return annee; }
    public boolean getDemo() { return demo; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CourseForm that = (CourseForm) o;
        return Objects.equals(id, that.id) && Objects.equals(course, that.course) && Objects.equals(teacher, that.teacher) && Objects.equals(room, that.room) && Objects.equals(day, that.day) && Objects.equals(start, that.start) && Objects.equals(end, that.end) && Objects.equals(group, that.group) && Objects.equals(filiere, that.filiere) && Objects.equals(annee, that.annee) && Objects.equals(demo, that.demo);
    }

    @Override public int hashCode() { return Objects.hash(id, course, teacher, room, day, start, end, group, filiere, annee, demo); }

    @Override public String toString() {
        return "CourseForm(" + "id=" + id + ", " + "course=" + course + ", " + "teacher=" + teacher + ", " + "room=" + room + ", " + "day=" + day + ", " + "start=" + start + ", " + "end=" + end + ", " + "group=" + group + ", " + "filiere=" + filiere + ", " + "annee=" + annee + ", " + "demo=" + demo + ")";
    }
}
