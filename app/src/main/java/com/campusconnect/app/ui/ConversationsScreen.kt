package com.campusconnect.app.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.campusconnect.app.data.MessagingLogic
import com.campusconnect.app.data.Conversation

/** Onglet « Chat » : salon général conservé + conversations privées de l'utilisateur connecté. */
@Composable
fun ConversationsScreen(
    vm: ConversationsViewModel,
    onOpenConversation: (String) -> Unit,
    onOpenGeneral: () -> Unit,
    onNewChat: () -> Unit
) {
    val now = System.currentTimeMillis()
    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewChat,
                icon = { Icon(Icons.Default.Add, null) },
                text = { Text("Nouveau message") }
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Text("Messages", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(16.dp, 16.dp, 16.dp, 8.dp))

            // Salon général (historique conservé) : toujours accessible en tête de liste
            Row(
                Modifier.fillMaxWidth().clickable(onClick = onOpenGeneral).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Groups, null)
                }
                Column(Modifier.padding(start = 12.dp)) {
                    Text("Salon général", style = MaterialTheme.typography.titleMedium)
                    Text("Ouvert à tous les étudiants", style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()

            when {
                vm.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                vm.error != null -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Button(onClick = vm::reload) { Text("Réessayer") }
                }
                vm.conversations.isEmpty() -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Aucune conversation privée", style = MaterialTheme.typography.titleMedium)
                    Text("Appuie sur « Nouveau message » pour écrire à un étudiant.")
                }
                else -> LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
                    items(vm.conversations, key = { it.id }) { c ->
                        ConversationRow(c, vm.uid, now) { onOpenConversation(c.id) }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(c: Conversation, me: String, nowMs: Long, onClick: () -> Unit) {
    val other = MessagingLogic.otherMember(c, me)
    val unread = MessagingLogic.unreadFor(c, me)
    val time = (c.lastMessageAt ?: c.createdAt)?.toDate()?.time?.let { MessagingLogic.listTime(it, nowMs) }.orEmpty()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(other.name, other.photoUrl, MessagingLogic.otherUid(c, me).orEmpty())
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                other.name.ifBlank { "Étudiant" }, style = MaterialTheme.typography.titleMedium,
                fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                MessagingLogic.preview(c, me), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(time, style = MaterialTheme.typography.labelSmall)
            if (unread > 0) Badge { Text(if (unread > 99) "99+" else unread.toString()) }
        }
    }
}

/** Recherche d'un étudiant (annuaire) pour ouvrir ou créer une conversation privée. */
@Composable
fun NewConversationScreen(vm: ConversationsViewModel, onBack: () -> Unit, onOpened: (String) -> Unit) {
    DisposableEffect(Unit) { onDispose { vm.resetSearch() } }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Text("Nouveau message", style = MaterialTheme.typography.titleMedium)
        }
        OutlinedTextField(
            vm.query, vm::onQueryChange, singleLine = true,
            label = { Text("Rechercher un étudiant par nom") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        Column(Modifier.padding(16.dp)) {
            when {
                vm.searchError != null -> Text(vm.searchError.orEmpty(), color = MaterialTheme.colorScheme.error)
                vm.query.isBlank() -> Text("Tape au moins 2 lettres du prénom ou du nom.", style = MaterialTheme.typography.bodySmall)
                vm.searching -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                vm.results.isEmpty() && com.campusconnect.app.data.MessagingLogic.searchPrefix(vm.query) == null ->
                    Text("Encore une lettre…", style = MaterialTheme.typography.bodySmall)
                vm.results.isEmpty() -> Text("Aucun étudiant trouvé.")
            }
        }
        LazyColumn {
            items(vm.results, key = { it.uid }) { u ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !vm.opening) { vm.openWith(u.uid, onOpened) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(u.name, u.photoUrl, u.uid)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(u.name, style = MaterialTheme.typography.titleMedium)
                        val sub = listOfNotNull(u.filiere.takeIf { it.isNotBlank() }, u.anneeEtude.takeIf { it > 0 }?.let { "année $it" }).joinToString(" · ")
                        if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall)
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
