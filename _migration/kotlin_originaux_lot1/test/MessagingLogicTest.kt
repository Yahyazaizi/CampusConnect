package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessagingLogicTest {
    private val zone = ZoneId.of("UTC")
    private val now = 1_800_000_000_000L   // jour J
    private val h = 3_600_000L
    private val day = 24 * h

    private fun conv(
        id: String, a: String = "alice", b: String = "bob", lastAt: Long? = null, createdAt: Long = 0, createdBy: String = a,
        unread: Map<String, Long> = emptyMap(), text: String? = null, sender: String? = null
    ) = Conversation(
        id = id, participants = listOf(a, b).sorted(),
        members = mapOf(a to ChatMember("Alice Martin", "pa"), b to ChatMember("Bob Durand")),
        unread = unread, lastMessageText = text, lastMessageSenderId = sender,
        lastMessageAt = lastAt?.let { Timestamp(Date(it)) }, createdBy = createdBy, createdAt = Timestamp(Date(createdAt))
    )

    private fun msg(id: String, at: Long?, text: String = "t", sender: String = "alice") =
        PrivateMessage(id, sender, text, at?.let { Timestamp(Date(it)) })

    // --- identifiants et recherche ---

    @Test
    fun `identifiant de conversation trie et symetrique, identique au serveur`() {
        assertEquals("alice_bob", MessagingLogic.conversationId("bob", "alice"))
        assertEquals("alice_bob", MessagingLogic.conversationId("alice", "bob"))
        assertNull(MessagingLogic.conversationId("alice", "alice"))
        assertNull(MessagingLogic.conversationId("a_b", "c"))
        assertNull(MessagingLogic.conversationId("a/b", "c"))
        assertNull(MessagingLogic.conversationId("", "c"))
    }

    @Test
    fun `normalisation de la recherche comme le serveur`() {
        assertEquals("eloise ben-ali", MessagingLogic.normalize("  ÉLOÏSE   Ben-Ali "))
        assertEquals("eloise", MessagingLogic.searchPrefix("Éloïse"))
        assertNull(MessagingLogic.searchPrefix("é"))
        assertNull(MessagingLogic.searchPrefix("   a "))
    }

    @Test
    fun `texte a envoyer`() {
        assertEquals("salut", MessagingLogic.cleanText("  salut \n"))
        assertNull(MessagingLogic.cleanText("   "))
        assertNull(MessagingLogic.cleanText(""))
        assertNull(MessagingLogic.cleanText("x".repeat(ChatLimits.TEXT_MAX + 1)))
        assertEquals(ChatLimits.TEXT_MAX, MessagingLogic.cleanText("x".repeat(ChatLimits.TEXT_MAX))?.length)
    }

    @Test
    fun `initiales et couleur stable`() {
        assertEquals("AM", MessagingLogic.initials("alice martin durand"))
        assertEquals("B", MessagingLogic.initials(" bob "))
        assertEquals("?", MessagingLogic.initials("  "))
        assertEquals(MessagingLogic.colorIndex("uid1", 8), MessagingLogic.colorIndex("uid1", 8))
        assertTrue(MessagingLogic.colorIndex("x".repeat(50) + "zzzz", 8) in 0..7)
        assertTrue(MessagingLogic.colorIndex("polygenelubricants", 8) in 0..7)   // hashCode négatif géré
    }

    // --- liste de conversations ---

    @Test
    fun `autre participant, apercu et non lus`() {
        val c = conv("alice_bob", unread = mapOf("alice" to 3L, "bob" to 0L), text = "Salut", sender = "bob")
        assertEquals("bob", MessagingLogic.otherUid(c, "alice"))
        assertEquals("Bob Durand", MessagingLogic.otherMember(c, "alice").name)
        assertEquals("Alice Martin", MessagingLogic.otherMember(c, "bob").name)
        assertEquals(3, MessagingLogic.unreadFor(c, "alice"))
        assertEquals(0, MessagingLogic.unreadFor(c, "bob"))
        assertEquals(0, MessagingLogic.unreadFor(c.copy(unread = emptyMap()), "alice"))
        assertEquals(0, MessagingLogic.unreadFor(c.copy(unread = mapOf("alice" to -4L)), "alice"))
        assertEquals("Salut", MessagingLogic.preview(c, "alice"))
        assertEquals("Toi : Salut", MessagingLogic.preview(c, "bob"))
        assertEquals("Aucun message pour l'instant", MessagingLogic.preview(conv("x"), "alice"))
    }

    @Test
    fun `total des non lus`() {
        val list = listOf(
            conv("a_b", unread = mapOf("alice" to 2L)),
            conv("a_c", b = "carl", unread = mapOf("alice" to 5L)),
            conv("a_d", b = "dan", unread = mapOf("dan" to 9L))
        )
        assertEquals(7, MessagingLogic.totalUnread(list, "alice"))
    }

    @Test
    fun `conversations visibles et triees`() {
        val old = conv("a_b", lastAt = now - 2 * day, text = "x")
        val recent = conv("a_c", b = "carl", lastAt = now - h, text = "y")
        val emptyMine = conv("a_d", b = "dan", createdBy = "alice", createdAt = now - 10)       // ouverte par moi, sans message
        val emptyTheirs = conv("a_e", b = "eve", createdBy = "eve", createdAt = now - 5)        // ouverte par quelqu'un d'autre
        val foreign = conv("b_c", a = "bob", b = "carl", lastAt = now, text = "z")                // je n'en suis pas participant
        val ids = MessagingLogic.visible(listOf(old, recent, emptyMine, emptyTheirs, foreign), "alice").map { it.id }
        assertEquals(listOf("a_d", "a_c", "a_b"), ids)
    }

    // --- messages ---

    @Test
    fun `fusion sans doublon, ordre chronologique, version recue prioritaire`() {
        val a = listOf(msg("m2", 200), msg("m3", 300))
        val b = listOf(msg("m1", 100), msg("m3", 300, text = "confirmé"), msg("m4", 400))
        val r = MessagingLogic.merge(a, b)
        assertEquals(listOf("m1", "m2", "m3", "m4"), r.map { it.id })
        assertEquals("confirmé", r.first { it.id == "m3" }.text)
    }

    @Test
    fun `fusion cumulative conserve les anciens messages sortis de la fenetre temps reel`() {
        val loadedOlder = listOf(msg("m1", 100), msg("m2", 200))
        val live = listOf(msg("m3", 300), msg("m4", 400))
        assertEquals(listOf("m1", "m2", "m3", "m4"), MessagingLogic.merge(loadedOlder, live).map { it.id })
    }

    @Test
    fun `message en attente sans horodatage affiche en dernier, egalite departagee par id`() {
        val r = MessagingLogic.merge(listOf(msg("p", null), msg("b", 100)), listOf(msg("a", 100)))
        assertEquals(listOf("a", "b", "p"), r.map { it.id })
    }

    // --- dates ---

    @Test
    fun `heure de liste selon l'anciennete`() {
        val noon = 1_799_990_400_000L + 12 * h         // un instant arbitraire
        val n = noon + 0
        assertEquals(MessagingLogic.timeText(n - h, zone), MessagingLogic.listTime(n - h, n, zone))
        assertEquals("Hier", MessagingLogic.listTime(n - day, n, zone))
        assertFalse(MessagingLogic.listTime(n - 3 * day, n, zone).contains("/"))      // jour de la semaine
        assertTrue(MessagingLogic.listTime(n - 20 * day, n, zone).contains("/"))      // date courte
    }

    @Test
    fun `separateurs de jour`() {
        val n = 1_799_990_400_000L + 12 * h
        assertEquals("Aujourd'hui", MessagingLogic.dayLabel(n - h, n, zone))
        assertEquals("Hier", MessagingLogic.dayLabel(n - day, n, zone))
        assertTrue(MessagingLogic.dayLabel(n - 30 * day, n, zone).first().isUpperCase())
        assertTrue(MessagingLogic.sameDay(n, n - h, zone))
        assertFalse(MessagingLogic.sameDay(n, n - day, zone))
    }
}
