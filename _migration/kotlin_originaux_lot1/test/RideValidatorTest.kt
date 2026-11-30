package com.campusconnect.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RideValidatorTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private val now = LocalDateTime.of(2026, 11, 1, 12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun validate(
        from: String = "Marrakech", to: String = "Casablanca", date: String = "15/11/2026", time: String = "08:30",
        seats: String = "3", contribution: String = "50", description: String = "Départ devant la fac",
        meeting: String = "Parking B", contact: String = "06 00 00 00 00"
    ) = RideValidator.validate(from, to, date, time, seats, contribution, description, meeting, contact, now, zone)

    @Test
    fun `formulaire valide - brouillon complet`() {
        val r = validate()
        assertTrue(r.errors.isEmpty())
        val d = r.draft!!
        assertEquals("Marrakech", d.fromCity)
        assertEquals("Casablanca", d.toCity)
        assertEquals(3, d.seats)
        assertEquals(50, d.contribution)
        assertEquals(LocalDateTime.of(2026, 11, 15, 8, 30).atZone(zone).toInstant().toEpochMilli(), d.departureMillis)
        assertEquals("Parking B", d.meetingPoint)
    }

    @Test
    fun `contribution facultative - vide = gratuit, description et coordonnees facultatives`() {
        val d = validate(contribution = "  ", description = "", meeting = "", contact = "").draft!!
        assertEquals(0, d.contribution)
        assertEquals("", d.description)
        assertEquals("", d.contact)
    }

    @Test
    fun `villes - espaces nettoyes, accents et tirets acceptes`() {
        val d = validate(from = "  Béni   Mellal ", to = "Aït-Ourir").draft!!
        assertEquals("Béni Mellal", d.fromCity)
        assertEquals("Aït-Ourir", d.toCity)
    }

    @Test
    fun `villes - vides, trop courtes, trop longues ou avec caracteres interdits refusees`() {
        for (bad in listOf("", "  ", "A", "x".repeat(61), "Casa123", "<b>", "Ville;DROP", "42")) {
            assertNotNull("« $bad » doit être refusée", validate(from = bad).errors[RideFields.FROM])
            assertNotNull("« $bad » doit être refusée", validate(to = bad).errors[RideFields.TO])
        }
    }

    @Test
    fun `depart et destination identiques refuses (casse et accents ignores)`() {
        assertNotNull(validate(from = "Fès", to = "fes").errors[RideFields.TO])
        assertNotNull(validate(from = "Marrakech", to = " MARRAKECH ").errors[RideFields.TO])
        assertNotNull(validate(from = "Béni Mellal", to = "beni  mellal").errors[RideFields.TO])
    }

    @Test
    fun `date et heure - invalides, passees ou trop lointaines refusees`() {
        for (bad in listOf("", "2026-11-15", "31/02/2026", "15/13/2026", "demain")) assertNotNull(validate(date = bad).errors[RideFields.DATE])
        for (bad in listOf("", "25:00", "08:60", "8h30")) assertNotNull(validate(time = bad).errors[RideFields.TIME])
        assertNotNull(validate(date = "01/11/2026", time = "11:00").errors[RideFields.DATE])
        assertNotNull(validate(date = "01/11/2026", time = "12:00").errors[RideFields.DATE])
        assertNull(validate(date = "01/11/2026", time = "12:01").errors[RideFields.DATE])
        assertNotNull(validate(date = "01/06/2027").errors[RideFields.DATE])
        assertNull(validate(date = "30/04/2027").errors[RideFields.DATE])
    }

    @Test
    fun `places entre 1 et 8`() {
        for (bad in listOf("", "0", "9", "-1", "x", "2.5")) assertNotNull("places « $bad »", validate(seats = bad).errors[RideFields.SEATS])
        assertNull(validate(seats = "1").errors[RideFields.SEATS])
        assertNull(validate(seats = "8").errors[RideFields.SEATS])
    }

    @Test
    fun `contribution entre 0 et 1000`() {
        for (bad in listOf("-1", "1001", "abc", "10.5")) assertNotNull("contribution « $bad »", validate(contribution = bad).errors[RideFields.CONTRIBUTION])
        assertNull(validate(contribution = "0").errors[RideFields.CONTRIBUTION])
        assertNull(validate(contribution = "1000").errors[RideFields.CONTRIBUTION])
    }

    @Test
    fun `longueurs maximales des textes`() {
        assertNotNull(validate(description = "d".repeat(501)).errors[RideFields.DESCRIPTION])
        assertNull(validate(description = "d".repeat(500)).errors[RideFields.DESCRIPTION])
        assertNotNull(validate(meeting = "m".repeat(121)).errors[RideFields.MEETING])
        assertNotNull(validate(contact = "c".repeat(61)).errors[RideFields.CONTACT])
    }

    @Test
    fun `en cas d'erreur aucun brouillon n'est produit`() {
        assertNull(validate(seats = "0").draft)
        assertNull(validate(from = "").draft)
        assertNull(validate(date = "nimporte quoi").draft)
    }
}
