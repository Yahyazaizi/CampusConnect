package com.campusconnect.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Analyse stricte des dates/heures saisies dans les formulaires Événements et Covoiturage.
 * Partagée par EventLogic et RideLogic : une régression ici casserait silencieusement
 * la création d'événements ET de trajets.
 */
class DateTimeInputTest {

    private val zone = ZoneId.of("Europe/Paris")

    @Test
    fun `date et heure valides sont acceptees et converties en millis`() {
        val r = DateTimeInput.parse("15/12/2026", "14:30", zone)
        assertNull(r.dateError)
        assertNull(r.timeError)
        assertNotNull(r.millis)
        val expected = LocalDateTime.of(2026, 12, 15, 14, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expected, r.millis)
    }

    @Test
    fun `date inexistante est refusee (31 fevrier)`() {
        val r = DateTimeInput.parse("31/02/2026", "10:00", zone)
        assertNotNull(r.dateError)
        assertNull(r.timeError)
        assertNull(r.millis)
    }

    @Test
    fun `heure invalide est refusee (25h ou minutes hors plage)`() {
        val r1 = DateTimeInput.parse("15/12/2026", "25:00", zone)
        assertNotNull(r1.timeError)
        assertNull(r1.millis)

        val r2 = DateTimeInput.parse("15/12/2026", "10:75", zone)
        assertNotNull(r2.timeError)
        assertNull(r2.millis)
    }

    @Test
    fun `format incorrect est refuse (mois-jour inverses, separateurs, texte)`() {
        assertNotNull(DateTimeInput.parse("2026-12-15", "10:00", zone).dateError)
        assertNotNull(DateTimeInput.parse("15-12-2026", "10:00", zone).dateError)
        assertNotNull(DateTimeInput.parse("quinze/douze/2026", "10:00", zone).dateError)
        assertNotNull(DateTimeInput.parse("15/12/2026", "dix heures", zone).timeError)
    }

    @Test
    fun `champs vides sont refuses`() {
        val r = DateTimeInput.parse("", "", zone)
        assertNotNull(r.dateError)
        assertNotNull(r.timeError)
        assertNull(r.millis)
    }

    @Test
    fun `annee bissextile accepte le 29 fevrier, annee normale le refuse`() {
        assertNull(DateTimeInput.parse("29/02/2024", "09:00", zone).dateError) // 2024 bissextile
        assertNotNull(DateTimeInput.parse("29/02/2023", "09:00", zone).dateError) // 2023 non bissextile
    }

    @Test
    fun `les espaces autour de la saisie sont tolerees`() {
        val r = DateTimeInput.parse("  15/12/2026 ", " 14:30 ", zone)
        assertNull(r.dateError)
        assertNull(r.timeError)
        assertNotNull(r.millis)
    }

    @Test
    fun `une erreur de date n'empeche pas de detecter aussi une erreur d'heure`() {
        val r = DateTimeInput.parse("31/02/2026", "25:00", zone)
        assertNotNull(r.dateError)
        assertNotNull(r.timeError)
        assertNull(r.millis)
    }

    @Test
    fun `des fuseaux differents donnent des instants differents pour la meme saisie locale`() {
        val paris = DateTimeInput.parse("15/12/2026", "14:30", ZoneId.of("Europe/Paris")).millis!!
        val utc = DateTimeInput.parse("15/12/2026", "14:30", ZoneId.of("UTC")).millis!!
        assertTrue(paris != utc)
    }

    @Test
    fun `minuit et 23h59 sont des heures limites valides`() {
        assertNull(DateTimeInput.parse("15/12/2026", "00:00", zone).timeError)
        assertNull(DateTimeInput.parse("15/12/2026", "23:59", zone).timeError)
    }
}
