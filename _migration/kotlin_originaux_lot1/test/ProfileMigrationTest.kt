package com.campusconnect.app.data

import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileMigrationTest {

    private val legacy: Map<String, Any?> = mapOf(
        "uid" to "u1", "name" to "Sara Alaoui El Idrissi", "email" to "sara@mail.com",
        "filiere" to "3IIR", "fcmToken" to "tok"
    )

    @Test
    fun `ancien profil recoit les nouveaux champs sans perdre les anciens`() {
        val patch = ProfileMigration.patchFor(legacy, "u1", "sara@mail.com", "", 1_700_000_000_000)
        assertEquals("Sara", patch["prenom"])
        assertEquals("Alaoui El Idrissi", patch["nom"])
        assertEquals("ETUDIANT", patch["role"])
        assertEquals(0, patch["anneeEtude"])
        assertEquals("", patch["groupe"])
        assertEquals("", patch["photoUrl"])
        assertEquals(Date(1_700_000_000_000), patch["createdAt"])
        // les champs existants ne sont jamais réécrits
        assertFalse(patch.containsKey("name"))
        assertFalse(patch.containsKey("filiere"))
        assertFalse(patch.containsKey("email"))
        assertFalse(patch.containsKey("uid"))
        assertFalse(patch.containsKey("fcmToken"))
    }

    @Test
    fun `profil deja complet donne un patch vide`() {
        val full = legacy + mapOf(
            "prenom" to "Sara", "nom" to "Alaoui", "anneeEtude" to 3L, "groupe" to "G1",
            "photoUrl" to "", "role" to "ETUDIANT", "createdAt" to Date(1)
        )
        assertTrue(ProfileMigration.patchFor(full, "u1", "sara@mail.com", "", 5).isEmpty())
    }

    @Test
    fun `la migration n'attribue jamais le role ADMIN et ne touche pas a un role existant`() {
        assertEquals("ETUDIANT", ProfileMigration.patchFor(emptyMap(), "u1", "a@b.com", "", null)["role"])
        val withAdmin = legacy + ("role" to "ADMIN")
        assertFalse(ProfileMigration.patchFor(withAdmin, "u1", "sara@mail.com", "", 5).containsKey("role"))
    }

    @Test
    fun `profil absent est reconstruit depuis le compte d'authentification`() {
        val patch = ProfileMigration.patchFor(emptyMap(), "u9", "yassine@mail.com", "Yassine Benali", 42)
        assertEquals("u9", patch["uid"])
        assertEquals("yassine@mail.com", patch["email"])
        assertEquals("Yassine Benali", patch["name"])
        assertEquals("Yassine", patch["prenom"])
        assertEquals("Benali", patch["nom"])
    }

    @Test
    fun `sans nom connu on utilise la partie locale de l'email`() {
        val patch = ProfileMigration.patchFor(emptyMap(), "u9", "yassine@mail.com", "", 42)
        assertEquals("yassine", patch["prenom"])
        assertEquals("", patch["nom"])
    }

    @Test
    fun `splitName`() {
        assertEquals("" to "", ProfileMigration.splitName("   "))
        assertEquals("Sara" to "", ProfileMigration.splitName("Sara"))
        assertEquals("Sara" to "El Idrissi", ProfileMigration.splitName(" Sara   El  Idrissi "))
    }
}
