package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

// Logique pure de la messagerie privée (testable sans Android ni Firebase).
// Rappel : la sécurité (participants, expéditeur, compteurs) est appliquée par firestore.rules et les Cloud Functions.
public final class MessagingLogic {
    private MessagingLogic() {}

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern UID_OK = Pattern.compile("^[A-Za-z0-9]{1,128}$");

    /** Identique à normalizeName() côté serveur : minuscules, sans accents, espaces simplifiés. */
    public static String normalize(String s) {
        String noMarks = MARKS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return SPACES.matcher(Texts.trim(noMarks.toLowerCase(Locale.ROOT))).replaceAll(" ");
    }

    /** Préfixe de recherche dans l'annuaire, ou null si trop court. */
    @Nullable
    public static String searchPrefix(String input) {
        String n = normalize(input);
        return n.length() >= ChatLimits.SEARCH_MIN ? n : null;
    }

    /** Identifiant déterministe d'une paire (même règle que le serveur ; uid alphanumériques uniquement). */
    @Nullable
    public static String conversationId(String a, String b) {
        if (a.equals(b) || !UID_OK.matcher(a).matches() || !UID_OK.matcher(b).matches()) return null;
        return a.compareTo(b) < 0 ? a + "_" + b : b + "_" + a;
    }

    /** Texte prêt à envoyer (espaces extrêmes retirés), ou null s'il est vide ou trop long. */
    @Nullable
    public static String cleanText(String raw) {
        String t = Texts.trim(raw);
        return (!t.isEmpty() && t.length() <= ChatLimits.TEXT_MAX) ? t : null;
    }

    public static String initials(String name) {
        List<String> parts = new ArrayList<>();
        for (String p : SPACES.split(Texts.trim(name), -1)) if (!p.isEmpty()) parts.add(p);
        if (parts.isEmpty()) return "?";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < Math.min(2, parts.size()); i++) {
            sb.append(parts.get(i).substring(0, 1).toUpperCase(Locale.ROOT));
        }
        return sb.toString();
    }

    public static int colorIndex(String seed, int size) {
        return ((seed.hashCode() % size) + size) % size;
    }

    // --- Conversations ---

    @Nullable
    public static String otherUid(Conversation c, String me) {
        for (String p : c.getParticipants()) if (!p.equals(me)) return p;
        return null;
    }

    public static ChatMember otherMember(Conversation c, String me) {
        String other = otherUid(c, me);
        ChatMember m = other == null ? null : c.getMembers().get(other);
        return m != null ? m : new ChatMember("Étudiant", "");
    }

    public static int unreadFor(Conversation c, String me) {
        Long v = c.getUnread().get(me);
        long n = v == null ? 0L : v;
        return (int) Math.max(0L, Math.min(9999L, n));
    }

    public static int totalUnread(List<Conversation> list, String me) {
        int sum = 0;
        for (Conversation c : list) sum += unreadFor(c, me);
        return sum;
    }

    private static long sortKey(Conversation c) {
        if (c.getLastMessageAt() != null) return c.getLastMessageAt().toDate().getTime();
        if (c.getCreatedAt() != null) return c.getCreatedAt().toDate().getTime();
        return 0L;
    }

    /**
     * Conversations à afficher : où je suis participant, et qui contiennent un message OU que j'ai moi-même ouvertes
     * (une conversation vide ouverte par quelqu'un d'autre n'apparaît pas). Plus récentes d'abord.
     */
    public static List<Conversation> visible(List<Conversation> list, String me) {
        List<Conversation> out = new ArrayList<>();
        for (Conversation c : list) {
            if (c.getParticipants().contains(me) && (c.getLastMessageAt() != null || c.getCreatedBy().equals(me))) out.add(c);
        }
        Collections.sort(out, new Comparator<Conversation>() {
            @Override public int compare(Conversation a, Conversation b) {
                int r = Long.compare(sortKey(b), sortKey(a));
                return r != 0 ? r : a.getId().compareTo(b.getId());
            }
        });
        return out;
    }

    public static String preview(Conversation c, String me) {
        String text = c.getLastMessageText();
        if (text == null || Texts.isBlank(text)) return "Aucun message pour l'instant";
        return me.equals(c.getLastMessageSenderId()) ? "Toi : " + text : text;
    }

    // --- Messages ---

    private static long at(PrivateMessage m) {
        return m.getCreatedAt() != null ? m.getCreatedAt().toDate().getTime() : Long.MAX_VALUE;   // en attente = tout en bas
    }

    /** Fusionne sans doublon (par id ; la version reçue remplace l'ancienne) ; ordre chronologique. */
    public static List<PrivateMessage> merge(List<PrivateMessage> existing, List<PrivateMessage> incoming) {
        Map<String, PrivateMessage> byId = new LinkedHashMap<>();
        for (PrivateMessage m : existing) byId.put(m.getId(), m);
        for (PrivateMessage m : incoming) byId.put(m.getId(), m);
        List<PrivateMessage> out = new ArrayList<>(byId.values());
        Collections.sort(out, new Comparator<PrivateMessage>() {
            @Override public int compare(PrivateMessage a, PrivateMessage b) {
                int r = Long.compare(at(a), at(b));
                return r != 0 ? r : a.getId().compareTo(b.getId());
            }
        });
        return out;
    }

    // --- Dates ---

    private static final DateTimeFormatter HHMM = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE);
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM/yy", Locale.FRANCE);
    private static final DateTimeFormatter DAY_FULL = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRANCE);
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE);

    private static LocalDate day(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).toLocalDate();
    }

    public static String timeText(long ms) {
        return timeText(ms, ZoneId.systemDefault());
    }

    public static String timeText(long ms, ZoneId zone) {
        return Instant.ofEpochMilli(ms).atZone(zone).format(HHMM);
    }

    public static String listTime(long ms, long nowMs) {
        return listTime(ms, nowMs, ZoneId.systemDefault());
    }

    /** Liste : aujourd'hui -> heure, hier -> « Hier », moins d'une semaine -> jour, sinon date courte. */
    public static String listTime(long ms, long nowMs, ZoneId zone) {
        LocalDate d = day(ms, zone);
        LocalDate today = day(nowMs, zone);
        if (d.equals(today)) return timeText(ms, zone);
        if (d.equals(today.minusDays(1))) return "Hier";
        if (d.isAfter(today.minusDays(7)) && d.isBefore(today)) return Instant.ofEpochMilli(ms).atZone(zone).format(WEEKDAY);
        return Instant.ofEpochMilli(ms).atZone(zone).format(DAY_MONTH);
    }

    public static String dayLabel(long ms, long nowMs) {
        return dayLabel(ms, nowMs, ZoneId.systemDefault());
    }

    /** Séparateur de jour dans la discussion. */
    public static String dayLabel(long ms, long nowMs, ZoneId zone) {
        LocalDate d = day(ms, zone);
        LocalDate today = day(nowMs, zone);
        if (d.equals(today)) return "Aujourd'hui";
        if (d.equals(today.minusDays(1))) return "Hier";
        return Texts.uppercaseFirst(Instant.ofEpochMilli(ms).atZone(zone).format(DAY_FULL));
    }

    public static boolean sameDay(long a, long b) {
        return sameDay(a, b, ZoneId.systemDefault());
    }

    public static boolean sameDay(long a, long b, ZoneId zone) {
        return day(a, zone).equals(day(b, zone));
    }
}
