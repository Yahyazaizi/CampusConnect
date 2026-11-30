package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class QrPayloadTest {
    private static final String TOKEN = "AbCdEfGhIjKlMnOpQrStUvWxYz012345";   // 32 caractères base64url

    private static String dropLast(String s) {
        return s.substring(0, s.length() - 1);
    }

    @Test
    public void encodePuisParseRedonneLeMemeJeton() {
        assertEquals(TOKEN, QrPayload.parse(QrPayload.encode(TOKEN)));
    }

    @Test
    public void leQrNeContientQueLePrefixeEtLeJeton() {
        String qr = QrPayload.encode(TOKEN);
        assertEquals("ccqr1:" + TOKEN, qr);
        assertFalse(qr.contains("@"));
        assertTrue(qr.length() < 40);
    }

    @Test
    public void parseAccepteLesEspacesEtRetoursALaLigneAutour() {
        assertEquals(TOKEN, QrPayload.parse("  ccqr1:" + TOKEN + "\n"));
    }

    @Test
    public void parseRefuseLAncienFormatEventUid() {
        assertNull(QrPayload.parse("event:e1:u1"));
        assertNull(QrPayload.parse("event:evt42:uidABC"));
    }

    @Test
    public void parseRefuseUnMauvaisPrefixeOuUneCasseDifferente() {
        assertNull(QrPayload.parse("ticket:" + TOKEN));
        assertNull(QrPayload.parse("CCQR1:" + TOKEN));
        assertNull(QrPayload.parse(TOKEN));
    }

    @Test
    public void parseRefuseUnJetonDeMauvaiseLongueurOuAvecDesCaracteresInterdits() {
        assertNull(QrPayload.parse("ccqr1:"));
        assertNull(QrPayload.parse("ccqr1:" + dropLast(TOKEN)));
        assertNull(QrPayload.parse("ccqr1:" + TOKEN + "A"));
        assertNull(QrPayload.parse("ccqr1:" + dropLast(TOKEN) + "/"));
        assertNull(QrPayload.parse("ccqr1:" + dropLast(TOKEN) + ":"));
        assertNull(QrPayload.parse("ccqr1:" + dropLast(TOKEN) + " "));
    }

    @Test
    public void parseRefuseUnTexteQuelconqueUneUrlOuDuVide() {
        assertNull(QrPayload.parse("https://example.com"));
        assertNull(QrPayload.parse(""));
        assertNull(QrPayload.parse("ccqr1:ccqr1:" + TOKEN));
    }

    @Test(expected = IllegalArgumentException.class)
    public void encodeRefuseUnJetonMalForme() {
        QrPayload.encode("trop-court");
    }
}
