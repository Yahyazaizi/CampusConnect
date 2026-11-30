package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatEngineTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private val now = EventDateInput.parse("15/01/2027", "14:30", zone)!!
    private val min = 60_000L
    private val hour = 60 * min
    private val day = 24 * hour
    private val convA = "d_" + "a".repeat(32)
    private val convB = "d_" + "b".repeat(32)

    private fun ts(ms: Long) = Timestamp(Date(ms))

    private fun conv(
        id: String = convA, p: List<String> = listOf("alice", "bob"), createdBy: String = "alice",
        lastAt: Long? = now - hour, lastSender: String = "bob", text: String = "Salut", unread: Map<String, Long> = emptyMap()
    ) = Conversation(
        id = id, participants = p, createdBy = createdBy, lastMessageText = text, lastMessageAt = lastAt?.let { ts(it) },
        lastSenderId = lastSender, unread = unread, createdAt = ts(now - 10 * day)
    )

    private fun item(id: String, ms: Long, sender: String = "alice", text: String = "t$id") = ChatItem(id, sender, null, text, ts(ms))

    // ---------- liste des conversations ----------

    @Test
    fun `interlocuteur - l autre participant, jamais pour un non participant`() {
        assertEquals("bob", ConversationEngine.otherUid(conv(), "alice"))
        assertEquals("alice", ConversationEngine.otherUid(conv(), "bob"))
        assertNull(ConversationEngine.otherUid(conv(), "carl"))
        assertNull(ConversationEngine.otherUid(conv(), ""))
    }

    @Test
    fun `non lus - valeur de l utilisateur, bornee, jamais negative`() {
        val c = conv(unread = mapOf("alice" to 3L, "bob" to 0L))
        assertEquals(3, ConversationEngine.unreadCount(c, "alice"))
        assertEquals(0, ConversationEngine.unreadCount(c, "bob"))
        assertEquals(0, ConversationEngine.unreadCount(c, "carl"))
        assertEquals(0, ConversationEngine.unreadCount(conv(unread = mapOf("alice" to -4L)), "alice"))
        assertEquals(999, ConversationEngine.unreadCount(conv(unread = mapOf("alice" to 5000L)), "alice"))
    }

    @Test
    fun `visibilite - une conversation vide n apparait que chez son createur`() {
        val empty = conv(lastAt = null, createdBy = "alice")
        assertTrue(ConversationEngine.isVisible(empty, "alice"))
        assertFalse(ConversationEngine.isVisible(empty, "bob"))
        assertTrue(ConversationEngine.isVisible(conv(), "bob"))
        assertFalse(ConversationEngine.isVisible(conv(), "carl"))                              // pas participant
        assertFalse(ConversationEngine.isVisible(conv(p = listOf("alice")), "alice"))         // données invalides
        assertFalse(ConversationEngine.isVisible(conv(p = listOf("alice", "bob", "carl")), "alice"))
    }

    @Test
    fun `lignes - tri par dernier message decroissant, non lus et total`() {
        val list = listOf(
            conv(convA, lastAt = now - 3 * hour, unread = mapOf("alice" to 2L)),
            conv(convB, p = listOf("alice", "carl"), lastAt = now - hour, unread = mapOf("alice" to 1L)),
            conv("d_" + "c".repeat(32), p = listOf("bob", "carl"), lastAt = now),
            conv("d_" + "d".repeat(32), p = listOf("alice", "dan"), lastAt = null, createdBy = "dan")
        )
        val rows = ConversationEngine.rows(list, "alice")
        assertEquals(listOf(convB, convA), rows.map { it.conversation.id })
        assertEquals(listOf("carl", "bob"), rows.map { it.otherUid })
        assertEquals(listOf(1, 2), rows.map { it.unread })
        assertEquals(3, ConversationEngine.totalUnread(list, "alice"))
    }

    @Test
    fun `apercu - moi ou l autre, conversation vide`() {
        assertEquals("Salut", ConversationEngine.previewLabel(conv(lastSender = "bob"), "alice"))
        assertEquals("Vous : Salut", ConversationEngine.previewLabel(conv(lastSender = "alice"), "alice"))
        assertEquals("Aucun message", ConversationEngine.previewLabel(conv(lastAt = null), "alice"))
    }

    // ---------- dates ----------

    @Test
    fun `date du dernier message - aujourd hui, hier, semaine, ancien, futur`() {
        assertEquals("09:05", ChatTime.listLabel(EventDateInput.parse("15/01/2027", "09:05", zone)!!, now, zone))
        assertEquals("Hier", ChatTime.listLabel(EventDateInput.parse("14/01/2027", "23:59", zone)!!, now, zone))
        assertEquals("12/01/2027".let { "mar." }, ChatTime.listLabel(EventDateInput.parse("12/01/2027", "10:00", zone)!!, now, zone).trimEnd('.') + ".")
        assertEquals("01/01/2027", ChatTime.listLabel(EventDateInput.parse("01/01/2027", "10:00", zone)!!, now, zone))
        assertEquals("16:00", ChatTime.listLabel(EventDateInput.parse("15/01/2027", "16:00", zone)!!, now, zone))
        assertEquals("16:00", ChatTime.listLabel(EventDateInput.parse("16/01/2027", "16:00", zone)!!, now, zone)) // horloge en avance
    }

    @Test
    fun `separateurs de jour`() {
        assertEquals("Aujourd'hui", ChatTime.dayHeader(now - hour, now, zone))
        assertEquals("Hier", ChatTime.dayHeader(now - day, now, zone))
        assertEquals("Mercredi 6 janvier 2027", ChatTime.dayHeader(EventDateInput.parse("06/01/2027", "12:00", zone)!!, now, zone))
        assertEquals("14:30", ChatTime.clock(now, zone))
    }

    @Test
    fun `lignes du fil - un separateur par jour, ordre conserve`() {
        val items = listOf(item("1", now - 2 * day), item("2", now - 2 * day + hour), item("3", now - hour), item("4", now))
        val rows = ChatRows.build(items, now, zone)
        assertEquals(listOf("Day", "Message", "Message", "Day", "Message", "Message"), rows.map { it::class.simpleName })
        assertEquals(rows.size, rows.map { it.key }.toSet().size)  // clés uniques pour LazyColumn
        assertTrue(ChatRows.build(emptyList(), now, zone).isEmpty())
    }

    // ---------- pagination ----------

    @Test
    fun `fusion - ordre chronologique, doublons retires, egalite departagee par identifiant`() {
        val merged = MessagePaging.addOlder(
            listOf(item("b", 2000), item("a", 2000), item("c", 3000)),
            listOf(item("z", 1000), item("c", 3000))
        )
        assertEquals(listOf("z", "a", "b", "c"), merged.map { it.id })
    }

    @Test
    fun `fenetre temps reel - les messages deja vus ne disparaissent pas quand elle glisse`() {
        val known = (1..5).map { item("m$it", it * 1000L) }
        // nouvelle fenêtre de 3 messages : m3, m4, m5 + un nouveau m6
        val live = listOf(item("m4", 4000), item("m5", 5000), item("m6", 6000))
        assertEquals(listOf("m1", "m2", "m3", "m4", "m5", "m6"), MessagePaging.applyLive(known, live).map { it.id })
    }

    @Test
    fun `fenetre temps reel - un message supprime dans la fenetre est retire`() {
        val known = (1..5).map { item("m$it", it * 1000L) }
        val live = listOf(item("m3", 3000), item("m5", 5000))     // m4 supprimé (modération du salon public)
        assertEquals(listOf("m1", "m2", "m3", "m5"), MessagePaging.applyLive(known, live).map { it.id })
        assertEquals(listOf("m1", "m2"), MessagePaging.applyLive(listOf(item("m1", 1000), item("m2", 2000)), emptyList()).map { it.id })
    }

    @Test
    fun `pagination - page pleine = il en reste, plus ancien message`() {
        assertTrue(MessagePaging.hasMore(30, 30))
        assertFalse(MessagePaging.hasMore(12, 30))
        assertEquals("a", MessagePaging.oldest(listOf(item("b", 2000), item("a", 1000)))?.id)
        assertNull(MessagePaging.oldest(emptyList()))
    }

    // ---------- navigation ----------

    @Test
    fun `routes - liste, detail, nouvelle conversation sont distincts et coherents`() {
        assertEquals("chat", ChatRoutes.LIST)
        assertEquals("chat/$convA", ChatRoutes.detail(convA))
        assertEquals("chat/general", ChatRoutes.detail("general"))
        assertEquals("chat_new", ChatRoutes.NEW)
        assertEquals(3, setOf(ChatRoutes.LIST, ChatRoutes.DETAIL, ChatRoutes.NEW).size)
        assertTrue(ChatRoutes.DETAIL.startsWith(ChatRoutes.LIST + "/"))
        assertFalse(ChatRoutes.NEW.startsWith(ChatRoutes.LIST + "/"))   // ne peut pas être pris pour un détail
    }

    @Test
    fun `routes - identifiants invalides refuses, pas d injection d itineraire`() {
        for (bad in listOf("", "d_", "d_xyz", "D_" + "a".repeat(32), "d_" + "A".repeat(32), "d_" + "a".repeat(33), "../x", "chat/new", "d_" + "a".repeat(32) + "/x", "rides")) {
            assertFalse(bad, ChatRoutes.isValidId(bad))
        }
        assertFalse(ChatRoutes.isValidId(null))
        var refused = false
        try { ChatRoutes.detail("../settings") } catch (e: IllegalArgumentException) { refused = true }
        assertTrue(refused)
    }

    @Test
    fun `notification - ouvre le detail d une conversation privee valide seulement`() {
        assertEquals("chat/$convA", ChatRoutes.fromNotification(convA))
        assertNull(ChatRoutes.fromNotification(null))
        assertNull(ChatRoutes.fromNotification(""))
        assertNull(ChatRoutes.fromNotification("general"))        // le salon public n'est jamais notifié
        assertNull(ChatRoutes.fromNotification("event/123"))
        assertNull(ChatRoutes.fromNotification("chat_new"))
    }

    // ---------- saisie et avatar ----------

    @Test
    fun `saisie - nettoyage et longueur`() {
        assertNull(ChatValidator.clean("   \n "))
        assertEquals("Salut", ChatValidator.clean("  Salut \r\n"))
        assertEquals("a\nb", ChatValidator.clean("a\r\nb"))
        assertFalse(ChatValidator.tooLong("x".repeat(1000)))
        assertTrue(ChatValidator.tooLong("x".repeat(1001)))
        assertFalse(ChatValidator.tooLong("😀".repeat(1000)))     // une émoji = un caractère, comme côté serveur
        assertTrue(ChatValidator.tooLong("😀".repeat(1001)))
    }

    @Test
    fun `avatar - initiales et couleur stable`() {
        assertEquals("SB", ChatText.initials("Salma B."))
        assertEquals("A", ChatText.initials("Ali"))
        assertEquals("ÉL", ChatText.initials("éric L."))
        assertEquals("?", ChatText.initials("  "))
        assertEquals("?", ChatText.initials("..."))
        assertEquals(ChatText.colorIndex("bob", 4), ChatText.colorIndex("bob", 4))
        assertTrue(ChatText.colorIndex("quelqu un", 4) in 0..3)
        assertTrue(ChatText.colorIndex("x", 0) == 0)
    }
}
