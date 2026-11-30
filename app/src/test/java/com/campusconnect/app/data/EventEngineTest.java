package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import org.junit.Test;

public class EventEngineTest {
    private static final long H = 3_600_000L;
    private static final long NOW = 1_800_000_000_000L;

    private static Timestamp ts(long ms) {
        return new Timestamp(new Date(ms));
    }

    /** Constructeur d'événements de test (valeurs par défaut de l'ancien helper Kotlin). */
    private static final class Ev {
        private long startOffset = 24 * H;
        private Long endOffset = 28 * H;
        private Integer capacity = 30;
        private int count = 0;
        private String organizer = "orga";
        private String id = "e1";

        Ev start(long v) { startOffset = v; return this; }
        Ev end(Long v) { endOffset = v; return this; }
        Ev capacity(Integer v) { capacity = v; return this; }
        Ev count(int v) { count = v; return this; }
        Ev organizer(String v) { organizer = v; return this; }
        Ev id(String v) { id = v; return this; }

        Event build() {
            Event e = new Event();
            e.setId(id);
            e.setTitle("Hackathon");
            e.setDate(ts(NOW + startOffset));
            e.setEndsAt(endOffset == null ? null : ts(NOW + endOffset));
            e.setCapacity(capacity);
            e.setRegisteredCount(count);
            e.setOrganizerId(organizer);
            return e;
        }
    }

    private static Ev ev() { return new Ev(); }

    private static Event event() { return new Ev().build(); }

    private static EventRegistration reg() { return reg(RegistrationStatus.REGISTERED, false); }

    private static EventRegistration reg(String status) { return reg(status, false); }

    private static EventRegistration reg(boolean attended) { return reg(RegistrationStatus.REGISTERED, attended); }

    private static EventRegistration reg(String status, boolean attended) {
        EventRegistration r = new EventRegistration();
        r.setId("e1");
        r.setStatus(status);
        r.setAttendedAt(attended ? ts(NOW) : null);
        return r;
    }

    private static List<String> ids(List<Event> list) {
        List<String> out = new ArrayList<>();
        for (Event e : list) out.add(e.getId());
        return out;
    }

    // --- phases et listes ---

    @Test
    public void phaseAVenirEnCoursTermine() {
        Event e = ev().start(0).end(2 * H).build();
        assertEquals(EventPhase.UPCOMING, EventEngine.phase(e, NOW - 1));
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, NOW));
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, NOW + 2 * H));
        assertEquals(EventPhase.PAST, EventEngine.phase(e, NOW + 2 * H + 1));
    }

    @Test
    public void ancienEvenementSansFinDure3Heures() {
        Event e = ev().start(0).end(null).build();
        assertEquals(NOW + 3 * H, EventEngine.endMillis(e));
        assertEquals(EventPhase.ONGOING, EventEngine.phase(e, NOW + 3 * H));
        assertEquals(EventPhase.PAST, EventEngine.phase(e, NOW + 3 * H + 1));
    }

    @Test
    public void finAnterieureAuDebutEstIgnoree() {
        Event e = ev().start(5 * H).end(1 * H).build();
        assertEquals(NOW + 8 * H, EventEngine.endMillis(e));
    }

    @Test
    public void aVenirInclutLesEvenementsEnCoursTriesDuPlusProcheAuPlusLointain() {
        Event far = ev().start(48 * H).end(50 * H).id("far").build();
        Event soon = ev().start(2 * H).end(3 * H).id("soon").build();
        Event running = ev().start(-1 * H).end(2 * H).id("run").build();
        Event old = ev().start(-48 * H).end(-46 * H).id("old").build();
        assertEquals(Arrays.asList("run", "soon", "far"), ids(EventEngine.upcoming(Arrays.asList(far, old, soon, running), NOW)));
    }

    @Test
    public void passesTriesDuPlusRecentAuPlusAncien() {
        Event a = ev().start(-48 * H).end(-46 * H).id("a").build();
        Event b = ev().start(-24 * H).end(-22 * H).id("b").build();
        Event future = ev().id("f").build();
        assertEquals(Arrays.asList("b", "a"), ids(EventEngine.past(Arrays.asList(a, future, b), NOW)));
    }

    // --- capacité ---

    @Test
    public void capaciteEtPlacesRestantes() {
        assertFalse(EventEngine.isFull(ev().capacity(2).count(1).build()));
        assertTrue(EventEngine.isFull(ev().capacity(2).count(2).build()));
        assertTrue(EventEngine.isFull(ev().capacity(2).count(3).build()));
        assertEquals(Integer.valueOf(1), EventEngine.seatsLeft(ev().capacity(2).count(1).build()));
        assertEquals(Integer.valueOf(0), EventEngine.seatsLeft(ev().capacity(2).count(5).build()));
    }

    @Test
    public void capaciteAbsenteEgaleIllimitee() {
        Event e = ev().capacity(null).count(9999).build();
        assertFalse(EventEngine.isFull(e));
        assertNull(EventEngine.seatsLeft(e));
        assertEquals("9999 inscrit(s)", EventEngine.capacityLabel(e));
        assertEquals("1 / 2 inscrits", EventEngine.capacityLabel(ev().capacity(2).count(1).build()));
    }

    // --- inscription / annulation ---

    @Test
    public void inscriptionPossibleSiOuvertPasDejaInscritPasComplet() {
        assertTrue(EventEngine.canRegister(event(), null, NOW));
        assertTrue(EventEngine.canRegister(event(), reg(RegistrationStatus.CANCELLED), NOW));
    }

    @Test
    public void inscriptionRefuseeDejaInscritCompletCommence() {
        assertEquals("Tu es déjà inscrit.", EventEngine.registerBlockReason(event(), reg(), NOW));
        assertEquals("Cet événement est complet.", EventEngine.registerBlockReason(ev().capacity(1).count(1).build(), null, NOW));
        assertEquals("Les inscriptions sont closes.", EventEngine.registerBlockReason(ev().start(0).build(), null, NOW));
        assertEquals("Les inscriptions sont closes.", EventEngine.registerBlockReason(ev().start(-H).build(), null, NOW));
    }

    @Test
    public void annulationPossibleAvantLeDebutSeulementEtSiPasPointe() {
        assertTrue(EventEngine.canCancel(event(), reg(), NOW));
        assertFalse(EventEngine.canCancel(event(), null, NOW));
        assertFalse(EventEngine.canCancel(event(), reg(RegistrationStatus.CANCELLED), NOW));
        assertFalse(EventEngine.canCancel(ev().start(0).build(), reg(), NOW));
        assertFalse(EventEngine.canCancel(event(), reg(true), NOW));
    }

    // --- QR ---

    @Test
    public void qrAffichablePourUnInscritNonPointeJusqua2hApresLaFin() {
        Event e = ev().start(0).end(2 * H).build();
        assertTrue(EventEngine.canShowQr(e, reg(), NOW));
        assertTrue(EventEngine.canShowQr(e, reg(), NOW + 4 * H));
        assertFalse(EventEngine.canShowQr(e, reg(), NOW + 4 * H + 1));
        assertFalse(EventEngine.canShowQr(e, null, NOW));
        assertFalse(EventEngine.canShowQr(e, reg(RegistrationStatus.CANCELLED), NOW));
        assertFalse(EventEngine.canShowQr(e, reg(true), NOW));
    }

    @Test
    public void unPointageSurUneInscriptionAnnuleeNeComptePasCommePresent() {
        EventRegistration cancelled = new EventRegistration();
        cancelled.setStatus(RegistrationStatus.CANCELLED);
        cancelled.setAttendedAt(ts(NOW));
        assertFalse(EventEngine.hasAttended(cancelled));
        assertTrue(EventEngine.hasAttended(reg(true)));
    }

    // --- fenêtre de pointage et organisateur ---

    @Test
    public void fenetreDePointage2hAvantLeDebutA2hApresLaFin() {
        Event e = ev().start(10 * H).end(12 * H).build();
        assertFalse(EventEngine.isCheckInOpen(e, NOW + 8 * H - 1));
        assertTrue(EventEngine.isCheckInOpen(e, NOW + 8 * H));
        assertTrue(EventEngine.isCheckInOpen(e, NOW + 14 * H));
        assertFalse(EventEngine.isCheckInOpen(e, NOW + 14 * H + 1));
    }

    @Test
    public void organisateurIdentifiantIdentiqueEtNonVideSeulement() {
        assertTrue(EventEngine.isOrganizer(ev().organizer("orga").build(), "orga"));
        assertFalse(EventEngine.isOrganizer(ev().organizer("orga").build(), "autre"));
        assertFalse(EventEngine.isOrganizer(ev().organizer("").build(), ""));
        assertFalse(EventEngine.isOrganizer(ev().organizer("").build(), null));
    }

    // --- historique et participants ---

    private static EventRegistration registration(String status, boolean attended, Long start, Long end) {
        EventRegistration r = new EventRegistration();
        r.setId("e1");
        r.setStatus(status);
        r.setAttendedAt(attended ? ts(NOW - 9 * H) : null);
        r.setEventDate(start == null ? null : ts(start));
        r.setEventEndsAt(end == null ? null : ts(end));
        return r;
    }

    private static EventRegistration registration() {
        return registration(RegistrationStatus.REGISTERED, false, NOW - 10 * H, NOW - 8 * H);
    }

    @Test
    public void historiquePresentAbsentAnnuleInscrit() {
        EventRegistration past = registration();
        Long end = EventEngine.registrationEndMillis(past);
        assertEquals("Absent", EventEngine.historyLabel(past, end, NOW));
        assertEquals("Présent", EventEngine.historyLabel(registration(RegistrationStatus.REGISTERED, true, NOW - 10 * H, NOW - 8 * H), end, NOW));
        assertEquals("Inscription annulée", EventEngine.historyLabel(registration(RegistrationStatus.CANCELLED, false, NOW - 10 * H, NOW - 8 * H), end, NOW));
        EventRegistration future = registration(RegistrationStatus.REGISTERED, false, NOW + H, NOW + 3 * H);
        assertEquals("Inscrit", EventEngine.historyLabel(future, EventEngine.registrationEndMillis(future), NOW));
    }

    @Test
    public void historiqueUnePresenceEnregistreePrimeSurAbsentUnAnnuleJamaisPresent() {
        EventRegistration attendedCancelled = new EventRegistration();
        attendedCancelled.setStatus(RegistrationStatus.CANCELLED);
        attendedCancelled.setAttendedAt(ts(NOW));
        assertEquals("Inscription annulée", EventEngine.historyLabel(attendedCancelled, null, NOW));
        assertEquals("Présent", EventEngine.historyLabel(registration(RegistrationStatus.REGISTERED, true, NOW - 10 * H, NOW - 8 * H), NOW - 1, NOW));
    }

    @Test
    public void historiqueFinInconnueEgaleDebutPlus3HeuresSansDateAucuneFin() {
        EventRegistration noEnd = registration(RegistrationStatus.REGISTERED, false, NOW - 5 * H, null);
        assertEquals(Long.valueOf(NOW - 2 * H), EventEngine.registrationEndMillis(noEnd));
        assertNull(EventEngine.registrationEndMillis(registration(RegistrationStatus.REGISTERED, false, null, null)));
        assertEquals("Inscrit", EventEngine.historyLabel(registration(RegistrationStatus.REGISTERED, false, null, null), null, NOW));
    }

    private static EventParticipant participant(String name) {
        return participant(name, RegistrationStatus.REGISTERED, false);
    }

    private static EventParticipant participant(String name, String status, boolean attended) {
        EventParticipant p = new EventParticipant();
        p.setId(name);
        p.setUid(name);
        p.setUserName(name);
        p.setStatus(status);
        p.setAttendedAt(attended ? ts(NOW) : null);
        return p;
    }

    private static List<String> names(List<EventParticipant> list) {
        List<String> out = new ArrayList<>();
        for (EventParticipant p : list) out.add(p.getUserName());
        return out;
    }

    @Test
    public void participantsResumeEtFiltres() {
        List<EventParticipant> list = Arrays.asList(
                participant("Zoe", RegistrationStatus.REGISTERED, true), participant("alice"), participant("Bob", RegistrationStatus.REGISTERED, true),
                participant("Carl", RegistrationStatus.CANCELLED, false),
                participant("Dan", RegistrationStatus.CANCELLED, true));   // annulé : jamais compté présent
        ParticipantSummary s = ParticipantEngine.summary(list);
        assertEquals(3, s.getRegistered());
        assertEquals(2, s.getPresent());
        assertEquals(2, s.getCancelled());
        assertEquals(Arrays.asList("Bob", "Zoe"), names(ParticipantEngine.filter(list, ParticipantFilter.PRESENT)));
        assertEquals(Arrays.asList("alice"), names(ParticipantEngine.filter(list, ParticipantFilter.ABSENT)));
        assertEquals(Arrays.asList("Carl", "Dan"), names(ParticipantEngine.filter(list, ParticipantFilter.CANCELLED)));
        assertEquals(Arrays.asList("alice", "Bob", "Zoe", "Carl", "Dan"), names(ParticipantEngine.filter(list, ParticipantFilter.ALL)));
    }
}
