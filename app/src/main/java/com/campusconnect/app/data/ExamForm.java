package com.campusconnect.app.data;

import java.util.Objects;

public final class ExamForm {
    private final String id;
    private final String title;
    private final String type;
    private final String date;
    private final String start;
    private final String end;
    private final String room;
    private final String filiere;
    private final String annee;
    private final String group;
    private final String description;
    private final boolean demo;

    public ExamForm() {
        this.id = "";
        this.title = "";
        this.type = "EXAMEN";
        this.date = "";
        this.start = "";
        this.end = "";
        this.room = "";
        this.filiere = "";
        this.annee = "";
        this.group = "";
        this.description = "";
        this.demo = false;
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room, String filiere, String annee, String group, String description, boolean demo) {
        this.id = id;
        this.title = title;
        this.type = type;
        this.date = date;
        this.start = start;
        this.end = end;
        this.room = room;
        this.filiere = filiere;
        this.annee = annee;
        this.group = group;
        this.description = description;
        this.demo = demo;
    }

    public ExamForm(String id) {
        this(id, "", "EXAMEN", "", "", "", "", "", "", "", "", false);
    }

    public ExamForm(String id, String title) {
        this(id, title, "EXAMEN", "", "", "", "", "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type) {
        this(id, title, type, "", "", "", "", "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date) {
        this(id, title, type, date, "", "", "", "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start) {
        this(id, title, type, date, start, "", "", "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end) {
        this(id, title, type, date, start, end, "", "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room) {
        this(id, title, type, date, start, end, room, "", "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room, String filiere) {
        this(id, title, type, date, start, end, room, filiere, "", "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room, String filiere, String annee) {
        this(id, title, type, date, start, end, room, filiere, annee, "", "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room, String filiere, String annee, String group) {
        this(id, title, type, date, start, end, room, filiere, annee, group, "", false);
    }

    public ExamForm(String id, String title, String type, String date, String start, String end, String room, String filiere, String annee, String group, String description) {
        this(id, title, type, date, start, end, room, filiere, annee, group, description, false);
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getType() { return type; }
    public String getDate() { return date; }
    public String getStart() { return start; }
    public String getEnd() { return end; }
    public String getRoom() { return room; }
    public String getFiliere() { return filiere; }
    public String getAnnee() { return annee; }
    public String getGroup() { return group; }
    public String getDescription() { return description; }
    public boolean getDemo() { return demo; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ExamForm that = (ExamForm) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(type, that.type) && Objects.equals(date, that.date) && Objects.equals(start, that.start) && Objects.equals(end, that.end) && Objects.equals(room, that.room) && Objects.equals(filiere, that.filiere) && Objects.equals(annee, that.annee) && Objects.equals(group, that.group) && Objects.equals(description, that.description) && Objects.equals(demo, that.demo);
    }

    @Override public int hashCode() { return Objects.hash(id, title, type, date, start, end, room, filiere, annee, group, description, demo); }

    @Override public String toString() {
        return "ExamForm(" + "id=" + id + ", " + "title=" + title + ", " + "type=" + type + ", " + "date=" + date + ", " + "start=" + start + ", " + "end=" + end + ", " + "room=" + room + ", " + "filiere=" + filiere + ", " + "annee=" + annee + ", " + "group=" + group + ", " + "description=" + description + ", " + "demo=" + demo + ")";
    }
}
