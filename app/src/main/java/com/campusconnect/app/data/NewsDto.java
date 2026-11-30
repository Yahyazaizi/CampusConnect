package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.util.Objects;

/** Contrat JSON de GET v1/news (tous les champs nullables : on ne fait pas confiance au serveur). */
public final class NewsDto {
    @Nullable private String title;
    @Nullable private String url;

    public NewsDto() {
        this.title = null;
        this.url = null;
    }

    public NewsDto(@Nullable String title, @Nullable String url) {
        this.title = title;
        this.url = url;
    }

    @Nullable public String getTitle() { return title; }
    public void setTitle(@Nullable String title) { this.title = title; }
    @Nullable public String getUrl() { return url; }
    public void setUrl(@Nullable String url) { this.url = url; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        NewsDto that = (NewsDto) o;
        return Objects.equals(title, that.title) && Objects.equals(url, that.url);
    }

    @Override public int hashCode() { return Objects.hash(title, url); }

    @Override public String toString() {
        return "NewsDto(" + "title=" + title + ", " + "url=" + url + ")";
    }
}
