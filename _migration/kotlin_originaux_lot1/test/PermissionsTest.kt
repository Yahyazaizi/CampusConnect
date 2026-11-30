package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionsTest {

    @Test
    fun `un etudiant n'a aucune permission d'administration`() {
        val adminOnly = listOf(
            Permission.PUBLISH_ANNOUNCEMENT, Permission.MANAGE_EVENTS, Permission.MODERATE_CHAT,
            Permission.VIEW_ALL_PROFILES, Permission.MANAGE_ROLES, Permission.ACCESS_ADMIN_SPACE
        )
        adminOnly.forEach { assertFalse("$it", Permissions.has(Role.ETUDIANT, it)) }
    }

    @Test
    fun `un etudiant garde les permissions de base`() {
        listOf(Permission.EDIT_OWN_PROFILE, Permission.SEND_MESSAGE, Permission.JOIN_EVENT)
            .forEach { assertTrue("$it", Permissions.has(Role.ETUDIANT, it)) }
    }

    @Test
    fun `un admin a toutes les permissions`() {
        Permission.entries.forEach { assertTrue("$it", Permissions.has(Role.ADMIN, it)) }
    }

    @Test
    fun `un claim absent, vide ou inconnu donne ETUDIANT`() {
        assertEquals(Role.ETUDIANT, Role.from(null))
        assertEquals(Role.ETUDIANT, Role.from(""))
        assertEquals(Role.ETUDIANT, Role.from("SUPERADMIN"))
        assertEquals(Role.ETUDIANT, Role.from("ROOT"))
    }

    @Test
    fun `le claim ADMIN est reconnu quelle que soit la casse`() {
        assertEquals(Role.ADMIN, Role.from("ADMIN"))
        assertEquals(Role.ADMIN, Role.from(" admin "))
    }

    @Test
    fun `le profil par defaut est ETUDIANT`() {
        assertEquals("ETUDIANT", UserProfile().role)
    }
}
