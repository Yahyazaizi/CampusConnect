package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

/** Page de messages plus anciens. */
public final class MessagePage {
    private final List<PrivateMessage> items;
    private final boolean hasMore;
    private final int skipped;

    public MessagePage(List<PrivateMessage> items, boolean hasMore, int skipped) {
        this.items = items;
        this.hasMore = hasMore;
        this.skipped = skipped;
    }

    public List<PrivateMessage> getItems() { return items; }
    public boolean getHasMore() { return hasMore; }
    public int getSkipped() { return skipped; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MessagePage)) return false;
        MessagePage that = (MessagePage) o;
        return hasMore == that.hasMore && skipped == that.skipped && Objects.equals(items, that.items);
    }

    @Override public int hashCode() { return Objects.hash(items, hasMore, skipped); }

    @Override public String toString() { return "MessagePage(items=" + items + ", hasMore=" + hasMore + ", skipped=" + skipped + ")"; }
}
