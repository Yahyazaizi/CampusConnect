package com.campusconnect.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Logique pure de l'emploi du temps (aucune dépendance Android ni Firebase : entièrement testable).

enum class Weekday(val label: String, val short: String, val javaDay: DayOfWeek, private val aliases: Set<String>) {
    MON("Lundi", "Lun", DayOfWeek.MONDAY, setOf("lundi", "lun", "monday", "mon", "1")),
    TUE("Mardi", "Mar", DayOfWeek.TUESDAY, setOf("mardi", "mar", "tuesday", "tue", "2")),
    WED("Mercredi", "Mer", DayOfWeek.WEDNESDAY, setOf("mercredi", "mer", "wednesday", "wed", "3")),
    THU("Jeudi", "Jeu", DayOfWeek.THURSDAY, setOf("jeudi", "jeu", "thursday", "thu", "4")),
    FRI("Vendredi", "Ven", DayOfWeek.FRIDAY, setOf("vendredi", "ven", "friday", "fri", "5")),
    SAT("Samedi", "Sam", DayOfWeek.SATURDAY, setOf("samedi", "sam", "saturday", "sat", "6")),
    SUN("Dimanche", "Dim", DayOfWeek.SUNDAY, setOf("dimanche", "dim", "sunday", "sun", "7"));

    companion object {
        /** Accepte « Lundi », « lun. », « Monday », « 1 »… Renvoie null si non reconnu. */
        fun parse(raw: String?): Weekday? {
            val key = raw?.trim()?.lowercase(Locale.ROOT)?.trimEnd('.') ?: return null
            return entries.firstOrNull { key in it.aliases }
        }

        fun of(day: DayOfWeek): Weekday = entries.first { it.javaDay == day }
        fun of(date: LocalDate): Weekday = of(date.dayOfWeek)
    }
}

/** Heures « HH:mm » (accepte aussi « 8:30 », « 08h30 », « 8h »), converties en minutes depuis minuit. */
object Hhmm {
    private val RE = Regex("^(\\d{1,2})\\s*[:hH]\\s*(\\d{2})?$")

    fun parse(raw: String?): Int? {
        val m = RE.matchEntire(raw?.trim().orEmpty()) ?: return null
        val h = m.groupValues[1].toInt()
        val min = m.groupValues[2].ifEmpty { "0" }.toInt()
        return if (h in 0..23 && min in 0..59) h * 60 + min else null
    }

    fun format(minutes: Int): String = "%02d:%02d".format(Locale.ROOT, minutes / 60, minutes % 60)
}

/** Cours dont le jour et les heures ont été lus avec succès. */
data class Course(val item: ScheduleItem, val day: Weekday, val startMin: Int, val endMin: Int) {
    fun timeRange(): String = "${Hhmm.format(startMin)} – ${Hhmm.format(endMin)}"
}

data class ExamEntry(val item: ExamItem, val date: LocalDate, val startMin: Int?, val endMin: Int?) {
    fun timeRange(): String =
        if (startMin == null || endMin == null) "Toute la journée"
        else "${Hhmm.format(startMin)} – ${Hhmm.format(endMin)}"
}

data class ResolvedCourses(val valid: List<Course>, val invalid: List<ScheduleItem>)
data class ResolvedExams(val valid: List<ExamEntry>, val invalid: List<ExamItem>)

/** Filtre d'affichage : un champ vide ne filtre pas. */
data class ScheduleFilter(val filiere: String = "", val annee: Int = 0, val groupe: String = "") {
    fun isEmpty(): Boolean = filiere.isBlank() && annee == 0 && groupe.isBlank()
}

object ScheduleEngine {
    val EXAM_TYPES = listOf("EXAMEN", "EVENEMENT")

    private fun textCompatible(a: String, b: String) =
        a.isBlank() || b.isBlank() || a.trim().equals(b.trim(), ignoreCase = true)

    private fun numberCompatible(a: Int, b: Int) = a == 0 || b == 0 || a == b

    /** Deux publics se recoupent si, pour chaque critère, l'un des deux est « tous » ou les deux sont égaux. */
    fun audienceOverlaps(
        filiereA: String, anneeA: Int, groupA: String,
        filiereB: String, anneeB: Int, groupB: String
    ): Boolean = textCompatible(filiereA, filiereB) && numberCompatible(anneeA, anneeB) && textCompatible(groupA, groupB)

    // --- Lecture et validité -------------------------------------------------------------

    /** Sépare les cours exploitables des entrées invalides (jour/heure illisibles, fin ≤ début, matière vide). */
    fun resolveCourses(items: List<ScheduleItem>): ResolvedCourses {
        val valid = mutableListOf<Course>()
        val invalid = mutableListOf<ScheduleItem>()
        for (item in items) {
            val day = Weekday.parse(item.day)
            val s = Hhmm.parse(item.start)
            val e = Hhmm.parse(item.end)
            if (item.course.isBlank() || day == null || s == null || e == null || e <= s) invalid += item
            else valid += Course(item, day, s, e)
        }
        return ResolvedCourses(
            valid.sortedWith(compareBy({ it.day.ordinal }, { it.startMin }, { it.endMin }, { it.item.course })),
            invalid
        )
    }

    fun resolveExams(items: List<ExamItem>): ResolvedExams {
        val valid = mutableListOf<ExamEntry>()
        val invalid = mutableListOf<ExamItem>()
        for (item in items) {
            val date = runCatching { LocalDate.parse(item.date.trim()) }.getOrNull()
            val hasTimes = item.start.isNotBlank() || item.end.isNotBlank()
            val s = Hhmm.parse(item.start)
            val e = Hhmm.parse(item.end)
            val timesOk = !hasTimes || (s != null && e != null && e > s)
            if (item.title.isBlank() || date == null || !timesOk || item.type !in EXAM_TYPES) invalid += item
            else valid += ExamEntry(item, date, if (hasTimes) s else null, if (hasTimes) e else null)
        }
        return ResolvedExams(
            valid.sortedWith(compareBy({ it.date }, { it.startMin ?: -1 }, { it.item.title })),
            invalid
        )
    }

    // --- Filtrage ------------------------------------------------------------------------

    fun filterCourses(courses: List<Course>, f: ScheduleFilter): List<Course> =
        if (f.isEmpty()) courses
        else courses.filter { audienceOverlaps(it.item.filiere, it.item.anneeEtude, it.item.group, f.filiere, f.annee, f.groupe) }

    fun filterExams(exams: List<ExamEntry>, f: ScheduleFilter): List<ExamEntry> =
        if (f.isEmpty()) exams
        else exams.filter { audienceOverlaps(it.item.filiere, it.item.anneeEtude, it.item.group, f.filiere, f.annee, f.groupe) }

    // --- Vues jour / semaine -------------------------------------------------------------

    fun coursesOn(courses: List<Course>, date: LocalDate): List<Course> =
        courses.filter { it.day == Weekday.of(date) }.sortedWith(compareBy({ it.startMin }, { it.endMin }))

    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun weekDates(date: LocalDate): List<LocalDate> = weekStart(date).let { start -> (0..6).map { start.plusDays(it.toLong()) } }

    fun examsOn(exams: List<ExamEntry>, date: LocalDate): List<ExamEntry> = exams.filter { it.date == date }

    /** (à venir ou aujourd'hui, passés) — les passés sont triés du plus récent au plus ancien. */
    fun splitUpcoming(exams: List<ExamEntry>, today: LocalDate): Pair<List<ExamEntry>, List<ExamEntry>> {
        val (upcoming, past) = exams.partition { !it.date.isBefore(today) }
        return upcoming to past.sortedByDescending { it.date }
    }

    // --- Conflits ------------------------------------------------------------------------

    private fun overlap(aStart: Int, aEnd: Int, bStart: Int, bEnd: Int) = aStart < bEnd && bStart < aEnd

    /** Dans l'emploi du temps affiché : cours qui se chevauchent le même jour (à signaler à l'étudiant). */
    fun overlappingCourses(courses: List<Course>): Set<Course> {
        val result = mutableSetOf<Course>()
        courses.groupBy { it.day }.values.forEach { day ->
            for (i in day.indices) for (j in i + 1 until day.size) {
                if (overlap(day[i].startMin, day[i].endMin, day[j].startMin, day[j].endMin)) {
                    result += day[i]; result += day[j]
                }
            }
        }
        return result
    }

    /**
     * À la saisie par l'administrateur : cours existants qui entrent réellement en conflit avec [candidate]
     * (même jour, horaires qui se chevauchent ET même salle, OU même enseignant, OU public qui se recoupe).
     * Le cours modifié lui-même (même id) est ignoré, tout comme les entrées invalides.
     */
    fun conflictsFor(candidate: ScheduleItem, existing: List<ScheduleItem>): List<ScheduleItem> {
        val day = Weekday.parse(candidate.day) ?: return emptyList()
        val s = Hhmm.parse(candidate.start) ?: return emptyList()
        val e = Hhmm.parse(candidate.end) ?: return emptyList()
        return existing.filter { other ->
            if (candidate.id.isNotBlank() && other.id == candidate.id) return@filter false
            val od = Weekday.parse(other.day) ?: return@filter false
            val os = Hhmm.parse(other.start) ?: return@filter false
            val oe = Hhmm.parse(other.end) ?: return@filter false
            if (od != day || !overlap(s, e, os, oe)) return@filter false
            val sameRoom = candidate.room.isNotBlank() && candidate.room.trim().equals(other.room.trim(), ignoreCase = true)
            val sameTeacher = candidate.teacher.isNotBlank() && candidate.teacher.trim().equals(other.teacher.trim(), ignoreCase = true)
            val sameAudience = audienceOverlaps(
                candidate.filiere, candidate.anneeEtude, candidate.group,
                other.filiere, other.anneeEtude, other.group
            )
            sameRoom || sameTeacher || sameAudience
        }
    }
}

// --- Saisie administrateur : formulaires et validation ---------------------------------------------------

object SF {
    const val COURSE = "course"
    const val TEACHER = "teacher"
    const val ROOM = "room"
    const val DAY = "day"
    const val START = "start"
    const val END = "end"
    const val GROUP = "group"
    const val FILIERE = "filiere"
    const val ANNEE = "annee"
    const val TITLE = "title"
    const val TYPE = "type"
    const val DATE = "date"
    const val DESCRIPTION = "description"
}

data class CourseForm(
    val id: String = "", val course: String = "", val teacher: String = "", val room: String = "",
    val day: String = "", val start: String = "", val end: String = "",
    val group: String = "", val filiere: String = "", val annee: String = "", val demo: Boolean = false
)

data class ExamForm(
    val id: String = "", val title: String = "", val type: String = "EXAMEN", val date: String = "",
    val start: String = "", val end: String = "", val room: String = "",
    val filiere: String = "", val annee: String = "", val group: String = "",
    val description: String = "", val demo: Boolean = false
)

object ScheduleValidator {
    private fun checkAnnee(raw: String): String? =
        if (ProfileValidator.parseAnnee(raw) == null) "Entre 1 et 7 (ou laisse vide)." else null

    fun validateCourse(f: CourseForm): FieldErrors = buildMap {
        if (f.course.isBlank()) put(SF.COURSE, "La matière est obligatoire.")
        else if (f.course.trim().length > 80) put(SF.COURSE, "80 caractères maximum.")
        if (f.teacher.trim().length > 80) put(SF.TEACHER, "80 caractères maximum.")
        if (f.room.trim().length > 30) put(SF.ROOM, "30 caractères maximum.")
        if (Weekday.parse(f.day) == null) put(SF.DAY, "Jour invalide (ex. Lundi).")
        val s = Hhmm.parse(f.start)
        val e = Hhmm.parse(f.end)
        if (s == null) put(SF.START, "Heure invalide (ex. 08:30).")
        if (e == null) put(SF.END, "Heure invalide (ex. 10:30).")
        if (s != null && e != null && e <= s) put(SF.END, "La fin doit être après le début.")
        if (f.group.trim().length > 20) put(SF.GROUP, "20 caractères maximum.")
        if (f.filiere.trim().length > 40) put(SF.FILIERE, "40 caractères maximum.")
        checkAnnee(f.annee)?.let { put(SF.ANNEE, it) }
    }

    /** À appeler seulement si [validateCourse] est vide : normalise le jour et les heures. */
    fun toCourse(f: CourseForm): ScheduleItem = ScheduleItem(
        id = f.id,
        course = f.course.trim(),
        teacher = f.teacher.trim(),
        room = f.room.trim(),
        day = Weekday.parse(f.day)!!.label,
        start = Hhmm.format(Hhmm.parse(f.start)!!),
        end = Hhmm.format(Hhmm.parse(f.end)!!),
        group = f.group.trim(),
        filiere = f.filiere.trim(),
        anneeEtude = ProfileValidator.parseAnnee(f.annee) ?: 0,
        demo = f.demo
    )

    fun validateExam(f: ExamForm): FieldErrors = buildMap {
        if (f.title.isBlank()) put(SF.TITLE, "Le titre est obligatoire.")
        else if (f.title.trim().length > 100) put(SF.TITLE, "100 caractères maximum.")
        if (f.type !in ScheduleEngine.EXAM_TYPES) put(SF.TYPE, "Type invalide.")
        if (runCatching { LocalDate.parse(f.date.trim()) }.isFailure) put(SF.DATE, "Date invalide (format 2026-12-15).")
        val hasTimes = f.start.isNotBlank() || f.end.isNotBlank()
        if (hasTimes) {
            val s = Hhmm.parse(f.start)
            val e = Hhmm.parse(f.end)
            if (s == null) put(SF.START, "Heure invalide (ou laisse début et fin vides).")
            if (e == null) put(SF.END, "Heure invalide (ou laisse début et fin vides).")
            if (s != null && e != null && e <= s) put(SF.END, "La fin doit être après le début.")
        }
        if (f.room.trim().length > 30) put(SF.ROOM, "30 caractères maximum.")
        if (f.group.trim().length > 20) put(SF.GROUP, "20 caractères maximum.")
        if (f.filiere.trim().length > 40) put(SF.FILIERE, "40 caractères maximum.")
        if (f.description.trim().length > 300) put(SF.DESCRIPTION, "300 caractères maximum.")
        checkAnnee(f.annee)?.let { put(SF.ANNEE, it) }
    }

    fun toExam(f: ExamForm): ExamItem {
        val hasTimes = f.start.isNotBlank() || f.end.isNotBlank()
        return ExamItem(
            id = f.id,
            title = f.title.trim(),
            type = f.type,
            date = LocalDate.parse(f.date.trim()).toString(),
            start = if (hasTimes) Hhmm.format(Hhmm.parse(f.start)!!) else "",
            end = if (hasTimes) Hhmm.format(Hhmm.parse(f.end)!!) else "",
            room = f.room.trim(),
            filiere = f.filiere.trim(),
            anneeEtude = ProfileValidator.parseAnnee(f.annee) ?: 0,
            group = f.group.trim(),
            description = f.description.trim(),
            demo = f.demo
        )
    }

    fun courseToForm(i: ScheduleItem) = CourseForm(
        i.id, i.course, i.teacher, i.room, i.day, i.start, i.end, i.group, i.filiere,
        i.anneeEtude.takeIf { it > 0 }?.toString().orEmpty(), i.demo
    )

    fun examToForm(i: ExamItem) = ExamForm(
        i.id, i.title, i.type, i.date, i.start, i.end, i.room, i.filiere,
        i.anneeEtude.takeIf { it > 0 }?.toString().orEmpty(), i.group, i.description, i.demo
    )
}

// --- Rappels ---------------------------------------------------------------------------------------------

data class Reminder(val id: Int, val triggerAt: LocalDateTime, val title: String, val text: String)

object ReminderPlanner {
    private val ALL_DAY_REMINDER_TIME = LocalTime.of(8, 0)

    /**
     * Prochains rappels (cours et examens) dans les [horizonDays] jours, [leadMinutes] avant le début.
     * Les examens « toute la journée » sont rappelés à 08:00. Rien dans le passé.
     */
    fun plan(
        courses: List<Course>,
        exams: List<ExamEntry>,
        now: LocalDateTime,
        leadMinutes: Int,
        horizonDays: Int = 7,
        max: Int = 40
    ): List<Reminder> {
        val out = mutableListOf<Reminder>()
        val today = now.toLocalDate()

        for (offset in 0..horizonDays) {
            val date = today.plusDays(offset.toLong())
            for (c in courses.filter { it.day == Weekday.of(date) }) {
                val start = date.atStartOfDay().plusMinutes(c.startMin.toLong())
                val trigger = start.minusMinutes(leadMinutes.toLong())
                if (trigger.isAfter(now)) {
                    val details = listOfNotNull(
                        c.timeRange(),
                        c.item.room.takeIf { it.isNotBlank() }?.let { "Salle $it" },
                        c.item.teacher.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    out += Reminder(
                        id = "${c.item.id}|${c.item.course}|$date".hashCode(),
                        triggerAt = trigger,
                        title = "Cours dans $leadMinutes min : ${c.item.course}",
                        text = details
                    )
                }
            }
        }
        for (x in exams) {
            if (x.date.isBefore(today) || x.date.isAfter(today.plusDays(horizonDays.toLong()))) continue
            val trigger = if (x.startMin != null) {
                x.date.atStartOfDay().plusMinutes(x.startMin.toLong() - leadMinutes)
            } else {
                x.date.atTime(ALL_DAY_REMINDER_TIME)
            }
            if (trigger.isAfter(now)) {
                val label = if (x.item.type == "EVENEMENT") "Événement" else "Examen"
                val details = listOfNotNull(
                    x.timeRange(),
                    x.item.room.takeIf { it.isNotBlank() }?.let { "Salle $it" }
                ).joinToString(" · ")
                out += Reminder(
                    id = "${x.item.id}|${x.item.title}|${x.date}".hashCode(),
                    triggerAt = trigger,
                    title = "$label : ${x.item.title}",
                    text = details
                )
            }
        }
        return out.sortedBy { it.triggerAt }.take(max)
    }
}
