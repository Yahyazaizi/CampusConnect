package com.campusconnect.app.data;

import java.util.Objects;

/** yyyy-MM-dd pour expires, vide = n'expire jamais. */
public final class AnnouncementForm {
    private final String id;
    private final String title;
    private final String body;
    private final String category;
    private final String priority;
    private final String expires;

    public AnnouncementForm() {
        this.id = "";
        this.title = "";
        this.body = "";
        this.category = AnnouncementCategory.GENERAL.name();
        this.priority = AnnouncementPriority.NORMALE.name();
        this.expires = "";
    }

    public AnnouncementForm(String id, String title, String body, String category, String priority, String expires) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.category = category;
        this.priority = priority;
        this.expires = expires;
    }

    public AnnouncementForm(String id) {
        this(id, "", "", AnnouncementCategory.GENERAL.name(), AnnouncementPriority.NORMALE.name(), "");
    }

    public AnnouncementForm(String id, String title) {
        this(id, title, "", AnnouncementCategory.GENERAL.name(), AnnouncementPriority.NORMALE.name(), "");
    }

    public AnnouncementForm(String id, String title, String body) {
        this(id, title, body, AnnouncementCategory.GENERAL.name(), AnnouncementPriority.NORMALE.name(), "");
    }

    public AnnouncementForm(String id, String title, String body, String category) {
        this(id, title, body, category, AnnouncementPriority.NORMALE.name(), "");
    }

    public AnnouncementForm(String id, String title, String body, String category, String priority) {
        this(id, title, body, category, priority, "");
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getBody() { return body; }
    public String getCategory() { return category; }
    public String getPriority() { return priority; }
    public String getExpires() { return expires; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnnouncementForm that = (AnnouncementForm) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(body, that.body) && Objects.equals(category, that.category) && Objects.equals(priority, that.priority) && Objects.equals(expires, that.expires);
    }

    @Override public int hashCode() { return Objects.hash(id, title, body, category, priority, expires); }

    @Override public String toString() {
        return "AnnouncementForm(" + "id=" + id + ", " + "title=" + title + ", " + "body=" + body + ", " + "category=" + category + ", " + "priority=" + priority + ", " + "expires=" + expires + ")";
    }
}
