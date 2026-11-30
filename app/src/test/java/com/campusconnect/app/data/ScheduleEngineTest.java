package com.campusconnect.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class ScheduleEngineTest {
    private final LocalDate monday = LocalDate.of(2026, 10, 26);   // un lundi

    private static Map<String, String> opts(String[] kv) {
        Map<String, String> o = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) o.put(kv[i], kv[i + 1]);
        return o;
    }

    private static String get(Map<String, String> o, String k, String def) {
        return o.containsKey(k) ? o.get(k) : def;
    }

    /** Cours de test ; options (clé, valeur) : id, course, day, start, end, room, teacher, filiere, annee, group. */
    private static ScheduleItem item(String... kv) {
        Map<String, String> o = opts(kv);
        return new ScheduleItem(get(o, "id", "c"), get(o, "course", "Maths"), get(o, "teacher", "T1"), get(o, "room", "A1"),
                get(o, "day", "Lundi"), get(o, "start", "08:30"), get(o, "end", "10:30"), get(o, "group", ""),
                get(o, "filiere", ""), Integer.parseInt(get(o, "annee", "0")), false);
    }

    /** Examen de test ; options : id, title, date, start, end, type, filiere, annee. */
    private static ExamItem exam(String... kv) {
        Map<String, String> o = opts(kv);
        return new ExamItem(get(o, "id", "x"), get(o, "title", "Exam"), get(o, "type", "EXAMEN"), get(o, "date", "2026-12-15"),
                get(o, "start", ""), get(o, "end", ""), "", get(o, "filiere", ""), Integer.parseInt(get(o, "annee", "0")), "", "", false);
    }

    private static List<String> courseIds(List<Course> l) {
        List<String> out = new ArrayList<>();
        for (Course c : l) out.add(c.getItem().getId());
        return out;
    }

    private static List<String> examIds(List<ExamEntry> l) {
        List<String> out = new ArrayList<>();
        for (ExamEntry c : l) out.add(c.getItem().getId());
        return out;
    }

    private static List<String> itemIds(List<ScheduleItem> l) {
        List<String> out = new ArrayList<>();
        for (ScheduleItem c : l) out.add(c.getId());
        return out;
    }

    private static List<Course> resolve(ScheduleItem... items) {
        return ScheduleEngine.resolveCourses(Arrays.asList(items)).getValid();
    }

    private static List<ExamEntry> resolveEx(ExamItem... items) {
        return ScheduleEngine.resolveExams(Arrays.asList(items)).getValid();
    }

    // --- jours et heures ---

    @Test
    public void joursReconnusEnFrancaisAbregesAnglaisEtNumeriques() {
        assertEquals(Weekday.MON, Weekday.parse("Lundi"));
        assertEquals(Weekday.MON, Weekday.parse("  lun. "));
        assertEquals(Weekday.WED, Weekday.parse("Wednesday"));
        assertEquals(Weekday.SUN, Weekday.parse("7"));
        assertNull(Weekday.parse("Funday"));
        assertNull(Weekday.parse(""));
        assertNull(Weekday.parse(null));
    }

    @Test
    public void heuresLuesDansPlusieursFormats() {
        assertEquals(Integer.valueOf(510), Hhmm.parse("08:30"));
        assertEquals(Integer.valueOf(510), Hhmm.parse("8:30"));
        assertEquals(Integer.valueOf(510), Hhmm.parse("8h30"));
        assertEquals(Integer.valueOf(480), Hhmm.parse("8h"));
        assertEquals(Integer.valueOf(0), Hhmm.parse("00:00"));
        assertEquals(Integer.valueOf(1439), Hhmm.parse("23:59"));
        assertNull(Hhmm.parse("24:00"));
        assertNull(Hhmm.parse("10:75"));
        assertNull(Hhmm.parse("abc"));
        assertNull(Hhmm.parse(""));
        assertEquals("08:05", Hhmm.format(485));
    }

    // --- données invalides ---

    @Test
    public void lesEntreesInvalidesSontSeparreesEtJamaisAffichees() {
        ResolvedCourses r = ScheduleEngine.resolveCourses(Arrays.asList(
                item("id", "ok"),
                item("id", "jour", "day", "Funday"),
                item("id", "heure", "start", "99:99"),
                item("id", "ordre", "start", "10:30", "end", "08:30"),
                item("id", "egal", "start", "09:00", "end", "09:00"),
                item("id", "vide", "course", " ")));
        assertEquals(Arrays.asList("ok"), courseIds(r.getValid()));
        assertEquals(new HashSet<>(Arrays.asList("jour", "heure", "ordre", "egal", "vide")), new HashSet<>(itemIds(r.getInvalid())));
    }

    @Test
    public void unAncienDocumentSansNouveauxChampsResteValide() {
        ScheduleItem legacy = new ScheduleItem();
        legacy.setCourse("Réseaux");
        legacy.setRoom("B2");
        legacy.setDay("Mardi");
        legacy.setStart("09:00");
        legacy.setEnd("11:00");
        legacy.setGroup("G1");
        ResolvedCourses r = ScheduleEngine.resolveCourses(Arrays.asList(legacy));
        assertEquals(1, r.getValid().size());
        assertEquals("", r.getValid().get(0).getItem().getTeacher());
        assertEquals(0, r.getValid().get(0).getItem().getAnneeEtude());
    }

    @Test
    public void lesCoursSontTriesParJourPuisHeure() {
        ResolvedCourses r = ScheduleEngine.resolveCourses(Arrays.asList(
                item("id", "c", "day", "Mardi", "start", "08:00", "end", "09:00"),
                item("id", "b", "day", "Lundi", "start", "14:00", "end", "15:00"),
                item("id", "a", "day", "Lundi", "start", "08:00", "end", "09:00")));
        assertEquals(Arrays.asList("a", "b", "c"), courseIds(r.getValid()));
    }

    @Test
    public void examensInvalidesDetectes() {
        ResolvedExams r = ScheduleEngine.resolveExams(Arrays.asList(
                exam("id", "ok", "start", "09:00", "end", "11:00"),
                exam("id", "journee"),
                exam("id", "date", "date", "15/12/2026"),
                exam("id", "titre", "title", ""),
                exam("id", "type", "type", "AUTRE"),
                exam("id", "demiheure", "start", "09:00", "end", ""),
                exam("id", "ordre", "start", "11:00", "end", "09:00")));
        assertEquals(new HashSet<>(Arrays.asList("ok", "journee")), new HashSet<>(examIds(r.getValid())));
        List<String> invalid = new ArrayList<>();
        for (ExamItem e : r.getInvalid()) invalid.add(e.getId());
        assertEquals(new HashSet<>(Arrays.asList("date", "titre", "type", "demiheure", "ordre")), new HashSet<>(invalid));
        ExamEntry journee = null;
        for (ExamEntry e : r.getValid()) if (e.getItem().getId().equals("journee")) journee = e;
        assertNull(journee.getStartMin());
        assertEquals("Toute la journée", journee.timeRange());
    }

    // --- vues jour et semaine ---

    @Test
    public void vueQuotidienneSeulementLesCoursDuJourTries() {
        List<Course> courses = resolve(item("id", "l2", "start", "14:00", "end", "16:00"), item("id", "l1"), item("id", "m1", "day", "Mardi"));
        assertEquals(Arrays.asList("l1", "l2"), courseIds(ScheduleEngine.coursesOn(courses, monday)));
        assertEquals(Arrays.asList("m1"), courseIds(ScheduleEngine.coursesOn(courses, monday.plusDays(1))));
        assertTrue(ScheduleEngine.coursesOn(courses, monday.plusDays(2)).isEmpty());
    }

    @Test
    public void vueHebdomadaireDuLundiAuDimancheQuelQueSoitLeJourChoisi() {
        List<LocalDate> week = ScheduleEngine.weekDates(monday.plusDays(4));   // un vendredi
        assertEquals(7, week.size());
        assertEquals(monday, week.get(0));
        assertEquals(monday.plusDays(6), week.get(6));
        assertEquals(monday, ScheduleEngine.weekStart(monday.plusDays(6)));   // dimanche -> lundi précédent
    }

    @Test
    public void examensAVenirEtPasses() {
        List<ExamEntry> exams = resolveEx(exam("id", "p1", "date", "2026-10-01"), exam("id", "p2", "date", "2026-10-20"),
                exam("id", "auj", "date", "2026-10-26"), exam("id", "f", "date", "2026-12-01"));
        Tuple2<List<ExamEntry>, List<ExamEntry>> split = ScheduleEngine.splitUpcoming(exams, monday);
        assertEquals(Arrays.asList("auj", "f"), examIds(split.getFirst()));
        assertEquals(Arrays.asList("p2", "p1"), examIds(split.getSecond()));
        assertEquals(Arrays.asList("auj"), examIds(ScheduleEngine.examsOn(exams, monday)));
    }

    // --- filtres ---

    @Test
    public void filtreVideToutEstAffiche() {
        List<Course> courses = resolve(item("id", "a", "filiere", "3IIR"), item("id", "b", "filiere", "2GC"));
        assertEquals(2, ScheduleEngine.filterCourses(courses, new ScheduleFilter()).size());
    }

    @Test
    public void filtreParFiliereAnneeEtGroupeInsensibleALaCasse() {
        List<Course> courses = resolve(
                item("id", "iir3g1", "filiere", "3IIR", "annee", "3", "group", "G1"),
                item("id", "iir3g2", "filiere", "3IIR", "annee", "3", "group", "G2"),
                item("id", "iir4", "filiere", "3IIR", "annee", "4"),
                item("id", "gc", "filiere", "2GC", "annee", "3", "group", "G1"));
        ScheduleFilter f = new ScheduleFilter("3iir", 3, "g1");
        assertEquals(Arrays.asList("iir3g1"), courseIds(ScheduleEngine.filterCourses(courses, f)));
    }

    @Test
    public void unCoursSansPublicPreciseConcerneTousLesFiltres() {
        List<Course> courses = resolve(item("id", "tous"), item("id", "iir", "filiere", "3IIR"));
        List<String> ids = courseIds(ScheduleEngine.filterCourses(courses, new ScheduleFilter("2GC", 0, "")));
        assertEquals(Arrays.asList("tous"), ids);
    }

    @Test
    public void unCoursDeGroupeVideEstVisibleParUnFiltreDeGroupe() {
        List<Course> courses = resolve(item("id", "cm", "filiere", "3IIR", "annee", "3"));
        assertEquals(1, ScheduleEngine.filterCourses(courses, new ScheduleFilter("3IIR", 3, "G2")).size());
    }

    @Test
    public void filtreAppliqueAuxExamens() {
        List<ExamEntry> exams = resolveEx(exam("id", "a", "filiere", "3IIR"), exam("id", "b", "filiere", "2GC"));
        assertEquals(Arrays.asList("a"), examIds(ScheduleEngine.filterExams(exams, new ScheduleFilter("3IIR", 0, ""))));
    }

    // --- conflits ---

    @Test
    public void chevauchementDansLEmploiDuTempsAffiche() {
        List<Course> courses = resolve(
                item("id", "a", "start", "08:00", "end", "10:00"),
                item("id", "b", "start", "09:30", "end", "11:00"),
                item("id", "c", "start", "10:00", "end", "12:00"),   // touche a (10:00) sans chevaucher
                item("id", "d", "day", "Mardi", "start", "08:00", "end", "10:00"));
        Set<String> ids = new HashSet<>();
        for (Course c : ScheduleEngine.overlappingCourses(courses)) ids.add(c.getItem().getId());
        assertEquals(new HashSet<>(Arrays.asList("a", "b", "c")), ids);   // c chevauche b (10:00 < 11:00)
        assertFalse(ids.contains("d"));
    }

    @Test
    public void desCoursQuiSeSuiventSansChevauchementNeSontPasEnConflit() {
        List<Course> courses = resolve(item("id", "a", "start", "08:00", "end", "10:00"), item("id", "b", "start", "10:00", "end", "12:00"));
        assertTrue(ScheduleEngine.overlappingCourses(courses).isEmpty());
    }

    @Test
    public void conflitDeSaisieMemeSalleAuMemeMoment() {
        List<ScheduleItem> existing = Arrays.asList(item("id", "a", "room", "A1", "teacher", "T1", "filiere", "3IIR", "annee", "3"));
        ScheduleItem candidate = item("id", "", "start", "09:00", "end", "11:00", "room", "a1", "teacher", "T2", "filiere", "2GC", "annee", "2");
        assertEquals(Arrays.asList("a"), itemIds(ScheduleEngine.conflictsFor(candidate, existing)));
    }

    @Test
    public void conflitDeSaisieMemeEnseignant() {
        List<ScheduleItem> existing = Arrays.asList(item("id", "a", "room", "A1", "teacher", "Prof X", "filiere", "3IIR", "annee", "3"));
        ScheduleItem candidate = item("id", "", "start", "09:00", "end", "11:00", "room", "B2", "teacher", "prof x", "filiere", "2GC", "annee", "2");
        assertEquals(1, ScheduleEngine.conflictsFor(candidate, existing).size());
    }

    @Test
    public void conflitDeSaisieMemePublic() {
        List<ScheduleItem> existing = Arrays.asList(item("id", "a", "room", "A1", "teacher", "T1", "filiere", "3IIR", "annee", "3", "group", "G1"));
        ScheduleItem sameAudience = item("id", "", "start", "09:00", "end", "11:00", "room", "B2", "teacher", "T2", "filiere", "3IIR", "annee", "3", "group", "G1");
        ScheduleItem otherGroup = item("id", "", "start", "09:00", "end", "11:00", "room", "B2", "teacher", "T2", "filiere", "3IIR", "annee", "3", "group", "G2");
        assertEquals(1, ScheduleEngine.conflictsFor(sameAudience, existing).size());
        assertTrue(ScheduleEngine.conflictsFor(otherGroup, existing).isEmpty());
    }

    @Test
    public void pasDeConflitSiAutreJourHorairesDisjointsOuModificationDuMemeCours() {
        List<ScheduleItem> existing = Arrays.asList(item("id", "a", "room", "A1", "teacher", "T1", "filiere", "3IIR", "annee", "3"));
        assertTrue(ScheduleEngine.conflictsFor(item("id", "", "day", "Mardi"), existing).isEmpty());
        assertTrue(ScheduleEngine.conflictsFor(item("id", "", "start", "10:30", "end", "12:00"), existing).isEmpty());
        assertTrue(ScheduleEngine.conflictsFor(item("id", "a", "room", "A1", "teacher", "T1", "filiere", "3IIR", "annee", "3"), existing).isEmpty());
    }

    @Test
    public void candidatInvalideOuEntreesExistantesInvalidesNeProvoquentPasDErreur() {
        List<ScheduleItem> existing = Arrays.asList(item("id", "bad", "day", "Funday"), item("id", "bad2", "start", "xx"));
        assertTrue(ScheduleEngine.conflictsFor(item("id", ""), existing).isEmpty());
        assertTrue(ScheduleEngine.conflictsFor(item("id", "", "day", "???"), Collections.singletonList(item("id", "a"))).isEmpty());
    }
}
