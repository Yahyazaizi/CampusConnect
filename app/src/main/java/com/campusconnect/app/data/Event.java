package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Événement universitaire (collection events). Ne pas ajouter de propriété calculée. */
public final class Event {
    @DocumentId private String id;
    private String title;
    private String description;
    private String location;
    private Timestamp date;
    @Nullable private Timestamp endsAt;
    @Nullable private Integer capacity;
    private int registeredCount;
    private String organizerId;
    private String organizerName;
    @Nullable private Timestamp createdAt;
    @Nullable private Timestamp updatedAt;
    private List<String> attendees;

    public Event() {
        this.id = "";
        this.title = "";
        this.description = "";
        this.location = "";
        this.date = Timestamp.now();
        this.endsAt = null;
        this.capacity = null;
        this.registeredCount = 0;
        this.organizerId = "";
        this.organizerName = "";
        this.createdAt = null;
        this.updatedAt = null;
        this.attendees = Collections.emptyList();
    }

    public Event(String id, String title, String description, String location, Timestamp date, @Nullable Timestamp endsAt, @Nullable Integer capacity, int registeredCount, String organizerId, String organizerName, @Nullable Timestamp createdAt, @Nullable Timestamp updatedAt, List<String> attendees) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.location = location;
        this.date = date;
        this.endsAt = endsAt;
        this.capacity = capacity;
        this.registeredCount = registeredCount;
        this.organizerId = organizerId;
        this.organizerName = organizerName;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.attendees = attendees;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Timestamp getDate() { return date; }
    public void setDate(Timestamp date) { this.date = date; }
    @Nullable public Timestamp getEndsAt() { return endsAt; }
    public void setEndsAt(@Nullable Timestamp endsAt) { this.endsAt = endsAt; }
    @Nullable public Integer getCapacity() { return capacity; }
    public void setCapacity(@Nullable Integer capacity) { this.capacity = capacity; }
    public int getRegisteredCount() { return registeredCount; }
    public void setRegisteredCount(int registeredCount) { this.registeredCount = registeredCount; }
    public String getOrganizerId() { return organizerId; }
    public void setOrganizerId(String organizerId) { this.organizerId = organizerId; }
    public String getOrganizerName() { return organizerName; }
    public void setOrganizerName(String organizerName) { this.organizerName = organizerName; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }
    @Nullable public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(@Nullable Timestamp updatedAt) { this.updatedAt = updatedAt; }
    public List<String> getAttendees() { return attendees; }
    public void setAttendees(List<String> attendees) { this.attendees = attendees; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Event that = (Event) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(description, that.description) && Objects.equals(location, that.location) && Objects.equals(date, that.date) && Objects.equals(endsAt, that.endsAt) && Objects.equals(capacity, that.capacity) && Objects.equals(registeredCount, that.registeredCount) && Objects.equals(organizerId, that.organizerId) && Objects.equals(organizerName, that.organizerName) && Objects.equals(createdAt, that.createdAt) && Objects.equals(updatedAt, that.updatedAt) && Objects.equals(attendees, that.attendees);
    }

    @Override public int hashCode() { return Objects.hash(id, title, description, location, date, endsAt, capacity, registeredCount, organizerId, organizerName, createdAt, updatedAt, attendees); }

    @Override public String toString() {
        return "Event(" + "id=" + id + ", " + "title=" + title + ", " + "description=" + description + ", " + "location=" + location + ", " + "date=" + date + ", " + "endsAt=" + endsAt + ", " + "capacity=" + capacity + ", " + "registeredCount=" + registeredCount + ", " + "organizerId=" + organizerId + ", " + "organizerName=" + organizerName + ", " + "createdAt=" + createdAt + ", " + "updatedAt=" + updatedAt + ", " + "attendees=" + attendees + ")";
    }
}
