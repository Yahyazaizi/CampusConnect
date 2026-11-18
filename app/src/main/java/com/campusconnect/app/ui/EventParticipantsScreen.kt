package com.campusconnect.app.ui

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.ParticipantEngine
import com.campusconnect.app.data.ParticipantFilter

/** Liste des participants d'un événement : inscrits, présents, absents, annulés (lecture admin, vérifiée par les règles). */
@Composable
fun EventParticipantsScreen(vm: EventsViewModel, eventId: String, onBack: () -> Unit) {
    val event = vm.events.firstOrNull { it.id == eventId }
    var filter by remember { mutableStateOf(ParticipantFilter.ALL) }

    LaunchedEffect(eventId) { vm.observeParticipants(eventId) }
    DisposableEffect(eventId) { onDispose { vm.stopParticipants() } }

    val summary = ParticipantEngine.summary(vm.participants)
    val list = ParticipantEngine.filter(vm.participants, filter)

    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp)) {
        BackHeader(event?.title ?: "Participants", onBack)
        Text(
            "Inscrits : ${summary.registered} · Présents : ${summary.present} · Annulés : ${summary.cancelled}",
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ParticipantFilter.entries.forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
            }
        }
        when {
            vm.participantsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            vm.participantsError != null -> Text(vm.participantsError.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
            else -> LazyColumn(
                contentPadding = PaddingValues(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (list.isEmpty()) item { Text("Aucun participant dans cette catégorie.") }
                items(list, key = { it.id }) { p ->
                    val (label, color) = when {
                        ParticipantEngine.isPresent(p) -> "Présent à ${formatHour(p.attendedAt!!.toDate().time)}" to SuccessGreen
                        ParticipantEngine.isActive(p) -> "Absent" to WarningOrange
                        else -> "Annulé" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.userName.ifBlank { "Participant" }, style = MaterialTheme.typography.titleSmall)
                                p.registeredAt?.let {
                                    Text("Inscrit le ${formatEventDate(it.toDate().time)}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            StatusChip(label, color)
                        }
                    }
                }
            }
        }
    }
}
