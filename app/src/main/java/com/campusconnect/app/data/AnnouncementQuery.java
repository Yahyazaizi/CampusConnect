package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

public final class AnnouncementQuery {
    private final String text;
    @Nullable private final AnnouncementCategory category;
    private final AnnouncementMode mode;

    public AnnouncementQuery() {
        this.text = "";
        this.category = null;
        this.mode = AnnouncementMode.ALL;
    }

    public AnnouncementQuery(String text, @Nullable AnnouncementCategory category, AnnouncementMode mode) {
        this.text = text;
        this.category = category;
        this.mode = mode;
    }

    public AnnouncementQuery(String text) {
        this(text, null, AnnouncementMode.ALL);
    }

    public AnnouncementQuery(String text, @Nullable AnnouncementCategory category) {
        this(text, category, AnnouncementMode.ALL);
    }

    public String getText() { return text; }
    @Nullable public AnnouncementCategory getCategory() { return category; }
    public AnnouncementMode getMode() { return mode; }

    public boolean isDefault() {
        return Texts.isBlank(text) && category == null && mode == AnnouncementMode.ALL;
    }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnnouncementQuery that = (AnnouncementQuery) o;
        return Objects.equals(text, that.text) && Objects.equals(category, that.category) && Objects.equals(mode, that.mode);
    }

    @Override public int hashCode() { return Objects.hash(text, category, mode); }

    @Override public String toString() {
        return "AnnouncementQuery(" + "text=" + text + ", " + "category=" + category + ", " + "mode=" + mode + ")";
    }
}
