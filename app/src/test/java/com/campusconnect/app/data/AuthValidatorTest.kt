package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun `inscription valide ne renvoie aucune erreur`() {
        val e = AuthValidator.validateRegister("Alaoui", "Sara", "sara@emsi-edu.ma", "Motdepasse1", "Motdepasse1", "3IIR", emptyList())
        assertTrue(e.toString(), e.isEmpty())
    }

    @Test
    fun `nom et prenom accentues, composes et avec apostrophe sont acceptes`() {
        assertNull(AuthValidator.validateName("El Idrissi-Amrani", "Nom"))
        assertNull(AuthValidator.validateName("Élodie", "Prénom"))
        assertNull(AuthValidator.validateName("O'Brien", "Nom"))
    }

    @Test
    fun `nom vide, trop court ou avec chiffres est refuse`() {
        assertEquals("Nom obligatoire.", AuthValidator.validateName("  ", "Nom"))
        assertNotNull(AuthValidator.validateName("A", "Nom"))
        assertNotNull(AuthValidator.validateName("Sara123", "Prénom"))
        assertNotNull(AuthValidator.validateName("x".repeat(61), "Nom"))
    }

    @Test
    fun `email invalide est refuse`() {
        assertNotNull(AuthValidator.validateEmail(""))
        assertNotNull(AuthValidator.validateEmail("sara"))
        assertNotNull(AuthValidator.validateEmail("sara@"))
        assertNotNull(AuthValidator.validateEmail("sara@domaine"))
        assertNull(AuthValidator.validateEmail("  sara.a+tag@emsi-edu.ma  "))
    }

    @Test
    fun `domaine etudiant impose uniquement quand une liste est fournie`() {
        assertNull(AuthValidator.validateEmail("sara@gmail.com", emptyList()))
        assertNotNull(AuthValidator.validateEmail("sara@gmail.com", listOf("emsi-edu.ma")))
        assertNull(AuthValidator.validateEmail("sara@emsi-edu.ma", listOf("emsi-edu.ma")))
        assertNull(AuthValidator.validateEmail("sara@etu.emsi-edu.ma", listOf("emsi-edu.ma")))
        assertNotNull(AuthValidator.validateEmail("sara@fakeemsi-edu.ma", listOf("emsi-edu.ma")))
    }

    @Test
    fun `mot de passe faible est refuse`() {
        assertNotNull(AuthValidator.validateNewPassword(""))
        assertNotNull(AuthValidator.validateNewPassword("abc12"))
        assertNotNull(AuthValidator.validateNewPassword("motdepasse"))
        assertNotNull(AuthValidator.validateNewPassword("12345678"))
        assertNull(AuthValidator.validateNewPassword("motdepasse1"))
    }

    @Test
    fun `confirmation differente est signalee`() {
        val e = AuthValidator.validateRegister("Alaoui", "Sara", "sara@emsi-edu.ma", "Motdepasse1", "Autre1234", "", emptyList())
        assertEquals(setOf(Fields.CONFIRM), e.keys)
    }

    @Test
    fun `connexion accepte un ancien mot de passe court mais pas vide`() {
        assertTrue(AuthValidator.validateLogin("ancien@mail.com", "123456").isEmpty())
        assertEquals(setOf(Fields.PASSWORD), AuthValidator.validateLogin("ancien@mail.com", "").keys)
        assertEquals(setOf(Fields.EMAIL), AuthValidator.validateLogin("pasunemail", "x").keys)
    }

    @Test
    fun `reinitialisation exige un email valide`() {
        assertTrue(AuthValidator.validateReset("sara@emsi-edu.ma").isEmpty())
        assertEquals(setOf(Fields.EMAIL), AuthValidator.validateReset("").keys)
    }
}
