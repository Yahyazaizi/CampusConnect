package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.campusconnect.app.data.ChatLimits
import com.campusconnect.app.data.MessagingLogic

/** Discussion privée : messages en temps réel, historique paginé (chargé en remontant), séparateurs de jour. */
@Composable
fun ConversationScreen(vm: ConversationViewModel, onBack: () -> Unit) {
    // Visible : marquer comme lu, et ne pas notifier cette conversation pendant qu'elle est ouverte
    DisposableEffect(vm.conversationId) {
        vm.setActive(true)
        PendingNavigation.activeConversationId = vm.conversationId
        onDispose {
            vm.setActive(false)
            if (PendingNavigation.activeConversationId == vm.conversationId) PendingNavigation.activeConversationId = null
        }
    }

    val me = vm.uid
    val other = vm.conversation?.let { MessagingLogic.otherMember(it, me) }
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val now = System.currentTimeMillis()
    val newestFirst = remember(vm.messages) { vm.messages.asReversed() }

    // Nouveau message : on reste en bas (liste inversée : index 0 = le plus récent)
    LaunchedEffect(vm.messages.lastOrNull()?.id) { if (vm.messages.isNotEmpty()) listState.animateScrollToItem(0) }

    Column(Modifier.fillMaxSize().imePadding()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
            Avatar(other?.name.orEmpty(), other?.photoUrl.orEmpty(), vm.conversation?.let { MessagingLogic.otherUid(it, me) }.orEmpty(), size = 40.dp)
            Text(
                other?.name?.ifBlank { null } ?: "Conversation", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 12.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                vm.loading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                vm.error != null -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Button(onClick = vm::start) { Text("Réessayer") }
                }
                vm.messages.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text("Aucun message pour l'instant. Écris le premier 👋")
                }
                else -> LazyColumn(
                    state = listState, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(newestFirst.size, key = { newestFirst[it].id }) { i ->
                        val m = newestFirst[i]
                        val at = m.createdAt?.toDate()?.time
                        val olderAt = newestFirst.getOrNull(i + 1)?.createdAt?.toDate()?.time
                        Column {
                            // Séparateur au-dessus du premier message de la journée
                            val firstOfDay = if (olderAt != null) !MessagingLogic.sameDay(at ?: olderAt, olderAt) else !vm.hasMore   // plus ancien chargé : on ne sait pas s'il reste des messages du même jour
                            if (at != null && firstOfDay) {
                                Text(
                                    MessagingLogic.dayLabel(at, now), style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Bubble(text = m.text, time = at?.let { MessagingLogic.timeText(it) }.orEmpty(), mine = m.senderId == me)
                        }
                    }
                    if (vm.hasMore) item(key = "older") {
                        Box(Modifier.fillMaxWidth().padding(8.dp), Alignment.Center) {
                            if (vm.loadingOlder) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                            else {
                                LaunchedEffect(Unit) { vm.loadOlder() }   // atteint en remontant : page suivante
                                Button(onClick = vm::loadOlder) { Text("Charger les messages précédents") }
                            }
                        }
                    }
                }
            }
        }

        vm.sendError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall) }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                input, { if (it.length <= ChatLimits.TEXT_MAX) { input = it; vm.clearSendError() } },
                modifier = Modifier.weight(1f), placeholder = { Text("Écrire un message…") }, maxLines = 4
            )
            IconButton(onClick = { if (vm.send(input)) input = "" }, enabled = input.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, "Envoyer")
            }
        }
    }
}

@Composable
private fun Bubble(text: String, time: String, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.End) {
                Text(text)
                if (time.isNotEmpty()) Text(time, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
