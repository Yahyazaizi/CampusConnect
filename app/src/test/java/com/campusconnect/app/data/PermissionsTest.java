package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public class PermissionsTest {
    @Test
    public void unEtudiantNAAucunePermissionDAdministration() {
        List<Permission> adminOnly = Arrays.asList(
                Permission.PUBLISH_ANNOUNCEMENT, Permission.MANAGE_EVENTS, Permission.MODERATE_CHAT,
                Permission.VIEW_ALL_PROFILES, Permission.MANAGE_ROLES, Permission.ACCESS_ADMIN_SPACE);
        for (Permission p : adminOnly) assertFalse(p.toString(), Permissions.has(Role.ETUDIANT, p));
    }

    @Test
    public void unEtudiantGardeLesPermissionsDeBase() {
        for (Permission p : Arrays.asList(Permission.EDIT_OWN_PROFILE, Permission.SEND_MESSAGE, Permission.JOIN_EVENT)) {
            assertTrue(p.toString(), Permissions.has(Role.ETUDIANT, p));
        }
    }

    @Test
    public void unAdminAToutesLesPermissions() {
        for (Permission p : Permission.values()) assertTrue(p.toString(), Permissions.has(Role.ADMIN, p));
    }

    @Test
    public void unClaimAbsentVideOuInconnuDonneEtudiant() {
        assertEquals(Role.ETUDIANT, Role.from(null));
        assertEquals(Role.ETUDIANT, Role.from(""));
        assertEquals(Role.ETUDIANT, Role.from("SUPERADMIN"));
        assertEquals(Role.ETUDIANT, Role.from("ROOT"));
    }

    @Test
    public void leClaimAdminEstReconnuQuelleQueSoitLaCasse() {
        assertEquals(Role.ADMIN, Role.from("ADMIN"));
        assertEquals(Role.ADMIN, Role.from(" admin "));
    }

    @Test
    public void leProfilParDefautEstEtudiant() {
        assertEquals("ETUDIANT", new UserProfile().getRole());
    }
}
