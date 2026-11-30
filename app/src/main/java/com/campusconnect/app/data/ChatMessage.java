package com.campusconnect.app.data;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

public final class ChatMessage {
    @DocumentId private String id;
    private String senderId;
    private String senderName;
    private String text;
    private Timestamp createdAt;

    public ChatMessage() {
        this.id = "";
        this.senderId = "";
        this.senderName = "";
        this.text = "";
        this.createdAt = Timestamp.now();
    }

    public ChatMessage(String id, String senderId, String senderName, String text, Timestamp createdAt) {
        this.id = id;
        this.senderId = senderId;
        this.senderName = senderName;
        this.text = text;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatMessage that = (ChatMessage) o;
        return Objects.equals(id, that.id) && Objects.equals(senderId, that.senderId) && Objects.equals(senderName, that.senderName) && Objects.equals(text, that.text) && Objects.equals(createdAt, that.createdAt);
    }

    @Override public int hashCode() { return Objects.hash(id, senderId, senderName, text, createdAt); }

    @Override public String toString() {
        return "ChatMessage(" + "id=" + id + ", " + "senderId=" + senderId + ", " + "senderName=" + senderName + ", " + "text=" + text + ", " + "createdAt=" + createdAt + ")";
    }
}
