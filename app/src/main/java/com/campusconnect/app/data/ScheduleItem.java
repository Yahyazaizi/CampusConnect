package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Un cours de l'emploi du temps (collection schedule). */
public final class ScheduleItem {
    @DocumentId private String id;
    private String course;
    private String teacher;
    private String room;
    private String day;
    private String start;
    private String end;
    private String group;
    private String filiere;
    private int anneeEtude;
    private boolean demo;

    public ScheduleItem() {
        this.id = "";
        this.course = "";
        this.teacher = "";
        this.room = "";
        this.day = "";
        this.start = "";
        this.end = "";
        this.group = "";
        this.filiere = "";
        this.anneeEtude = 0;
        this.demo = false;
    }

    public ScheduleItem(String id, String course, String teacher, String room, String day, String start, String end, String group, String filiere, int anneeEtude, boolean demo) {
        this.id = id;
        this.course = course;
        this.teacher = teacher;
        this.room = room;
        this.day = day;
        this.start = start;
        this.end = end;
        this.group = group;
        this.filiere = filiere;
        this.anneeEtude = anneeEtude;
        this.demo = demo;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCourse() { return course; }
    public void setCourse(String course) { this.course = course; }
    public String getTeacher() { return teacher; }
    public void setTeacher(String teacher) { this.teacher = teacher; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getDay() { return day; }
    public void setDay(String day) { this.day = day; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }
    public String getGroup() { return group; }
    public void setGroup(String group) { this.group = group; }
    public String getFiliere() { return filiere; }
    public void setFiliere(String filiere) { this.filiere = filiere; }
    public int getAnneeEtude() { return anneeEtude; }
    public void setAnneeEtude(int anneeEtude) { this.anneeEtude = anneeEtude; }
    public boolean getDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ScheduleItem that = (ScheduleItem) o;
        return Objects.equals(id, that.id) && Objects.equals(course, that.course) && Objects.equals(teacher, that.teacher) && Objects.equals(room, that.room) && Objects.equals(day, that.day) && Objects.equals(start, that.start) && Objects.equals(end, that.end) && Objects.equals(group, that.group) && Objects.equals(filiere, that.filiere) && Objects.equals(anneeEtude, that.anneeEtude) && Objects.equals(demo, that.demo);
    }

    @Override public int hashCode() { return Objects.hash(id, course, teacher, room, day, start, end, group, filiere, anneeEtude, demo); }

    @Override public String toString() {
        return "ScheduleItem(" + "id=" + id + ", " + "course=" + course + ", " + "teacher=" + teacher + ", " + "room=" + room + ", " + "day=" + day + ", " + "start=" + start + ", " + "end=" + end + ", " + "group=" + group + ", " + "filiere=" + filiere + ", " + "anneeEtude=" + anneeEtude + ", " + "demo=" + demo + ")";
    }
}
