package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import com.google.firebase.Timestamp;
import java.util.List;
import java.util.Objects;

public final class AuditPage {
    private final List<AuditEntry> entries;
    @Nullable private final Timestamp cursor;
    private final boolean hasMore;

    public AuditPage(List<AuditEntry> entries, @Nullable Timestamp cursor, boolean hasMore) {
        this.entries = entries;
        this.cursor = cursor;
        this.hasMore = hasMore;
    }

    public List<AuditEntry> getEntries() { return entries; }
    @Nullable public Timestamp getCursor() { return cursor; }
    public boolean getHasMore() { return hasMore; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AuditPage that = (AuditPage) o;
        return Objects.equals(entries, that.entries) && Objects.equals(cursor, that.cursor) && Objects.equals(hasMore, that.hasMore);
    }

    @Override public int hashCode() { return Objects.hash(entries, cursor, hasMore); }

    @Override public String toString() {
        return "AuditPage(" + "entries=" + entries + ", " + "cursor=" + cursor + ", " + "hasMore=" + hasMore + ")";
    }
}
