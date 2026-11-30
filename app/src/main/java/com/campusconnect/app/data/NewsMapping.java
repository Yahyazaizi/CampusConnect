package com.campusconnect.app.data;

import java.util.List;
import java.util.Objects;

public final class NewsMapping {
    private final List<NewsItem> items;
    private final int dropped;

    public NewsMapping(List<NewsItem> items, int dropped) {
        this.items = items;
        this.dropped = dropped;
    }

    public List<NewsItem> getItems() { return items; }
    public int getDropped() { return dropped; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        NewsMapping that = (NewsMapping) o;
        return Objects.equals(items, that.items) && Objects.equals(dropped, that.dropped);
    }

    @Override public int hashCode() { return Objects.hash(items, dropped); }

    @Override public String toString() {
        return "NewsMapping(" + "items=" + items + ", " + "dropped=" + dropped + ")";
    }
}
