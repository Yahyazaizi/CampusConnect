package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Participant vu par l'organisateur. */
public final class EventParticipant {
    @DocumentId private String id;
    private String uid;
    private String userName;
    private String status;
    @Nullable private Timestamp registeredAt;
    @Nullable private Timestamp cancelledAt;
    @Nullable private Timestamp attendedAt;

    public EventParticipant() {
        this.id = "";
        this.uid = "";
        this.userName = "";
        this.status = RegistrationStatus.REGISTERED;
        this.registeredAt = null;
        this.cancelledAt = null;
        this.attendedAt = null;
    }

    public EventParticipant(String id, String uid, String userName, String status, @Nullable Timestamp registeredAt, @Nullable Timestamp cancelledAt, @Nullable Timestamp attendedAt) {
        this.id = id;
        this.uid = uid;
        this.userName = userName;
        this.status = status;
        this.registeredAt = registeredAt;
        this.cancelledAt = cancelledAt;
        this.attendedAt = attendedAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }
    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }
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
        EventParticipant that = (EventParticipant) o;
        return Objects.equals(id, that.id) && Objects.equals(uid, that.uid) && Objects.equals(userName, that.userName) && Objects.equals(status, that.status) && Objects.equals(registeredAt, that.registeredAt) && Objects.equals(cancelledAt, that.cancelledAt) && Objects.equals(attendedAt, that.attendedAt);
    }

    @Override public int hashCode() { return Objects.hash(id, uid, userName, status, registeredAt, cancelledAt, attendedAt); }

    @Override public String toString() {
        return "EventParticipant(" + "id=" + id + ", " + "uid=" + uid + ", " + "userName=" + userName + ", " + "status=" + status + ", " + "registeredAt=" + registeredAt + ", " + "cancelledAt=" + cancelledAt + ", " + "attendedAt=" + attendedAt + ")";
    }
}
