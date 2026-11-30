package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class NewsMapper {
    private NewsMapper() {}

    public static final int MAX_ITEMS = 20;
    public static final int TITLE_MAX = 120;

    @Nullable
    private static String safeUrl(@Nullable String raw) {
        String text = raw == null ? "" : Texts.trim(raw);
        if (text.isEmpty() || text.length() > 500) return null;
        URI uri;
        try {
            uri = new URI(text);
        } catch (Exception e) {
            return null;
        }
        boolean ok = "https".equalsIgnoreCase(uri.getScheme())
                && uri.getHost() != null && !Texts.isBlank(uri.getHost())
                && uri.getUserInfo() == null;
        return ok ? text : null;
    }

    /** Entrées invalides ignorées (comptées), doublons d'URL retirés, liste bornée. Une réponse nulle ou vide donne une liste vide. */
    public static NewsMapping map(@Nullable List<NewsDto> dtos) {
        Map<String, NewsItem> out = new LinkedHashMap<>();
        int dropped = 0;
        if (dtos != null) {
            for (NewsDto d : dtos) {
                String rawTitle = d == null || d.getTitle() == null ? "" : Texts.trim(d.getTitle());
                String title = Texts.take(rawTitle, TITLE_MAX);
                String url = safeUrl(d == null ? null : d.getUrl());
                if (title.isEmpty() || url == null || out.containsKey(url)) { dropped++; continue; }
                if (out.size() < MAX_ITEMS) out.put(url, new NewsItem(title, url)); else dropped++;
            }
        }
        return new NewsMapping(new ArrayList<>(out.values()), dropped);
    }
}
