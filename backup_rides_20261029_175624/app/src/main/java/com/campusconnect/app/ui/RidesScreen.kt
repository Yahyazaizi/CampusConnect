package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RidesScreen(vm: CampusViewModel, onBack: () -> Unit = {}) {
    val rides by vm.rides.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, "Proposer un trajet")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                    Text("Covoiturage", style = MaterialTheme.typography.headlineSmall)
                }
            }
            if (rides.isEmpty()) item { EmptyState(message = "Aucun trajet proposé pour le moment.") }
            items(rides, key = { it.id }) { r ->
                val free = r.seats - r.passengers.size
                val mine = r.driverId == vm.uid
                val joined = vm.uid in r.passengers
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${r.from} → ${r.to}", style = MaterialTheme.typography.titleMedium)
                        Text("${r.departure} · Conducteur : ${r.driverName}")
                        Text("${free.coerceAtLeast(0)} place(s) libre(s)")
                        Spacer(Modifier.height(8.dp))
                        when {
                            mine -> Text("Ton trajet", style = MaterialTheme.typography.labelMedium)
                            joined -> Text("Réservé ✅", style = MaterialTheme.typography.labelMedium)
                            free > 0 -> Button(onClick = { vm.joinRide(r.id) }) { Text("Réserver") }
                            else -> Text("Complet")
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showDialog) {
        var from by remember { mutableStateOf("") }
        var to by remember { mutableStateOf("") }
        var departure by remember { mutableStateOf("") }
        var seats by remember { mutableStateOf("3") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Proposer un trajet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(from, { from = it }, label = { Text("Départ") }, singleLine = true)
                    OutlinedTextField(to, { to = it }, label = { Text("Arrivée") }, singleLine = true)
                    OutlinedTextField(
                        departure, { departure = it },
                        label = { Text("Quand ? (ex. Lun 08:30)") }, singleLine = true
                    )
                    OutlinedTextField(
                        seats, { seats = it.filter(Char::isDigit).take(1) },
                        label = { Text("Places") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = from.isNotBlank() && to.isNotBlank() && departure.isNotBlank(),
                    onClick = {
                        vm.createRide(from, to, departure, seats.toIntOrNull() ?: 1)
                        showDialog = false
                    }
                ) { Text("Publier") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Annuler") } }
        )
    }
}
