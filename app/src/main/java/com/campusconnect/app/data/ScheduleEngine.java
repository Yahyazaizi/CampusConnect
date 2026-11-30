package com.campusconnect.app.data;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Logique pure de l'emploi du temps (aucune dépendance Android ni Firebase : entièrement testable).
public final class ScheduleEngine {
    private ScheduleEngine() {}

    public static final List<String> EXAM_TYPES = Collections.unmodifiableList(Arrays.asList("EXAMEN", "EVENEMENT"));

    private static boolean textCompatible(String a, String b) {
        return Texts.isBlank(a) || Texts.isBlank(b) || Texts.trim(a).equalsIgnoreCase(Texts.trim(b));
    }

    private static boolean numberCompatible(int a, int b) {
        return a == 0 || b == 0 || a == b;
    }

    /** Deux publics se recoupent si, pour chaque critère, l'un des deux est « tous » ou les deux sont égaux. */
    public static boolean audienceOverlaps(String filiereA, int anneeA, String groupA,
                                           String filiereB, int anneeB, String groupB) {
        return textCompatible(filiereA, filiereB) && numberCompatible(anneeA, anneeB) && textCompatible(groupA, groupB);
    }

    static LocalDate parseDateOrNull(String raw) {
        try {
            return LocalDate.parse(Texts.trim(raw));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    // --- Lecture et validité ---

    /** Sépare les cours exploitables des entrées invalides (jour/heure illisibles, fin ≤ début, matière vide). */
    public static ResolvedCourses resolveCourses(List<ScheduleItem> items) {
        List<Course> valid = new ArrayList<>();
        List<ScheduleItem> invalid = new ArrayList<>();
        for (ScheduleItem item : items) {
            Weekday day = Weekday.parse(item.getDay());
            Integer s = Hhmm.parse(item.getStart());
            Integer e = Hhmm.parse(item.getEnd());
            if (Texts.isBlank(item.getCourse()) || day == null || s == null || e == null || e <= s) invalid.add(item);
            else valid.add(new Course(item, day, s, e));
        }
        Collections.sort(valid, new Comparator<Course>() {
            @Override public int compare(Course a, Course b) {
                int c = Integer.compare(a.getDay().ordinal(), b.getDay().ordinal());
                if (c == 0) c = Integer.compare(a.getStartMin(), b.getStartMin());
                if (c == 0) c = Integer.compare(a.getEndMin(), b.getEndMin());
                if (c == 0) c = a.getItem().getCourse().compareTo(b.getItem().getCourse());
                return c;
            }
        });
        return new ResolvedCourses(valid, invalid);
    }

    public static ResolvedExams resolveExams(List<ExamItem> items) {
        List<ExamEntry> valid = new ArrayList<>();
        List<ExamItem> invalid = new ArrayList<>();
        for (ExamItem item : items) {
            LocalDate date = parseDateOrNull(item.getDate());
            boolean hasTimes = Texts.isNotBlank(item.getStart()) || Texts.isNotBlank(item.getEnd());
            Integer s = Hhmm.parse(item.getStart());
            Integer e = Hhmm.parse(item.getEnd());
            boolean timesOk = !hasTimes || (s != null && e != null && e > s);
            if (Texts.isBlank(item.getTitle()) || date == null || !timesOk || !EXAM_TYPES.contains(item.getType())) invalid.add(item);
            else valid.add(new ExamEntry(item, date, hasTimes ? s : null, hasTimes ? e : null));
        }
        Collections.sort(valid, new Comparator<ExamEntry>() {
            @Override public int compare(ExamEntry a, ExamEntry b) {
                int c = a.getDate().compareTo(b.getDate());
                if (c == 0) c = Integer.compare(a.getStartMin() != null ? a.getStartMin() : -1, b.getStartMin() != null ? b.getStartMin() : -1);
                if (c == 0) c = a.getItem().getTitle().compareTo(b.getItem().getTitle());
                return c;
            }
        });
        return new ResolvedExams(valid, invalid);
    }

    // --- Filtrage ---

    public static List<Course> filterCourses(List<Course> courses, ScheduleFilter f) {
        if (f.isEmpty()) return courses;
        List<Course> out = new ArrayList<>();
        for (Course c : courses) {
            if (audienceOverlaps(c.getItem().getFiliere(), c.getItem().getAnneeEtude(), c.getItem().getGroup(), f.getFiliere(), f.getAnnee(), f.getGroupe())) out.add(c);
        }
        return out;
    }

    public static List<ExamEntry> filterExams(List<ExamEntry> exams, ScheduleFilter f) {
        if (f.isEmpty()) return exams;
        List<ExamEntry> out = new ArrayList<>();
        for (ExamEntry x : exams) {
            if (audienceOverlaps(x.getItem().getFiliere(), x.getItem().getAnneeEtude(), x.getItem().getGroup(), f.getFiliere(), f.getAnnee(), f.getGroupe())) out.add(x);
        }
        return out;
    }

    // --- Vues jour / semaine ---

    public static List<Course> coursesOn(List<Course> courses, LocalDate date) {
        Weekday wd = Weekday.of(date);
        List<Course> out = new ArrayList<>();
        for (Course c : courses) if (c.getDay() == wd) out.add(c);
        Collections.sort(out, new Comparator<Course>() {
            @Override public int compare(Course a, Course b) {
                int c = Integer.compare(a.getStartMin(), b.getStartMin());
                return c != 0 ? c : Integer.compare(a.getEndMin(), b.getEndMin());
            }
        });
        return out;
    }

    public static LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static List<LocalDate> weekDates(LocalDate date) {
        LocalDate start = weekStart(date);
        List<LocalDate> out = new ArrayList<>();
        for (int i = 0; i <= 6; i++) out.add(start.plusDays(i));
        return out;
    }

    public static List<ExamEntry> examsOn(List<ExamEntry> exams, LocalDate date) {
        List<ExamEntry> out = new ArrayList<>();
        for (ExamEntry x : exams) if (x.getDate().equals(date)) out.add(x);
        return out;
    }

    /** (à venir ou aujourd'hui, passés) — les passés sont triés du plus récent au plus ancien. */
    public static Tuple2<List<ExamEntry>, List<ExamEntry>> splitUpcoming(List<ExamEntry> exams, LocalDate today) {
        List<ExamEntry> upcoming = new ArrayList<>();
        List<ExamEntry> past = new ArrayList<>();
        for (ExamEntry x : exams) if (!x.getDate().isBefore(today)) upcoming.add(x); else past.add(x);
        Collections.sort(past, new Comparator<ExamEntry>() {
            @Override public int compare(ExamEntry a, ExamEntry b) { return b.getDate().compareTo(a.getDate()); }
        });
        return new Tuple2<>(upcoming, past);
    }

    // --- Conflits ---

    private static boolean overlap(int aStart, int aEnd, int bStart, int bEnd) {
        return aStart < bEnd && bStart < aEnd;
    }

    /** Dans l'emploi du temps affiché : cours qui se chevauchent le même jour (à signaler à l'étudiant). */
    public static Set<Course> overlappingCourses(List<Course> courses) {
        Set<Course> result = new LinkedHashSet<>();
        Map<Weekday, List<Course>> byDay = new LinkedHashMap<>();
        for (Course c : courses) {
            List<Course> l = byDay.get(c.getDay());
            if (l == null) { l = new ArrayList<>(); byDay.put(c.getDay(), l); }
            l.add(c);
        }
        for (List<Course> day : byDay.values()) {
            for (int i = 0; i < day.size(); i++) {
                for (int j = i + 1; j < day.size(); j++) {
                    if (overlap(day.get(i).getStartMin(), day.get(i).getEndMin(), day.get(j).getStartMin(), day.get(j).getEndMin())) {
                        result.add(day.get(i));
                        result.add(day.get(j));
                    }
                }
            }
        }
        return result;
    }

    /**
     * À la saisie par l'administrateur : cours existants qui entrent réellement en conflit avec candidate
     * (même jour, horaires qui se chevauchent ET même salle, OU même enseignant, OU public qui se recoupe).
     * Le cours modifié lui-même (même id) est ignoré, tout comme les entrées invalides.
     */
    public static List<ScheduleItem> conflictsFor(ScheduleItem candidate, List<ScheduleItem> existing) {
        Weekday day = Weekday.parse(candidate.getDay());
        Integer s = Hhmm.parse(candidate.getStart());
        Integer e = Hhmm.parse(candidate.getEnd());
        if (day == null || s == null || e == null) return new ArrayList<>();
        List<ScheduleItem> out = new ArrayList<>();
        for (ScheduleItem other : existing) {
            if (Texts.isNotBlank(candidate.getId()) && other.getId().equals(candidate.getId())) continue;
            Weekday od = Weekday.parse(other.getDay());
            Integer os = Hhmm.parse(other.getStart());
            Integer oe = Hhmm.parse(other.getEnd());
            if (od == null || os == null || oe == null) continue;
            if (od != day || !overlap(s, e, os, oe)) continue;
            boolean sameRoom = Texts.isNotBlank(candidate.getRoom()) && Texts.trim(candidate.getRoom()).equalsIgnoreCase(Texts.trim(other.getRoom()));
            boolean sameTeacher = Texts.isNotBlank(candidate.getTeacher()) && Texts.trim(candidate.getTeacher()).equalsIgnoreCase(Texts.trim(other.getTeacher()));
            boolean sameAudience = audienceOverlaps(candidate.getFiliere(), candidate.getAnneeEtude(), candidate.getGroup(),
                    other.getFiliere(), other.getAnneeEtude(), other.getGroup());
            if (sameRoom || sameTeacher || sameAudience) out.add(other);
        }
        return out;
    }
}
