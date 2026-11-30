package com.campusconnect.app.data

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPlannerTest {

    private val now = LocalDateTime.of(2026, 10, 26, 9, 0)   // lundi 09:00

    private fun courses(vararg items: ScheduleItem) = ScheduleEngine.resolveCourses(items.toList()).valid
    private fun exams(vararg items: ExamItem) = ScheduleEngine.resolveExams(items.toList()).valid

    private fun course(id: String, day: String, start: String, end: String = "23:00") =
        ScheduleItem(id = id, course = "Maths $id", teacher = "T", room = "A1", day = day, start = start, end = end)

    @Test
    fun `rappel avant le cours, jamais dans le passe`() {
        val planned = ReminderPlanner.plan(
            courses(course("passe", "Lundi", "08:30"), course("proche", "Lundi", "09:10"), course("apres", "Lundi", "14:00")),
            emptyList(), now, leadMinutes = 15, horizonDays = 0
        )
        // « proche » commence à 09:10 : son rappel (08:55) est déjà passé ; seul 14:00 -> 13:45 reste aujourd'hui
        assertTrue(planned.any { it.title.contains("Maths apres") && it.triggerAt == LocalDateTime.of(2026, 10, 26, 13, 45) })
        assertTrue(planned.none { it.title.contains("passe") || it.title.contains("proche") })
    }

    @Test
    fun `les cours des jours suivants sont planifies dans l'horizon`() {
        val planned = ReminderPlanner.plan(courses(course("m", "Mardi", "08:00")), emptyList(), now, 30, horizonDays = 7)
        val mardi = planned.filter { it.title.contains("Maths m") }
        assertEquals(1, mardi.size)
        assertEquals(LocalDateTime.of(2026, 10, 27, 7, 30), mardi[0].triggerAt)
        // un cours du lundi revient le lundi suivant (jour 7) : 08:00 -> 07:30
        val lundi = ReminderPlanner.plan(courses(course("l", "Lundi", "08:00")), emptyList(), now, 30, horizonDays = 7)
        assertEquals(listOf(LocalDateTime.of(2026, 11, 2, 7, 30)), lundi.map { it.triggerAt })
    }

    @Test
    fun `examen avec horaire et examen toute la journee`() {
        val planned = ReminderPlanner.plan(
            emptyList(),
            exams(
                ExamItem(id = "a", title = "Exam A", date = "2026-10-28", start = "09:00", end = "11:00", room = "B2"),
                ExamItem(id = "b", title = "Journée B", type = "EVENEMENT", date = "2026-10-29")
            ),
            now, 60
        )
        assertEquals(LocalDateTime.of(2026, 10, 28, 8, 0), planned[0].triggerAt)
        assertTrue(planned[0].title.startsWith("Examen"))
        assertEquals(LocalDateTime.of(2026, 10, 29, 8, 0), planned[1].triggerAt)
        assertTrue(planned[1].title.startsWith("Événement"))
    }

    @Test
    fun `examens hors horizon ou passes ignores`() {
        val planned = ReminderPlanner.plan(
            emptyList(),
            exams(
                ExamItem(id = "loin", title = "Loin", date = "2026-12-15", start = "09:00", end = "11:00"),
                ExamItem(id = "hier", title = "Hier", date = "2026-10-25", start = "09:00", end = "11:00")
            ),
            now, 15
        )
        assertTrue(planned.isEmpty())
    }

    @Test
    fun `resultat trie, limite et sans doublon d'identifiant`() {
        val many = (1..10).map { course("c$it", "Mardi", "%02d:00".format(it + 7)) }
        val planned = ReminderPlanner.plan(courses(*many.toTypedArray()), emptyList(), now, 15, max = 5)
        assertEquals(5, planned.size)
        assertEquals(planned.sortedBy { it.triggerAt }, planned)
        assertEquals(planned.size, planned.map { it.id }.toSet().size)
    }

    @Test
    fun `aucun cours, aucun rappel`() {
        assertTrue(ReminderPlanner.plan(emptyList(), emptyList(), now, 15).isEmpty())
    }
}
