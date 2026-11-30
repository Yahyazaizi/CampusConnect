package com.campusconnect.app.data;

import java.time.LocalDateTime;
import java.util.Objects;

public final class Reminder {
    private final int id;
    private final LocalDateTime triggerAt;
    private final String title;
    private final String text;

    public Reminder(int id, LocalDateTime triggerAt, String title, String text) {
        this.id = id;
        this.triggerAt = triggerAt;
        this.title = title;
        this.text = text;
    }

    public int getId() { return id; }
    public LocalDateTime getTriggerAt() { return triggerAt; }
    public String getTitle() { return title; }
    public String getText() { return text; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Reminder that = (Reminder) o;
        return Objects.equals(id, that.id) && Objects.equals(triggerAt, that.triggerAt) && Objects.equals(title, that.title) && Objects.equals(text, that.text);
    }

    @Override public int hashCode() { return Objects.hash(id, triggerAt, title, text); }

    @Override public String toString() {
        return "Reminder(" + "id=" + id + ", " + "triggerAt=" + triggerAt + ", " + "title=" + title + ", " + "text=" + text + ")";
    }
}
