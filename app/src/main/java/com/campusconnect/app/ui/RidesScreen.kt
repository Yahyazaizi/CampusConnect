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
import com.google.firebase.Timestamp
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun RidesScreen(vm: CampusViewModel, onBack: () -> Unit = {}) {
    val rides by vm.rides.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    val message = vm.rideMessage

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Proposer un trajet")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                    Text("Covoiturage", style = MaterialTheme.typography.headlineSmall)
                }
            }

            if (message != null) {
                item {
                    TextButton(onClick = { vm.clearRideMessage() }) {
                        Text(message)
                    }
                }
            }

            if (rides.isEmpty()) {
                item { EmptyState(message = "Aucun trajet proposé pour le moment.") }
            }

            items(rides, key = { it.id }) { ride ->
                val free = ride.seatsLeft.coerceAtLeast(0)
                val mine = ride.driverId == vm.uid
                val active = ride.status == "OPEN" && free > 0 &&
                    ride.departureAt.toDate().time > System.currentTimeMillis()

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "${ride.fromCity} → ${ride.toCity}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "${ride.departureAt.toDate()} · Conducteur : ${ride.driverName}"
                        )
                        Text("$free place(s) libre(s)")
                        if (ride.contribution > 0) {
                            Text("Contribution : ${ride.contribution} MAD")
                        }

                        Spacer(Modifier.height(8.dp))

                        when {
                            mine -> Text("Ton trajet")
                            !active -> Text("Trajet indisponible ou complet")
                            else -> Button(onClick = { vm.joinRide(ride.id) }) {
                                Text("Demander une place")
                            }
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
        var date by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("") }
        var seats by remember { mutableStateOf("3") }
        var error by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Proposer un trajet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = from, onValueChange = { from = it },
                        label = { Text("Ville de départ") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = to, onValueChange = { to = it },
                        label = { Text("Ville d'arrivée") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = date, onValueChange = { date = it },
                        label = { Text("Date (jj/mm/aaaa)") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = time, onValueChange = { time = it },
                        label = { Text("Heure (HH:mm)") }, singleLine = true
                    )
                    OutlinedTextField(
                        value = seats,
                        onValueChange = { seats = it.filter(Char::isDigit).take(1) },
                        label = { Text("Places disponibles (1 à 8)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    if (error != null) {
                        Text(error!!, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        error = try {
                            val day = LocalDate.parse(
                                date.trim(),
                                DateTimeFormatter.ofPattern("dd/MM/uuuu")
                            )
                            val hour = LocalTime.parse(
                                time.trim(),
                                DateTimeFormatter.ofPattern("HH:mm")
                            )
                            val millis = day.atTime(hour)
                                .atZone(ZoneId.systemDefault())
                                .toInstant().toEpochMilli()
                            val count = seats.toIntOrNull()
                                ?: throw IllegalArgumentException("Nombre de places invalide.")

                            require(from.trim().length in 2..60) {
                                "Ville de départ : 2 à 60 caractères."
                            }
                            require(to.trim().length in 2..60) {
                                "Ville d'arrivée : 2 à 60 caractères."
                            }
                            require(!from.trim().equals(to.trim(), ignoreCase = true)) {
                                "Les villes doivent être différentes."
                            }
                            require(millis > System.currentTimeMillis()) {
                                "La date doit être dans le futur."
                            }
                            require(count in 1..8) {
                                "Le nombre de places doit être entre 1 et 8."
                            }

                            vm.createRide(from, to, millis, count)
                            showDialog = false
                            null
                        } catch (_: Exception) {
                            "Vérifie les villes, la date (jj/mm/aaaa), l'heure (HH:mm) et les places."
                        }
                    }
                ) { Text("Publier") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Annuler") }
            }
        )
    }
}
