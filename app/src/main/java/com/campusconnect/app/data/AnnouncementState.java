package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentId;
import java.util.Objects;

/** État personnel d'une annonce (users/{uid}/announcementStates/{announcementId}) : lu / favori. */
public final class AnnouncementState {
    private boolean read;
    private boolean favorite;
    @Nullable private Timestamp readAt;

    public AnnouncementState() {
        this.read = false;
        this.favorite = false;
        this.readAt = null;
    }

    public AnnouncementState(boolean read, boolean favorite, @Nullable Timestamp readAt) {
        this.read = read;
        this.favorite = favorite;
        this.readAt = readAt;
    }

    public boolean getRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public boolean getFavorite() { return favorite; }
    public void setFavorite(boolean favorite) { this.favorite = favorite; }
    @Nullable public Timestamp getReadAt() { return readAt; }
    public void setReadAt(@Nullable Timestamp readAt) { this.readAt = readAt; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnnouncementState that = (AnnouncementState) o;
        return Objects.equals(read, that.read) && Objects.equals(favorite, that.favorite) && Objects.equals(readAt, that.readAt);
    }

    @Override public int hashCode() { return Objects.hash(read, favorite, readAt); }

    @Override public String toString() {
        return "AnnouncementState(" + "read=" + read + ", " + "favorite=" + favorite + ", " + "readAt=" + readAt + ")";
    }
}
