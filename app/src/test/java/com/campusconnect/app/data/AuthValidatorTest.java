package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class AuthValidatorTest {
    private static final List<String> NONE = Collections.emptyList();
    private static final List<String> EMSI = Collections.singletonList("emsi-edu.ma");

    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    @Test
    public void inscriptionValideNeRenvoieAucuneErreur() {
        Map<String, String> e = AuthValidator.validateRegister("Alaoui", "Sara", "sara@emsi-edu.ma", "Motdepasse1", "Motdepasse1", "3IIR", NONE);
        assertTrue(e.toString(), e.isEmpty());
    }

    @Test
    public void nomEtPrenomAccentuesComposesEtAvecApostropheSontAcceptes() {
        assertNull(AuthValidator.validateName("El Idrissi-Amrani", "Nom"));
        assertNull(AuthValidator.validateName("Élodie", "Prénom"));
        assertNull(AuthValidator.validateName("O'Brien", "Nom"));
    }

    @Test
    public void nomVideTropCourtOuAvecChiffresEstRefuse() {
        assertEquals("Nom obligatoire.", AuthValidator.validateName("  ", "Nom"));
        assertNotNull(AuthValidator.validateName("A", "Nom"));
        assertNotNull(AuthValidator.validateName("Sara123", "Prénom"));
        assertNotNull(AuthValidator.validateName(rep("x", 61), "Nom"));
    }

    @Test
    public void emailInvalideEstRefuse() {
        assertNotNull(AuthValidator.validateEmail(""));
        assertNotNull(AuthValidator.validateEmail("sara"));
        assertNotNull(AuthValidator.validateEmail("sara@"));
        assertNotNull(AuthValidator.validateEmail("sara@domaine"));
        assertNull(AuthValidator.validateEmail("  sara.a+tag@emsi-edu.ma  "));
    }

    @Test
    public void domaineEtudiantImposeUniquementQuandUneListeEstFournie() {
        assertNull(AuthValidator.validateEmail("sara@gmail.com", NONE));
        assertNotNull(AuthValidator.validateEmail("sara@gmail.com", EMSI));
        assertNull(AuthValidator.validateEmail("sara@emsi-edu.ma", EMSI));
        assertNull(AuthValidator.validateEmail("sara@etu.emsi-edu.ma", EMSI));
        assertNotNull(AuthValidator.validateEmail("sara@fakeemsi-edu.ma", EMSI));
    }

    @Test
    public void motDePasseFaibleEstRefuse() {
        assertNotNull(AuthValidator.validateNewPassword(""));
        assertNotNull(AuthValidator.validateNewPassword("abc12"));
        assertNotNull(AuthValidator.validateNewPassword("motdepasse"));
        assertNotNull(AuthValidator.validateNewPassword("12345678"));
        assertNull(AuthValidator.validateNewPassword("motdepasse1"));
    }

    @Test
    public void confirmationDifferenteEstSignalee() {
        Map<String, String> e = AuthValidator.validateRegister("Alaoui", "Sara", "sara@emsi-edu.ma", "Motdepasse1", "Autre1234", "", NONE);
        assertEquals(set(Fields.CONFIRM), e.keySet());
    }

    @Test
    public void connexionAccepteUnAncienMotDePasseCourtMaisPasVide() {
        assertTrue(AuthValidator.validateLogin("ancien@mail.com", "123456").isEmpty());
        assertEquals(set(Fields.PASSWORD), AuthValidator.validateLogin("ancien@mail.com", "").keySet());
        assertEquals(set(Fields.EMAIL), AuthValidator.validateLogin("pasunemail", "x").keySet());
    }

    @Test
    public void reinitialisationExigeUnEmailValide() {
        assertTrue(AuthValidator.validateReset("sara@emsi-edu.ma").isEmpty());
        assertEquals(set(Fields.EMAIL), AuthValidator.validateReset("").keySet());
    }
}
