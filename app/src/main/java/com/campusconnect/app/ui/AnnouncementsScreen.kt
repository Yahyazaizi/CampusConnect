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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.Announcement
import com.campusconnect.app.data.AnnouncementCategory
import com.campusconnect.app.data.AnnouncementEngine
import com.campusconnect.app.data.AnnouncementForm
import com.campusconnect.app.data.AnnouncementMode
import com.campusconnect.app.data.AnnouncementPriority
import com.campusconnect.app.data.AnnouncementState
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.Role
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatDate(a: Announcement): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(a.createdAt.toDate())

@Composable
fun AnnouncementsScreen(vm: AnnouncementsViewModel, role: Role, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val isAdmin = Permissions.has(role, Permission.PUBLISH_ANNOUNCEMENT)   // affichage seulement ; les règles décident
    val query = vm.query
    val now = System.currentTimeMillis()
    val visible = vm.visible(isAdmin)
    val urgent = if (query.isDefault()) vm.urgent() else emptyList()
    val urgentIds = urgent.map { it.id }.toSet()
    val listState = rememberLazyListState()
    var formState by remember { mutableStateOf<AnnouncementForm?>(null) }

    // Chargement progressif : quand la fin de la liste est visible, on charge la page suivante
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, vm.items.size, vm.hasMore) {
        if (nearEnd && vm.hasMore) vm.loadMore()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                Text("Annonces", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::refresh) { Text("Actualiser") }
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

        if (isAdmin) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { formState = AnnouncementForm() }) { Text("+ Annonce") }
                    Text("Afficher les expirées", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Switch(checked = vm.showExpired, onCheckedChange = { vm.showExpired = it })
                }
            }
        }

        item {
            OutlinedTextField(
                value = query.text,
                onValueChange = { vm.updateQuery(query.copy(text = it)) },
                label = { Text("Rechercher (titre, contenu, auteur)") },
                singleLine = true,
                trailingIcon = if (query.text.isNotEmpty()) {
                    { TextButton(onClick = { vm.updateQuery(query.copy(text = "")) }) { Text("Effacer") } }
                } else null,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = query.category == null, onClick = { vm.updateQuery(query.copy(category = null)) }, label = { Text("Toutes catégories") })
                AnnouncementCategory.entries.forEach { c ->
                    FilterChip(selected = query.category == c, onClick = { vm.updateQuery(query.copy(category = c)) }, label = { Text(c.label) })
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AnnouncementMode.entries.forEach { m ->
                    val label = if (m == AnnouncementMode.UNREAD && vm.unreadCount > 0) "${m.label} (${vm.unreadCount})" else m.label
                    FilterChip(selected = query.mode == m, onClick = { vm.updateQuery(query.copy(mode = m)) }, label = { Text(label) })
                }
                if (vm.unreadCount > 0) TextButton(onClick = vm::markAllRead) { Text("Tout lire") }
            }
        }

        when {
            vm.loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }

            vm.error != null && vm.items.isEmpty() -> item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Impossible de charger les annonces", style = MaterialTheme.typography.titleSmall)
                        Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Button(onClick = vm::refresh) { Text("Réessayer") }
                    }
                }
            }

            else -> {
                if (vm.skipped > 0) item { Text("⚠ ${vm.skipped} annonce(s) illisible(s) ignorée(s).", style = MaterialTheme.typography.bodySmall) }

                if (urgent.isNotEmpty()) {
                    item { Text("🚨 Urgentes", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error) }
                    items(urgent, key = { "u_" + it.id }) { a ->
                        AnnouncementCard(a, vm.states[a.id], now, urgentStyle = true, onOpen = { onOpen(a.id) }, onFavorite = { vm.toggleFavorite(a.id) })
                    }
                    item { Text("Toutes les annonces", style = MaterialTheme.typography.titleMedium) }
                }

                val rest = visible.filter { it.id !in urgentIds }
                if (visible.isEmpty()) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    if (query.isDefault()) "Aucune annonce pour le moment." else "Aucune annonce ne correspond.",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                if (!query.isDefault()) {
                                    Text(
                                        if (vm.hasMore) "La recherche porte sur les annonces déjà chargées ; d'autres pages sont en cours de chargement."
                                        else "Essaie d'autres mots ou d'autres filtres.",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    OutlinedButton(onClick = { vm.updateQuery(com.campusconnect.app.data.AnnouncementQuery()) }) { Text("Réinitialiser") }
                                }
                            }
                        }
                    }
                } else {
                    items(rest, key = { it.id }) { a ->
                        AnnouncementCard(a, vm.states[a.id], now, urgentStyle = false, onOpen = { onOpen(a.id) }, onFavorite = { vm.toggleFavorite(a.id) })
                    }
                }

                if (vm.error != null) {
                    item { Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error) }
                    item { OutlinedButton(onClick = vm::refresh) { Text("Réessayer") } }
                }
                if (vm.loadingMore) item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) } }
                else if (vm.hasMore) item { OutlinedButton(onClick = vm::loadMore, modifier = Modifier.fillMaxWidth()) { Text("Charger plus d'annonces") } }
                else if (vm.items.isNotEmpty()) item { Text("Fin des annonces.", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }

    formState?.let { initial ->
        AnnouncementDialog(
            initial = initial, busy = vm.busy, onDismiss = { formState = null },
            onSave = { f -> vm.save(f, role) { formState = null } }
        )
    }
}

@Composable
private fun AnnouncementCard(
    a: Announcement, state: AnnouncementState?, nowMillis: Long, urgentStyle: Boolean,
    onOpen: () -> Unit, onFavorite: () -> Unit
) {
    val unread = state?.read != true
    val priority = AnnouncementPriority.from(a.priority)
    val expired = AnnouncementEngine.isExpired(a, nowMillis)
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        colors = if (urgentStyle) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer) else CardDefaults.cardColors()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (unread) Text("●", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    Text(
                        AnnouncementCategory.from(a.category).label,
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary
                    )
                    if (priority != AnnouncementPriority.NORMALE) {
                        Text(
                            if (priority == AnnouncementPriority.URGENTE) "URGENTE" else "IMPORTANTE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold
                        )
                    }
                    if (expired) Text("EXPIRÉE", style = MaterialTheme.typography.labelSmall)
                }
                Text(
                    a.title, style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    AnnouncementEngine.snippet(a.body), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3, overflow = TextOverflow.Ellipsis
                )
                Text(
                    formatDate(a) + if (a.authorName.isNotBlank()) " · ${a.authorName}" else "",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onFavorite) {
                val fav = state?.favorite == true
                Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, if (fav) "Retirer des favoris" else "Ajouter aux favoris")
            }
        }
    }
}

// --- Détail --------------------------------------------------------------------------------------

@Composable
fun AnnouncementDetailScreen(vm: AnnouncementsViewModel, id: String, role: Role, onBack: () -> Unit) {
    val isAdmin = Permissions.has(role, Permission.PUBLISH_ANNOUNCEMENT)
    val a = vm.find(id)
    var formState by remember { mutableStateOf<AnnouncementForm?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(id) { vm.ensureLoaded(id) }
    // L'ouverture du détail marque l'annonce comme lue
    LaunchedEffect(a?.id) { if (a != null && vm.states[id]?.read != true) vm.setRead(id, true) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text("Annonce", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            if (a != null) {
                val fav = vm.states[id]?.favorite == true
                IconButton(onClick = { vm.toggleFavorite(id) }) {
                    Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, if (fav) "Retirer des favoris" else "Ajouter aux favoris")
                }
            }
        }

        vm.adminMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

        if (a == null) {
            if (vm.isMissing(id)) Text("Cette annonce n'existe plus.")
            else Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }

        val priority = AnnouncementPriority.from(a.priority)
        val expired = AnnouncementEngine.isExpired(a, System.currentTimeMillis())
        val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE) }

        Column(Modifier.weight(1f).verticalScrollCompat(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(AnnouncementCategory.from(a.category).label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                if (priority != AnnouncementPriority.NORMALE) {
                    Text(priority.label.uppercase(Locale.FRANCE), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
                if (expired) Text("EXPIRÉE", style = MaterialTheme.typography.labelLarge)
            }
            Text(a.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                "Publiée le ${formatDate(a)}" + if (a.authorName.isNotBlank()) " par ${a.authorName}" else "",
                style = MaterialTheme.typography.bodySmall
            )
            a.updatedAt?.let { Text("Modifiée le ${dateFmt.format(it.toDate())}", style = MaterialTheme.typography.bodySmall) }
            a.expiresAt?.let { Text("Valable jusqu'au ${dateFmt.format(Date(it.toDate().time - 1))}", style = MaterialTheme.typography.bodySmall) }
            Text(a.body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 8.dp))
        }

        OutlinedButton(onClick = { vm.setRead(id, false) }) { Text("Marquer comme non lue") }
        if (isAdmin) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    formState = AnnouncementForm(
                        id = a.id, title = a.title, body = a.body,
                        category = AnnouncementCategory.from(a.category).name,
                        priority = AnnouncementPriority.from(a.priority).name,
                        expires = a.expiresAt?.let { java.time.Instant.ofEpochMilli(it.toDate().time - 1).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() }.orEmpty()
                    )
                }) { Text("Modifier") }
                OutlinedButton(onClick = { confirmDelete = true }) { Text("Supprimer") }
            }
        }
    }

    formState?.let { initial ->
        AnnouncementDialog(initial, vm.busy, onDismiss = { formState = null }, onSave = { f -> vm.save(f, role) { formState = null } })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Supprimer cette annonce ?") },
            text = { Text("Elle disparaîtra pour tous les étudiants. Cette action est définitive.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(id, role) { onBack() } }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annuler") } }
        )
    }
}

@Composable
private fun Modifier.verticalScrollCompat(): Modifier =
    this.then(Modifier.verticalScroll(rememberScrollState()))

// --- Formulaire administrateur ---------------------------------------------------------------------

@Composable
fun AnnouncementDialog(initial: AnnouncementForm, busy: Boolean, onDismiss: () -> Unit, onSave: (AnnouncementForm) -> com.campusconnect.app.data.FieldErrors) {
    var form by remember { mutableStateOf(initial) }
    var errors by remember { mutableStateOf<com.campusconnect.app.data.FieldErrors>(emptyMap()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Publier une annonce" else "Modifier l'annonce") },
        text = {
            Column(Modifier.verticalScrollCompat(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    form.title, { form = form.copy(title = it) }, label = { Text("Titre") }, singleLine = true,
                    isError = errors[com.campusconnect.app.data.AF.TITLE] != null,
                    supportingText = errors[com.campusconnect.app.data.AF.TITLE]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    form.body, { form = form.copy(body = it) }, label = { Text("Contenu") }, minLines = 4,
                    isError = errors[com.campusconnect.app.data.AF.BODY] != null,
                    supportingText = errors[com.campusconnect.app.data.AF.BODY]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Catégorie", style = MaterialTheme.typography.labelMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnouncementCategory.entries.forEach { c ->
                        FilterChip(selected = form.category == c.name, onClick = { form = form.copy(category = c.name) }, label = { Text(c.label) })
                    }
                }
                Text("Priorité", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnnouncementPriority.entries.forEach { p ->
                        FilterChip(selected = form.priority == p.name, onClick = { form = form.copy(priority = p.name) }, label = { Text(p.label) })
                    }
                }
                OutlinedTextField(
                    form.expires, { form = form.copy(expires = it) }, label = { Text("Expire le (2026-12-31, vide = jamais)") }, singleLine = true,
                    isError = errors[com.campusconnect.app.data.AF.EXPIRES] != null,
                    supportingText = errors[com.campusconnect.app.data.AF.EXPIRES]?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial.id.isBlank()) {
                    Text("Une notification est envoyée automatiquement à la publication.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy, onClick = { errors = onSave(form) }) { Text(if (initial.id.isBlank()) "Publier" else "Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
