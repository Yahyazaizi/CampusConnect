package com.campusconnect.app.data;

import java.util.Objects;

public final class ChatSummary {
    private final String id;
    private final String title;
    private final long updatedAtMillis;
    private final AssistantLang lang;

    public ChatSummary(String id, String title, long updatedAtMillis, AssistantLang lang) {
        this.id = id;
        this.title = title;
        this.updatedAtMillis = updatedAtMillis;
        this.lang = lang;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public long getUpdatedAtMillis() { return updatedAtMillis; }
    public AssistantLang getLang() { return lang; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ChatSummary that = (ChatSummary) o;
        return Objects.equals(id, that.id) && Objects.equals(title, that.title) && Objects.equals(updatedAtMillis, that.updatedAtMillis) && Objects.equals(lang, that.lang);
    }

    @Override public int hashCode() { return Objects.hash(id, title, updatedAtMillis, lang); }

    @Override public String toString() {
        return "ChatSummary(" + "id=" + id + ", " + "title=" + title + ", " + "updatedAtMillis=" + updatedAtMillis + ", " + "lang=" + lang + ")";
    }
}
