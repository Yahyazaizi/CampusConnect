package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Historique personnel d'une inscription (users/{uid}/eventRegistrations/{eventId}). */
public final class EventRegistration {
    @DocumentId private String id;
    private String eventTitle;
    @Nullable private Timestamp eventDate;
    @Nullable private Timestamp eventEndsAt;
    private String eventLocation;
    private String status;
    @Nullable private Timestamp registeredAt;
    @Nullable private Timestamp cancelledAt;
    @Nullable private Timestamp attendedAt;

    public EventRegistration() {
        this.id = "";
        this.eventTitle = "";
        this.eventDate = null;
        this.eventEndsAt = null;
        this.eventLocation = "";
        this.status = RegistrationStatus.REGISTERED;
        this.registeredAt = null;
        this.cancelledAt = null;
        this.attendedAt = null;
    }

    public EventRegistration(String id, String eventTitle, @Nullable Timestamp eventDate, @Nullable Timestamp eventEndsAt, String eventLocation, String status, @Nullable Timestamp registeredAt, @Nullable Timestamp cancelledAt, @Nullable Timestamp attendedAt) {
        this.id = id;
        this.eventTitle = eventTitle;
        this.eventDate = eventDate;
        this.eventEndsAt = eventEndsAt;
        this.eventLocation = eventLocation;
        this.status = status;
        this.registeredAt = registeredAt;
        this.cancelledAt = cancelledAt;
        this.attendedAt = attendedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getEventTitle() { return eventTitle; }
    public void setEventTitle(String eventTitle) { this.eventTitle = eventTitle; }
    @Nullable public Timestamp getEventDate() { return eventDate; }
    public void setEventDate(@Nullable Timestamp eventDate) { this.eventDate = eventDate; }
    @Nullable public Timestamp getEventEndsAt() { return eventEndsAt; }
    public void setEventEndsAt(@Nullable Timestamp eventEndsAt) { this.eventEndsAt = eventEndsAt; }
    public String getEventLocation() { return eventLocation; }
    public void setEventLocation(String eventLocation) { this.eventLocation = eventLocation; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    @Nullable public Timestamp getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(@Nullable Timestamp registeredAt) { this.registeredAt = registeredAt; }
    @Nullable public Timestamp getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(@Nullable Timestamp cancelledAt) { this.cancelledAt = cancelledAt; }
    @Nullable public Timestamp getAttendedAt() { return attendedAt; }
    public void setAttendedAt(@Nullable Timestamp attendedAt) { this.attendedAt = attendedAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        EventRegistration that = (EventRegistration) o;
        return Objects.equals(id, that.id) && Objects.equals(eventTitle, that.eventTitle) && Objects.equals(eventDate, that.eventDate) && Objects.equals(eventEndsAt, that.eventEndsAt) && Objects.equals(eventLocation, that.eventLocation) && Objects.equals(status, that.status) && Objects.equals(registeredAt, that.registeredAt) && Objects.equals(cancelledAt, that.cancelledAt) && Objects.equals(attendedAt, that.attendedAt);
    }

    @Override public int hashCode() { return Objects.hash(id, eventTitle, eventDate, eventEndsAt, eventLocation, status, registeredAt, cancelledAt, attendedAt); }

    @Override public String toString() {
        return "EventRegistration(" + "id=" + id + ", " + "eventTitle=" + eventTitle + ", " + "eventDate=" + eventDate + ", " + "eventEndsAt=" + eventEndsAt + ", " + "eventLocation=" + eventLocation + ", " + "status=" + status + ", " + "registeredAt=" + registeredAt + ", " + "cancelledAt=" + cancelledAt + ", " + "attendedAt=" + attendedAt + ")";
    }
}
