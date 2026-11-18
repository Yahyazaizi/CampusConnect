package com.campusconnect.app.data

import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnnouncementEngineTest {

    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun ann(
        id: String, title: String = "Titre $id", body: String = "Contenu $id",
        category: String = "GENERAL", priority: String = "NORMALE",
        ageDays: Long = 0, expiresInDays: Long? = null, author: String = "Admin"
    ) = Announcement(
        id = id, title = title, body = body, category = category, priority = priority,
        createdAt = Timestamp(Date(now - ageDays * day)),
        expiresAt = expiresInDays?.let { Timestamp(Date(now + it * day)) },
        authorId = "u1", authorName = author
    )

    private fun ids(list: List<Announcement>) = list.map { it.id }

    @Test
    fun `les plus recentes sont en premier`() {
        val list = listOf(ann("vieille", ageDays = 10), ann("recente", ageDays = 0), ann("moyenne", ageDays = 3))
        assertEquals(listOf("recente", "moyenne", "vieille"), ids(AnnouncementEngine.sortNewestFirst(list)))
    }

    @Test
    fun `fusion de pages sans doublon, la version recente de la page l'emporte`() {
        val old = listOf(ann("a", title = "ancien titre", ageDays = 1), ann("b", ageDays = 2))
        val incoming = listOf(ann("a", title = "nouveau titre", ageDays = 1), ann("c", ageDays = 3))
        val merged = AnnouncementEngine.merge(old, incoming)
        assertEquals(listOf("a", "b", "c"), ids(merged))
        assertEquals("nouveau titre", merged.first { it.id == "a" }.title)
    }

    @Test
    fun `une ancienne annonce sans nouveaux champs recoit les valeurs par defaut`() {
        val legacy = Announcement(id = "old", title = "Ancienne", body = "Texte", createdAt = Timestamp(Date(now)))
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from(legacy.category))
        assertEquals(AnnouncementPriority.NORMALE, AnnouncementPriority.from(legacy.priority))
        assertFalse(AnnouncementEngine.isExpired(legacy, now))
    }

    @Test
    fun `categorie et priorite inconnues retombent sur les valeurs par defaut`() {
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from("N_IMPORTE_QUOI"))
        assertEquals(AnnouncementCategory.GENERAL, AnnouncementCategory.from(null))
        assertEquals(AnnouncementCategory.EXAMENS, AnnouncementCategory.from(" examens "))
        assertEquals(AnnouncementPriority.NORMALE, AnnouncementPriority.from("???"))
        assertEquals(AnnouncementPriority.URGENTE, AnnouncementPriority.from("urgente"))
    }

    // --- expiration ---

    @Test
    fun `annonce expiree masquee sauf pour les admins`() {
        val list = listOf(ann("ok", expiresInDays = 2), ann("perimee", expiresInDays = -1), ann("sans"))
        val student = AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(), now)
        assertEquals(setOf("ok", "sans"), ids(student).toSet())
        val admin = AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(), now, includeExpired = true)
        assertEquals(3, admin.size)
    }

    @Test
    fun `une annonce expire exactement a l'instant d'expiration`() {
        val a = ann("x").copy(expiresAt = Timestamp(Date(now)))
        assertTrue(AnnouncementEngine.isExpired(a, now))
        assertFalse(AnnouncementEngine.isExpired(a, now - 1))
    }

    // --- recherche ---

    @Test
    fun `recherche insensible a la casse et aux accents`() {
        val list = listOf(
            ann("a", title = "Calendrier des examens", body = "Session de rattrapage"),
            ann("b", title = "Inscription", body = "Dossier à déposer")
        )
        fun search(t: String) = ids(AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(text = t), now))
        assertEquals(listOf("a"), search("EXAMENS"))
        assertEquals(listOf("a"), search("éxamens"))
        assertEquals(listOf("b"), search("depose"))
        assertEquals(listOf("b"), search("à déposer"))
    }

    @Test
    fun `tous les mots doivent etre presents, dans le titre le contenu l'auteur ou la categorie`() {
        val list = listOf(
            ann("a", title = "Bourses", body = "Dépôt avant vendredi", author = "Mme Alami", category = "SCOLARITE"),
            ann("b", title = "Bourses", body = "Autre chose")
        )
        fun search(t: String) = ids(AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(text = t), now))
        assertEquals(listOf("a"), search("bourses vendredi"))
        assertEquals(listOf("a"), search("alami"))
        assertEquals(listOf("a"), search("scolarite"))
        assertTrue(search("bourses introuvable").isEmpty())
        assertEquals(2, search("   ").size)
    }

    // --- filtres ---

    @Test
    fun `filtre par categorie`() {
        val list = listOf(ann("a", category = "EXAMENS"), ann("b", category = "STAGES"), ann("ancienne", category = ""))
        fun cat(c: AnnouncementCategory) = ids(AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(category = c), now))
        assertEquals(listOf("a"), cat(AnnouncementCategory.EXAMENS))
        assertEquals(listOf("b"), cat(AnnouncementCategory.STAGES))
        assertEquals(listOf("ancienne"), cat(AnnouncementCategory.GENERAL))   // sans catégorie = Général
    }

    @Test
    fun `filtres non lues et favoris`() {
        val list = listOf(ann("a"), ann("b"), ann("c"))
        val states = mapOf(
            "a" to AnnouncementState(read = true, favorite = true),
            "b" to AnnouncementState(read = true),
            "c" to AnnouncementState(favorite = true)
        )
        fun mode(m: AnnouncementMode) = AnnouncementEngine.visible(list, states, AnnouncementQuery(mode = m), now).map { it.id }.toSet()
        assertEquals(setOf("c"), mode(AnnouncementMode.UNREAD))
        assertEquals(setOf("a", "c"), mode(AnnouncementMode.FAVORITES))
        assertEquals(3, mode(AnnouncementMode.ALL).size)
    }

    @Test
    fun `une annonce sans etat est non lue et non favorite`() {
        val list = listOf(ann("nouvelle"))
        assertEquals(1, AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(mode = AnnouncementMode.UNREAD), now).size)
        assertTrue(AnnouncementEngine.visible(list, emptyMap(), AnnouncementQuery(mode = AnnouncementMode.FAVORITES), now).isEmpty())
    }

    @Test
    fun `compteur de non lues ignore les expirees et les lues`() {
        val list = listOf(ann("a"), ann("b"), ann("expiree", expiresInDays = -2), ann("lue"))
        val states = mapOf("lue" to AnnouncementState(read = true))
        assertEquals(2, AnnouncementEngine.unreadCount(list, states, now))
    }

    @Test
    fun `filtres combines`() {
        val list = listOf(
            ann("a", title = "Examens finaux", category = "EXAMENS"),
            ann("b", title = "Examens rattrapage", category = "EXAMENS"),
            ann("c", title = "Examens stage", category = "STAGES")
        )
        val q = AnnouncementQuery(text = "examens", category = AnnouncementCategory.EXAMENS, mode = AnnouncementMode.UNREAD)
        val states = mapOf("a" to AnnouncementState(read = true))
        assertEquals(listOf("b"), ids(AnnouncementEngine.visible(list, states, q, now)))
    }

    // --- urgentes ---

    @Test
    fun `urgentes valides seulement, plus recentes d'abord`() {
        val list = listOf(
            ann("u_ancienne", priority = "URGENTE", ageDays = 5),
            ann("u_recente", priority = "URGENTE", ageDays = 1),
            ann("u_expiree", priority = "URGENTE", expiresInDays = -1),
            ann("importante", priority = "IMPORTANTE"),
            ann("normale")
        )
        assertEquals(listOf("u_recente", "u_ancienne"), ids(AnnouncementEngine.urgent(list, now)))
    }

    @Test
    fun `urgentes sans doublon quand une annonce est dans les deux listes`() {
        val u = ann("u", priority = "URGENTE")
        assertEquals(listOf("u"), ids(AnnouncementEngine.urgent(listOf(u, u), now)))
    }

    @Test
    fun `extrait du contenu`() {
        assertEquals("Court texte", AnnouncementEngine.snippet("  Court\n\n texte  "))
        val long = AnnouncementEngine.snippet("mot ".repeat(100), 20)
        assertTrue(long.endsWith("…"))
        assertTrue(long.length <= 21)
    }
}
