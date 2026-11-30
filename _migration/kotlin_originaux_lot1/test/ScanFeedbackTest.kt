package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanFeedbackTest {
    @Test
    fun `succes - vert, nom du participant affiche`() {
        val f = ScanFeedbacks.success("Alice Martin")
        assertEquals(ScanKind.SUCCESS, f.kind)
        assertEquals("Alice Martin", f.detail)
    }

    @Test
    fun `deja utilise - avertissement distinct de l'erreur`() {
        val f = ScanFeedbacks.fromError("ALREADY_EXISTS", "QR code déjà utilisé.")
        assertEquals(ScanKind.WARNING, f.kind)
        assertEquals("QR code déjà utilisé.", f.detail)
    }

    @Test
    fun `refus serveur - erreur avec le message du serveur`() {
        for (code in listOf("PERMISSION_DENIED", "NOT_FOUND", "FAILED_PRECONDITION", "INVALID_ARGUMENT")) {
            val f = ScanFeedbacks.fromError(code, "Message serveur")
            assertEquals(code, ScanKind.ERROR, f.kind)
            assertEquals(code, "Message serveur", f.detail)
        }
    }

    @Test
    fun `reseau coupe - erreur claire, jamais une validation`() {
        for (code in listOf("UNAVAILABLE", "DEADLINE_EXCEEDED")) {
            val f = ScanFeedbacks.fromError(code, null)
            assertEquals(ScanKind.ERROR, f.kind)
            assertTrue(f.title.contains("connexion", ignoreCase = true))
        }
    }

    @Test
    fun `code inconnu - erreur generique sans fuite du message technique`() {
        val f = ScanFeedbacks.fromError("INTERNAL", "stack trace secrète")
        assertEquals(ScanKind.ERROR, f.kind)
        assertFalse(f.detail.contains("secrète"))
    }

    @Test
    fun `qr etranger - erreur`() {
        assertEquals(ScanKind.ERROR, ScanFeedbacks.notAnEventQr().kind)
    }

    @Test
    fun `messages d'action - serveur pour les refus metier, generique sinon`() {
        assertEquals("Cet événement est complet.", eventActionMessage("RESOURCE_EXHAUSTED", "Cet événement est complet."))
        assertEquals("Tu es déjà inscrit à cet événement.", eventActionMessage("ALREADY_EXISTS", "Tu es déjà inscrit à cet événement."))
        assertTrue(eventActionMessage("UNAVAILABLE", null).contains("réseau"))
        assertFalse(eventActionMessage("INTERNAL", "NullPointerException at ...").contains("NullPointer"))
        assertEquals("Action refusée.", eventActionMessage("PERMISSION_DENIED", " "))
    }
}
