package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminLogicTest {
    private fun row(id: String, title: String, sub: String = "", badge: String = "", ms: Long = 0) = AdminRow(id, title, sub, badge, ms)

    @Test
    fun `acces - seul un admin entre, tout role inconnu est un etudiant`() {
        assertTrue(AdminAccess.canEnter(Role.ADMIN))
        assertFalse(AdminAccess.canEnter(Role.ETUDIANT))
        assertFalse(AdminAccess.canEnter(Role.from(null)))
        assertFalse(AdminAccess.canEnter(Role.from("SUPERADMIN")))
        assertFalse(AdminAccess.canEnter(Role.from("")))
        assertTrue(Permissions.has(Role.ADMIN, Permission.ACCESS_ADMIN_SPACE))
        assertFalse(Permissions.has(Role.ETUDIANT, Permission.ACCESS_ADMIN_SPACE))
    }

    @Test
    fun `sections - les quatre suppressions proposees correspondent aux collections gerees`() {
        assertEquals(setOf(AdminSection.ANNOUNCEMENTS, AdminSection.EVENTS, AdminSection.COURSES, AdminSection.EXAMS), AdminSection.entries.filter { it.deletable }.toSet())
        assertNull(AdminSection.USERS.collection); assertNull(AdminSection.DASHBOARD.collection)
        assertEquals("schedule", AdminSection.COURSES.collection)
        assertFalse(AdminSection.RIDES.deletable)   // le covoiturage est en consultation seule
    }

    @Test
    fun `recherche - sans accent ni casse, titre et detail, tri du plus recent`() {
        val rows = listOf(row("a", "Réinscription 2027", "Scolarité", "GENERAL", 10), row("b", "Examens de janvier", "Salle 3", "EXAMENS", 30), row("c", "reinscription tardive", "", "GENERAL", 20))
        assertEquals(listOf("c", "a"), AdminList.filter(rows, "REINSCRIPTION", null).map { it.id })
        assertEquals(listOf("b"), AdminList.filter(rows, "salle", null).map { it.id })
        assertEquals(listOf("a", "c").sorted(), AdminList.filter(rows, "", "GENERAL").map { it.id }.sorted())
        assertEquals(listOf("b", "c", "a"), AdminList.filter(rows, "  ", null).map { it.id })
        assertTrue(AdminList.filter(rows, "inexistant", null).isEmpty())
        assertEquals(listOf("EXAMENS", "GENERAL"), AdminList.badges(rows))
    }

    @Test
    fun `pagination - bornes, liste vide, derniere page partielle`() {
        val rows = (1..32).map { row("r$it", "t$it") }
        val p0 = AdminList.page(rows, 0); assertEquals(15, p0.items.size); assertEquals(3, p0.pageCount); assertEquals(32, p0.total)
        assertEquals(2, AdminList.page(rows, 2).items.size)
        assertEquals(2, AdminList.page(rows, 99).page)         // trop grande après une suppression
        assertEquals(0, AdminList.page(rows, -4).page)
        val empty = AdminList.page(emptyList(), 3)
        assertTrue(empty.items.isEmpty()); assertEquals(1, empty.pageCount); assertEquals(0, empty.page)
    }

    @Test
    fun `statistiques - les valeurs absentes restent absentes, jamais 0`() {
        val raw = mapOf(
            "generatedAt" to 1_700_000_000_000L,
            "stats" to mapOf("users" to mapOf("total" to 12, "admins" to 2L), "rides" to null, "events" to mapOf("total" to 3.0, "bad" to "x")),
            "partial" to listOf("events"), "unavailable" to listOf("rides")
        )
        val d = AdminParser.dashboard(raw)
        assertEquals(12L, d.value("users", "total")); assertEquals(2L, d.value("users", "admins")); assertEquals(3L, d.value("events", "total"))
        assertNull(d.value("rides", "total")); assertNull(d.value("events", "bad")); assertNull(d.value("inconnu", "x"))
        assertEquals(setOf("events"), d.partial); assertEquals(setOf("rides"), d.unavailable)
        assertEquals("—", AdminParser.format(null)); assertEquals("0", AdminParser.format(0)); assertEquals("—", AdminParser.percent(null)); assertEquals("33 %", AdminParser.percent(1.0 / 3))
        assertNotNull(AdminParser.dashboard(mapOf<String, Any>()))
        var refused = false
        try { AdminParser.dashboard("texte") } catch (e: IllegalArgumentException) { refused = true }
        assertTrue(refused)
    }

    @Test
    fun `roles - pas d auto-retrogradation, pas de changement inutile`() {
        assertNull(RoleRules.validate("root", "alice", Role.ADMIN, Role.ETUDIANT))
        assertNull(RoleRules.validate("root", "orga", Role.ETUDIANT, Role.ADMIN))
        assertNotNull(RoleRules.validate("root", "root", Role.ETUDIANT, Role.ADMIN))
        assertNotNull(RoleRules.validate("root", "alice", Role.ETUDIANT, Role.ETUDIANT))
        assertNotNull(RoleRules.validate("root", "", Role.ADMIN, Role.ETUDIANT))
        assertTrue(RoleRules.confirmation("Alice", Role.ADMIN).contains("Alice"))
        assertTrue(RoleRules.confirmation("Alice", Role.ETUDIANT).contains("fermée"))
    }

    @Test
    fun `journal - libelles et details sans objets`() {
        assertEquals("Rôle modifié", AuditLabels.describe("ROLE_CHANGED"))
        assertEquals("Action : AUTRE", AuditLabels.describe("AUTRE"))
        assertEquals("from : ETUDIANT · to : ADMIN", AuditLabels.detail(mapOf("from" to "ETUDIANT", "to" to "ADMIN", "nested" to mapOf("a" to 1))))
    }

    @Test
    fun `confirmation de suppression - nomme l element et previent de l irreversibilite`() {
        val m = DeleteConfirm.message(AdminSection.EVENTS, "Journée portes ouvertes")
        assertTrue(m.contains("l'événement") && m.contains("Journée portes ouvertes") && m.contains("ne peut pas être annulée"))
        assertTrue(DeleteConfirm.message(AdminSection.ANNOUNCEMENTS, "x".repeat(200)).length < 220)
    }
}
