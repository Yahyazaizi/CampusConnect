package com.campusconnect.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.AdminAccess
import com.campusconnect.app.data.AdminList
import com.campusconnect.app.data.AdminParser
import com.campusconnect.app.data.AdminRow
import com.campusconnect.app.data.AdminSection
import com.campusconnect.app.data.AdminUser
import com.campusconnect.app.data.AuditLabels
import com.campusconnect.app.data.DeleteConfirm
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.RoleRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Espace administrateur, séparé de l'interface étudiante (onglet visible seulement pour un ADMIN).
 * Le masquage est un confort d'affichage : chaque action est revérifiée par le serveur (claim `role` du jeton).
 */
@Composable
fun AdminScreen(vm: AdminViewModel, role: Role, selfUid: String, onBack: () -> Unit, onOpenManage: (String) -> Unit) {
    if (!AdminAccess.canEnter(role)) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Accès refusé", style = MaterialTheme.typography.headlineSmall)
            Text("Cet espace est réservé aux administrateurs.", Modifier.padding(vertical = 8.dp))
            Button(onClick = onBack) { Text("Retour") }
        }
        return
    }
    var sectionName by rememberSaveable { mutableStateOf<String?>(null) }
    val section = sectionName?.let { n -> AdminSection.entries.firstOrNull { it.name == n } }
    val snackbar = remember { SnackbarHostState() }
    val msg = vm.message
    LaunchedEffect(msg) { if (msg != null) { snackbar.showSnackbar(msg); vm.consumeMessage() } }
    BackHandler(enabled = section != null) { sectionName = null }

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (section != null) sectionName = null else onBack() }) { Text("← Retour") }
                Text(section?.title ?: "Espace administrateur", style = MaterialTheme.typography.titleLarge)
            }
            when (section) {
                null -> Hub { sectionName = it.name }
                AdminSection.DASHBOARD -> DashboardSection(vm)
                AdminSection.USERS -> UsersSection(vm, selfUid)
                AdminSection.AUDIT -> AuditSection(vm)
                AdminSection.CONTENT -> ContentSection(vm)
                else -> RowsSection(vm, section, onOpenManage)
            }
        }
    }
}

@Composable
private fun Hub(onOpen: (AdminSection) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(AdminSection.entries.toList()) { s ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(s) }) { Text("${s.emoji}  ${s.title}", Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

private val statSpec = listOf(
    Triple("users", "Utilisateurs", listOf("total" to "Comptes", "admins" to "Administrateurs")),
    Triple("announcements", "Annonces", listOf("total" to "Total", "urgent" to "Urgentes", "expired" to "Expirées")),
    Triple("events", "Événements", listOf("total" to "Total", "upcoming" to "À venir", "registrations" to "Inscriptions")),
    Triple("schedule", "Emploi du temps", listOf("courses" to "Cours", "exams" to "Examens")),
    Triple("rides", "Covoiturage", listOf("total" to "Trajets", "open" to "Ouverts", "full" to "Complets", "completed" to "Terminés", "cancelled" to "Annulés", "pendingRequests" to "Demandes en attente")),
    Triple("content", "Contenus administratifs", listOf("faq" to "Questions", "services" to "Services", "categories" to "Catégories")),
    Triple("audit", "Journal d'audit", listOf("total" to "Entrées", "last7Days" to "7 derniers jours"))
)

@Composable
private fun DashboardSection(vm: AdminViewModel) {
    LaunchedEffect(Unit) { vm.loadDashboard() }
    val d = vm.dashboard
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(enabled = !vm.dashboardLoading, onClick = vm::loadDashboard) { Text("Actualiser") }
                if (vm.dashboardLoading) CircularProgressIndicator(Modifier.padding(4.dp))
                d?.generatedAtMs?.let { Text("Calculé à ${SimpleDateFormat("HH:mm", Locale.FRANCE).format(Date(it))}", style = MaterialTheme.typography.labelMedium) }
            }
        }
        vm.dashboardError?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        if (d == null && !vm.dashboardLoading && vm.dashboardError == null) item { Text("Aucune donnée.") }
        if (d != null) {
            item { Text("Chiffres lus dans la base à l'instant ; « — » = indisponible, jamais une estimation.", style = MaterialTheme.typography.bodySmall) }
            items(statSpec) { (key, title, fields) ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        if (key in d.unavailable || d.sections[key] == null) Text("Indisponible", color = MaterialTheme.colorScheme.error)
                        else fields.forEach { (k, label) -> Text("$label : ${AdminParser.format(d.value(key, k))}") }
                        if (key in d.partial) Text("Valeurs partielles : plafond de lecture atteint.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private val manageRoute = mapOf(
    AdminSection.ANNOUNCEMENTS to "announcements", AdminSection.EVENTS to "events",
    AdminSection.COURSES to "schedule", AdminSection.EXAMS to "schedule"
)

@Composable
private fun RowsSection(vm: AdminViewModel, section: AdminSection, onOpenManage: (String) -> Unit) {
    LaunchedEffect(section) { vm.observe(section) }
    DisposableEffect(section) { onDispose { vm.stopObserving() } }
    var query by remember(section) { mutableStateOf("") }
    var badge by remember(section) { mutableStateOf<String?>(null) }
    var page by remember(section) { mutableIntStateOf(0) }
    var toDelete by remember(section) { mutableStateOf<AdminRow?>(null) }
    val filtered = remember(vm.rows, query, badge) { AdminList.filter(vm.rows, query, badge) }
    val pg = AdminList.page(filtered, page)

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            manageRoute[section]?.let { r -> OutlinedButton(onClick = { onOpenManage(r) }) { Text("Créer / modifier dans l'écran de gestion") } }
            OutlinedTextField(query, { query = it.take(60); page = 0 }, label = { Text("Rechercher") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.horizontalScrollRow(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AdminList.badges(vm.rows).forEach { b -> FilterChip(selected = badge == b, onClick = { badge = if (badge == b) null else b; page = 0 }, label = { Text(b) }) }
            }
        }
        when {
            vm.rowsLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            vm.rowsError != null -> Text(vm.rowsError.orEmpty(), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pg.items.isEmpty()) item { Text(if (vm.rows.isEmpty()) "Aucun élément." else "Aucun résultat pour cette recherche.") }
                items(pg.items, key = { it.id }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.title.ifBlank { r.id }, style = MaterialTheme.typography.titleSmall)
                            if (r.subtitle.isNotBlank()) Text(r.subtitle, style = MaterialTheme.typography.bodySmall)
                            if (r.badge.isNotBlank()) Text(r.badge, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (section == AdminSection.EVENTS) OutlinedButton(enabled = !vm.busy, onClick = { vm.openAttendance(r.id, r.title) }) { Text("Présences") }
                                if (section == AdminSection.RIDES) OutlinedButton(enabled = !vm.busy, onClick = { vm.openRide(r.id) }) { Text("Demandes") }
                                if (section.deletable) OutlinedButton(enabled = !vm.busy, onClick = { toDelete = r }) { Text("Supprimer") }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = pg.page > 0, onClick = { page = pg.page - 1 }) { Text("Précédent") }
            Text("Page ${pg.page + 1}/${pg.pageCount} · ${pg.total}", style = MaterialTheme.typography.labelMedium)
            TextButton(enabled = pg.page + 1 < pg.pageCount, onClick = { page = pg.page + 1 }) { Text("Suivant") }
        }
    }

    toDelete?.let { r ->
        ConfirmDialog("Confirmer la suppression", DeleteConfirm.message(section, r.title), "Supprimer", onConfirm = { vm.delete(section, r.id); toDelete = null }, onDismiss = { toDelete = null })
    }
    vm.attendance?.let { (title, a) ->
        AlertDialog(
            onDismissRequest = vm::clearDetails, title = { Text("Présences : $title") },
            text = {
                Column {
                    Text("Inscrits actifs : ${a.registered}"); Text("Présents : ${a.attended}"); Text("Pas encore pointés : ${(a.registered - a.attended).coerceAtLeast(0)}")
                    Text("Inscriptions annulées : ${a.cancelled}"); Text("Taux de présence : ${AdminParser.percent(a.rate)}")
                    if (a.partial) Text("Lecture plafonnée : chiffres partiels.", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = vm::clearDetails) { Text("Fermer") } }
        )
    }
    vm.rideOverview?.let { o ->
        AlertDialog(
            onDismissRequest = vm::clearDetails, title = { Text(o.title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Statut : ${o.status}")
                    Text("Seuls les noms publics et statuts sont visibles : ni contact, ni point de rendez-vous.", style = MaterialTheme.typography.bodySmall)
                    if (o.requests.isEmpty()) Text("Aucune demande.")
                    o.requests.forEach { (name, status, at) -> Text("• $name : $status" + (at?.let { " (${SimpleDateFormat("dd/MM HH:mm", Locale.FRANCE).format(Date(it))})" } ?: "")) }
                }
            },
            confirmButton = { TextButton(onClick = vm::clearDetails) { Text("Fermer") } }
        )
    }
}

private fun Modifier.horizontalScrollRow(): Modifier = this.fillMaxWidth()

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun UsersSection(vm: AdminViewModel, selfUid: String) {
    LaunchedEffect(Unit) { vm.searchUsers("") }
    var search by remember { mutableStateOf("") }
    var target by remember { mutableStateOf<Pair<AdminUser, Role>?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(search, { search = it.take(60) }, label = { Text("E-mail (début)") }, singleLine = true, modifier = Modifier.weight(1f))
                Button(onClick = { vm.searchUsers(search) }) { Text("OK") }
            }
        }
        vm.usersError?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        if (vm.users.isEmpty() && !vm.usersLoading && vm.usersError == null) item { Text("Aucun utilisateur.") }
        items(vm.users, key = { it.uid }) { u ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(u.name.ifBlank { u.email }, style = MaterialTheme.typography.titleSmall)
                    Text("${u.email}${if (u.filiere.isNotBlank()) " · ${u.filiere}" else ""}", style = MaterialTheme.typography.bodySmall)
                    Text(if (u.role == Role.ADMIN) "Administrateur" else "Étudiant", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    val next = if (u.role == Role.ADMIN) Role.ETUDIANT else Role.ADMIN
                    val problem = RoleRules.validate(selfUid, u.uid, next, u.role)
                    OutlinedButton(enabled = !vm.busy && problem == null, onClick = { target = u to next }) {
                        Text(if (next == Role.ADMIN) "Donner les droits admin" else "Retirer les droits admin")
                    }
                    if (problem != null && u.uid == selfUid) Text(problem, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            if (vm.usersLoading) CircularProgressIndicator()
            else if (vm.usersNext != null) OutlinedButton(onClick = { vm.loadMoreUsers() }) { Text("Charger plus") }
        }
    }
    target?.let { (u, role) ->
        ConfirmDialog("Changer le rôle", RoleRules.confirmation(u.name.ifBlank { u.email }, role), "Confirmer", onConfirm = { vm.setRole(u, role); target = null }, onDismiss = { target = null })
    }
}

@Composable
private fun AuditSection(vm: AdminViewModel) {
    LaunchedEffect(Unit) { vm.loadAudit(reset = true) }
    val fmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        vm.auditError?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        if (vm.audit.isEmpty() && !vm.auditLoading && vm.auditError == null) item { Text("Aucune action enregistrée pour le moment.") }
        items(vm.audit, key = { it.id }) { e ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(AuditLabels.describe(e.action), style = MaterialTheme.typography.titleSmall)
                    Text("${fmt.format(Date(e.atMs))} · admin ${e.actorUid.take(8)}…", style = MaterialTheme.typography.bodySmall)
                    Text("${e.targetType} ${e.targetId.take(24)}", style = MaterialTheme.typography.bodySmall)
                    AuditLabels.detail(e.details).takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
        item {
            if (vm.auditLoading) CircularProgressIndicator()
            else if (vm.auditMore) OutlinedButton(onClick = { vm.loadAudit(reset = false) }) { Text("Charger plus") }
        }
    }
}

private val contentKinds = listOf("faq" to "Questions", "adminService" to "Services", "category" to "Catégories")
private fun collectionOf(kind: String) = when (kind) { "faq" -> "faq"; "adminService" -> "adminServices"; else -> "faqCategories" }

@Composable
private fun ContentSection(vm: AdminViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val kind = contentKinds[tab].first
    LaunchedEffect(kind) { vm.observeContent(kind) }
    DisposableEffect(Unit) { onDispose { vm.stopObserving() } }
    var query by remember(kind) { mutableStateOf("") }
    var page by remember(kind) { mutableIntStateOf(0) }
    var editing by remember(kind) { mutableStateOf<AdminRow?>(null) }
    var creating by remember(kind) { mutableStateOf(false) }
    var toDelete by remember(kind) { mutableStateOf<AdminRow?>(null) }
    val pg = AdminList.page(AdminList.filter(vm.rows, query, null), page)

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) { contentKinds.forEachIndexed { i, (_, t) -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) } }
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it.take(60); page = 0 }, label = { Text("Rechercher") }, singleLine = true, modifier = Modifier.weight(1f))
            Button(onClick = { creating = true }) { Text("+ Ajouter") }
        }
        when {
            vm.rowsLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            vm.rowsError != null -> Text(vm.rowsError.orEmpty(), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error)
            else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (pg.items.isEmpty()) item { Text(if (vm.rows.isEmpty()) "Aucun élément. Ajoute le premier avec « + Ajouter »." else "Aucun résultat.") }
                items(pg.items, key = { it.id }) { r ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(r.title.ifBlank { r.id }, style = MaterialTheme.typography.titleSmall)
                            if (r.subtitle.isNotBlank()) Text(r.subtitle, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(enabled = !vm.busy, onClick = { editing = r }) { Text("Modifier") }
                                OutlinedButton(enabled = !vm.busy, onClick = { toDelete = r }) { Text("Supprimer") }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(enabled = pg.page > 0, onClick = { page = pg.page - 1 }) { Text("Précédent") }
            Text("Page ${pg.page + 1}/${pg.pageCount} · ${pg.total}", style = MaterialTheme.typography.labelMedium)
            TextButton(enabled = pg.page + 1 < pg.pageCount, onClick = { page = pg.page + 1 }) { Text("Suivant") }
        }
    }
    if (creating) ContentForm(kind, null, vm, onDismiss = { creating = false })
    editing?.let { r -> ContentForm(kind, r, vm, onDismiss = { editing = null }) }
    toDelete?.let { r ->
        ConfirmDialog("Confirmer la suppression", "Supprimer définitivement « ${r.title.take(60)} » ? Cette action est enregistrée dans le journal.", "Supprimer",
            onConfirm = { vm.deleteContent(collectionOf(kind), r.id); toDelete = null }, onDismiss = { toDelete = null })
    }
}

@Composable
private fun ContentForm(kind: String, row: AdminRow?, vm: AdminViewModel, onDismiss: () -> Unit) {
    val editing = row != null
    var a by remember { mutableStateOf(row?.title.orEmpty()) }   // question / nom
    var b by remember { mutableStateOf("") }                     // réponse / nom arabe / ordre
    var c by remember { mutableStateOf("") }                     // thème / e-mail
    var d by remember { mutableStateOf("") }                     // téléphone
    var e by remember { mutableStateOf("") }                     // horaires
    var f by remember { mutableStateOf("") }                     // lieu
    var g by remember { mutableStateOf("") }                     // thèmes (virgules)
    val labels = when (kind) {
        "faq" -> listOf("Question", "Réponse (obligatoire)", "Thème (inscription, examens…)")
        "adminService" -> listOf("Nom du service", "Nom en arabe", "E-mail du service", "Téléphone du service", "Horaires", "Lieu", "Thèmes (séparés par des virgules)")
        else -> listOf("Nom de la catégorie", "Ordre (0 à 999)")
    }
    val values = listOf(a, b, c, d, e, f, g)
    val setters = listOf<(String) -> Unit>({ a = it }, { b = it }, { c = it }, { d = it }, { e = it }, { f = it }, { g = it })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing) "Modifier" else "Ajouter") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                labels.forEachIndexed { i, l -> OutlinedTextField(values[i], { setters[i](it.take(if (kind == "faq" && i == 1) 2000 else 300)) }, label = { Text(l) }, modifier = Modifier.fillMaxWidth()) }
                if (editing && kind == "adminService") Text("Les champs laissés vides conservent leur valeur actuelle.", style = MaterialTheme.typography.bodySmall)
                if (editing && kind == "faq") Text("Ressaisis la réponse : elle est obligatoire à chaque enregistrement.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(enabled = !vm.busy && a.isNotBlank(), onClick = {
                val data: Map<String, Any?> = when (kind) {
                    "faq" -> mapOf("question" to a, "answer" to b, "topic" to c.ifBlank { null })
                    "adminService" -> mapOf("name" to a, "nameAr" to b, "email" to c, "phone" to d, "hours" to e, "location" to f, "topics" to g.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                    else -> mapOf("name" to a, "order" to (b.trim().toIntOrNull() ?: 0))
                }
                vm.save(kind, row?.id, data, onDismiss)
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
