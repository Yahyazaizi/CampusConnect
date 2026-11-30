package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Locale;
import org.junit.Test;

public class ScanFeedbackTest {
    @Test
    public void succesVertNomDuParticipantAffiche() {
        ScanFeedback f = ScanFeedbacks.success("Alice Martin");
        assertEquals(ScanKind.SUCCESS, f.getKind());
        assertEquals("Alice Martin", f.getDetail());
    }

    @Test
    public void dejaUtiliseAvertissementDistinctDeLErreur() {
        ScanFeedback f = ScanFeedbacks.fromError("ALREADY_EXISTS", "QR code déjà utilisé.");
        assertEquals(ScanKind.WARNING, f.getKind());
        assertEquals("QR code déjà utilisé.", f.getDetail());
    }

    @Test
    public void refusServeurErreurAvecLeMessageDuServeur() {
        for (String code : Arrays.asList("PERMISSION_DENIED", "NOT_FOUND", "FAILED_PRECONDITION", "INVALID_ARGUMENT")) {
            ScanFeedback f = ScanFeedbacks.fromError(code, "Message serveur");
            assertEquals(code, ScanKind.ERROR, f.getKind());
            assertEquals(code, "Message serveur", f.getDetail());
        }
    }

    @Test
    public void reseauCoupeErreurClaireJamaisUneValidation() {
        for (String code : Arrays.asList("UNAVAILABLE", "DEADLINE_EXCEEDED")) {
            ScanFeedback f = ScanFeedbacks.fromError(code, null);
            assertEquals(ScanKind.ERROR, f.getKind());
            assertTrue(f.getTitle().toLowerCase(Locale.ROOT).contains("connexion"));
        }
    }

    @Test
    public void codeInconnuErreurGeneriqueSansFuiteDuMessageTechnique() {
        ScanFeedback f = ScanFeedbacks.fromError("INTERNAL", "stack trace secrète");
        assertEquals(ScanKind.ERROR, f.getKind());
        assertFalse(f.getDetail().contains("secrète"));
    }

    @Test
    public void qrEtrangerErreur() {
        assertEquals(ScanKind.ERROR, ScanFeedbacks.notAnEventQr().getKind());
    }

    @Test
    public void messagesDActionServeurPourLesRefusMetierGeneriqueSinon() {
        assertEquals("Cet événement est complet.", EventMessages.eventActionMessage("RESOURCE_EXHAUSTED", "Cet événement est complet."));
        assertEquals("Tu es déjà inscrit à cet événement.", EventMessages.eventActionMessage("ALREADY_EXISTS", "Tu es déjà inscrit à cet événement."));
        assertTrue(EventMessages.eventActionMessage("UNAVAILABLE", null).contains("réseau"));
        assertFalse(EventMessages.eventActionMessage("INTERNAL", "NullPointerException at ...").contains("NullPointer"));
        assertEquals("Action refusée.", EventMessages.eventActionMessage("PERMISSION_DENIED", " "));
    }
}
