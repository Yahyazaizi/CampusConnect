package com.campusconnect.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleValidatorTest {

    private val goodCourse = CourseForm(
        course = "Mathématiques", teacher = "Prof. Démo", room = "A1", day = "lun.", start = "8h30", end = "10:30",
        filiere = "3IIR", annee = "3", group = "G1"
    )

    @Test
    fun `cours valide est normalise`() {
        assertTrue(ScheduleValidator.validateCourse(goodCourse).isEmpty())
        val item = ScheduleValidator.toCourse(goodCourse)
        assertEquals("Lundi", item.day)
        assertEquals("08:30", item.start)
        assertEquals("10:30", item.end)
        assertEquals(3, item.anneeEtude)
    }

    @Test
    fun `champs obligatoires et formats`() {
        val errors = ScheduleValidator.validateCourse(CourseForm())
        assertEquals(setOf(SF.COURSE, SF.DAY, SF.START, SF.END), errors.keys)
    }

    @Test
    fun `fin avant debut refusee`() {
        val errors = ScheduleValidator.validateCourse(goodCourse.copy(start = "11:00", end = "10:00"))
        assertEquals(setOf(SF.END), errors.keys)
        assertTrue(ScheduleValidator.validateCourse(goodCourse.copy(end = "08:30")).containsKey(SF.END))
    }

    @Test
    fun `jour, heure et annee invalides`() {
        val e = ScheduleValidator.validateCourse(goodCourse.copy(day = "Funday", start = "25:00", annee = "9"))
        assertEquals(setOf(SF.DAY, SF.START, SF.ANNEE), e.keys)
    }

    @Test
    fun `longueurs maximales`() {
        val e = ScheduleValidator.validateCourse(
            goodCourse.copy(course = "x".repeat(81), teacher = "t".repeat(81), room = "r".repeat(31), group = "g".repeat(21), filiere = "f".repeat(41))
        )
        assertEquals(setOf(SF.COURSE, SF.TEACHER, SF.ROOM, SF.GROUP, SF.FILIERE), e.keys)
    }

    @Test
    fun `aller-retour formulaire - cours`() {
        val item = ScheduleValidator.toCourse(goodCourse)
        val back = ScheduleValidator.courseToForm(item.copy(id = "abc"))
        assertEquals("abc", back.id)
        assertEquals("Lundi", back.day)
        assertEquals("3", back.annee)
        assertTrue(ScheduleValidator.validateCourse(back).isEmpty())
    }

    private val goodExam = ExamForm(title = "Examen de Maths", date = "2026-12-15", start = "09:00", end = "11:00")

    @Test
    fun `examen valide, avec ou sans horaires`() {
        assertTrue(ScheduleValidator.validateExam(goodExam).isEmpty())
        assertTrue(ScheduleValidator.validateExam(goodExam.copy(start = "", end = "")).isEmpty())
        val allDay = ScheduleValidator.toExam(goodExam.copy(start = "", end = ""))
        assertEquals("", allDay.start)
        assertEquals("2026-12-15", allDay.date)
    }

    @Test
    fun `examen invalide`() {
        assertEquals(setOf(SF.TITLE, SF.DATE), ScheduleValidator.validateExam(ExamForm()).keys)
        assertEquals(setOf(SF.DATE), ScheduleValidator.validateExam(goodExam.copy(date = "15/12/2026")).keys)
        assertEquals(setOf(SF.DATE), ScheduleValidator.validateExam(goodExam.copy(date = "2026-13-45")).keys)
        assertTrue(ScheduleValidator.validateExam(goodExam.copy(end = "")).containsKey(SF.END))
        assertTrue(ScheduleValidator.validateExam(goodExam.copy(start = "12:00", end = "10:00")).containsKey(SF.END))
        assertEquals(setOf(SF.TYPE), ScheduleValidator.validateExam(goodExam.copy(type = "AUTRE")).keys)
        assertEquals(setOf(SF.DESCRIPTION), ScheduleValidator.validateExam(goodExam.copy(description = "d".repeat(301))).keys)
    }
}
