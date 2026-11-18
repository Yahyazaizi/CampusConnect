package com.campusconnect.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import com.campusconnect.app.data.EventEngine
import com.campusconnect.app.data.EventPhase
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.Role

/** Détail d'un événement : infos, inscription / annulation, QR code personnel, accès organisateur. */
@Composable
fun EventDetailScreen(
    vm: EventsViewModel,
    eventId: String,
    role: Role,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onParticipants: () -> Unit
) {
    val event = vm.events.firstOrNull { it.id == eventId }
    val reg = vm.registrations[eventId]
    val now by rememberNow()
    val isAdmin = Permissions.has(role, Permission.MANAGE_EVENTS)   // affichage seulement ; le serveur décide
    var confirmCancel by remember { mutableStateOf(false) }

    // Le QR et les messages ne survivent pas à l'écran
    LaunchedEffect(eventId) { vm.clearMessage(); vm.clearQr() }
    DisposableEffect(eventId) { onDispose { vm.clearQr(); vm.clearMessage() } }

    // Dès que l'organisateur a pointé l'étudiant, son QR est caduc : on le ferme
    val attended = EventEngine.hasAttended(reg)
    LaunchedEffect(attended) { if (attended && vm.qr !is QrState.Idle) vm.clearQr() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(event?.title ?: "Événement", onBack)

        if (event == null) {
            if (vm.loading) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            else Text("Événement introuvable ou supprimé.")
            return@Column
        }

        val phase = EventEngine.phase(event, now)
        val busy = vm.busyEventId == eventId

        // --- Informations ---
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(
                    phase.label,
                    when (phase) {
                        EventPhase.UPCOMING -> MaterialTheme.colorScheme.primary
                        EventPhase.ONGOING -> WarningOrange
                        EventPhase.PAST -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Text("🗓️ ${formatEventDate(EventEngine.startMillis(event))} → ${formatHour(EventEngine.endMillis(event))}")
                if (event.location.isNotBlank()) Text("📍 ${event.location}")
                Text("👤 Organisateur : ${event.organizerName.ifBlank { "non renseigné" }}")
                Text(EventEngine.capacityLabel(event), style = MaterialTheme.typography.titleSmall)
                event.capacity?.let { cap ->
                    LinearProgressIndicator(
                        progress = { (event.registeredCount.toFloat() / cap).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        if (EventEngine.isFull(event)) "Complet" else "${EventEngine.seatsLeft(event)} place(s) libre(s)",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
        if (event.description.isNotBlank()) Text(event.description)

        // --- Mon inscription ---
        HorizontalDivider()
        Text("Mon inscription", style = MaterialTheme.typography.titleMedium)
        when {
            attended -> Text("✅ Ta présence est enregistrée.", color = SuccessGreen, style = MaterialTheme.typography.titleSmall)
            EventEngine.isRegistered(reg) -> {
                Text("Tu es inscrit(e).", color = SuccessGreen, style = MaterialTheme.typography.titleSmall)
                if (EventEngine.canShowQr(event, reg, now)) {
                    Button(onClick = { vm.loadQr(eventId) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Afficher mon QR code")
                    }
                }
                if (EventEngine.canCancel(event, reg, now)) {
                    OutlinedButton(onClick = { confirmCancel = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Annuler mon inscription")
                    }
                } else {
                    Text("L'annulation n'est plus possible.", style = MaterialTheme.typography.labelMedium)
                }
            }
            else -> {
                val reason = EventEngine.registerBlockReason(event, reg, now)
                if (reason == null) {
                    Button(onClick = { vm.register(eventId) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                        if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("S'inscrire")
                    }
                } else {
                    Text(reason, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        vm.message?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
        }

        // --- Espace organisateur ---
        if (isAdmin) {
            HorizontalDivider()
            Text("Espace organisateur", style = MaterialTheme.typography.titleMedium)
            when {
                event.organizerId.isBlank() ->
                    Text("Cet ancien événement n'a pas d'organisateur : le pointage n'est pas disponible (voir scripts/migrate-events.js).")
                EventEngine.isOrganizer(event, vm.uid) -> {
                    val open = EventEngine.isCheckInOpen(event, now)
                    Button(onClick = onScan, enabled = open, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.QrCodeScanner, null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Scanner les présences")
                    }
                    if (!open) {
                        Text(
                            "Pointage ouvert de ${formatEventDate(EventEngine.checkInOpensAt(event))} à ${formatEventDate(EventEngine.checkInClosesAt(event))}.",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                else -> Text("Seul l'organisateur (${event.organizerName.ifBlank { "?" }}) peut pointer les présences.")
            }
            OutlinedButton(onClick = onParticipants, modifier = Modifier.fillMaxWidth()) {
                Text("Participants (${event.registeredCount})")
            }
        }
        Spacer(Modifier.height(24.dp))

        if (confirmCancel) {
            AlertDialog(
                onDismissRequest = { confirmCancel = false },
                title = { Text("Annuler l'inscription ?") },
                text = { Text("Ta place sera libérée et ton QR code ne sera plus valable.") },
                confirmButton = {
                    TextButton(onClick = { confirmCancel = false; vm.cancelRegistration(eventId) }) { Text("Annuler l'inscription") }
                },
                dismissButton = { TextButton(onClick = { confirmCancel = false }) { Text("Garder ma place") } }
            )
        }
    }

    // --- QR code (fenêtre sécurisée : pas de capture d'écran possible) ---
    if (vm.qr !is QrState.Idle) {
        AlertDialog(
            onDismissRequest = vm::clearQr,
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = { Text("Mon QR code") },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when (val s = vm.qr) {
                        QrState.Idle -> Unit
                        QrState.Loading -> CircularProgressIndicator()
                        is QrState.Ready -> {
                            val bitmap = remember(s.payload) { qrBitmap(s.payload).asImageBitmap() }
                            Surface(color = Color.White, shape = MaterialTheme.shapes.medium) {
                                Image(
                                    bitmap = bitmap, contentDescription = "QR code de présence",
                                    modifier = Modifier.fillMaxWidth().aspectRatio(1f).padding(8.dp)
                                )
                            }
                            Text(
                                "Présente ce code à l'organisateur. Il change à chaque ouverture : une ancienne capture ne fonctionne plus, et il ne sert qu'une fois.",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        is QrState.Failed -> Text(s.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = vm::clearQr) { Text("Fermer") } }
        )
    }
}
