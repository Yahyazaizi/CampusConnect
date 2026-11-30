package com.campusconnect.app.data;

import androidx.annotation.Nullable;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

// --- Saisie administrateur : formulaires et validation ---
public final class ScheduleValidator {
    private ScheduleValidator() {}

    @Nullable
    private static String checkAnnee(String raw) {
        return ProfileValidator.parseAnnee(raw) == null ? "Entre 1 et 7 (ou laisse vide)." : null;
    }

    public static Map<String, String> validateCourse(CourseForm f) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (Texts.isBlank(f.getCourse())) errors.put(SF.COURSE, "La matière est obligatoire.");
        else if (Texts.trim(f.getCourse()).length() > 80) errors.put(SF.COURSE, "80 caractères maximum.");
        if (Texts.trim(f.getTeacher()).length() > 80) errors.put(SF.TEACHER, "80 caractères maximum.");
        if (Texts.trim(f.getRoom()).length() > 30) errors.put(SF.ROOM, "30 caractères maximum.");
        if (Weekday.parse(f.getDay()) == null) errors.put(SF.DAY, "Jour invalide (ex. Lundi).");
        Integer s = Hhmm.parse(f.getStart());
        Integer e = Hhmm.parse(f.getEnd());
        if (s == null) errors.put(SF.START, "Heure invalide (ex. 08:30).");
        if (e == null) errors.put(SF.END, "Heure invalide (ex. 10:30).");
        if (s != null && e != null && e <= s) errors.put(SF.END, "La fin doit être après le début.");
        if (Texts.trim(f.getGroup()).length() > 20) errors.put(SF.GROUP, "20 caractères maximum.");
        if (Texts.trim(f.getFiliere()).length() > 40) errors.put(SF.FILIERE, "40 caractères maximum.");
        String a = checkAnnee(f.getAnnee());
        if (a != null) errors.put(SF.ANNEE, a);
        return errors;
    }

    private static int anneeOrZero(String raw) {
        Integer a = ProfileValidator.parseAnnee(raw);
        return a != null ? a : 0;
    }

    /** À appeler seulement si validateCourse est vide : normalise le jour et les heures. */
    public static ScheduleItem toCourse(CourseForm f) {
        return new ScheduleItem(
                f.getId(),
                Texts.trim(f.getCourse()),
                Texts.trim(f.getTeacher()),
                Texts.trim(f.getRoom()),
                Weekday.parse(f.getDay()).getLabel(),
                Hhmm.format(Hhmm.parse(f.getStart())),
                Hhmm.format(Hhmm.parse(f.getEnd())),
                Texts.trim(f.getGroup()),
                Texts.trim(f.getFiliere()),
                anneeOrZero(f.getAnnee()),
                f.getDemo());
    }

    public static Map<String, String> validateExam(ExamForm f) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (Texts.isBlank(f.getTitle())) errors.put(SF.TITLE, "Le titre est obligatoire.");
        else if (Texts.trim(f.getTitle()).length() > 100) errors.put(SF.TITLE, "100 caractères maximum.");
        if (!ScheduleEngine.EXAM_TYPES.contains(f.getType())) errors.put(SF.TYPE, "Type invalide.");
        if (ScheduleEngine.parseDateOrNull(f.getDate()) == null) errors.put(SF.DATE, "Date invalide (format 2026-12-15).");
        boolean hasTimes = Texts.isNotBlank(f.getStart()) || Texts.isNotBlank(f.getEnd());
        if (hasTimes) {
            Integer s = Hhmm.parse(f.getStart());
            Integer e = Hhmm.parse(f.getEnd());
            if (s == null) errors.put(SF.START, "Heure invalide (ou laisse début et fin vides).");
            if (e == null) errors.put(SF.END, "Heure invalide (ou laisse début et fin vides).");
            if (s != null && e != null && e <= s) errors.put(SF.END, "La fin doit être après le début.");
        }
        if (Texts.trim(f.getRoom()).length() > 30) errors.put(SF.ROOM, "30 caractères maximum.");
        if (Texts.trim(f.getGroup()).length() > 20) errors.put(SF.GROUP, "20 caractères maximum.");
        if (Texts.trim(f.getFiliere()).length() > 40) errors.put(SF.FILIERE, "40 caractères maximum.");
        if (Texts.trim(f.getDescription()).length() > 300) errors.put(SF.DESCRIPTION, "300 caractères maximum.");
        String a = checkAnnee(f.getAnnee());
        if (a != null) errors.put(SF.ANNEE, a);
        return errors;
    }

    public static ExamItem toExam(ExamForm f) {
        boolean hasTimes = Texts.isNotBlank(f.getStart()) || Texts.isNotBlank(f.getEnd());
        return new ExamItem(
                f.getId(),
                Texts.trim(f.getTitle()),
                f.getType(),
                LocalDate.parse(Texts.trim(f.getDate())).toString(),
                hasTimes ? Hhmm.format(Hhmm.parse(f.getStart())) : "",
                hasTimes ? Hhmm.format(Hhmm.parse(f.getEnd())) : "",
                Texts.trim(f.getRoom()),
                Texts.trim(f.getFiliere()),
                anneeOrZero(f.getAnnee()),
                Texts.trim(f.getGroup()),
                Texts.trim(f.getDescription()),
                f.getDemo());
    }

    private static String anneeText(int annee) {
        return annee > 0 ? Integer.toString(annee) : "";
    }

    public static CourseForm courseToForm(ScheduleItem i) {
        return new CourseForm(i.getId(), i.getCourse(), i.getTeacher(), i.getRoom(), i.getDay(), i.getStart(), i.getEnd(),
                i.getGroup(), i.getFiliere(), anneeText(i.getAnneeEtude()), i.getDemo());
    }

    public static ExamForm examToForm(ExamItem i) {
        return new ExamForm(i.getId(), i.getTitle(), i.getType(), i.getDate(), i.getStart(), i.getEnd(), i.getRoom(),
                i.getFiliere(), anneeText(i.getAnneeEtude()), i.getGroup(), i.getDescription(), i.getDemo());
    }
}
