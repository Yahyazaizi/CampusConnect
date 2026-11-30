package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class AdminLogicTest {
    private static AdminRow row(String id, String title) {
        return new AdminRow(id, title, "", "", 0);
    }

    private static AdminRow row(String id, String title, String sub, String badge, long ms) {
        return new AdminRow(id, title, sub, badge, ms);
    }

    private static List<String> ids(List<AdminRow> rows) {
        List<String> out = new ArrayList<>();
        for (AdminRow r : rows) out.add(r.getId());
        return out;
    }

    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    @Test
    public void accesSeulUnAdminEntreToutRoleInconnuEstUnEtudiant() {
        assertTrue(AdminAccess.canEnter(Role.ADMIN));
        assertFalse(AdminAccess.canEnter(Role.ETUDIANT));
        assertFalse(AdminAccess.canEnter(Role.from(null)));
        assertFalse(AdminAccess.canEnter(Role.from("SUPERADMIN")));
        assertFalse(AdminAccess.canEnter(Role.from("")));
        assertTrue(Permissions.has(Role.ADMIN, Permission.ACCESS_ADMIN_SPACE));
        assertFalse(Permissions.has(Role.ETUDIANT, Permission.ACCESS_ADMIN_SPACE));
    }

    @Test
    public void sectionsLesQuatreSuppressionsProposeesCorrespondentAuxCollectionsGerees() {
        Set<AdminSection> deletable = new HashSet<>();
        for (AdminSection s : AdminSection.values()) if (s.getDeletable()) deletable.add(s);
        assertEquals(new HashSet<>(Arrays.asList(AdminSection.ANNOUNCEMENTS, AdminSection.EVENTS, AdminSection.COURSES, AdminSection.EXAMS)), deletable);
        assertNull(AdminSection.USERS.getCollection());
        assertNull(AdminSection.DASHBOARD.getCollection());
        assertEquals("schedule", AdminSection.COURSES.getCollection());
        assertFalse(AdminSection.RIDES.getDeletable());   // le covoiturage est en consultation seule
    }

    @Test
    public void rechercheSansAccentNiCasseTitreEtDetailTriDuPlusRecent() {
        List<AdminRow> rows = Arrays.asList(
                row("a", "Réinscription 2027", "Scolarité", "GENERAL", 10),
                row("b", "Examens de janvier", "Salle 3", "EXAMENS", 30),
                row("c", "reinscription tardive", "", "GENERAL", 20));
        assertEquals(Arrays.asList("c", "a"), ids(AdminList.filter(rows, "REINSCRIPTION", null)));
        assertEquals(Arrays.asList("b"), ids(AdminList.filter(rows, "salle", null)));
        List<String> general = ids(AdminList.filter(rows, "", "GENERAL"));
        Collections.sort(general);
        assertEquals(Arrays.asList("a", "c"), general);
        assertEquals(Arrays.asList("b", "c", "a"), ids(AdminList.filter(rows, "  ", null)));
        assertTrue(AdminList.filter(rows, "inexistant", null).isEmpty());
        assertEquals(Arrays.asList("EXAMENS", "GENERAL"), AdminList.badges(rows));
    }

    @Test
    public void paginationBornesListeVideDernierePagePartielle() {
        List<AdminRow> rows = new ArrayList<>();
        for (int i = 1; i <= 32; i++) rows.add(row("r" + i, "t" + i));
        PageResult<AdminRow> p0 = AdminList.page(rows, 0);
        assertEquals(15, p0.getItems().size());
        assertEquals(3, p0.getPageCount());
        assertEquals(32, p0.getTotal());
        assertEquals(2, AdminList.page(rows, 2).getItems().size());
        assertEquals(2, AdminList.page(rows, 99).getPage());         // trop grande après une suppression
        assertEquals(0, AdminList.page(rows, -4).getPage());
        PageResult<AdminRow> empty = AdminList.page(Collections.<AdminRow>emptyList(), 3);
        assertTrue(empty.getItems().isEmpty());
        assertEquals(1, empty.getPageCount());
        assertEquals(0, empty.getPage());
    }

    @Test
    public void statistiquesLesValeursAbsentesRestentAbsentesJamais0() {
        Map<String, Object> users = new LinkedHashMap<>();
        users.put("total", 12);
        users.put("admins", 2L);
        Map<String, Object> events = new LinkedHashMap<>();
        events.put("total", 3.0);
        events.put("bad", "x");
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("users", users);
        stats.put("rides", null);
        stats.put("events", events);
        Map<String, Object> raw = new LinkedHashMap<>();
        raw.put("generatedAt", 1_700_000_000_000L);
        raw.put("stats", stats);
        raw.put("partial", Arrays.asList("events"));
        raw.put("unavailable", Arrays.asList("rides"));
        Dashboard d = AdminParser.dashboard(raw);
        assertEquals(Long.valueOf(12L), d.value("users", "total"));
        assertEquals(Long.valueOf(2L), d.value("users", "admins"));
        assertEquals(Long.valueOf(3L), d.value("events", "total"));
        assertNull(d.value("rides", "total"));
        assertNull(d.value("events", "bad"));
        assertNull(d.value("inconnu", "x"));
        assertEquals(set("events"), d.getPartial());
        assertEquals(set("rides"), d.getUnavailable());
        assertEquals("—", AdminParser.format(null));
        assertEquals("0", AdminParser.format(0L));
        assertEquals("—", AdminParser.percent(null));
        assertEquals("33 %", AdminParser.percent(1.0 / 3));
        assertNotNull(AdminParser.dashboard(new LinkedHashMap<String, Object>()));
        boolean refused = false;
        try {
            AdminParser.dashboard("texte");
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        assertTrue(refused);
    }

    @Test
    public void rolesPasDAutoRetrogradationPasDeChangementInutile() {
        assertNull(RoleRules.validate("root", "alice", Role.ADMIN, Role.ETUDIANT));
        assertNull(RoleRules.validate("root", "orga", Role.ETUDIANT, Role.ADMIN));
        assertNotNull(RoleRules.validate("root", "root", Role.ETUDIANT, Role.ADMIN));
        assertNotNull(RoleRules.validate("root", "alice", Role.ETUDIANT, Role.ETUDIANT));
        assertNotNull(RoleRules.validate("root", "", Role.ADMIN, Role.ETUDIANT));
        assertTrue(RoleRules.confirmation("Alice", Role.ADMIN).contains("Alice"));
        assertTrue(RoleRules.confirmation("Alice", Role.ETUDIANT).contains("fermée"));
    }

    @Test
    public void journalLibellesEtDetailsSansObjets() {
        assertEquals("Rôle modifié", AuditLabels.describe("ROLE_CHANGED"));
        assertEquals("Action : AUTRE", AuditLabels.describe("AUTRE"));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", "ETUDIANT");
        details.put("to", "ADMIN");
        details.put("nested", Collections.singletonMap("a", 1));
        assertEquals("from : ETUDIANT · to : ADMIN", AuditLabels.detail(details));
    }

    @Test
    public void confirmationDeSuppressionNommeLElementEtPrevientDeLIrreversibilite() {
        String m = DeleteConfirm.message(AdminSection.EVENTS, "Journée portes ouvertes");
        assertTrue(m.contains("l'événement") && m.contains("Journée portes ouvertes") && m.contains("ne peut pas être annulée"));
        assertTrue(DeleteConfirm.message(AdminSection.ANNOUNCEMENTS, String.join("", Collections.nCopies(200, "x"))).length() < 220);
    }
}
