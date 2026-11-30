package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Examen ou événement important (collection exams). */
public final class ExamItem {
    @DocumentId private String id;
    private String title;
    private String type;
    private String date;
    private String start;
    private String end;
    private String room;
    private String filiere;
    private int anneeEtude;
    private String group;
    private String description;
    private boolean demo;

    public ExamItem() {
        this.id = "";
        this.title = "";
        this.type = "EXAMEN";
        this.date = "";
        this.start = "";
        this.end = "";
        this.room = "";
        this.filiere = "";
        this.anneeEtude = 0;
        this.group = "";
        this.description = "";
        this.demo = false;
    }

    public ExamItem(String id, String title, String type, String date, String start, String end, String room, String filiere, int anneeEtude, String group, String description, boolean demo) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.date = date;
        this.start = start;
        this.end = end;
        this.room = room;
        this.filiere = filiere;
        this.anneeEtude = anneeEtude;
        this.group = group;
        this.description = description;
        this.demo = demo;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getStart() { return start; }
    public void setStart(String start) { this.start = start; }
    public String getEnd() { return end; }
    public void setEnd(String end) { this.end = end; }
    public String getRoom() { return room; }
    public void setRoom(String room) { this.room = room; }
    public String getFiliere() { return filiere; }
    public void setFiliere(String filiere) { this.filiere = filiere; }
    public int getAnneeEtude() { return anneeEtude; }
    public void setAnneeEtude(int anneeEtude) { this.anneeEtude = anneeEtude; }
    public String getGroup() { return group; }
    public void setGroup(String group) { this.group = group; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean getDemo() { return demo; }
    public void setDemo(boolean demo) { this.demo = demo; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ExamItem that = (ExamItem) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(type, that.type) && Objects.equals(date, that.date) && Objects.equals(start, that.start) && Objects.equals(end, that.end) && Objects.equals(room, that.room) && Objects.equals(filiere, that.filiere) && Objects.equals(anneeEtude, that.anneeEtude) && Objects.equals(group, that.group) && Objects.equals(description, that.description) && Objects.equals(demo, that.demo);
    }

    @Override public int hashCode() { return Objects.hash(id, title, type, date, start, end, room, filiere, anneeEtude, group, description, demo); }

    @Override public String toString() {
        return "ExamItem(" + "id=" + id + ", " + "title=" + title + ", " + "type=" + type + ", " + "date=" + date + ", " + "start=" + start + ", " + "end=" + end + ", " + "room=" + room + ", " + "filiere=" + filiere + ", " + "anneeEtude=" + anneeEtude + ", " + "group=" + group + ", " + "description=" + description + ", " + "demo=" + demo + ")";
    }
}
