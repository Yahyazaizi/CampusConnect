package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileValidatorTest {

    @Test
    fun `profil valide`() {
        assertTrue(ProfileValidator.validate("Alaoui", "Sara", "3IIR", "3", "G2").isEmpty())
    }

    @Test
    fun `champs facultatifs peuvent etre vides`() {
        assertTrue(ProfileValidator.validate("Alaoui", "Sara", "", "", "").isEmpty())
    }

    @Test
    fun `annee d'etude`() {
        assertEquals(0, ProfileValidator.parseAnnee(""))
        assertEquals(1, ProfileValidator.parseAnnee("1"))
        assertEquals(7, ProfileValidator.parseAnnee(" 7 "))
        assertNull(ProfileValidator.parseAnnee("0"))
        assertNull(ProfileValidator.parseAnnee("8"))
        assertNull(ProfileValidator.parseAnnee("abc"))
        assertEquals(setOf(Fields.ANNEE), ProfileValidator.validate("Alaoui", "Sara", "", "9", "").keys)
    }

    @Test
    fun `groupe et filiere trop longs ou invalides`() {
        assertEquals(setOf(Fields.GROUPE), ProfileValidator.validate("Alaoui", "Sara", "", "", "g".repeat(21)).keys)
        assertEquals(setOf(Fields.GROUPE), ProfileValidator.validate("Alaoui", "Sara", "", "", "G<2>").keys)
        assertEquals(setOf(Fields.FILIERE), ProfileValidator.validate("Alaoui", "Sara", "f".repeat(41), "", "").keys)
    }

    @Test
    fun `nom et prenom obligatoires`() {
        assertEquals(setOf(Fields.NOM, Fields.PRENOM), ProfileValidator.validate("", "", "", "", "").keys)
    }
}
