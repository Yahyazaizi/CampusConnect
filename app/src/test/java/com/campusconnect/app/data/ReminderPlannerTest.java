package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.Test;

public class ReminderPlannerTest {
    private final LocalDateTime now = LocalDateTime.of(2026, 10, 26, 9, 0);   // lundi 09:00

    private static List<Course> courses(ScheduleItem... items) {
        return ScheduleEngine.resolveCourses(Arrays.asList(items)).getValid();
    }

    private static List<ExamEntry> exams(ExamItem... items) {
        return ScheduleEngine.resolveExams(Arrays.asList(items)).getValid();
    }

    private static ScheduleItem course(String id, String day, String start) {
        return course(id, day, start, "23:00");
    }

    private static ScheduleItem course(String id, String day, String start, String end) {
        return new ScheduleItem(id, "Maths " + id, "T", "A1", day, start, end, "", "", 0, false);
    }

    private static ExamItem exam(String id, String title, String type, String date, String start, String end, String room) {
        return new ExamItem(id, title, type, date, start, end, room, "", 0, "", "", false);
    }

    @Test
    public void rappelAvantLeCoursJamaisDansLePasse() {
        List<Reminder> planned = ReminderPlanner.plan(
                courses(course("passe", "Lundi", "08:30"), course("proche", "Lundi", "09:10"), course("apres", "Lundi", "14:00")),
                Collections.<ExamEntry>emptyList(), now, 15, 0, 40);
        // « proche » commence à 09:10 : son rappel (08:55) est déjà passé ; seul 14:00 -> 13:45 reste aujourd'hui
        boolean found = false;
        boolean none = true;
        for (Reminder r : planned) {
            if (r.getTitle().contains("Maths apres") && r.getTriggerAt().equals(LocalDateTime.of(2026, 10, 26, 13, 45))) found = true;
            if (r.getTitle().contains("passe") || r.getTitle().contains("proche")) none = false;
        }
        assertTrue(found);
        assertTrue(none);
    }

    @Test
    public void lesCoursDesJoursSuivantsSontPlanifiesDansLHorizon() {
        List<Reminder> planned = ReminderPlanner.plan(courses(course("m", "Mardi", "08:00")), Collections.<ExamEntry>emptyList(), now, 30, 7, 40);
        List<Reminder> mardi = new ArrayList<>();
        for (Reminder r : planned) if (r.getTitle().contains("Maths m")) mardi.add(r);
        assertEquals(1, mardi.size());
        assertEquals(LocalDateTime.of(2026, 10, 27, 7, 30), mardi.get(0).getTriggerAt());
        // un cours du lundi revient le lundi suivant (jour 7) : 08:00 -> 07:30
        List<Reminder> lundi = ReminderPlanner.plan(courses(course("l", "Lundi", "08:00")), Collections.<ExamEntry>emptyList(), now, 30, 7, 40);
        List<LocalDateTime> triggers = new ArrayList<>();
        for (Reminder r : lundi) triggers.add(r.getTriggerAt());
        assertEquals(Arrays.asList(LocalDateTime.of(2026, 11, 2, 7, 30)), triggers);
    }

    @Test
    public void examenAvecHoraireEtExamenTouteLaJournee() {
        List<Reminder> planned = ReminderPlanner.plan(
                Collections.<Course>emptyList(),
                exams(exam("a", "Exam A", "EXAMEN", "2026-10-28", "09:00", "11:00", "B2"),
                        exam("b", "Journée B", "EVENEMENT", "2026-10-29", "", "", "")),
                now, 60);
        assertEquals(LocalDateTime.of(2026, 10, 28, 8, 0), planned.get(0).getTriggerAt());
        assertTrue(planned.get(0).getTitle().startsWith("Examen"));
        assertEquals(LocalDateTime.of(2026, 10, 29, 8, 0), planned.get(1).getTriggerAt());
        assertTrue(planned.get(1).getTitle().startsWith("Événement"));
    }

    @Test
    public void examensHorsHorizonOuPassesIgnores() {
        List<Reminder> planned = ReminderPlanner.plan(
                Collections.<Course>emptyList(),
                exams(exam("loin", "Loin", "EXAMEN", "2026-12-15", "09:00", "11:00", ""),
                        exam("hier", "Hier", "EXAMEN", "2026-10-25", "09:00", "11:00", "")),
                now, 15);
        assertTrue(planned.isEmpty());
    }

    @Test
    public void resultatTrieLimiteEtSansDoublonDIdentifiant() {
        List<ScheduleItem> many = new ArrayList<>();
        for (int i = 1; i <= 10; i++) many.add(course("c" + i, "Mardi", String.format(Locale.ROOT, "%02d:00", i + 7)));
        List<Reminder> planned = ReminderPlanner.plan(courses(many.toArray(new ScheduleItem[0])),
                Collections.<ExamEntry>emptyList(), now, 15, 7, 5);
        assertEquals(5, planned.size());
        List<Reminder> sorted = new ArrayList<>(planned);
        Collections.sort(sorted, new Comparator<Reminder>() {
            @Override public int compare(Reminder a, Reminder b) { return a.getTriggerAt().compareTo(b.getTriggerAt()); }
        });
        assertEquals(sorted, planned);
        Set<Integer> ids = new HashSet<>();
        for (Reminder r : planned) ids.add(r.getId());
        assertEquals(planned.size(), ids.size());
    }

    @Test
    public void aucunCoursAucunRappel() {
        assertTrue(ReminderPlanner.plan(Collections.<Course>emptyList(), Collections.<ExamEntry>emptyList(), now, 15).isEmpty());
    }
}
