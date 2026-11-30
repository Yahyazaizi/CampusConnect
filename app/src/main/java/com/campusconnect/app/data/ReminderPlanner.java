package com.campusconnect.app.data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

// --- Rappels ---
public final class ReminderPlanner {
    private ReminderPlanner() {}

    private static final LocalTime ALL_DAY_REMINDER_TIME = LocalTime.of(8, 0);

    public static List<Reminder> plan(List<Course> courses, List<ExamEntry> exams, LocalDateTime now, int leadMinutes) {
        return plan(courses, exams, now, leadMinutes, 7, 40);
    }

    /**
     * Prochains rappels (cours et examens) dans les horizonDays jours, leadMinutes avant le début.
     * Les examens « toute la journée » sont rappelés à 08:00. Rien dans le passé.
     */
    public static List<Reminder> plan(List<Course> courses, List<ExamEntry> exams, LocalDateTime now, int leadMinutes,
                                      int horizonDays, int max) {
        List<Reminder> out = new ArrayList<>();
        LocalDate today = now.toLocalDate();

        for (int offset = 0; offset <= horizonDays; offset++) {
            LocalDate date = today.plusDays(offset);
            for (Course c : courses) {
                if (c.getDay() != Weekday.of(date)) continue;
                LocalDateTime start = date.atStartOfDay().plusMinutes(c.getStartMin());
                LocalDateTime trigger = start.minusMinutes(leadMinutes);
                if (trigger.isAfter(now)) {
                    List<String> parts = new ArrayList<>();
                    parts.add(c.timeRange());
                    if (Texts.isNotBlank(c.getItem().getRoom())) parts.add("Salle " + c.getItem().getRoom());
                    if (Texts.isNotBlank(c.getItem().getTeacher())) parts.add(c.getItem().getTeacher());
                    out.add(new Reminder(
                            (c.getItem().getId() + "|" + c.getItem().getCourse() + "|" + date).hashCode(),
                            trigger,
                            "Cours dans " + leadMinutes + " min : " + c.getItem().getCourse(),
                            String.join(" · ", parts)));
                }
            }
        }
        for (ExamEntry x : exams) {
            if (x.getDate().isBefore(today) || x.getDate().isAfter(today.plusDays(horizonDays))) continue;
            LocalDateTime trigger = x.getStartMin() != null
                    ? x.getDate().atStartOfDay().plusMinutes((long) x.getStartMin() - leadMinutes)
                    : x.getDate().atTime(ALL_DAY_REMINDER_TIME);
            if (trigger.isAfter(now)) {
                String label = "EVENEMENT".equals(x.getItem().getType()) ? "Événement" : "Examen";
                List<String> parts = new ArrayList<>();
                parts.add(x.timeRange());
                if (Texts.isNotBlank(x.getItem().getRoom())) parts.add("Salle " + x.getItem().getRoom());
                out.add(new Reminder(
                        (x.getItem().getId() + "|" + x.getItem().getTitle() + "|" + x.getDate()).hashCode(),
                        trigger,
                        label + " : " + x.getItem().getTitle(),
                        String.join(" · ", parts)));
            }
        }
        Collections.sort(out, new Comparator<Reminder>() {
            @Override public int compare(Reminder a, Reminder b) { return a.getTriggerAt().compareTo(b.getTriggerAt()); }
        });
        return new ArrayList<>(out.subList(0, Math.min(max, out.size())));
    }
}
