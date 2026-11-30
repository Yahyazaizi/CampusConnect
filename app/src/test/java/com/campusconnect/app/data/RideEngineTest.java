package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.firebase.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import org.junit.Test;

public class RideEngineTest {
    private static final long H = 3_600_000L;
    private static final ZoneId ZONE = ZoneId.of("Africa/Casablanca");
    private static final long NOW = LocalDateTime.of(2026, 11, 10, 8, 0).atZone(ZONE).toInstant().toEpochMilli();

    private static Timestamp ts(long ms) {
        return new Timestamp(new Date(ms));
    }

    /** Constructeur de trajets de test (valeurs par défaut de l'ancien helper Kotlin). */
    private static final class Rd {
        private final String id;
        private String driver = "driver";
        private String from = "Marrakech";
        private String to = "Casablanca";
        private long dep = 24 * H;
        private int seats = 3;
        private Integer left = null;
        private String status = RideStatus.OPEN;
        private int contribution = 50;

        Rd(String id) { this.id = id; }

        Rd driver(String v) { driver = v; return this; }
        Rd from(String v) { from = v; return this; }
        Rd to(String v) { to = v; return this; }
        Rd dep(long v) { dep = v; return this; }
        Rd left(int v) { left = v; return this; }
        Rd status(String v) { status = v; return this; }
        Rd contribution(int v) { contribution = v; return this; }

        Ride build() {
            Ride r = new Ride();
            r.setId(id);
            r.setDriverId(driver);
            r.setDriverName("Alice M.");
            r.setFromCity(from);
            r.setToCity(to);
            r.setDepartureAt(ts(NOW + dep));
            r.setSeats(seats);
            r.setSeatsLeft(left != null ? left : seats);
            r.setStatus(status);
            r.setContribution(contribution);
            return r;
        }
    }

    private static Rd rd() { return new Rd("r1"); }

    private static Ride ride() { return rd().build(); }

    private static RideBooking booking(String status, String rideStatus, Long dep) {
        RideBooking b = new RideBooking();
        b.setId("r1");
        b.setStatus(status);
        b.setRideStatus(rideStatus);
        b.setDepartureAt(dep == null ? null : ts(NOW + dep));
        return b;
    }

    private static RideBooking booking(String status) { return booking(status, RideStatus.OPEN, 24 * H); }

    private static RideBooking booking(String status, String rideStatus) { return booking(status, rideStatus, 24 * H); }

    private static RideBooking bookingRide(String rideStatus) { return booking(RequestStatus.PENDING, rideStatus, 24 * H); }

    private static RideBooking bookingDep(Long dep) { return booking(RequestStatus.PENDING, RideStatus.OPEN, dep); }

    private static RideRequestItem item(String status, int seats, long created) {
        RideRequestItem i = new RideRequestItem();
        i.setId("r1_bob");
        i.setRideId("r1");
        i.setPassengerId("bob");
        i.setStatus(status);
        i.setSeats(seats);
        i.setCreatedAt(ts(NOW + created));
        return i;
    }

    private static RideRequestItem item() { return item(RequestStatus.PENDING, 1, 0); }

    private static RideRequestItem item(String status) { return item(status, 1, 0); }

    private static List<String> ids(List<Ride> l) {
        List<String> out = new ArrayList<>();
        for (Ride r : l) out.add(r.getId());
        return out;
    }

    // --- états ---

    @Test
    public void etatsDisponibleCompletAnnuleTermine() {
        assertEquals(RideState.AVAILABLE, RideEngine.state(ride()));
        assertEquals(RideState.FULL, RideEngine.state(rd().status(RideStatus.FULL).left(0).build()));
        assertEquals(RideState.CANCELLED, RideEngine.state(rd().status(RideStatus.CANCELLED).build()));
        assertEquals(RideState.COMPLETED, RideEngine.state(rd().status(RideStatus.COMPLETED).build()));
        List<String> labels = new ArrayList<>();
        for (RideState s : RideState.values()) labels.add(s.getLabel());
        assertEquals(Arrays.asList("Disponible", "Complet", "Annulé", "Terminé"), labels);
    }

    @Test
    public void etatPlusAucunePlaceLibreEgaleCompletMemeSiLeStatutTarde() {
        assertEquals(RideState.FULL, RideEngine.state(rd().status(RideStatus.OPEN).left(0).build()));
    }

    @Test
    public void placesAfficheesSelonLEtat() {
        assertEquals("2 / 3 place(s) libre(s)", RideEngine.seatsLabel(rd().left(2).build()));
        assertEquals("Complet", RideEngine.seatsLabel(rd().left(0).status(RideStatus.FULL).build()));
        assertEquals("3 place(s) proposée(s)", RideEngine.seatsLabel(rd().status(RideStatus.CANCELLED).build()));
    }

    @Test
    public void contributionGratuitOuMontant() {
        assertEquals("Gratuit", RideLabels.contributionLabel(0));
        assertEquals("50 MAD", RideLabels.contributionLabel(50));
    }

    // --- demande de réservation ---

    @Test
    public void demandePossibleSurUnTrajetDisponible() {
        assertNull(RideEngine.requestBlockReason(ride(), null, "bob", 1, NOW));
        assertNull(RideEngine.requestBlockReason(ride(), booking(RequestStatus.CANCELLED), "bob", 1, NOW));
    }

    @Test
    public void demandeRefuseePropreTrajetAnnuleTermineCompletParti() {
        assertEquals("C'est ton propre trajet.", RideEngine.requestBlockReason(ride(), null, "driver", 1, NOW));
        assertEquals("Ce trajet a été annulé.", RideEngine.requestBlockReason(rd().status(RideStatus.CANCELLED).build(), null, "bob", 1, NOW));
        assertEquals("Ce trajet est terminé.", RideEngine.requestBlockReason(rd().status(RideStatus.COMPLETED).build(), null, "bob", 1, NOW));
        assertEquals("Ce trajet est complet.", RideEngine.requestBlockReason(rd().left(0).status(RideStatus.FULL).build(), null, "bob", 1, NOW));
        assertEquals("Le départ a déjà eu lieu.", RideEngine.requestBlockReason(rd().dep(-H).build(), null, "bob", 1, NOW));
        assertEquals("Le départ a déjà eu lieu.", RideEngine.requestBlockReason(rd().dep(0).build(), null, "bob", 1, NOW));
    }

    @Test
    public void demandeRefuseeDoublonRefusDuConducteurTropDePlaces() {
        assertEquals("Ta demande est en attente.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.PENDING), "bob", 1, NOW));
        assertEquals("Tu as déjà une place sur ce trajet.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.ACCEPTED), "bob", 1, NOW));
        assertEquals("Le conducteur a refusé ta demande.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.REFUSED), "bob", 1, NOW));
        assertEquals("Il ne reste que 2 place(s).", RideEngine.requestBlockReason(rd().left(2).build(), null, "bob", 3, NOW));
        assertNull(RideEngine.requestBlockReason(rd().left(2).build(), null, "bob", 2, NOW));
    }

    // --- annulations ---

    @Test
    public void annulationDUneReservationAvantLeDepartTrajetActifDemandeOuverte() {
        assertTrue(RideEngine.canCancelBooking(booking(RequestStatus.PENDING), NOW));
        assertTrue(RideEngine.canCancelBooking(booking(RequestStatus.ACCEPTED, RideStatus.FULL), NOW));
        assertFalse(RideEngine.canCancelBooking(null, NOW));
        assertFalse(RideEngine.canCancelBooking(booking(RequestStatus.REFUSED), NOW));
        assertFalse(RideEngine.canCancelBooking(booking(RequestStatus.CANCELLED), NOW));
        assertFalse(RideEngine.canCancelBooking(bookingRide(RideStatus.CANCELLED), NOW));
        assertFalse(RideEngine.canCancelBooking(bookingRide(RideStatus.COMPLETED), NOW));
        assertFalse(RideEngine.canCancelBooking(bookingDep(-H), NOW));
        assertFalse(RideEngine.canCancelBooking(bookingDep(null), NOW));
    }

    @Test
    public void annulationDuTrajetConducteurAvantLeDepartAdminATToutMomentJamaisUnTiers() {
        assertTrue(RideEngine.canCancelRide(ride(), "driver", false, NOW));
        assertFalse(RideEngine.canCancelRide(rd().dep(-H).build(), "driver", false, NOW));
        assertTrue(RideEngine.canCancelRide(rd().dep(-H).build(), "root", true, NOW));
        assertFalse(RideEngine.canCancelRide(ride(), "bob", false, NOW));
        assertFalse(RideEngine.canCancelRide(ride(), null, false, NOW));
        assertFalse(RideEngine.canCancelRide(rd().status(RideStatus.CANCELLED).build(), "root", true, NOW));
        assertFalse(RideEngine.canCancelRide(rd().status(RideStatus.COMPLETED).build(), "driver", false, NOW));
    }

    @Test
    public void terminerSeulementLeConducteurApresLeDepartTrajetActif() {
        assertFalse(RideEngine.canComplete(ride(), "driver", NOW));
        assertTrue(RideEngine.canComplete(rd().dep(-H).build(), "driver", NOW));
        assertTrue(RideEngine.canComplete(rd().dep(-H).left(0).status(RideStatus.FULL).build(), "driver", NOW));
        assertFalse(RideEngine.canComplete(rd().dep(-H).build(), "bob", NOW));
        assertFalse(RideEngine.canComplete(rd().dep(-H).build(), "root", NOW));
        assertFalse(RideEngine.canComplete(rd().dep(-H).status(RideStatus.COMPLETED).build(), "driver", NOW));
        assertFalse(RideEngine.canComplete(rd().dep(-H).status(RideStatus.CANCELLED).build(), "driver", NOW));
    }

    // --- demandes reçues ---

    @Test
    public void accepterRaisonsDeRefus() {
        assertNull(RideEngine.acceptBlockReason(item(), ride(), NOW));
        assertEquals("Cette demande a déjà été traitée.", RideEngine.acceptBlockReason(item(RequestStatus.ACCEPTED), ride(), NOW));
        assertEquals("Trajet introuvable.", RideEngine.acceptBlockReason(item(), null, NOW));
        assertEquals("Ce trajet a été annulé.", RideEngine.acceptBlockReason(item(), rd().status(RideStatus.CANCELLED).build(), NOW));
        assertEquals("Ce trajet est terminé.", RideEngine.acceptBlockReason(item(), rd().status(RideStatus.COMPLETED).build(), NOW));
        assertEquals("Ce trajet est complet.", RideEngine.acceptBlockReason(item(), rd().left(0).status(RideStatus.FULL).build(), NOW));
        assertEquals("Le départ a déjà eu lieu.", RideEngine.acceptBlockReason(item(), rd().dep(-H).build(), NOW));
        assertEquals("Pas assez de places (1 restante(s)).", RideEngine.acceptBlockReason(item(RequestStatus.PENDING, 2, 0), rd().left(1).build(), NOW));
    }

    @Test
    public void refuserDemandeEnAttenteSurUnTrajetActifSeulement() {
        assertTrue(RideEngine.canRefuse(item(), ride()));
        assertTrue(RideEngine.canRefuse(item(), rd().left(0).status(RideStatus.FULL).build()));
        assertFalse(RideEngine.canRefuse(item(RequestStatus.ACCEPTED), ride()));
        assertFalse(RideEngine.canRefuse(item(), rd().status(RideStatus.CANCELLED).build()));
        assertFalse(RideEngine.canRefuse(item(), null));
    }

    @Test
    public void coordonneesPriveesConducteurOuPassagerAccepteJamaisUnTrajetAnnule() {
        assertTrue(RideEngine.canSeePrivateDetails(ride(), null, "driver"));
        assertTrue(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.ACCEPTED), "bob"));
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.PENDING), "bob"));
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.REFUSED), "bob"));
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.CANCELLED), "bob"));
        assertFalse(RideEngine.canSeePrivateDetails(ride(), null, "carl"));
        assertFalse(RideEngine.canSeePrivateDetails(ride(), null, null));
        assertFalse(RideEngine.canSeePrivateDetails(rd().status(RideStatus.CANCELLED).build(), booking(RequestStatus.ACCEPTED), "bob"));
        assertFalse(RideEngine.canSeePrivateDetails(rd().status(RideStatus.CANCELLED).build(), null, "driver"));
        assertTrue(RideEngine.canSeePrivateDetails(rd().status(RideStatus.COMPLETED).build(), booking(RequestStatus.ACCEPTED, RideStatus.COMPLETED), "bob"));
    }

    // --- recherche et filtres ---

    private static List<Ride> rides() {
        Ride legacy = new Ride();
        legacy.setId("legacy");
        legacy.setDriverId("x");
        legacy.setSeats(3);
        legacy.setSeatsLeft(3);
        return Arrays.asList(
                new Rd("a").from("Marrakech").to("Casablanca").dep(30 * H).contribution(50).build(),
                new Rd("b").from("Marrakech").to("Rabat").dep(5 * H).contribution(0).build(),
                new Rd("c").from("Béni Mellal").to("Marrakech").dep(50 * H).contribution(30).build(),
                new Rd("d").from("Marrakech").to("Casablanca").dep(10 * H).left(0).status(RideStatus.FULL).build(),
                new Rd("e").from("Marrakech").to("Casablanca").dep(12 * H).status(RideStatus.CANCELLED).build(),
                new Rd("f").from("Marrakech").to("Casablanca").dep(14 * H).status(RideStatus.COMPLETED).build(),
                new Rd("g").from("Marrakech").to("Fès").dep(-2 * H).build(),
                legacy);
    }

    private static List<String> search(RideQuery q) {
        return ids(RideEngine.search(rides(), q, NOW, ZONE));
    }

    private static RideQuery q(String from, String to, LocalDate date, boolean onlyWithSeats, Integer max) {
        return new RideQuery(from, to, date, onlyWithSeats, max);
    }

    @Test
    public void rechercheParDefautDisponiblesAVenirTriesParDepartSansCompletsNiAnnulesNiAnciens() {
        assertEquals(Arrays.asList("b", "a", "c"), search(new RideQuery()));
    }

    @Test
    public void rechercheInclureLesComplets() {
        assertEquals(Arrays.asList("b", "d", "a", "c"), search(q("", "", null, false, null)));
    }

    @Test
    public void rechercheVillesSansAccentsNiCasseCorrespondancePartielle() {
        assertEquals(Arrays.asList("a"), search(q("marrakech", "CASA", null, true, null)));
        assertEquals(Arrays.asList("c"), search(q("beni mellal", "", null, true, null)));
        assertEquals(Arrays.asList("c"), search(q("  béni   mel ", "", null, true, null)));
        assertEquals(Arrays.asList("b", "a"), search(q("Marrakech", "", null, true, null)));
        assertEquals(Arrays.asList("c"), search(q("", "marra", null, true, null)));
        assertEquals(Collections.<String>emptyList(), search(q("Agadir", "", null, true, null)));
    }

    @Test
    public void rechercheParDateEtParContributionMaximale() {
        LocalDate day = LocalDate.of(2026, 11, 11);         // now + 24 h = 11/11 à 08:00 : a (30 h) = 11/11 14:00
        assertEquals(Arrays.asList("a"), search(q("", "", day, true, null)));
        assertEquals(Arrays.asList("b"), search(q("", "", null, true, 0)));
        assertEquals(Arrays.asList("b", "c"), search(q("", "", null, true, 30)));
        assertEquals(Collections.<String>emptyList(), search(q("", "", LocalDate.of(2030, 1, 1), true, null)));
    }

    @Test
    public void rechercheFiltresCombines() {
        assertEquals(Arrays.asList("a"), search(q("marrakech", "casablanca", LocalDate.of(2026, 11, 11), true, 50)));
        assertEquals(Collections.<String>emptyList(), search(q("marrakech", "casablanca", null, true, 10)));
    }

    @Test
    public void requeteParDefautDetectee() {
        assertTrue(new RideQuery().isDefault());
        assertFalse(q("x", "", null, true, null).isDefault());
        assertFalse(q("", "", null, false, null).isDefault());
    }

    @Test
    public void anciensTrajetsSansVilleIgnores() {
        Ride legacy = new Ride();
        legacy.setId("legacy");
        assertTrue(RideEngine.isLegacy(legacy));
        assertFalse(RideEngine.isLegacy(ride()));
    }

    // --- listes personnelles ---

    @Test
    public void mesTrajetsActifsDAbordParDepartPuisClosDuPlusRecentAuPlusAncienSansCeuxDesAutres() {
        List<Ride> mine = Arrays.asList(
                new Rd("x1").dep(30 * H).build(), new Rd("x2").dep(5 * H).build(), new Rd("done").dep(-48 * H).status(RideStatus.COMPLETED).build(),
                new Rd("cancelled").dep(-5 * H).status(RideStatus.CANCELLED).build(), new Rd("other").driver("bob").build());
        assertEquals(Arrays.asList("x2", "x1", "cancelled", "done"), ids(RideEngine.myRides(mine, "driver")));
    }

    private static RideBooking bk(String id, long departure) {
        RideBooking b = new RideBooking();
        b.setId(id);
        b.setDepartureAt(ts(departure));
        return b;
    }

    @Test
    public void mesReservationsAVenirPuisHistorique() {
        List<RideBooking> list = Arrays.asList(bk("old", NOW - 48 * H), bk("soon", NOW + 2 * H), bk("later", NOW + 30 * H), bk("recent", NOW - 2 * H));
        List<String> ids = new ArrayList<>();
        for (RideBooking b : RideEngine.myBookings(list, NOW)) ids.add(b.getId());
        assertEquals(Arrays.asList("soon", "later", "recent", "old"), ids);
    }

    private static RideRequestItem withId(RideRequestItem i, String id) {
        i.setId(id);
        return i;
    }

    @Test
    public void demandesRecuesEnAttenteDAbordLesPlusAnciennesPuisTraitees() {
        List<RideRequestItem> list = Arrays.asList(
                withId(item(RequestStatus.ACCEPTED, 1, -5 * H), "acc"),
                withId(item(RequestStatus.PENDING, 1, -1 * H), "p2"),
                withId(item(RequestStatus.PENDING, 1, -3 * H), "p1"),
                withId(item(RequestStatus.REFUSED, 1, -2 * H), "ref"));
        List<String> ids = new ArrayList<>();
        for (RideRequestItem i : RideEngine.inbox(list)) ids.add(i.getId());
        assertEquals(Arrays.asList("p1", "p2", "ref", "acc"), ids);
        assertEquals(2, RideEngine.pendingCount(list));
    }

    @Test
    public void libellesDesDemandes() {
        assertEquals("En attente", RideLabels.requestStatusLabel(RequestStatus.PENDING));
        assertEquals("Acceptée", RideLabels.requestStatusLabel(RequestStatus.ACCEPTED));
        assertEquals("Refusée", RideLabels.requestStatusLabel(RequestStatus.REFUSED));
        assertEquals("Annulée", RideLabels.requestStatusLabel(RequestStatus.CANCELLED));
    }
}
