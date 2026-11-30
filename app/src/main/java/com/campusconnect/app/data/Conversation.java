package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Conversation privée : conversations/{uid1_uid2}. */
public final class Conversation {
    @DocumentId private String id;
    private String type;
    private List<String> participants;
    private Map<String, ChatMember> members;
    private Map<String, Long> unread;
    @Nullable private String lastMessageText;
    @Nullable private String lastMessageSenderId;
    @Nullable private Timestamp lastMessageAt;
    private String createdBy;
    @Nullable private Timestamp createdAt;

    public Conversation() {
        this.id = "";
        this.type = "PRIVATE";
        this.participants = Collections.emptyList();
        this.members = Collections.emptyMap();
        this.unread = Collections.emptyMap();
        this.lastMessageText = null;
        this.lastMessageSenderId = null;
        this.lastMessageAt = null;
        this.createdBy = "";
        this.createdAt = null;
    }

    public Conversation(String id, String type, List<String> participants, Map<String, ChatMember> members, Map<String, Long> unread, @Nullable String lastMessageText, @Nullable String lastMessageSenderId, @Nullable Timestamp lastMessageAt, String createdBy, @Nullable Timestamp createdAt) {
        this.id = id;
        this.type = type;
        this.participants = participants;
        this.members = members;
        this.unread = unread;
        this.lastMessageText = lastMessageText;
        this.lastMessageSenderId = lastMessageSenderId;
        this.lastMessageAt = lastMessageAt;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public List<String> getParticipants() { return participants; }
    public void setParticipants(List<String> participants) { this.participants = participants; }
    public Map<String, ChatMember> getMembers() { return members; }
    public void setMembers(Map<String, ChatMember> members) { this.members = members; }
    public Map<String, Long> getUnread() { return unread; }
    public void setUnread(Map<String, Long> unread) { this.unread = unread; }
    @Nullable public String getLastMessageText() { return lastMessageText; }
    public void setLastMessageText(@Nullable String lastMessageText) { this.lastMessageText = lastMessageText; }
    @Nullable public String getLastMessageSenderId() { return lastMessageSenderId; }
    public void setLastMessageSenderId(@Nullable String lastMessageSenderId) { this.lastMessageSenderId = lastMessageSenderId; }
    @Nullable public Timestamp getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(@Nullable Timestamp lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    @Nullable public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(@Nullable Timestamp createdAt) { this.createdAt = createdAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Conversation that = (Conversation) o;
        return Objects.equals(id, that.id) && Objects.equals(type, that.type) && Objects.equals(participants, that.participants) && Objects.equals(members, that.members) && Objects.equals(unread, that.unread) && Objects.equals(lastMessageText, that.lastMessageText) && Objects.equals(lastMessageSenderId, that.lastMessageSenderId) && Objects.equals(lastMessageAt, that.lastMessageAt) && Objects.equals(createdBy, that.createdBy) && Objects.equals(createdAt, that.createdAt);
    }

    @Override public int hashCode() { return Objects.hash(id, type, participants, members, unread, lastMessageText, lastMessageSenderId, lastMessageAt, createdBy, createdAt); }

    @Override public String toString() {
        return "Conversation(" + "id=" + id + ", " + "type=" + type + ", " + "participants=" + participants + ", " + "members=" + members + ", " + "unread=" + unread + ", " + "lastMessageText=" + lastMessageText + ", " + "lastMessageSenderId=" + lastMessageSenderId + ", " + "lastMessageAt=" + lastMessageAt + ", " + "createdBy=" + createdBy + ", " + "createdAt=" + createdAt + ")";
    }
}
