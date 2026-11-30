package com.campusconnect.app.data

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementValidatorTest {

    private val today = LocalDate.of(2026, 10, 27)
    private val good = AnnouncementForm(title = "Fermeture exceptionnelle", body = "Le campus sera fermé lundi.")

    @Test
    fun `annonce valide`() {
        assertTrue(AnnouncementValidator.validate(good, today).isEmpty())
        assertTrue(AnnouncementValidator.validate(good.copy(category = "EXAMENS", priority = "URGENTE", expires = "2026-12-31"), today).isEmpty())
    }

    @Test
    fun `titre et contenu obligatoires`() {
        val e = AnnouncementValidator.validate(AnnouncementForm(), today)
        assertEquals(setOf(AF.TITLE, AF.BODY), e.keys)
        assertEquals(setOf(AF.TITLE, AF.BODY), AnnouncementValidator.validate(good.copy(title = "  ", body = "\n"), today).keys)
    }

    @Test
    fun `longueurs maximales`() {
        assertTrue(AnnouncementValidator.validate(good.copy(title = "t".repeat(120), body = "b".repeat(5000)), today).isEmpty())
        val e = AnnouncementValidator.validate(good.copy(title = "t".repeat(121), body = "b".repeat(5001)), today)
        assertEquals(setOf(AF.TITLE, AF.BODY), e.keys)
    }

    @Test
    fun `categorie et priorite inconnues refusees`() {
        val e = AnnouncementValidator.validate(good.copy(category = "PIRATE", priority = "MEGA"), today)
        assertEquals(setOf(AF.CATEGORY, AF.PRIORITY), e.keys)
    }

    @Test
    fun `date d'expiration`() {
        assertTrue(AnnouncementValidator.validate(good.copy(expires = ""), today).isEmpty())
        assertTrue(AnnouncementValidator.validate(good.copy(expires = "2026-10-27"), today).isEmpty())   // aujourd'hui : accepté
        assertEquals(setOf(AF.EXPIRES), AnnouncementValidator.validate(good.copy(expires = "2026-10-26"), today).keys)
        assertEquals(setOf(AF.EXPIRES), AnnouncementValidator.validate(good.copy(expires = "31/12/2026"), today).keys)
        assertEquals(setOf(AF.EXPIRES), AnnouncementValidator.validate(good.copy(expires = "2026-02-30"), today).keys)
    }

    @Test
    fun `l'annonce expire a la fin du jour indique`() {
        val utc = ZoneId.of("UTC")
        // 2026-10-27 -> expire le 2026-10-28 à 00:00 UTC
        val expected = LocalDate.of(2026, 10, 28).atStartOfDay(utc).toInstant().toEpochMilli()
        assertEquals(expected, AnnouncementValidator.expiresAtMillis("2026-10-27", utc))
        assertNull(AnnouncementValidator.expiresAtMillis("", utc))
        assertNull(AnnouncementValidator.expiresAtMillis("pas une date", utc))
    }
}
