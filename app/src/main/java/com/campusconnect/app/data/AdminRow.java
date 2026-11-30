package com.campusconnect.app.data;

import java.util.Objects;

public final class AdminRow {
    private final String id;
    private final String title;
    private final String subtitle;
    private final String badge;
    private final long sortMs;

    public AdminRow(String id, String title, String subtitle, String badge, long sortMs) {
        this.id = id;
        this.title = title;
        this.subtitle = subtitle;
        this.badge = badge;
        this.sortMs = sortMs;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getSubtitle() { return subtitle; }
    public String getBadge() { return badge; }
    public long getSortMs() { return sortMs; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AdminRow that = (AdminRow) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(subtitle, that.subtitle) && Objects.equals(badge, that.badge) && Objects.equals(sortMs, that.sortMs);
    }

    @Override public int hashCode() { return Objects.hash(id, title, subtitle, badge, sortMs); }

    @Override public String toString() {
        return "AdminRow(" + "id=" + id + ", " + "title=" + title + ", " + "subtitle=" + subtitle + ", " + "badge=" + badge + ", " + "sortMs=" + sortMs + ")";
    }
}
