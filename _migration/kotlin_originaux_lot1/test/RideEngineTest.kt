package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideEngineTest {
    private val h = 3_600_000L
    private val zone = ZoneId.of("Africa/Casablanca")
    private val now = LocalDateTime.of(2026, 11, 10, 8, 0).atZone(zone).toInstant().toEpochMilli()

    private fun ts(ms: Long) = Timestamp(Date(ms))

    private fun ride(
        id: String = "r1", driver: String = "driver", from: String = "Marrakech", to: String = "Casablanca",
        dep: Long = 24 * h, seats: Int = 3, left: Int = seats, status: String = RideStatus.OPEN, contribution: Int = 50
    ) = Ride(
        id = id, driverId = driver, driverName = "Alice M.", fromCity = from, toCity = to,
        departureAt = ts(now + dep), seats = seats, seatsLeft = left, status = status, contribution = contribution
    )

    private fun booking(
        status: String = RequestStatus.PENDING, rideStatus: String = RideStatus.OPEN, dep: Long? = 24 * h
    ) = RideBooking(id = "r1", status = status, rideStatus = rideStatus, departureAt = dep?.let { ts(now + it) })

    private fun item(status: String = RequestStatus.PENDING, seats: Int = 1, created: Long = 0) =
        RideRequestItem(id = "r1_bob", rideId = "r1", passengerId = "bob", status = status, seats = seats, createdAt = ts(now + created))

    // --- états ---

    @Test
    fun `etats - disponible, complet, annule, termine`() {
        assertEquals(RideState.AVAILABLE, RideEngine.state(ride()))
        assertEquals(RideState.FULL, RideEngine.state(ride(status = RideStatus.FULL, left = 0)))
        assertEquals(RideState.CANCELLED, RideEngine.state(ride(status = RideStatus.CANCELLED)))
        assertEquals(RideState.COMPLETED, RideEngine.state(ride(status = RideStatus.COMPLETED)))
        assertEquals(listOf("Disponible", "Complet", "Annulé", "Terminé"), RideState.entries.map { it.label })
    }

    @Test
    fun `etat - plus aucune place libre = complet meme si le statut tarde`() {
        assertEquals(RideState.FULL, RideEngine.state(ride(status = RideStatus.OPEN, left = 0)))
    }

    @Test
    fun `places affichees selon l'etat`() {
        assertEquals("2 / 3 place(s) libre(s)", RideEngine.seatsLabel(ride(left = 2)))
        assertEquals("Complet", RideEngine.seatsLabel(ride(left = 0, status = RideStatus.FULL)))
        assertEquals("3 place(s) proposée(s)", RideEngine.seatsLabel(ride(status = RideStatus.CANCELLED)))
    }

    @Test
    fun `contribution - gratuit ou montant`() {
        assertEquals("Gratuit", contributionLabel(0))
        assertEquals("50 MAD", contributionLabel(50))
    }

    // --- demande de réservation ---

    @Test
    fun `demande possible sur un trajet disponible`() {
        assertNull(RideEngine.requestBlockReason(ride(), null, "bob", 1, now))
        assertNull(RideEngine.requestBlockReason(ride(), booking(RequestStatus.CANCELLED), "bob", 1, now))
    }

    @Test
    fun `demande refusee - propre trajet, annule, termine, complet, parti`() {
        assertEquals("C'est ton propre trajet.", RideEngine.requestBlockReason(ride(), null, "driver", 1, now))
        assertEquals("Ce trajet a été annulé.", RideEngine.requestBlockReason(ride(status = RideStatus.CANCELLED), null, "bob", 1, now))
        assertEquals("Ce trajet est terminé.", RideEngine.requestBlockReason(ride(status = RideStatus.COMPLETED), null, "bob", 1, now))
        assertEquals("Ce trajet est complet.", RideEngine.requestBlockReason(ride(left = 0, status = RideStatus.FULL), null, "bob", 1, now))
        assertEquals("Le départ a déjà eu lieu.", RideEngine.requestBlockReason(ride(dep = -h), null, "bob", 1, now))
        assertEquals("Le départ a déjà eu lieu.", RideEngine.requestBlockReason(ride(dep = 0), null, "bob", 1, now))
    }

    @Test
    fun `demande refusee - doublon, refus du conducteur, trop de places`() {
        assertEquals("Ta demande est en attente.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.PENDING), "bob", 1, now))
        assertEquals("Tu as déjà une place sur ce trajet.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.ACCEPTED), "bob", 1, now))
        assertEquals("Le conducteur a refusé ta demande.", RideEngine.requestBlockReason(ride(), booking(RequestStatus.REFUSED), "bob", 1, now))
        assertEquals("Il ne reste que 2 place(s).", RideEngine.requestBlockReason(ride(left = 2), null, "bob", 3, now))
        assertNull(RideEngine.requestBlockReason(ride(left = 2), null, "bob", 2, now))
    }

    // --- annulations ---

    @Test
    fun `annulation d'une reservation - avant le depart, trajet actif, demande ouverte`() {
        assertTrue(RideEngine.canCancelBooking(booking(RequestStatus.PENDING), now))
        assertTrue(RideEngine.canCancelBooking(booking(RequestStatus.ACCEPTED, RideStatus.FULL), now))
        assertFalse(RideEngine.canCancelBooking(null, now))
        assertFalse(RideEngine.canCancelBooking(booking(RequestStatus.REFUSED), now))
        assertFalse(RideEngine.canCancelBooking(booking(RequestStatus.CANCELLED), now))
        assertFalse(RideEngine.canCancelBooking(booking(rideStatus = RideStatus.CANCELLED), now))
        assertFalse(RideEngine.canCancelBooking(booking(rideStatus = RideStatus.COMPLETED), now))
        assertFalse(RideEngine.canCancelBooking(booking(dep = -h), now))
        assertFalse(RideEngine.canCancelBooking(booking(dep = null), now))
    }

    @Test
    fun `annulation du trajet - conducteur avant le depart, admin a tout moment, jamais un tiers`() {
        assertTrue(RideEngine.canCancelRide(ride(), "driver", false, now))
        assertFalse(RideEngine.canCancelRide(ride(dep = -h), "driver", false, now))
        assertTrue(RideEngine.canCancelRide(ride(dep = -h), "root", true, now))
        assertFalse(RideEngine.canCancelRide(ride(), "bob", false, now))
        assertFalse(RideEngine.canCancelRide(ride(), null, false, now))
        assertFalse(RideEngine.canCancelRide(ride(status = RideStatus.CANCELLED), "root", true, now))
        assertFalse(RideEngine.canCancelRide(ride(status = RideStatus.COMPLETED), "driver", false, now))
    }

    @Test
    fun `terminer - seulement le conducteur, apres le depart, trajet actif`() {
        assertFalse(RideEngine.canComplete(ride(), "driver", now))
        assertTrue(RideEngine.canComplete(ride(dep = -h), "driver", now))
        assertTrue(RideEngine.canComplete(ride(dep = -h, left = 0, status = RideStatus.FULL), "driver", now))
        assertFalse(RideEngine.canComplete(ride(dep = -h), "bob", now))
        assertFalse(RideEngine.canComplete(ride(dep = -h), "root", now))
        assertFalse(RideEngine.canComplete(ride(dep = -h, status = RideStatus.COMPLETED), "driver", now))
        assertFalse(RideEngine.canComplete(ride(dep = -h, status = RideStatus.CANCELLED), "driver", now))
    }

    // --- demandes reçues ---

    @Test
    fun `accepter - raisons de refus`() {
        assertNull(RideEngine.acceptBlockReason(item(), ride(), now))
        assertEquals("Cette demande a déjà été traitée.", RideEngine.acceptBlockReason(item(RequestStatus.ACCEPTED), ride(), now))
        assertEquals("Trajet introuvable.", RideEngine.acceptBlockReason(item(), null, now))
        assertEquals("Ce trajet a été annulé.", RideEngine.acceptBlockReason(item(), ride(status = RideStatus.CANCELLED), now))
        assertEquals("Ce trajet est terminé.", RideEngine.acceptBlockReason(item(), ride(status = RideStatus.COMPLETED), now))
        assertEquals("Ce trajet est complet.", RideEngine.acceptBlockReason(item(), ride(left = 0, status = RideStatus.FULL), now))
        assertEquals("Le départ a déjà eu lieu.", RideEngine.acceptBlockReason(item(), ride(dep = -h), now))
        assertEquals("Pas assez de places (1 restante(s)).", RideEngine.acceptBlockReason(item(seats = 2), ride(left = 1), now))
    }

    @Test
    fun `refuser - demande en attente sur un trajet actif seulement`() {
        assertTrue(RideEngine.canRefuse(item(), ride()))
        assertTrue(RideEngine.canRefuse(item(), ride(left = 0, status = RideStatus.FULL)))
        assertFalse(RideEngine.canRefuse(item(RequestStatus.ACCEPTED), ride()))
        assertFalse(RideEngine.canRefuse(item(), ride(status = RideStatus.CANCELLED)))
        assertFalse(RideEngine.canRefuse(item(), null))
    }

    @Test
    fun `coordonnees privees - conducteur ou passager accepte, jamais un trajet annule`() {
        assertTrue(RideEngine.canSeePrivateDetails(ride(), null, "driver"))
        assertTrue(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.ACCEPTED), "bob"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.PENDING), "bob"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.REFUSED), "bob"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(), booking(RequestStatus.CANCELLED), "bob"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(), null, "carl"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(), null, null))
        assertFalse(RideEngine.canSeePrivateDetails(ride(status = RideStatus.CANCELLED), booking(RequestStatus.ACCEPTED), "bob"))
        assertFalse(RideEngine.canSeePrivateDetails(ride(status = RideStatus.CANCELLED), null, "driver"))
        assertTrue(RideEngine.canSeePrivateDetails(ride(status = RideStatus.COMPLETED), booking(RequestStatus.ACCEPTED, RideStatus.COMPLETED), "bob"))
    }

    // --- recherche et filtres ---

    private val rides = listOf(
        ride("a", from = "Marrakech", to = "Casablanca", dep = 30 * h, contribution = 50),
        ride("b", from = "Marrakech", to = "Rabat", dep = 5 * h, contribution = 0),
        ride("c", from = "Béni Mellal", to = "Marrakech", dep = 50 * h, contribution = 30),
        ride("d", from = "Marrakech", to = "Casablanca", dep = 10 * h, left = 0, status = RideStatus.FULL),
        ride("e", from = "Marrakech", to = "Casablanca", dep = 12 * h, status = RideStatus.CANCELLED),
        ride("f", from = "Marrakech", to = "Casablanca", dep = 14 * h, status = RideStatus.COMPLETED),
        ride("g", from = "Marrakech", to = "Fès", dep = -2 * h),
        Ride(id = "legacy", driverId = "x", seats = 3, seatsLeft = 3)
    )

    private fun ids(q: RideQuery = RideQuery()) = RideEngine.search(rides, q, now, zone).map { it.id }

    @Test
    fun `recherche par defaut - disponibles a venir, tries par depart, sans complets ni annules ni anciens`() {
        assertEquals(listOf("b", "a", "c"), ids())
    }

    @Test
    fun `recherche - inclure les complets`() {
        assertEquals(listOf("b", "d", "a", "c"), ids(RideQuery(onlyWithSeats = false)))
    }

    @Test
    fun `recherche - villes sans accents ni casse, correspondance partielle`() {
        assertEquals(listOf("a"), ids(RideQuery(from = "marrakech", to = "CASA")))
        assertEquals(listOf("c"), ids(RideQuery(from = "beni mellal")))
        assertEquals(listOf("c"), ids(RideQuery(from = "  béni   mel ")))
        assertEquals(listOf("b", "a"), ids(RideQuery(from = "Marrakech")))
        assertEquals(listOf("c"), ids(RideQuery(to = "marra")))
        assertEquals(emptyList<String>(), ids(RideQuery(from = "Agadir")))
    }

    @Test
    fun `recherche - par date et par contribution maximale`() {
        val day = LocalDate.of(2026, 11, 11)         // now + 24 h = 11/11 à 08:00 : a (30 h) = 11/11 14:00
        assertEquals(listOf("a"), ids(RideQuery(date = day)))
        assertEquals(listOf("b"), ids(RideQuery(maxContribution = 0)))
        assertEquals(listOf("b", "c"), ids(RideQuery(maxContribution = 30)))
        assertEquals(emptyList<String>(), ids(RideQuery(date = LocalDate.of(2030, 1, 1))))
    }

    @Test
    fun `recherche - filtres combines`() {
        assertEquals(listOf("a"), ids(RideQuery(from = "marrakech", to = "casablanca", date = LocalDate.of(2026, 11, 11), maxContribution = 50)))
        assertEquals(emptyList<String>(), ids(RideQuery(from = "marrakech", to = "casablanca", maxContribution = 10)))
    }

    @Test
    fun `requete par defaut detectee`() {
        assertTrue(RideQuery().isDefault())
        assertFalse(RideQuery(from = "x").isDefault())
        assertFalse(RideQuery(onlyWithSeats = false).isDefault())
    }

    @Test
    fun `anciens trajets sans ville ignores`() {
        assertTrue(RideEngine.isLegacy(Ride(id = "legacy")))
        assertFalse(RideEngine.isLegacy(ride()))
    }

    // --- listes personnelles ---

    @Test
    fun `mes trajets - actifs d'abord par depart, puis clos du plus recent au plus ancien, sans ceux des autres`() {
        val mine = listOf(
            ride("x1", dep = 30 * h), ride("x2", dep = 5 * h), ride("done", dep = -48 * h, status = RideStatus.COMPLETED),
            ride("cancelled", dep = -5 * h, status = RideStatus.CANCELLED), ride("other", driver = "bob")
        )
        assertEquals(listOf("x2", "x1", "cancelled", "done"), RideEngine.myRides(mine, "driver").map { it.id })
    }

    @Test
    fun `mes reservations - a venir puis historique`() {
        val list = listOf(
            RideBooking(id = "old", departureAt = ts(now - 48 * h)), RideBooking(id = "soon", departureAt = ts(now + 2 * h)),
            RideBooking(id = "later", departureAt = ts(now + 30 * h)), RideBooking(id = "recent", departureAt = ts(now - 2 * h))
        )
        assertEquals(listOf("soon", "later", "recent", "old"), RideEngine.myBookings(list, now).map { it.id })
    }

    @Test
    fun `demandes recues - en attente d'abord (les plus anciennes), puis traitees`() {
        val list = listOf(
            item(RequestStatus.ACCEPTED, created = -5 * h).copy(id = "acc"),
            item(RequestStatus.PENDING, created = -1 * h).copy(id = "p2"),
            item(RequestStatus.PENDING, created = -3 * h).copy(id = "p1"),
            item(RequestStatus.REFUSED, created = -2 * h).copy(id = "ref")
        )
        assertEquals(listOf("p1", "p2", "ref", "acc"), RideEngine.inbox(list).map { it.id })
        assertEquals(2, RideEngine.pendingCount(list))
    }

    @Test
    fun `libelles des demandes`() {
        assertEquals("En attente", requestStatusLabel(RequestStatus.PENDING))
        assertEquals("Acceptée", requestStatusLabel(RequestStatus.ACCEPTED))
        assertEquals("Refusée", requestStatusLabel(RequestStatus.REFUSED))
        assertEquals("Annulée", requestStatusLabel(RequestStatus.CANCELLED))
    }
}
