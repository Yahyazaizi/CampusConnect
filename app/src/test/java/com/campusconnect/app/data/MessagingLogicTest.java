package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class MessagingLogicTest {
    private final ZoneId zone = ZoneId.of("UTC");
    private static final long NOW = 1_800_000_000_000L;   // jour J
    private static final long H = 3_600_000L;
    private static final long DAY = 24 * H;

    /** Constructeur de conversations de test (valeurs par défaut de l'ancien helper Kotlin). */
    private static final class Conv {
        private final String id;
        private String a = "alice";
        private String b = "bob";
        private Long lastAt = null;
        private long createdAt = 0;
        private String createdBy = null;
        private Map<String, Long> unread = Collections.emptyMap();
        private String text = null;
        private String sender = null;

        Conv(String id) { this.id = id; }

        Conv a(String v) { a = v; return this; }
        Conv b(String v) { b = v; return this; }
        Conv lastAt(long v) { lastAt = v; return this; }
        Conv createdAt(long v) { createdAt = v; return this; }
        Conv createdBy(String v) { createdBy = v; return this; }
        Conv unread(Map<String, Long> v) { unread = v; return this; }
        Conv text(String v) { text = v; return this; }
        Conv sender(String v) { sender = v; return this; }

        Conversation build() {
            List<String> participants = new ArrayList<>(Arrays.asList(a, b));
            Collections.sort(participants);
            Map<String, ChatMember> members = new LinkedHashMap<>();
            members.put(a, new ChatMember("Alice Martin", "pa"));
            members.put(b, new ChatMember("Bob Durand", ""));
            Conversation c = new Conversation();
            c.setId(id);
            c.setParticipants(participants);
            c.setMembers(members);
            c.setUnread(unread);
            c.setLastMessageText(text);
            c.setLastMessageSenderId(sender);
            c.setLastMessageAt(lastAt == null ? null : new Timestamp(new Date(lastAt)));
            c.setCreatedBy(createdBy != null ? createdBy : a);
            c.setCreatedAt(new Timestamp(new Date(createdAt)));
            return c;
        }
    }

    private static Conv conv(String id) { return new Conv(id); }

    private static Map<String, Long> unread(Object... kv) {
        Map<String, Long> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Long) kv[i + 1]);
        return m;
    }

    private static PrivateMessage msg(String id, Long at) { return msg(id, at, "t"); }

    private static PrivateMessage msg(String id, Long at, String text) {
        return new PrivateMessage(id, "alice", text, at == null ? null : new Timestamp(new Date(at)));
    }

    private static List<String> ids(List<?> list) {
        List<String> out = new ArrayList<>();
        for (Object o : list) out.add(o instanceof Conversation ? ((Conversation) o).getId() : ((PrivateMessage) o).getId());
        return out;
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    // --- identifiants et recherche ---

    @Test
    public void identifiantDeConversationTrieEtSymetriqueIdentiqueAuServeur() {
        assertEquals("alice_bob", MessagingLogic.conversationId("bob", "alice"));
        assertEquals("alice_bob", MessagingLogic.conversationId("alice", "bob"));
        assertNull(MessagingLogic.conversationId("alice", "alice"));
        assertNull(MessagingLogic.conversationId("a_b", "c"));
        assertNull(MessagingLogic.conversationId("a/b", "c"));
        assertNull(MessagingLogic.conversationId("", "c"));
    }

    @Test
    public void normalisationDeLaRechercheCommeLeServeur() {
        assertEquals("eloise ben-ali", MessagingLogic.normalize("  ÉLOÏSE   Ben-Ali "));
        assertEquals("eloise", MessagingLogic.searchPrefix("Éloïse"));
        assertNull(MessagingLogic.searchPrefix("é"));
        assertNull(MessagingLogic.searchPrefix("   a "));
    }

    @Test
    public void texteAEnvoyer() {
        assertEquals("salut", MessagingLogic.cleanText("  salut \n"));
        assertNull(MessagingLogic.cleanText("   "));
        assertNull(MessagingLogic.cleanText(""));
        assertNull(MessagingLogic.cleanText(rep("x", ChatLimits.TEXT_MAX + 1)));
        assertEquals(ChatLimits.TEXT_MAX, MessagingLogic.cleanText(rep("x", ChatLimits.TEXT_MAX)).length());
    }

    @Test
    public void initialesEtCouleurStable() {
        assertEquals("AM", MessagingLogic.initials("alice martin durand"));
        assertEquals("B", MessagingLogic.initials(" bob "));
        assertEquals("?", MessagingLogic.initials("  "));
        assertEquals(MessagingLogic.colorIndex("uid1", 8), MessagingLogic.colorIndex("uid1", 8));
        int i1 = MessagingLogic.colorIndex(rep("x", 50) + "zzzz", 8);
        assertTrue(i1 >= 0 && i1 <= 7);
        int i2 = MessagingLogic.colorIndex("polygenelubricants", 8);   // hashCode négatif géré
        assertTrue(i2 >= 0 && i2 <= 7);
    }

    // --- liste de conversations ---

    @Test
    public void autreParticipantApercuEtNonLus() {
        Conversation c = conv("alice_bob").unread(unread("alice", 3L, "bob", 0L)).text("Salut").sender("bob").build();
        assertEquals("bob", MessagingLogic.otherUid(c, "alice"));
        assertEquals("Bob Durand", MessagingLogic.otherMember(c, "alice").getName());
        assertEquals("Alice Martin", MessagingLogic.otherMember(c, "bob").getName());
        assertEquals(3, MessagingLogic.unreadFor(c, "alice"));
        assertEquals(0, MessagingLogic.unreadFor(c, "bob"));
        Conversation noUnread = conv("alice_bob").unread(Collections.<String, Long>emptyMap()).text("Salut").sender("bob").build();
        assertEquals(0, MessagingLogic.unreadFor(noUnread, "alice"));
        Conversation negative = conv("alice_bob").unread(unread("alice", -4L)).text("Salut").sender("bob").build();
        assertEquals(0, MessagingLogic.unreadFor(negative, "alice"));
        assertEquals("Salut", MessagingLogic.preview(c, "alice"));
        assertEquals("Toi : Salut", MessagingLogic.preview(c, "bob"));
        assertEquals("Aucun message pour l'instant", MessagingLogic.preview(conv("x").build(), "alice"));
    }

    @Test
    public void totalDesNonLus() {
        List<Conversation> list = Arrays.asList(
                conv("a_b").unread(unread("alice", 2L)).build(),
                conv("a_c").b("carl").unread(unread("alice", 5L)).build(),
                conv("a_d").b("dan").unread(unread("dan", 9L)).build());
        assertEquals(7, MessagingLogic.totalUnread(list, "alice"));
    }

    @Test
    public void conversationsVisiblesEtTriees() {
        Conversation old = conv("a_b").lastAt(NOW - 2 * DAY).text("x").build();
        Conversation recent = conv("a_c").b("carl").lastAt(NOW - H).text("y").build();
        Conversation emptyMine = conv("a_d").b("dan").createdBy("alice").createdAt(NOW - 10).build();       // ouverte par moi, sans message
        Conversation emptyTheirs = conv("a_e").b("eve").createdBy("eve").createdAt(NOW - 5).build();        // ouverte par quelqu'un d'autre
        Conversation foreign = conv("b_c").a("bob").b("carl").lastAt(NOW).text("z").build();                // je n'en suis pas participant
        List<String> ids = ids(MessagingLogic.visible(Arrays.asList(old, recent, emptyMine, emptyTheirs, foreign), "alice"));
        assertEquals(Arrays.asList("a_d", "a_c", "a_b"), ids);
    }

    // --- messages ---

    @Test
    public void fusionSansDoublonOrdreChronologiqueVersionRecuePrioritaire() {
        List<PrivateMessage> a = Arrays.asList(msg("m2", 200L), msg("m3", 300L));
        List<PrivateMessage> b = Arrays.asList(msg("m1", 100L), msg("m3", 300L, "confirmé"), msg("m4", 400L));
        List<PrivateMessage> r = MessagingLogic.merge(a, b);
        assertEquals(Arrays.asList("m1", "m2", "m3", "m4"), ids(r));
        String m3 = null;
        for (PrivateMessage m : r) if (m.getId().equals("m3")) m3 = m.getText();
        assertEquals("confirmé", m3);
    }

    @Test
    public void fusionCumulativeConserveLesAnciensMessagesSortisDeLaFenetreTempsReel() {
        List<PrivateMessage> loadedOlder = Arrays.asList(msg("m1", 100L), msg("m2", 200L));
        List<PrivateMessage> live = Arrays.asList(msg("m3", 300L), msg("m4", 400L));
        assertEquals(Arrays.asList("m1", "m2", "m3", "m4"), ids(MessagingLogic.merge(loadedOlder, live)));
    }

    @Test
    public void messageEnAttenteSansHorodatageAfficheEnDernierEgaliteDepartageeParId() {
        List<PrivateMessage> r = MessagingLogic.merge(Arrays.asList(msg("p", null), msg("b", 100L)), Arrays.asList(msg("a", 100L)));
        assertEquals(Arrays.asList("a", "b", "p"), ids(r));
    }

    // --- dates ---

    @Test
    public void heureDeListeSelonLAnciennete() {
        long n = 1_799_990_400_000L + 12 * H;         // un instant arbitraire
        assertEquals(MessagingLogic.timeText(n - H, zone), MessagingLogic.listTime(n - H, n, zone));
        assertEquals("Hier", MessagingLogic.listTime(n - DAY, n, zone));
        assertFalse(MessagingLogic.listTime(n - 3 * DAY, n, zone).contains("/"));      // jour de la semaine
        assertTrue(MessagingLogic.listTime(n - 20 * DAY, n, zone).contains("/"));      // date courte
    }

    @Test
    public void separateursDeJour() {
        long n = 1_799_990_400_000L + 12 * H;
        assertEquals("Aujourd'hui", MessagingLogic.dayLabel(n - H, n, zone));
        assertEquals("Hier", MessagingLogic.dayLabel(n - DAY, n, zone));
        assertTrue(Character.isUpperCase(MessagingLogic.dayLabel(n - 30 * DAY, n, zone).charAt(0)));
        assertTrue(MessagingLogic.sameDay(n, n - H, zone));
        assertFalse(MessagingLogic.sameDay(n, n - DAY, zone));
    }
}
