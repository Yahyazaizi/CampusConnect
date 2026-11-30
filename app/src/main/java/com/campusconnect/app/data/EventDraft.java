package com.campusconnect.app.data;

import java.util.Objects;

public final class EventDraft {
    private final String title;
    private final String description;
    private final String location;
    private final int capacity;
    private final long startMillis;
    private final long endMillis;

    public EventDraft(String title, String description, String location, int capacity, long startMillis, long endMillis) {
        this.title = title;
        this.description = description;
        this.location = location;
        this.capacity = capacity;
        this.startMillis = startMillis;
        this.endMillis = endMillis;
    }

    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public int getCapacity() { return capacity; }
    public long getStartMillis() { return startMillis; }
    public long getEndMillis() { return endMillis; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EventDraft that = (EventDraft) o;
        return Objects.equals(title, that.title) && Objects.equals(description, that.description) && Objects.equals(location, that.location) && Objects.equals(capacity, that.capacity) && Objects.equals(startMillis, that.startMillis) && Objects.equals(endMillis, that.endMillis);
    }

    @Override public int hashCode() { return Objects.hash(title, description, location, capacity, startMillis, endMillis); }

    @Override public String toString() {
        return "EventDraft(" + "title=" + title + ", " + "description=" + description + ", " + "location=" + location + ", " + "capacity=" + capacity + ", " + "startMillis=" + startMillis + ", " + "endMillis=" + endMillis + ")";
    }
}
