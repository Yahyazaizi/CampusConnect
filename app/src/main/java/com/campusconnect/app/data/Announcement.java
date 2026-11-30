package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** Annonce (collection announcements). */
public final class Announcement {
    @DocumentId private String id;
    private String title;
    private String body;
    private String category;
    private String priority;
    private Timestamp createdAt;
    @Nullable private Timestamp updatedAt;
    @Nullable private Timestamp expiresAt;
    private String authorId;
    private String authorName;

    public Announcement() {
        this.id = "";
        this.title = "";
        this.body = "";
        this.category = AnnouncementCategory.GENERAL.name();
        this.priority = AnnouncementPriority.NORMALE.name();
        this.createdAt = Timestamp.now();
        this.updatedAt = null;
        this.expiresAt = null;
        this.authorId = "";
        this.authorName = "";
    }

    public Announcement(String id, String title, String body, String category, String priority, Timestamp createdAt, @Nullable Timestamp updatedAt, @Nullable Timestamp expiresAt, String authorId, String authorName) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.category = category;
        this.priority = priority;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.expiresAt = expiresAt;
        this.authorId = authorId;
        this.authorName = authorName;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    @Nullable public Timestamp getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(@Nullable Timestamp updatedAt) { this.updatedAt = updatedAt; }
    @Nullable public Timestamp getExpiresAt() { return expiresAt; }
    public void setExpiresAt(@Nullable Timestamp expiresAt) { this.expiresAt = expiresAt; }
    public String getAuthorId() { return authorId; }
    public void setAuthorId(String authorId) { this.authorId = authorId; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Announcement that = (Announcement) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(body, that.body) && Objects.equals(category, that.category) && Objects.equals(priority, that.priority) && Objects.equals(createdAt, that.createdAt) && Objects.equals(updatedAt, that.updatedAt) && Objects.equals(expiresAt, that.expiresAt) && Objects.equals(authorId, that.authorId) && Objects.equals(authorName, that.authorName);
    }

    @Override public int hashCode() { return Objects.hash(id, title, body, category, priority, createdAt, updatedAt, expiresAt, authorId, authorName); }

    @Override public String toString() {
        return "Announcement(" + "id=" + id + ", " + "title=" + title + ", " + "body=" + body + ", " + "category=" + category + ", " + "priority=" + priority + ", " + "createdAt=" + createdAt + ", " + "updatedAt=" + updatedAt + ", " + "expiresAt=" + expiresAt + ", " + "authorId=" + authorId + ", " + "authorName=" + authorName + ")";
    }
}
