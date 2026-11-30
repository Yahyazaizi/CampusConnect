package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AuthErrorsTest {
    @Test
    public void identifiantsInvalidesNeRevelentPasSiLeCompteExiste() {
        String expected = AuthErrors.BAD_CREDENTIALS;
        assertEquals(expected, AuthErrors.fromCode("ERROR_WRONG_PASSWORD"));
        assertEquals(expected, AuthErrors.fromCode("ERROR_INVALID_CREDENTIAL"));
        assertEquals(expected, AuthErrors.fromCode("ERROR_USER_NOT_FOUND"));
    }

    @Test
    public void erreurReseauEtTropDeTentativesSontTraduites() {
        assertEquals(AuthErrors.NETWORK, AuthErrors.fromCode("ERROR_NETWORK_REQUEST_FAILED"));
        assertTrue(AuthErrors.fromCode("ERROR_TOO_MANY_REQUESTS").startsWith("Trop de tentatives"));
    }

    @Test
    public void emailDejaUtiliseEtCompteDesactive() {
        assertTrue(AuthErrors.fromCode("ERROR_EMAIL_ALREADY_IN_USE").contains("existe déjà"));
        assertTrue(AuthErrors.fromCode("ERROR_USER_DISABLED").contains("désactivé"));
    }

    @Test
    public void codeInconnuOuNulDonneLeMessageGenerique() {
        assertEquals(AuthErrors.GENERIC, AuthErrors.fromCode("ERROR_QUELQUE_CHOSE"));
        assertEquals(AuthErrors.GENERIC, AuthErrors.fromCode(null));
    }
}
