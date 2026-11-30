package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** conversations/{id}/messages/{messageId}. */
public final class PrivateMessage {
    @DocumentId private String id;
    private String senderId;
    private String text;
    @Nullable private Timestamp createdAt;

    public PrivateMessage() {
        this.id = "";
        this.senderId = "";
        this.text = "";
        this.createdAt = null;
    }

    public PrivateMessage(String id, String senderId, String text, @Nullable Timestamp createdAt) {
        this.id = id;
        this.senderId = senderId;
        this.text = text;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PrivateMessage that = (PrivateMessage) o;
        return Objects.equals(id, that.id) && Objects.equals(senderId, that.senderId) && Objects.equals(text, that.text) && Objects.equals(createdAt, that.createdAt);
    }

    @Override public int hashCode() { return Objects.hash(id, senderId, text, createdAt); }

    @Override public String toString() {
        return "PrivateMessage(" + "id=" + id + ", " + "senderId=" + senderId + ", " + "text=" + text + ", " + "createdAt=" + createdAt + ")";
    }
}
