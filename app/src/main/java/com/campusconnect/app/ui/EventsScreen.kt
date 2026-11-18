package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Tab as TabItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.Event
import com.campusconnect.app.data.EventEngine
import com.campusconnect.app.data.EventFields
import com.campusconnect.app.data.EventPhase
import com.campusconnect.app.data.EventRegistration
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.RegistrationStatus
import com.campusconnect.app.data.Role

private val TAB_TITLES = listOf("À venir", "Passés", "Mes inscriptions")

/** Liste des événements : à venir (et en cours), passés, et historique personnel des inscriptions / présences. */
@Composable
fun EventsScreen(vm: EventsViewModel, role: Role, onOpen: (String) -> Unit) {
    val isAdmin = Permissions.has(role, Permission.MANAGE_EVENTS)   // affichage seulement ; les règles décident
    val now by rememberNow()
    var tab by rememberSaveable { mutableStateOf(0) }
    var showCreate by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { vm.clearMessage() } }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Événements", style = MaterialTheme.typography.headlineSmall)
            if (isAdmin) {
                TextButton(onClick = { vm.clearCreateState(); showCreate = true }) { Text("+ Événement") }
            }
        }
        TabRow(selectedTabIndex = tab) {
            TAB_TITLES.forEachIndexed { i, title ->
                TabItem(
                    selected = tab == i, onClick = { tab = i },
                    text = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
        vm.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(16.dp, 8.dp, 16.dp, 0.dp))
        }

        when {
            vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.error != null -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                Button(onClick = vm::start, modifier = Modifier.padding(top = 12.dp)) { Text("Réessayer") }
            }
            tab == 2 -> HistoryList(vm, now, onOpen)
            else -> {
                val list = if (tab == 0) EventEngine.upcoming(vm.events, now) else EventEngine.past(vm.events, now)
                EventList(
                    list, vm.registrations, now, onOpen,
                    empty = if (tab == 0) "Aucun événement à venir." else "Aucun événement passé."
                )
            }
        }
    }

    if (showCreate) CreateEventDialog(vm, onDismiss = { showCreate = false })
}

@Composable
private fun EventList(
    list: List<Event>, registrations: Map<String, EventRegistration>, now: Long,
    onOpen: (String) -> Unit, empty: String
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (list.isEmpty()) item { Text(empty) }
        items(list, key = { it.id }) { e -> EventCard(e, registrations[e.id], now) { onOpen(e.id) } }
    }
}

@Composable
private fun EventCard(e: Event, reg: EventRegistration?, now: Long, onClick: () -> Unit) {
    val badge: Pair<String, Color>? = when {
        EventEngine.hasAttended(reg) -> "Présent" to SuccessGreen
        EventEngine.isRegistered(reg) -> "Inscrit" to SuccessGreen
        EventEngine.phase(e, now) == EventPhase.PAST -> "Terminé" to MaterialTheme.colorScheme.onSurfaceVariant
        EventEngine.isFull(e) -> "Complet" to MaterialTheme.colorScheme.error
        EventEngine.phase(e, now) == EventPhase.ONGOING -> "En cours" to WarningOrange
        else -> null
    }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(e.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                badge?.let { (text, color) -> StatusChip(text, color) }
            }
            Text(formatEventDate(EventEngine.startMillis(e)))
            if (e.location.isNotBlank()) Text("📍 ${e.location}")
            val left = EventEngine.seatsLeft(e)
            Text(
                EventEngine.capacityLabel(e) + if (left != null) " · $left place(s) libre(s)" else "",
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun HistoryList(vm: EventsViewModel, now: Long, onOpen: (String) -> Unit) {
    val items = vm.registrations.values.sortedByDescending { it.registeredAt?.toDate()?.time ?: 0L }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (items.isEmpty()) item { Text("Tu ne t'es encore inscrit à aucun événement.") }
        items(items, key = { it.id }) { r ->
            val live = vm.events.firstOrNull { it.id == r.id }
            val end = live?.let { EventEngine.endMillis(it) } ?: EventEngine.registrationEndMillis(r)
            val label = EventEngine.historyLabel(r, end, now)
            val color = when (label) {
                "Présent" -> SuccessGreen
                "Absent" -> MaterialTheme.colorScheme.error
                "Inscrit" -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Card(
                onClick = { if (live != null) onOpen(r.id) },
                enabled = live != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(r.eventTitle.ifBlank { "Événement" }, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        StatusChip(label, color)
                    }
                    r.eventDate?.let { Text(formatEventDate(it.toDate().time)) }
                    if (r.eventLocation.isNotBlank()) Text("📍 ${r.eventLocation}")
                    r.attendedAt?.takeIf { r.status == RegistrationStatus.REGISTERED }?.let {
                        Text("Pointé à ${formatHour(it.toDate().time)}", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateEventDialog(vm: EventsViewModel, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var capacity by remember { mutableStateOf("50") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var duration by remember { mutableStateOf("120") }
    val errors = vm.createErrors

    @Composable
    fun field(
        label: String, value: String, key: String, onChange: (String) -> Unit,
        keyboard: KeyboardType = KeyboardType.Text, singleLine: Boolean = true
    ) {
        OutlinedTextField(
            value = value, onValueChange = onChange, label = { Text(label) },
            singleLine = singleLine, isError = errors[key] != null,
            supportingText = { errors[key]?.let { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            modifier = Modifier.fillMaxWidth()
        )
    }

    AlertDialog(
        onDismissRequest = { if (!vm.creating) onDismiss() },
        title = { Text("Nouvel événement") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                field("Titre", title, EventFields.TITLE, { title = it })
                field("Lieu", location, EventFields.LOCATION, { location = it })
                field("Description (facultative)", description, EventFields.DESCRIPTION, { description = it }, singleLine = false)
                field("Capacité (places)", capacity, EventFields.CAPACITY, { capacity = it.filter(Char::isDigit).take(5) }, KeyboardType.Number)
                field("Date (jj/mm/aaaa)", date, EventFields.DATE, { date = it.take(10) })
                field("Heure de début (hh:mm)", time, EventFields.TIME, { time = it.take(5) })
                field("Durée (minutes)", duration, EventFields.DURATION, { duration = it.filter(Char::isDigit).take(4) }, KeyboardType.Number)
                vm.createError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    "Tu seras l'organisateur : toi seul pourras pointer les présences.",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !vm.creating,
                onClick = { vm.createEvent(title, description, location, capacity, date, time, duration, onCreated = onDismiss) }
            ) {
                if (vm.creating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Créer")
            }
        },
        dismissButton = { TextButton(enabled = !vm.creating, onClick = onDismiss) { Text("Annuler") } }
    )
}
