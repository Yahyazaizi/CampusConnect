package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;

public class ProfileMigrationTest {
    private static Map<String, Object> legacy() {
        Map<String, Object> m = new HashMap<>();
        m.put("uid", "u1");
        m.put("name", "Sara Alaoui El Idrissi");
        m.put("email", "sara@mail.com");
        m.put("filiere", "3IIR");
        m.put("fcmToken", "tok");
        return m;
    }

    @Test
    public void ancienProfilRecoitLesNouveauxChampsSansPerdreLesAnciens() {
        Map<String, Object> patch = ProfileMigration.patchFor(legacy(), "u1", "sara@mail.com", "", 1_700_000_000_000L);
        assertEquals("Sara", patch.get("prenom"));
        assertEquals("Alaoui El Idrissi", patch.get("nom"));
        assertEquals("ETUDIANT", patch.get("role"));
        assertEquals(0, patch.get("anneeEtude"));
        assertEquals("", patch.get("groupe"));
        assertEquals("", patch.get("photoUrl"));
        assertEquals(new Date(1_700_000_000_000L), patch.get("createdAt"));
        // les champs existants ne sont jamais réécrits
        assertFalse(patch.containsKey("name"));
        assertFalse(patch.containsKey("filiere"));
        assertFalse(patch.containsKey("email"));
        assertFalse(patch.containsKey("uid"));
        assertFalse(patch.containsKey("fcmToken"));
    }

    @Test
    public void profilDejaCompletDonneUnPatchVide() {
        Map<String, Object> full = legacy();
        full.put("prenom", "Sara");
        full.put("nom", "Alaoui");
        full.put("anneeEtude", 3L);
        full.put("groupe", "G1");
        full.put("photoUrl", "");
        full.put("role", "ETUDIANT");
        full.put("createdAt", new Date(1));
        assertTrue(ProfileMigration.patchFor(full, "u1", "sara@mail.com", "", 5L).isEmpty());
    }

    @Test
    public void laMigrationNAttribueJamaisLeRoleAdminEtNeTouchePasAUnRoleExistant() {
        assertEquals("ETUDIANT", ProfileMigration.patchFor(Collections.<String, Object>emptyMap(), "u1", "a@b.com", "", null).get("role"));
        Map<String, Object> withAdmin = legacy();
        withAdmin.put("role", "ADMIN");
        assertFalse(ProfileMigration.patchFor(withAdmin, "u1", "sara@mail.com", "", 5L).containsKey("role"));
    }

    @Test
    public void profilAbsentEstReconstruitDepuisLeCompteDAuthentification() {
        Map<String, Object> patch = ProfileMigration.patchFor(Collections.<String, Object>emptyMap(), "u9", "yassine@mail.com", "Yassine Benali", 42L);
        assertEquals("u9", patch.get("uid"));
        assertEquals("yassine@mail.com", patch.get("email"));
        assertEquals("Yassine Benali", patch.get("name"));
        assertEquals("Yassine", patch.get("prenom"));
        assertEquals("Benali", patch.get("nom"));
    }

    @Test
    public void sansNomConnuOnUtiliseLaPartieLocaleDeLEmail() {
        Map<String, Object> patch = ProfileMigration.patchFor(Collections.<String, Object>emptyMap(), "u9", "yassine@mail.com", "", 42L);
        assertEquals("yassine", patch.get("prenom"));
        assertEquals("", patch.get("nom"));
    }

    @Test
    public void splitName() {
        assertEquals(new Tuple2<>("", ""), ProfileMigration.splitName("   "));
        assertEquals(new Tuple2<>("Sara", ""), ProfileMigration.splitName("Sara"));
        assertEquals(new Tuple2<>("Sara", "El Idrissi"), ProfileMigration.splitName(" Sara   El  Idrissi "));
    }
}
