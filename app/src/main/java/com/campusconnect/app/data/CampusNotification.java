package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import java.util.Objects;

public final class CampusNotification {
    private final String id;
    private final String title;
    private final String body;
    private final NotificationType type;
    private final String targetId;
    private final Timestamp timestamp;
    private final boolean isRead;

    public CampusNotification() {
        this.id = "";
        this.title = "";
        this.body = "";
        this.type = NotificationType.ANNOUNCEMENT;
        this.targetId = "";
        this.timestamp = Timestamp.now();
        this.isRead = false;
    }

    public CampusNotification(String id, String title, String body, NotificationType type, String targetId, Timestamp timestamp, boolean isRead) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.type = type;
        this.targetId = targetId;
        this.timestamp = timestamp;
        this.isRead = isRead;
    }

    public CampusNotification(String id) {
        this(id, "", "", NotificationType.ANNOUNCEMENT, "", Timestamp.now(), false);
    }

    public CampusNotification(String id, String title) {
        this(id, title, "", NotificationType.ANNOUNCEMENT, "", Timestamp.now(), false);
    }

    public CampusNotification(String id, String title, String body) {
        this(id, title, body, NotificationType.ANNOUNCEMENT, "", Timestamp.now(), false);
    }

    public CampusNotification(String id, String title, String body, NotificationType type) {
        this(id, title, body, type, "", Timestamp.now(), false);
    }

    public CampusNotification(String id, String title, String body, NotificationType type, String targetId) {
        this(id, title, body, type, targetId, Timestamp.now(), false);
    }

    public CampusNotification(String id, String title, String body, NotificationType type, String targetId, Timestamp timestamp) {
        this(id, title, body, type, targetId, timestamp, false);
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public NotificationType getType() { return type; }
    public String getTargetId() { return targetId; }
    public Timestamp getTimestamp() { return timestamp; }
    public boolean isRead() { return isRead; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CampusNotification that = (CampusNotification) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(body, that.body) && Objects.equals(type, that.type) && Objects.equals(targetId, that.targetId) && Objects.equals(timestamp, that.timestamp) && Objects.equals(isRead, that.isRead);
    }

    @Override public int hashCode() { return Objects.hash(id, title, body, type, targetId, timestamp, isRead); }

    @Override public String toString() {
        return "CampusNotification(" + "id=" + id + ", " + "title=" + title + ", " + "body=" + body + ", " + "type=" + type + ", " + "targetId=" + targetId + ", " + "timestamp=" + timestamp + ", " + "isRead=" + isRead + ")";
    }
}
