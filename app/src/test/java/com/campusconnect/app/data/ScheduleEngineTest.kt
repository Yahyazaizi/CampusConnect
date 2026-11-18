package com.campusconnect.app.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleEngineTest {

    private val monday = LocalDate.of(2026, 10, 26)   // un lundi

    private fun item(
        id: String = "c", course: String = "Maths", day: String = "Lundi", start: String = "08:30", end: String = "10:30",
        room: String = "A1", teacher: String = "T1", filiere: String = "", annee: Int = 0, group: String = ""
    ) = ScheduleItem(id = id, course = course, teacher = teacher, room = room, day = day, start = start, end = end,
        group = group, filiere = filiere, anneeEtude = annee)

    private fun exam(
        id: String = "x", title: String = "Exam", date: String = "2026-12-15", start: String = "", end: String = "",
        type: String = "EXAMEN", filiere: String = "", annee: Int = 0
    ) = ExamItem(id = id, title = title, type = type, date = date, start = start, end = end, filiere = filiere, anneeEtude = annee)

    // --- jours et heures ---

    @Test
    fun `jours reconnus en francais, abreges, anglais et numeriques`() {
        assertEquals(Weekday.MON, Weekday.parse("Lundi"))
        assertEquals(Weekday.MON, Weekday.parse("  lun. "))
        assertEquals(Weekday.WED, Weekday.parse("Wednesday"))
        assertEquals(Weekday.SUN, Weekday.parse("7"))
        assertNull(Weekday.parse("Funday"))
        assertNull(Weekday.parse(""))
        assertNull(Weekday.parse(null))
    }

    @Test
    fun `heures lues dans plusieurs formats`() {
        assertEquals(510, Hhmm.parse("08:30"))
        assertEquals(510, Hhmm.parse("8:30"))
        assertEquals(510, Hhmm.parse("8h30"))
        assertEquals(480, Hhmm.parse("8h"))
        assertEquals(0, Hhmm.parse("00:00"))
        assertEquals(1439, Hhmm.parse("23:59"))
        assertNull(Hhmm.parse("24:00"))
        assertNull(Hhmm.parse("10:75"))
        assertNull(Hhmm.parse("abc"))
        assertNull(Hhmm.parse(""))
        assertEquals("08:05", Hhmm.format(485))
    }

    // --- données invalides ---

    @Test
    fun `les entrees invalides sont separees et jamais affichees`() {
        val r = ScheduleEngine.resolveCourses(
            listOf(
                item(id = "ok"),
                item(id = "jour", day = "Funday"),
                item(id = "heure", start = "99:99"),
                item(id = "ordre", start = "10:30", end = "08:30"),
                item(id = "egal", start = "09:00", end = "09:00"),
                item(id = "vide", course = " ")
            )
        )
        assertEquals(listOf("ok"), r.valid.map { it.item.id })
        assertEquals(setOf("jour", "heure", "ordre", "egal", "vide"), r.invalid.map { it.id }.toSet())
    }

    @Test
    fun `un ancien document sans nouveaux champs reste valide`() {
        val legacy = ScheduleItem(course = "Réseaux", room = "B2", day = "Mardi", start = "09:00", end = "11:00", group = "G1")
        val r = ScheduleEngine.resolveCourses(listOf(legacy))
        assertEquals(1, r.valid.size)
        assertEquals("", r.valid[0].item.teacher)
        assertEquals(0, r.valid[0].item.anneeEtude)
    }

    @Test
    fun `les cours sont tries par jour puis heure`() {
        val r = ScheduleEngine.resolveCourses(
            listOf(
                item(id = "c", day = "Mardi", start = "08:00", end = "09:00"),
                item(id = "b", day = "Lundi", start = "14:00", end = "15:00"),
                item(id = "a", day = "Lundi", start = "08:00", end = "09:00")
            )
        )
        assertEquals(listOf("a", "b", "c"), r.valid.map { it.item.id })
    }

    @Test
    fun `examens invalides detectes`() {
        val r = ScheduleEngine.resolveExams(
            listOf(
                exam(id = "ok", start = "09:00", end = "11:00"),
                exam(id = "journee"),
                exam(id = "date", date = "15/12/2026"),
                exam(id = "titre", title = ""),
                exam(id = "type", type = "AUTRE"),
                exam(id = "demiheure", start = "09:00", end = ""),
                exam(id = "ordre", start = "11:00", end = "09:00")
            )
        )
        assertEquals(setOf("ok", "journee"), r.valid.map { it.item.id }.toSet())
        assertEquals(setOf("date", "titre", "type", "demiheure", "ordre"), r.invalid.map { it.id }.toSet())
        assertNull(r.valid.first { it.item.id == "journee" }.startMin)
        assertEquals("Toute la journée", r.valid.first { it.item.id == "journee" }.timeRange())
    }

    // --- vues jour et semaine ---

    @Test
    fun `vue quotidienne - seulement les cours du jour, tries`() {
        val courses = ScheduleEngine.resolveCourses(
            listOf(item(id = "l2", start = "14:00", end = "16:00"), item(id = "l1"), item(id = "m1", day = "Mardi"))
        ).valid
        assertEquals(listOf("l1", "l2"), ScheduleEngine.coursesOn(courses, monday).map { it.item.id })
        assertEquals(listOf("m1"), ScheduleEngine.coursesOn(courses, monday.plusDays(1)).map { it.item.id })
        assertTrue(ScheduleEngine.coursesOn(courses, monday.plusDays(2)).isEmpty())
    }

    @Test
    fun `vue hebdomadaire - du lundi au dimanche, quel que soit le jour choisi`() {
        val week = ScheduleEngine.weekDates(monday.plusDays(4))   // un vendredi
        assertEquals(7, week.size)
        assertEquals(monday, week.first())
        assertEquals(monday.plusDays(6), week.last())
        assertEquals(monday, ScheduleEngine.weekStart(monday.plusDays(6)))   // dimanche -> lundi précédent
    }

    @Test
    fun `examens a venir et passes`() {
        val exams = ScheduleEngine.resolveExams(
            listOf(exam(id = "p1", date = "2026-10-01"), exam(id = "p2", date = "2026-10-20"),
                exam(id = "auj", date = "2026-10-26"), exam(id = "f", date = "2026-12-01"))
        ).valid
        val (upcoming, past) = ScheduleEngine.splitUpcoming(exams, monday)
        assertEquals(listOf("auj", "f"), upcoming.map { it.item.id })
        assertEquals(listOf("p2", "p1"), past.map { it.item.id })
        assertEquals(listOf("auj"), ScheduleEngine.examsOn(exams, monday).map { it.item.id })
    }

    // --- filtres ---

    @Test
    fun `filtre vide - tout est affiche`() {
        val courses = ScheduleEngine.resolveCourses(listOf(item(id = "a", filiere = "3IIR"), item(id = "b", filiere = "2GC"))).valid
        assertEquals(2, ScheduleEngine.filterCourses(courses, ScheduleFilter()).size)
    }

    @Test
    fun `filtre par filiere, annee et groupe, insensible a la casse`() {
        val courses = ScheduleEngine.resolveCourses(
            listOf(
                item(id = "iir3g1", filiere = "3IIR", annee = 3, group = "G1"),
                item(id = "iir3g2", filiere = "3IIR", annee = 3, group = "G2"),
                item(id = "iir4", filiere = "3IIR", annee = 4),
                item(id = "gc", filiere = "2GC", annee = 3, group = "G1")
            )
        ).valid
        val f = ScheduleFilter(filiere = "3iir", annee = 3, groupe = "g1")
        assertEquals(listOf("iir3g1"), ScheduleEngine.filterCourses(courses, f).map { it.item.id })
    }

    @Test
    fun `un cours sans public precise concerne tous les filtres`() {
        val courses = ScheduleEngine.resolveCourses(listOf(item(id = "tous"), item(id = "iir", filiere = "3IIR"))).valid
        val ids = ScheduleEngine.filterCourses(courses, ScheduleFilter(filiere = "2GC")).map { it.item.id }
        assertEquals(listOf("tous"), ids)
    }

    @Test
    fun `un cours de groupe vide est visible par un filtre de groupe`() {
        val courses = ScheduleEngine.resolveCourses(listOf(item(id = "cm", filiere = "3IIR", annee = 3))).valid
        assertEquals(1, ScheduleEngine.filterCourses(courses, ScheduleFilter("3IIR", 3, "G2")).size)
    }

    @Test
    fun `filtre applique aux examens`() {
        val exams = ScheduleEngine.resolveExams(listOf(exam(id = "a", filiere = "3IIR"), exam(id = "b", filiere = "2GC"))).valid
        assertEquals(listOf("a"), ScheduleEngine.filterExams(exams, ScheduleFilter(filiere = "3IIR")).map { it.item.id })
    }

    // --- conflits ---

    @Test
    fun `chevauchement dans l'emploi du temps affiche`() {
        val courses = ScheduleEngine.resolveCourses(
            listOf(
                item(id = "a", start = "08:00", end = "10:00"),
                item(id = "b", start = "09:30", end = "11:00"),
                item(id = "c", start = "10:00", end = "12:00"),   // touche a (10:00) sans chevaucher
                item(id = "d", day = "Mardi", start = "08:00", end = "10:00")
            )
        ).valid
        val ids = ScheduleEngine.overlappingCourses(courses).map { it.item.id }.toSet()
        assertEquals(setOf("a", "b", "c"), ids)   // c chevauche b (10:00 < 11:00)
        assertFalse("d" in ids)
    }

    @Test
    fun `des cours qui se suivent sans chevauchement ne sont pas en conflit`() {
        val courses = ScheduleEngine.resolveCourses(
            listOf(item(id = "a", start = "08:00", end = "10:00"), item(id = "b", start = "10:00", end = "12:00"))
        ).valid
        assertTrue(ScheduleEngine.overlappingCourses(courses).isEmpty())
    }

    @Test
    fun `conflit de saisie - meme salle au meme moment`() {
        val existing = listOf(item(id = "a", room = "A1", teacher = "T1", filiere = "3IIR", annee = 3))
        val candidate = item(id = "", start = "09:00", end = "11:00", room = "a1", teacher = "T2", filiere = "2GC", annee = 2)
        assertEquals(listOf("a"), ScheduleEngine.conflictsFor(candidate, existing).map { it.id })
    }

    @Test
    fun `conflit de saisie - meme enseignant`() {
        val existing = listOf(item(id = "a", room = "A1", teacher = "Prof X", filiere = "3IIR", annee = 3))
        val candidate = item(id = "", start = "09:00", end = "11:00", room = "B2", teacher = "prof x", filiere = "2GC", annee = 2)
        assertEquals(1, ScheduleEngine.conflictsFor(candidate, existing).size)
    }

    @Test
    fun `conflit de saisie - meme public`() {
        val existing = listOf(item(id = "a", room = "A1", teacher = "T1", filiere = "3IIR", annee = 3, group = "G1"))
        val sameAudience = item(id = "", start = "09:00", end = "11:00", room = "B2", teacher = "T2", filiere = "3IIR", annee = 3, group = "G1")
        val otherGroup = sameAudience.copy(group = "G2")
        assertEquals(1, ScheduleEngine.conflictsFor(sameAudience, existing).size)
        assertTrue(ScheduleEngine.conflictsFor(otherGroup, existing).isEmpty())
    }

    @Test
    fun `pas de conflit si autre jour, horaires disjoints, ou modification du meme cours`() {
        val existing = listOf(item(id = "a", room = "A1", teacher = "T1", filiere = "3IIR", annee = 3))
        assertTrue(ScheduleEngine.conflictsFor(item(id = "", day = "Mardi"), existing).isEmpty())
        assertTrue(ScheduleEngine.conflictsFor(item(id = "", start = "10:30", end = "12:00"), existing).isEmpty())
        assertTrue(ScheduleEngine.conflictsFor(item(id = "a", room = "A1", teacher = "T1", filiere = "3IIR", annee = 3), existing).isEmpty())
    }

    @Test
    fun `candidat invalide ou entrees existantes invalides ne provoquent pas d'erreur`() {
        val existing = listOf(item(id = "bad", day = "Funday"), item(id = "bad2", start = "xx"))
        assertTrue(ScheduleEngine.conflictsFor(item(id = ""), existing).isEmpty())
        assertTrue(ScheduleEngine.conflictsFor(item(id = "", day = "???"), listOf(item(id = "a"))).isEmpty())
    }
}
