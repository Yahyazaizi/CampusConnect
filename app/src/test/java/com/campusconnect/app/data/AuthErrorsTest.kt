package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthErrorsTest {

    @Test
    fun `identifiants invalides ne revelent pas si le compte existe`() {
        val expected = AuthErrors.BAD_CREDENTIALS
        assertEquals(expected, AuthErrors.fromCode("ERROR_WRONG_PASSWORD"))
        assertEquals(expected, AuthErrors.fromCode("ERROR_INVALID_CREDENTIAL"))
        assertEquals(expected, AuthErrors.fromCode("ERROR_USER_NOT_FOUND"))
    }

    @Test
    fun `erreur reseau et trop de tentatives sont traduites`() {
        assertEquals(AuthErrors.NETWORK, AuthErrors.fromCode("ERROR_NETWORK_REQUEST_FAILED"))
        assertTrue(AuthErrors.fromCode("ERROR_TOO_MANY_REQUESTS").startsWith("Trop de tentatives"))
    }

    @Test
    fun `email deja utilise et compte desactive`() {
        assertTrue(AuthErrors.fromCode("ERROR_EMAIL_ALREADY_IN_USE").contains("existe déjà"))
        assertTrue(AuthErrors.fromCode("ERROR_USER_DISABLED").contains("désactivé"))
    }

    @Test
    fun `code inconnu ou nul donne le message generique`() {
        assertEquals(AuthErrors.GENERIC, AuthErrors.fromCode("ERROR_QUELQUE_CHOSE"))
        assertEquals(AuthErrors.GENERIC, AuthErrors.fromCode(null))
    }
}
