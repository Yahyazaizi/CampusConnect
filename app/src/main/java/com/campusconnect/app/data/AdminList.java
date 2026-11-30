package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.regex.Pattern;

public final class AdminList {
    private AdminList() {}

    public static final int PAGE_SIZE = 15;

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{N}]+");

    public static String normalize(String s) {
        String a = MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
        return Texts.trim(NON_ALNUM.matcher(a).replaceAll(" "));
    }

    /** Recherche (titre + détail, sans accent ni casse) et filtre par badge. */
    public static List<AdminRow> filter(List<AdminRow> rows, String query, @Nullable String badge) {
        String q = normalize(query);
        List<AdminRow> out = new ArrayList<>();
        for (AdminRow r : rows) {
            if ((badge == null || r.getBadge().equals(badge))
                    && (q.isEmpty() || normalize(r.getTitle() + " " + r.getSubtitle()).contains(q))) out.add(r);
        }
        Collections.sort(out, new Comparator<AdminRow>() {
            @Override public int compare(AdminRow a, AdminRow b) {
                int c = Long.compare(b.getSortMs(), a.getSortMs());
                return c != 0 ? c : a.getId().compareTo(b.getId());
            }
        });
        return out;
    }

    public static List<String> badges(List<AdminRow> rows) {
        TreeSet<String> set = new TreeSet<>();
        for (AdminRow r : rows) if (!Texts.isBlank(r.getBadge())) set.add(r.getBadge());
        return new ArrayList<>(set);
    }

    public static PageResult<AdminRow> page(List<AdminRow> rows, int page) {
        return page(rows, page, PAGE_SIZE);
    }

    /** Page demandée, ramenée dans les bornes (page trop grande après une suppression, liste vide…). */
    public static PageResult<AdminRow> page(List<AdminRow> rows, int page, int size) {
        int count = rows.isEmpty() ? 1 : (rows.size() + size - 1) / size;
        int p = Math.max(0, Math.min(count - 1, page));
        int from = Math.min(rows.size(), p * size);
        int to = Math.min(rows.size(), from + size);
        return new PageResult<>(new ArrayList<>(rows.subList(from, to)), p, count, rows.size());
    }
}
