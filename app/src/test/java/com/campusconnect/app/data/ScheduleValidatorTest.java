package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class ScheduleValidatorTest {
    private static Set<String> set(String... s) {
        return new HashSet<>(Arrays.asList(s));
    }

    private static String rep(String s, int n) {
        return String.join("", Collections.nCopies(n, s));
    }

    /** Cours valide par défaut ; les paires clé/valeur passées en argument remplacent des champs (équivalent de copy). */
    private static CourseForm course(String... overrides) {
        Map<String, String> v = new HashMap<>();
        v.put("id", "");
        v.put("course", "Mathématiques");
        v.put("teacher", "Prof. Démo");
        v.put("room", "A1");
        v.put("day", "lun.");
        v.put("start", "8h30");
        v.put("end", "10:30");
        v.put("group", "G1");
        v.put("filiere", "3IIR");
        v.put("annee", "3");
        for (int i = 0; i < overrides.length; i += 2) v.put(overrides[i], overrides[i + 1]);
        return new CourseForm(v.get("id"), v.get("course"), v.get("teacher"), v.get("room"), v.get("day"), v.get("start"),
                v.get("end"), v.get("group"), v.get("filiere"), v.get("annee"), false);
    }

    private static ExamForm exam(String... overrides) {
        Map<String, String> v = new HashMap<>();
        v.put("id", "");
        v.put("title", "Examen de Maths");
        v.put("type", "EXAMEN");
        v.put("date", "2026-12-15");
        v.put("start", "09:00");
        v.put("end", "11:00");
        v.put("room", "");
        v.put("filiere", "");
        v.put("annee", "");
        v.put("group", "");
        v.put("description", "");
        for (int i = 0; i < overrides.length; i += 2) v.put(overrides[i], overrides[i + 1]);
        return new ExamForm(v.get("id"), v.get("title"), v.get("type"), v.get("date"), v.get("start"), v.get("end"),
                v.get("room"), v.get("filiere"), v.get("annee"), v.get("group"), v.get("description"), false);
    }

    @Test
    public void coursValideEstNormalise() {
        CourseForm goodCourse = course();
        assertTrue(ScheduleValidator.validateCourse(goodCourse).isEmpty());
        ScheduleItem item = ScheduleValidator.toCourse(goodCourse);
        assertEquals("Lundi", item.getDay());
        assertEquals("08:30", item.getStart());
        assertEquals("10:30", item.getEnd());
        assertEquals(3, item.getAnneeEtude());
    }

    @Test
    public void champsObligatoiresEtFormats() {
        Map<String, String> errors = ScheduleValidator.validateCourse(new CourseForm());
        assertEquals(set(SF.COURSE, SF.DAY, SF.START, SF.END), errors.keySet());
    }

    @Test
    public void finAvantDebutRefusee() {
        Map<String, String> errors = ScheduleValidator.validateCourse(course("start", "11:00", "end", "10:00"));
        assertEquals(set(SF.END), errors.keySet());
        assertTrue(ScheduleValidator.validateCourse(course("end", "08:30")).containsKey(SF.END));
    }

    @Test
    public void jourHeureEtAnneeInvalides() {
        Map<String, String> e = ScheduleValidator.validateCourse(course("day", "Funday", "start", "25:00", "annee", "9"));
        assertEquals(set(SF.DAY, SF.START, SF.ANNEE), e.keySet());
    }

    @Test
    public void longueursMaximales() {
        Map<String, String> e = ScheduleValidator.validateCourse(course(
                "course", rep("x", 81), "teacher", rep("t", 81), "room", rep("r", 31), "group", rep("g", 21), "filiere", rep("f", 41)));
        assertEquals(set(SF.COURSE, SF.TEACHER, SF.ROOM, SF.GROUP, SF.FILIERE), e.keySet());
    }

    @Test
    public void allerRetourFormulaireCours() {
        ScheduleItem item = ScheduleValidator.toCourse(course());
        item.setId("abc");
        CourseForm back = ScheduleValidator.courseToForm(item);
        assertEquals("abc", back.getId());
        assertEquals("Lundi", back.getDay());
        assertEquals("3", back.getAnnee());
        assertTrue(ScheduleValidator.validateCourse(back).isEmpty());
    }

    @Test
    public void examenValideAvecOuSansHoraires() {
        assertTrue(ScheduleValidator.validateExam(exam()).isEmpty());
        assertTrue(ScheduleValidator.validateExam(exam("start", "", "end", "")).isEmpty());
        ExamItem allDay = ScheduleValidator.toExam(exam("start", "", "end", ""));
        assertEquals("", allDay.getStart());
        assertEquals("2026-12-15", allDay.getDate());
    }

    @Test
    public void examenInvalide() {
        assertEquals(set(SF.TITLE, SF.DATE), ScheduleValidator.validateExam(new ExamForm()).keySet());
        assertEquals(set(SF.DATE), ScheduleValidator.validateExam(exam("date", "15/12/2026")).keySet());
        assertEquals(set(SF.DATE), ScheduleValidator.validateExam(exam("date", "2026-13-45")).keySet());
        assertTrue(ScheduleValidator.validateExam(exam("end", "")).containsKey(SF.END));
        assertTrue(ScheduleValidator.validateExam(exam("start", "12:00", "end", "10:00")).containsKey(SF.END));
        assertEquals(set(SF.TYPE), ScheduleValidator.validateExam(exam("type", "AUTRE")).keySet());
        assertEquals(set(SF.DESCRIPTION), ScheduleValidator.validateExam(exam("description", rep("d", 301))).keySet());
    }
}
