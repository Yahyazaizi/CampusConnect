package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Arrays;
import java.util.Set;
import org.junit.Test;

public class ProfileValidatorTest {
    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    @Test
    public void profilValide() {
        assertTrue(ProfileValidator.validate("Alaoui", "Sara", "3IIR", "3", "G2").isEmpty());
    }

    @Test
    public void champsFacultatifsPeuventEtreVides() {
        assertTrue(ProfileValidator.validate("Alaoui", "Sara", "", "", "").isEmpty());
    }

    @Test
    public void anneeDEtude() {
        assertEquals(Integer.valueOf(0), ProfileValidator.parseAnnee(""));
        assertEquals(Integer.valueOf(1), ProfileValidator.parseAnnee("1"));
        assertEquals(Integer.valueOf(7), ProfileValidator.parseAnnee(" 7 "));
        assertNull(ProfileValidator.parseAnnee("0"));
        assertNull(ProfileValidator.parseAnnee("8"));
        assertNull(ProfileValidator.parseAnnee("abc"));
        assertEquals(set(Fields.ANNEE), ProfileValidator.validate("Alaoui", "Sara", "", "9", "").keySet());
    }

    @Test
    public void groupeEtFiliereTropLongsOuInvalides() {
        assertEquals(set(Fields.GROUPE), ProfileValidator.validate("Alaoui", "Sara", "", "", rep("g", 21)).keySet());
        assertEquals(set(Fields.GROUPE), ProfileValidator.validate("Alaoui", "Sara", "", "", "G<2>").keySet());
        assertEquals(set(Fields.FILIERE), ProfileValidator.validate("Alaoui", "Sara", rep("f", 41), "", "").keySet());
    }

    @Test
    public void nomEtPrenomObligatoires() {
        assertEquals(set(Fields.NOM, Fields.PRENOM), ProfileValidator.validate("", "", "", "", "").keySet());
    }
}
