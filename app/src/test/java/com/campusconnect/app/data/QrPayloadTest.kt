package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrPayloadTest {
    private val token = "AbCdEfGhIjKlMnOpQrStUvWxYz012345"   // 32 caractères base64url

    @Test
    fun `encode puis parse redonne le meme jeton`() {
        assertEquals(token, QrPayload.parse(QrPayload.encode(token)))
    }

    @Test
    fun `le QR ne contient que le prefixe et le jeton`() {
        val qr = QrPayload.encode(token)
        assertEquals("ccqr1:$token", qr)
        assertFalse(qr.contains("@"))
        assertTrue(qr.length < 40)
    }

    @Test
    fun `parse accepte les espaces et retours a la ligne autour`() {
        assertEquals(token, QrPayload.parse("  ccqr1:$token\n"))
    }

    @Test
    fun `parse refuse l'ancien format event uid (non prouvable)`() {
        assertNull(QrPayload.parse("event:e1:u1"))
        assertNull(QrPayload.parse("event:evt42:uidABC"))
    }

    @Test
    fun `parse refuse un mauvais prefixe ou une casse differente`() {
        assertNull(QrPayload.parse("ticket:$token"))
        assertNull(QrPayload.parse("CCQR1:$token"))
        assertNull(QrPayload.parse(token))
    }

    @Test
    fun `parse refuse un jeton de mauvaise longueur ou avec des caracteres interdits`() {
        assertNull(QrPayload.parse("ccqr1:"))
        assertNull(QrPayload.parse("ccqr1:" + token.dropLast(1)))
        assertNull(QrPayload.parse("ccqr1:" + token + "A"))
        assertNull(QrPayload.parse("ccqr1:" + token.dropLast(1) + "/"))
        assertNull(QrPayload.parse("ccqr1:" + token.dropLast(1) + ":"))
        assertNull(QrPayload.parse("ccqr1:" + token.dropLast(1) + " "))
    }

    @Test
    fun `parse refuse un texte quelconque, une URL ou du vide`() {
        assertNull(QrPayload.parse("https://example.com"))
        assertNull(QrPayload.parse(""))
        assertNull(QrPayload.parse("ccqr1:ccqr1:$token"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `encode refuse un jeton mal forme`() {
        QrPayload.encode("trop-court")
    }
}
