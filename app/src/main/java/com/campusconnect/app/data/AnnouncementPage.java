package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.firestore.DocumentSnapshot;
import java.util.List;
import java.util.Objects;

/** Une page d'annonces. {@code cursor} sert à demander la suivante ; {@code skipped} = documents illisibles ignorés. */
public final class AnnouncementPage {
    private final List<Announcement> items;
    @Nullable private final DocumentSnapshot cursor;
    private final boolean hasMore;
    private final int skipped;

    public AnnouncementPage(List<Announcement> items, @Nullable DocumentSnapshot cursor, boolean hasMore, int skipped) {
        this.items = items;
        this.cursor = cursor;
        this.hasMore = hasMore;
        this.skipped = skipped;
    }

    public List<Announcement> getItems() { return items; }
    @Nullable public DocumentSnapshot getCursor() { return cursor; }
    public boolean getHasMore() { return hasMore; }
    public int getSkipped() { return skipped; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AnnouncementPage)) return false;
        AnnouncementPage that = (AnnouncementPage) o;
        return hasMore == that.hasMore && skipped == that.skipped && Objects.equals(items, that.items) && Objects.equals(cursor, that.cursor);
    }

    @Override public int hashCode() { return Objects.hash(items, cursor, hasMore, skipped); }

    @Override public String toString() {
        return "AnnouncementPage(items=" + items + ", cursor=" + cursor + ", hasMore=" + hasMore + ", skipped=" + skipped + ")";
    }
}
