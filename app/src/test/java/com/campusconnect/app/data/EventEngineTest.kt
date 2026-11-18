package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventEngineTest {
    private val h = 3_600_000L
    private val now = 1_800_000_000_000L

    private fun ts(ms: Long) = Timestamp(Date(ms))

    private fun event(
        startOffset: Long = 24 * h,
        endOffset: Long? = 28 * h,
        capacity: Int? = 30,
        count: Int = 0,
        organizer: String = "orga",
        id: String = "e1"
    ) = Event(
        id = id, title = "Hackathon", date = ts(now + startOffset),
        endsAt = endOffset?.let { ts(now + it) }, capacity = capacity,
        registeredCount = count, organizerId = organizer
    )

    private fun reg(
        status: String = RegistrationStatus.REGISTERED, attended: Boolean = false
    ) = EventRegistration(id = "e1", status = status, attendedAt = if (attended) ts(now) else null)

    // --- phases et listes ---

    @Test
    fun `phase a venir, en cours, termine`() {
        val e = event(startOffset = 0, endOffset = 2 * h)
        assertEquals(EventPhase.UPCOMING, EventEngine.phase(e, now - 1))
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, now))
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, now + 2 * h))
        assertEquals(EventPhase.PAST, EventEngine.phase(e, now + 2 * h + 1))
    }

    @Test
    fun `ancien evenement sans fin dure 3 heures`() {
        val e = event(startOffset = 0, endOffset = null)
        assertEquals(now + 3 * h, EventEngine.endMillis(e))
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, now + 3 * h))
        assertEquals(EventPhase.PAST, EventEngine.phase(e, now + 3 * h + 1))
    }

    @Test
    fun `fin anterieure au debut est ignoree`() {
        val e = event(startOffset = 5 * h, endOffset = 1 * h)
        assertEquals(now + 8 * h, EventEngine.endMillis(e))
    }

    @Test
    fun `a venir inclut les evenements en cours, tries du plus proche au plus lointain`() {
        val far = event(startOffset = 48 * h, endOffset = 50 * h, id = "far")
        val soon = event(startOffset = 2 * h, endOffset = 3 * h, id = "soon")
        val running = event(startOffset = -1 * h, endOffset = 2 * h, id = "run")
        val old = event(startOffset = -48 * h, endOffset = -46 * h, id = "old")
        assertEquals(listOf("run", "soon", "far"), EventEngine.upcoming(listOf(far, old, soon, running), now).map { it.id })
    }

    @Test
    fun `passes tries du plus recent au plus ancien`() {
        val a = event(startOffset = -48 * h, endOffset = -46 * h, id = "a")
        val b = event(startOffset = -24 * h, endOffset = -22 * h, id = "b")
        val future = event(id = "f")
        assertEquals(listOf("b", "a"), EventEngine.past(listOf(a, future, b), now).map { it.id })
    }

    // --- capacité ---

    @Test
    fun `capacite et places restantes`() {
        assertFalse(EventEngine.isFull(event(capacity = 2, count = 1)))
        assertTrue(EventEngine.isFull(event(capacity = 2, count = 2)))
        assertTrue(EventEngine.isFull(event(capacity = 2, count = 3)))
        assertEquals(1, EventEngine.seatsLeft(event(capacity = 2, count = 1)))
        assertEquals(0, EventEngine.seatsLeft(event(capacity = 2, count = 5)))
    }

    @Test
    fun `capacite absente = illimitee`() {
        val e = event(capacity = null, count = 9999)
        assertFalse(EventEngine.isFull(e))
        assertNull(EventEngine.seatsLeft(e))
        assertEquals("9999 inscrit(s)", EventEngine.capacityLabel(e))
        assertEquals("1 / 2 inscrits", EventEngine.capacityLabel(event(capacity = 2, count = 1)))
    }

    // --- inscription / annulation ---

    @Test
    fun `inscription possible si ouvert, pas deja inscrit, pas complet`() {
        assertTrue(EventEngine.canRegister(event(), null, now))
        assertTrue(EventEngine.canRegister(event(), reg(RegistrationStatus.CANCELLED), now))
    }

    @Test
    fun `inscription refusee - deja inscrit, complet, commence`() {
        assertEquals("Tu es déjà inscrit.", EventEngine.registerBlockReason(event(), reg(), now))
        assertEquals("Cet événement est complet.", EventEngine.registerBlockReason(event(capacity = 1, count = 1), null, now))
        assertEquals("Les inscriptions sont closes.", EventEngine.registerBlockReason(event(startOffset = 0), null, now))
        assertEquals("Les inscriptions sont closes.", EventEngine.registerBlockReason(event(startOffset = -h), null, now))
    }

    @Test
    fun `annulation possible avant le debut seulement et si pas pointe`() {
        assertTrue(EventEngine.canCancel(event(), reg(), now))
        assertFalse(EventEngine.canCancel(event(), null, now))
        assertFalse(EventEngine.canCancel(event(), reg(RegistrationStatus.CANCELLED), now))
        assertFalse(EventEngine.canCancel(event(startOffset = 0), reg(), now))
        assertFalse(EventEngine.canCancel(event(), reg(attended = true), now))
    }

    // --- QR ---

    @Test
    fun `QR affichable pour un inscrit non pointe jusqu'a 2 h apres la fin`() {
        val e = event(startOffset = 0, endOffset = 2 * h)
        assertTrue(EventEngine.canShowQr(e, reg(), now))
        assertTrue(EventEngine.canShowQr(e, reg(), now + 4 * h))
        assertFalse(EventEngine.canShowQr(e, reg(), now + 4 * h + 1))
        assertFalse(EventEngine.canShowQr(e, null, now))
        assertFalse(EventEngine.canShowQr(e, reg(RegistrationStatus.CANCELLED), now))
        assertFalse(EventEngine.canShowQr(e, reg(attended = true), now))
    }

    @Test
    fun `un pointage sur une inscription annulee ne compte pas comme present`() {
        assertFalse(EventEngine.hasAttended(EventRegistration(status = RegistrationStatus.CANCELLED, attendedAt = ts(now))))
        assertTrue(EventEngine.hasAttended(reg(attended = true)))
    }

    // --- fenêtre de pointage et organisateur ---

    @Test
    fun `fenetre de pointage - 2 h avant le debut a 2 h apres la fin`() {
        val e = event(startOffset = 10 * h, endOffset = 12 * h)
        assertFalse(EventEngine.isCheckInOpen(e, now + 8 * h - 1))
        assertTrue(EventEngine.isCheckInOpen(e, now + 8 * h))
        assertTrue(EventEngine.isCheckInOpen(e, now + 14 * h))
        assertFalse(EventEngine.isCheckInOpen(e, now + 14 * h + 1))
    }

    @Test
    fun `organisateur - identifiant identique et non vide seulement`() {
        assertTrue(EventEngine.isOrganizer(event(organizer = "orga"), "orga"))
        assertFalse(EventEngine.isOrganizer(event(organizer = "orga"), "autre"))
        assertFalse(EventEngine.isOrganizer(event(organizer = ""), ""))
        assertFalse(EventEngine.isOrganizer(event(organizer = ""), null))
    }

    // --- historique et participants ---

    private fun registration(
        status: String = RegistrationStatus.REGISTERED, attended: Boolean = false,
        start: Long? = now - 10 * h, end: Long? = now - 8 * h
    ) = EventRegistration(
        id = "e1", status = status, attendedAt = if (attended) ts(now - 9 * h) else null,
        eventDate = start?.let { ts(it) }, eventEndsAt = end?.let { ts(it) }
    )

    @Test
    fun `historique - present, absent, annule, inscrit`() {
        val past = registration()
        val end = EventEngine.registrationEndMillis(past)
        assertEquals("Absent", EventEngine.historyLabel(past, end, now))
        assertEquals("Présent", EventEngine.historyLabel(registration(attended = true), end, now))
        assertEquals("Inscription annulée", EventEngine.historyLabel(registration(status = RegistrationStatus.CANCELLED), end, now))
        val future = registration(start = now + h, end = now + 3 * h)
        assertEquals("Inscrit", EventEngine.historyLabel(future, EventEngine.registrationEndMillis(future), now))
    }

    @Test
    fun `historique - une presence enregistree prime sur absent, un annule jamais present`() {
        val attendedCancelled = EventRegistration(status = RegistrationStatus.CANCELLED, attendedAt = ts(now))
        assertEquals("Inscription annulée", EventEngine.historyLabel(attendedCancelled, null, now))
        assertEquals("Présent", EventEngine.historyLabel(registration(attended = true), now - 1, now))
    }

    @Test
    fun `historique - fin inconnue = debut plus 3 heures, sans date aucune fin`() {
        val noEnd = registration(start = now - 5 * h, end = null)
        assertEquals(now - 2 * h, EventEngine.registrationEndMillis(noEnd))
        assertNull(EventEngine.registrationEndMillis(registration(start = null, end = null)))
        assertEquals("Inscrit", EventEngine.historyLabel(registration(start = null, end = null), null, now))
    }

    private fun participant(
        name: String, status: String = RegistrationStatus.REGISTERED, attended: Boolean = false
    ) = EventParticipant(id = name, uid = name, userName = name, status = status, attendedAt = if (attended) ts(now) else null)

    @Test
    fun `participants - resume et filtres`() {
        val list = listOf(
            participant("Zoe", attended = true), participant("alice"), participant("Bob", attended = true),
            participant("Carl", status = RegistrationStatus.CANCELLED),
            participant("Dan", status = RegistrationStatus.CANCELLED, attended = true)   // annulé : jamais compté présent
        )
        val s = ParticipantEngine.summary(list)
        assertEquals(3, s.registered)
        assertEquals(2, s.present)
        assertEquals(2, s.cancelled)
        assertEquals(listOf("Bob", "Zoe"), ParticipantEngine.filter(list, ParticipantFilter.PRESENT).map { it.userName })
        assertEquals(listOf("alice"), ParticipantEngine.filter(list, ParticipantFilter.ABSENT).map { it.userName })
        assertEquals(listOf("Carl", "Dan"), ParticipantEngine.filter(list, ParticipantFilter.CANCELLED).map { it.userName })
        assertEquals(listOf("alice", "Bob", "Zoe", "Carl", "Dan"), ParticipantEngine.filter(list, ParticipantFilter.ALL).map { it.userName })
    }
}
