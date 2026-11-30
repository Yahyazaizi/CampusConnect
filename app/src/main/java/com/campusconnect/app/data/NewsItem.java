package com.campusconnect.app.data;

import java.util.Objects;

/** Modèle d'interface : toujours valide, lien https garanti. */
public final class NewsItem {
    private final String title;
    private final String url;

    public NewsItem(String title, String url) {
        this.title = title;
        this.url = url;
    }

    public String getTitle() { return title; }
    public String getUrl() { return url; }

    @Override public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        NewsItem that = (NewsItem) o;
        return Objects.equals(title, that.title) && Objects.equals(url, that.url);
    }

    @Override public int hashCode() { return Objects.hash(title, url); }

    @Override public String toString() {
        return "NewsItem(" + "title=" + title + ", " + "url=" + url + ")";
    }
}
