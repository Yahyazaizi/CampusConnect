package com.campusconnect.app.data;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// Logique pure du module annonces (testable sans Android ni Firebase).
public final class AnnouncementEngine {
    private AnnouncementEngine() {}

    private static final Pattern MARKS_MN = Pattern.compile("\\p{Mn}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static long createdMillis(Announcement a) {
        return a.getCreatedAt().toDate().getTime();
    }

    public static boolean isExpired(Announcement a, long nowMillis) {
        return a.getExpiresAt() != null && a.getExpiresAt().toDate().getTime() <= nowMillis;
    }

    /** Minuscules sans accents : « Examen » et « éxamen » se trouvent mutuellement. */
    public static String normalize(String text) {
        return MARKS_MN.matcher(Normalizer.normalize(text, Normalizer.Form.NFD)).replaceAll("").toLowerCase(Locale.ROOT);
    }

    public static boolean matchesText(Announcement a, String text) {
        List<String> tokens = new ArrayList<>();
        for (String t : SPACES.split(normalize(text), -1)) if (!t.isEmpty()) tokens.add(t);
        if (tokens.isEmpty()) return true;
        String haystack = normalize(a.getTitle() + " " + a.getBody() + " " + a.getAuthorName() + " "
                + AnnouncementCategory.from(a.getCategory()).getLabel());
        for (String t : tokens) if (!haystack.contains(t)) return false;
        return true;
    }

    private static final Comparator<Announcement> NEWEST_FIRST = new Comparator<Announcement>() {
        @Override public int compare(Announcement a, Announcement b) {
            int c = Long.compare(createdMillis(b), createdMillis(a));
            return c != 0 ? c : a.getId().compareTo(b.getId());
        }
    };

    public static List<Announcement> sortNewestFirst(List<Announcement> items) {
        List<Announcement> out = new ArrayList<>(items);
        Collections.sort(out, NEWEST_FIRST);
        return out;
    }

    private static List<Announcement> distinctById(List<Announcement> items) {
        Set<String> seen = new HashSet<>();
        List<Announcement> out = new ArrayList<>();
        for (Announcement a : items) if (seen.add(a.getId())) out.add(a);
        return out;
    }

    /** Fusionne deux listes sans doublon d'id (la 2e l'emporte) et trie la plus récente en premier. */
    public static List<Announcement> merge(List<Announcement> existing, List<Announcement> incoming) {
        List<Announcement> all = new ArrayList<>(incoming);
        all.addAll(existing);
        return sortNewestFirst(distinctById(all));
    }

    public static List<Announcement> visible(List<Announcement> items, Map<String, AnnouncementState> states,
                                             AnnouncementQuery query, long nowMillis) {
        return visible(items, states, query, nowMillis, false);
    }

    /**
     * Liste affichée : plus récentes en premier, après recherche, catégorie et mode.
     * Les annonces expirées sont masquées sauf si includeExpired (admins).
     */
    public static List<Announcement> visible(List<Announcement> items, Map<String, AnnouncementState> states,
                                             AnnouncementQuery query, long nowMillis, boolean includeExpired) {
        List<Announcement> out = new ArrayList<>();
        for (Announcement a : sortNewestFirst(items)) {
            if (!includeExpired && isExpired(a, nowMillis)) continue;
            if (query.getCategory() != null && AnnouncementCategory.from(a.getCategory()) != query.getCategory()) continue;
            AnnouncementState st = states.get(a.getId());
            boolean modeOk;
            switch (query.getMode()) {
                case UNREAD: modeOk = !(st != null && st.getRead()); break;
                case FAVORITES: modeOk = st != null && st.getFavorite(); break;
                default: modeOk = true;
            }
            if (modeOk && matchesText(a, query.getText())) out.add(a);
        }
        return out;
    }

    /** Annonces urgentes encore valides, les plus récentes d'abord. */
    public static List<Announcement> urgent(List<Announcement> items, long nowMillis) {
        List<Announcement> out = new ArrayList<>();
        for (Announcement a : sortNewestFirst(distinctById(items))) {
            if (AnnouncementPriority.from(a.getPriority()) == AnnouncementPriority.URGENTE && !isExpired(a, nowMillis)) out.add(a);
        }
        return out;
    }

    public static int unreadCount(List<Announcement> items, Map<String, AnnouncementState> states, long nowMillis) {
        int n = 0;
        for (Announcement a : items) {
            AnnouncementState st = states.get(a.getId());
            if (!isExpired(a, nowMillis) && !(st != null && st.getRead())) n++;
        }
        return n;
    }

    public static String snippet(String body) {
        return snippet(body, 140);
    }

    public static String snippet(String body, int max) {
        String flat = SPACES.matcher(Texts.trim(body)).replaceAll(" ");
        return flat.length() <= max ? flat : Texts.trimEnd(Texts.take(flat, max)) + "…";
    }
}
