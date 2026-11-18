package com.campusconnect.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventValidatorTest {
    private val zone = ZoneId.of("Africa/Casablanca")
    private val now = LocalDateTime.of(2026, 11, 1, 12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun validate(
        title: String = "Hackathon", description: String = "48 h de code", location: String = "Amphi A",
        capacity: String = "30", date: String = "15/11/2026", time: String = "09:30", duration: String = "120"
    ) = EventValidator.validate(title, description, location, capacity, date, time, duration, now, zone)

    @Test
    fun `formulaire valide - brouillon calcule, debut et fin`() {
        val r = validate()
        assertTrue(r.errors.isEmpty())
        val d = r.draft!!
        assertEquals("Hackathon", d.title)
        assertEquals(30, d.capacity)
        assertEquals(LocalDateTime.of(2026, 11, 15, 9, 30).atZone(zone).toInstant().toEpochMilli(), d.startMillis)
        assertEquals(d.startMillis + 120 * 60_000L, d.endMillis)
    }

    @Test
    fun `les textes sont nettoyes`() {
        val d = validate(title = "  Hackathon  ", location = " Amphi A ", description = "  ").draft!!
        assertEquals("Hackathon", d.title)
        assertEquals("Amphi A", d.location)
        assertEquals("", d.description)
    }

    @Test
    fun `titre et lieu obligatoires, longueurs maximales`() {
        assertNotNull(validate(title = "  ").errors[EventFields.TITLE])
        assertNotNull(validate(title = "t".repeat(121)).errors[EventFields.TITLE])
        assertNull(validate(title = "t".repeat(120)).errors[EventFields.TITLE])
        assertNotNull(validate(location = "").errors[EventFields.LOCATION])
        assertNotNull(validate(description = "d".repeat(2001)).errors[EventFields.DESCRIPTION])
    }

    @Test
    fun `capacite entre 1 et 10000`() {
        for (bad in listOf("", "0", "-3", "10001", "abc", "1.5")) {
            assertNotNull("capacité « $bad » doit être refusée", validate(capacity = bad).errors[EventFields.CAPACITY])
        }
        assertNull(validate(capacity = "1").errors[EventFields.CAPACITY])
        assertNull(validate(capacity = "10000").errors[EventFields.CAPACITY])
    }

    @Test
    fun `duree entre 15 minutes et 24 heures`() {
        for (bad in listOf("", "14", "1441", "x")) {
            assertNotNull("durée « $bad » doit être refusée", validate(duration = bad).errors[EventFields.DURATION])
        }
        assertNull(validate(duration = "15").errors[EventFields.DURATION])
        assertNull(validate(duration = "1440").errors[EventFields.DURATION])
    }

    @Test
    fun `date invalide ou inexistante refusee`() {
        for (bad in listOf("", "2026-11-15", "15/13/2026", "31/02/2026", "32/01/2026", "15-11-2026", "hier")) {
            assertNotNull("date « $bad » doit être refusée", validate(date = bad).errors[EventFields.DATE])
        }
    }

    @Test
    fun `heure invalide refusee`() {
        for (bad in listOf("", "25:00", "09:60", "9h30", "9:30pm")) {
            assertNotNull("heure « $bad » doit être refusée", validate(time = bad).errors[EventFields.TIME])
        }
        assertNull(validate(time = "23:59").errors[EventFields.TIME])
    }

    @Test
    fun `debut dans le passe refuse, y compris l'instant present`() {
        assertNotNull(validate(date = "01/11/2026", time = "11:00").errors[EventFields.DATE])
        assertNotNull(validate(date = "01/11/2026", time = "12:00").errors[EventFields.DATE])
        assertNull(validate(date = "01/11/2026", time = "12:01").errors[EventFields.DATE])
    }

    @Test
    fun `en cas d'erreur aucun brouillon n'est produit`() {
        assertNull(validate(capacity = "0").draft)
        assertNull(validate(date = "n'importe quoi").draft)
    }
}
