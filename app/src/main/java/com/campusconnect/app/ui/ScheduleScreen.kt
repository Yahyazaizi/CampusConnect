package com.campusconnect.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.Course
import com.campusconnect.app.data.CourseForm
import com.campusconnect.app.data.ExamEntry
import com.campusconnect.app.data.ExamForm
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.ReminderPlanner
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.ScheduleEngine
import com.campusconnect.app.data.ScheduleValidator
import com.campusconnect.app.data.Weekday
import com.campusconnect.app.schedule.ReminderPrefs
import com.campusconnect.app.schedule.ReminderScheduler
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fullFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.FRANCE)
private val shortFmt = DateTimeFormatter.ofPattern("dd/MM", Locale.FRANCE)

private sealed interface DeleteTarget {
    val label: String
    data class OfCourse(val id: String, override val label: String) : DeleteTarget
    data class OfExam(val id: String, override val label: String) : DeleteTarget
}

@Composable
fun ScheduleScreen(vm: ScheduleViewModel, role: Role, onBack: () -> Unit) {
    val context = LocalContext.current
    val isAdmin = Permissions.has(role, Permission.MANAGE_EVENTS)   // affichage seulement ; les règles Firestore décident
    val filter = vm.filter
    val ready = (vm.state as? ScheduleState.Ready)?.data

    val courses = remember(ready, filter) { ready?.let { ScheduleEngine.filterCourses(it.courses, filter) }.orEmpty() }
    val exams = remember(ready, filter) { ready?.let { ScheduleEngine.filterExams(it.exams, filter) }.orEmpty() }
    val overlaps = remember(courses) { ScheduleEngine.overlappingCourses(courses) }

    val prefs = remember { ReminderPrefs(context) }
    var remindersOn by remember { mutableStateOf(prefs.enabled) }
    var lead by remember { mutableStateOf(prefs.leadMinutes) }
    var showSettings by remember { mutableStateOf(false) }

    var courseDialog by remember { mutableStateOf<CourseForm?>(null) }
    var examDialog by remember { mutableStateOf<ExamForm?>(null) }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }

    // Rappels locaux : reprogrammés quand les données, le filtre ou les réglages changent
    LaunchedEffect(courses, exams, remindersOn, lead, ready != null) {
        if (ready == null) return@LaunchedEffect
        val scheduler = ReminderScheduler(context)
        if (remindersOn) scheduler.sync(ReminderPlanner.plan(courses, exams, LocalDateTime.now(), lead))
        else scheduler.cancelAll()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                Text("Emploi du temps", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = { showSettings = !showSettings }) {
                    Text(if (showSettings) "Masquer" else "Filtres et rappels")
                }
            }
        }

        vm.adminMessage?.let { msg ->
            item {
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(msg, Modifier.weight(1f))
                        TextButton(onClick = vm::clearAdminMessage) { Text("OK") }
                    }
                }
            }
        }

        item { FilterSummary(vm) }
        if (showSettings) {
            item { FilterCard(vm) }
            item {
                RemindersCard(
                    enabled = remindersOn, lead = lead,
                    onToggle = { remindersOn = it; prefs.enabled = it },
                    onLead = { lead = it; prefs.leadMinutes = it }
                )
            }
        }

        item {
            TabRow(selectedTabIndex = vm.tab.ordinal) {
                ScheduleTab.entries.forEach { t ->
                    Tab(selected = vm.tab == t, onClick = { vm.tab = t }, text = { Text(t.label) })
                }
            }
        }

        when (val s = vm.state) {
            ScheduleState.Loading -> item { CenterBox { CircularProgressIndicator() } }

            is ScheduleState.Error -> item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Impossible de charger l'emploi du temps", style = MaterialTheme.typography.titleSmall)
                        Text(s.message, color = MaterialTheme.colorScheme.error)
                        Button(onClick = vm::retry) { Text("Réessayer") }
                    }
                }
            }

            is ScheduleState.Ready -> {
                val data = s.data
                val nothingPublished = data.courses.isEmpty() && data.exams.isEmpty() &&
                    data.invalidCourses.isEmpty() && data.invalidExams.isEmpty()

                // Données invalides : signalées, jamais affichées dans la grille
                val invalidCount = data.invalidCourses.size + data.invalidExams.size + data.skippedDocs
                if (invalidCount > 0) {
                    item {
                        Card(
                            Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "⚠ $invalidCount entrée(s) ignorée(s) : jour, heure ou date invalide.",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (isAdmin) {
                                    Text("Corrige-les ou supprime-les :", style = MaterialTheme.typography.bodySmall)
                                    data.invalidCourses.forEach { c ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "${c.course.ifBlank { "(sans matière)" }} — ${c.day} ${c.start}-${c.end}",
                                                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall
                                            )
                                            TextButton(onClick = { courseDialog = ScheduleValidator.courseToForm(c) }) { Text("Corriger") }
                                            TextButton(onClick = { deleteTarget = DeleteTarget.OfCourse(c.id, c.course.ifBlank { "cours sans nom" }) }) { Text("Suppr.") }
                                        }
                                    }
                                    data.invalidExams.forEach { x ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "${x.title.ifBlank { "(sans titre)" }} — ${x.date}",
                                                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall
                                            )
                                            TextButton(onClick = { examDialog = ScheduleValidator.examToForm(x) }) { Text("Corriger") }
                                            TextButton(onClick = { deleteTarget = DeleteTarget.OfExam(x.id, x.title.ifBlank { "entrée sans titre" }) }) { Text("Suppr.") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (nothingPublished) {
                    item {
                        EmptyCard(
                            "Aucun emploi du temps publié pour le moment.",
                            if (isAdmin) "Ajoute des cours avec le bouton ci-dessous, ou charge les données de démonstration (voir la fiche ETAPE_16)."
                            else "Les horaires sont saisis par l'administration de ton établissement."
                        )
                    }
                } else when (vm.tab) {
                    ScheduleTab.DAY -> dayView(vm, courses, exams, overlaps, isAdmin,
                        onEdit = { courseDialog = ScheduleValidator.courseToForm(it.item) },
                        onDelete = { deleteTarget = DeleteTarget.OfCourse(it.item.id, it.item.course) })
                    ScheduleTab.WEEK -> weekView(vm, courses, exams, overlaps, isAdmin,
                        onEdit = { courseDialog = ScheduleValidator.courseToForm(it.item) },
                        onDelete = { deleteTarget = DeleteTarget.OfCourse(it.item.id, it.item.course) })
                    ScheduleTab.EXAMS -> examsView(vm, exams, isAdmin,
                        onEdit = { examDialog = ScheduleValidator.examToForm(it.item) },
                        onDelete = { deleteTarget = DeleteTarget.OfExam(it.item.id, it.item.title) })
                }

                if (isAdmin) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { courseDialog = CourseForm() }) { Text("+ Cours") }
                            OutlinedButton(onClick = { examDialog = ExamForm() }) { Text("+ Examen / événement") }
                        }
                    }
                }
            }
        }
    }

    courseDialog?.let { initial ->
        CourseDialog(
            initial = initial, busy = vm.busy,
            onDismiss = { courseDialog = null },
            onSave = { form -> vm.saveCourse(form, role) { courseDialog = null } }
        )
    }
    examDialog?.let { initial ->
        ExamDialog(
            initial = initial, busy = vm.busy,
            onDismiss = { examDialog = null },
            onSave = { form -> vm.saveExam(form, role) { examDialog = null } }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Supprimer ?") },
            text = { Text("« ${target.label} » sera supprimé définitivement.") },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        is DeleteTarget.OfCourse -> vm.deleteCourse(target.id, role)
                        is DeleteTarget.OfExam -> vm.deleteExam(target.id, role)
                    }
                    deleteTarget = null
                }) { Text("Supprimer") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Annuler") } }
        )
    }
}

// --- Vues ---------------------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.dayView(
    vm: ScheduleViewModel, courses: List<Course>, exams: List<ExamEntry>, overlaps: Set<Course>,
    isAdmin: Boolean, onEdit: (Course) -> Unit, onDelete: (Course) -> Unit
) {
    val date = vm.selectedDate
    item {
        DateNavigator(
            label = "${Weekday.of(date).label} ${date.format(fullFmt)}",
            onPrev = { vm.shiftDate(-1) }, onNext = { vm.shiftDate(1) }, onToday = vm::goToday
        )
    }
    val dayExams = ScheduleEngine.examsOn(exams, date)
    if (dayExams.isNotEmpty()) {
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("📌 Ce jour-là (voir l'onglet Examens)", style = MaterialTheme.typography.titleSmall)
                    dayExams.forEach { Text("• ${it.item.title} · ${it.timeRange()}") }
                }
            }
        }
    }
    val dayCourses = ScheduleEngine.coursesOn(courses, date)
    if (dayCourses.isEmpty()) {
        item {
            EmptyCard(
                if (courses.isEmpty()) "Aucun cours pour ces filtres." else "Aucun cours ce jour-là.",
                if (courses.isEmpty() && !vm.filter.isEmpty()) "Élargis ou réinitialise les filtres." else null,
                action = if (courses.isEmpty() && !vm.filter.isEmpty()) ("Réinitialiser les filtres" to vm::clearFilter) else null
            )
        }
    } else {
        items(dayCourses) { c -> CourseCard(c, c in overlaps, isAdmin, { onEdit(c) }, { onDelete(c) }) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.weekView(
    vm: ScheduleViewModel, courses: List<Course>, exams: List<ExamEntry>, overlaps: Set<Course>,
    isAdmin: Boolean, onEdit: (Course) -> Unit, onDelete: (Course) -> Unit
) {
    val dates = ScheduleEngine.weekDates(vm.selectedDate)
    val today = LocalDate.now()
    item {
        DateNavigator(
            label = "Semaine du ${dates.first().format(shortFmt)} au ${dates.last().format(fullFmt)}",
            onPrev = { vm.shiftDate(-7) }, onNext = { vm.shiftDate(7) }, onToday = vm::goToday
        )
    }
    if (courses.isEmpty()) {
        item {
            EmptyCard(
                "Aucun cours pour ces filtres.", null,
                action = if (!vm.filter.isEmpty()) ("Réinitialiser les filtres" to vm::clearFilter) else null
            )
        }
        return
    }
    dates.forEach { d ->
        val dayCourses = ScheduleEngine.coursesOn(courses, d)
        val dayExams = ScheduleEngine.examsOn(exams, d)
        item {
            Text(
                "${Weekday.of(d).label} ${d.format(shortFmt)}" + if (d == today) " · aujourd'hui" else "",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (d == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
        if (dayExams.isNotEmpty()) item { Text("📌 " + dayExams.joinToString(" · ") { it.item.title }, style = MaterialTheme.typography.bodySmall) }
        if (dayCourses.isEmpty()) item { Text("—", style = MaterialTheme.typography.bodySmall) }
        else items(dayCourses) { c -> CourseCard(c, c in overlaps, isAdmin, { onEdit(c) }, { onDelete(c) }) }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.examsView(
    vm: ScheduleViewModel, exams: List<ExamEntry>, isAdmin: Boolean,
    onEdit: (ExamEntry) -> Unit, onDelete: (ExamEntry) -> Unit
) {
    if (exams.isEmpty()) {
        item {
            EmptyCard(
                "Aucun examen ni événement.",
                if (!vm.filter.isEmpty()) "Ces résultats suivent tes filtres." else null,
                action = if (!vm.filter.isEmpty()) ("Réinitialiser les filtres" to vm::clearFilter) else null
            )
        }
        return
    }
    val (upcoming, past) = ScheduleEngine.splitUpcoming(exams, LocalDate.now())
    if (upcoming.isNotEmpty()) {
        item { Text("À venir", style = MaterialTheme.typography.titleMedium) }
        items(upcoming) { x -> ExamCard(x, isAdmin, { onEdit(x) }, { onDelete(x) }) }
    }
    if (past.isNotEmpty()) {
        item { Text("Passés", style = MaterialTheme.typography.titleMedium) }
        items(past) { x -> ExamCard(x, isAdmin, { onEdit(x) }, { onDelete(x) }) }
    }
}

// --- Composants -----------------------------------------------------------------------------------

@Composable
private fun CenterBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun EmptyCard(title: String, hint: String?, action: Pair<String, () -> Unit>? = null) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            action?.let { (label, run) -> OutlinedButton(onClick = run) { Text(label) } }
        }
    }
}

@Composable
private fun DateNavigator(label: String, onPrev: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Précédent") }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Suivant") }
        TextButton(onClick = onToday) { Text("Aujourd'hui") }
    }
}

private fun audienceLabel(filiere: String, annee: Int, group: String): String {
    val parts = listOfNotNull(
        filiere.trim().takeIf { it.isNotEmpty() },
        annee.takeIf { it > 0 }?.let { "${it}e année" },
        group.trim().takeIf { it.isNotEmpty() }?.let { "Groupe $it" }
    )
    return if (parts.isEmpty()) "Tous publics" else parts.joinToString(" · ")
}

@Composable
private fun DemoBadge() {
    Text(
        "DÉMO",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        modifier = Modifier.background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun CourseCard(c: Course, conflict: Boolean, isAdmin: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val item = c.item
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(c.timeRange(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                if (item.demo) DemoBadge()
            }
            Text(item.course, style = MaterialTheme.typography.titleMedium)
            Text("Enseignant : ${item.teacher.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
            Text("Salle : ${item.room.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
            Text(audienceLabel(item.filiere, item.anneeEtude, item.group), style = MaterialTheme.typography.bodySmall)
            if (conflict) {
                Text("⚠ Chevauche un autre cours de ton emploi du temps", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (isAdmin) {
                Row {
                    TextButton(onClick = onEdit) { Text("Modifier") }
                    TextButton(onClick = onDelete) { Text("Supprimer") }
                }
            }
        }
    }
}

@Composable
private fun ExamCard(x: ExamEntry, isAdmin: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val item = x.item
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    (if (item.type == "EVENEMENT") "📌 Événement" else "📝 Examen"),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                )
                if (item.demo) DemoBadge()
            }
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text("${Weekday.of(x.date).label} ${x.date.format(fullFmt)} · ${x.timeRange()}")
            if (item.room.isNotBlank()) Text("Salle : ${item.room}")
            if (item.description.isNotBlank()) Text(item.description, style = MaterialTheme.typography.bodyMedium)
            Text(audienceLabel(item.filiere, item.anneeEtude, item.group), style = MaterialTheme.typography.bodySmall)
            if (isAdmin) {
                Row {
                    TextButton(onClick = onEdit) { Text("Modifier") }
                    TextButton(onClick = onDelete) { Text("Supprimer") }
                }
            }
        }
    }
}

@Composable
private fun FilterSummary(vm: ScheduleViewModel) {
    val f = vm.filter
    Text(
        if (f.isEmpty()) "Filtre : tous les cours" else "Filtre : " + audienceLabel(f.filiere, f.annee, f.groupe),
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
private fun FilterCard(vm: ScheduleViewModel) {
    val f = vm.filter
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Filtres", style = MaterialTheme.typography.titleSmall)
            Text("Un cours sans filière, année ou groupe renseigné s'affiche pour tout le monde.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                f.filiere, { vm.updateFilter(f.copy(filiere = it)) }, label = { Text("Filière (ex. 3IIR)") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    f.annee.takeIf { it > 0 }?.toString().orEmpty(),
                    { vm.updateFilter(f.copy(annee = it.filter(Char::isDigit).take(1).toIntOrNull() ?: 0)) },
                    label = { Text("Année") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    f.groupe, { vm.updateFilter(f.copy(groupe = it)) }, label = { Text("Groupe") },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            TextButton(onClick = vm::clearFilter) { Text("Réinitialiser (tout afficher)") }
        }
    }
}

@Composable
private fun RemindersCard(enabled: Boolean, lead: Int, onToggle: (Boolean) -> Unit, onLead: (Int) -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Rappels", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Notification avant chaque cours et examen de ton filtre (7 prochains jours). " +
                            "Reprogrammés à chaque ouverture de cet écran ; nécessite l'autorisation de notifications.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            if (enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Avant :")
                    listOf(10, 15, 30, 60).forEach { m ->
                        FilterChip(selected = lead == m, onClick = { onLead(m) }, label = { Text("$m min") })
                    }
                }
            }
        }
    }
}
