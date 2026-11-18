package com.campusconnect.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.campusconnect.app.data.AssistantContent
import com.campusconnect.app.data.AssistantLang
import com.campusconnect.app.data.AssistantMessage
import com.campusconnect.app.data.AssistantRole
import com.campusconnect.app.data.AssistantStrings
import com.campusconnect.app.data.ChatLogic
import com.campusconnect.app.data.Referral

/** Conversation avec l'assistant. L'interface s'inverse (RTL) quand l'arabe est choisi. */
@Composable
fun AssistantScreen(vm: AssistantViewModel, onBack: () -> Unit = {}) {
    val s = AssistantContent.strings(vm.lang)
    val chats by vm.chats.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    var input by remember { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }

    // Défile jusqu'au dernier élément (message, « je réfléchis… » ou message d'accueil)
    val count = vm.messages.size + (if (vm.thinking) 1 else 0) + (if (vm.messages.isEmpty()) 1 else 0)
    LaunchedEffect(count) {
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    fun send() {
        if (ChatLogic.canSend(input, vm.thinking, vm.cooldownSec)) {
            vm.ask(input)
            input = ""
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides if (vm.lang == AssistantLang.AR) LayoutDirection.Rtl else LayoutDirection.Ltr
    ) {
        Column(Modifier.fillMaxSize().imePadding()) {
            // --- En-tête : titre, langue, historique, nouvelle conversation ---
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
                Text(s.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                FilterChip(
                    selected = vm.lang == AssistantLang.FR,
                    onClick = { vm.setLanguage(AssistantLang.FR) },
                    label = { Text("FR") }
                )
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = vm.lang == AssistantLang.AR,
                    onClick = { vm.setLanguage(AssistantLang.AR) },
                    label = { Text("عربي") }
                )
                IconButton(onClick = { showHistory = true }) { Icon(Icons.Default.History, s.history) }
                IconButton(onClick = { vm.newChat() }) { Icon(Icons.Default.Add, s.newChat) }
            }
            Text(
                s.disclaimer,
                style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            // --- Messages ---
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (vm.messages.isEmpty()) {
                    item { Bubble(AssistantMessage(AssistantRole.ASSISTANT, s.greeting), s) }
                }
                items(vm.messages) { m -> Bubble(m, s) }
                if (vm.thinking) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(s.thinking, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            // --- Erreur (réseau, limite, configuration…) avec réessai quand il a un sens ---
            vm.failure?.let { f ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                ) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        val wait = if (vm.cooldownSec > 0) " (${ChatLogic.waitLabel(vm.cooldownSec, vm.lang)})" else ""
                        Text(
                            f.message + wait,
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content)
                        )
                        if (f.retryable) {
                            TextButton(onClick = { vm.retry() }, enabled = vm.cooldownSec == 0 && !vm.thinking) { Text(s.retry) }
                        }
                        IconButton(onClick = { vm.dismissFailure() }) { Icon(Icons.Default.Close, s.close) }
                    }
                }
            }

            // --- Questions suggérées ---
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                items(AssistantContent.suggestions) { sg ->
                    AssistChip(
                        onClick = { vm.ask(sg.text(vm.lang), sg.topic) },
                        label = { Text(sg.text(vm.lang)) },
                        enabled = !vm.thinking && vm.cooldownSec == 0
                    )
                }
            }

            // --- Saisie ---
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.length <= ChatLogic.MAX_QUESTION) input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(s.placeholder) },
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    supportingText = { Text("${input.length}/${ChatLogic.MAX_QUESTION}") }
                )
                IconButton(onClick = { send() }, enabled = ChatLogic.canSend(input, vm.thinking, vm.cooldownSec)) {
                    Icon(Icons.AutoMirrored.Filled.Send, s.send)
                }
            }
        }

        // --- Historique des conversations ---
        if (showHistory) {
            AlertDialog(
                onDismissRequest = { showHistory = false },
                confirmButton = { TextButton(onClick = { showHistory = false }) { Text(s.close) } },
                title = { Text(s.history) },
                text = {
                    if (chats.isEmpty()) {
                        Text(s.noHistory)
                    } else {
                        LazyColumn {
                            items(chats, key = { it.id }) { c ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = {
                                            vm.openChat(c.id)
                                            showHistory = false
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(c.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { vm.deleteChat(c.id) }) { Icon(Icons.Default.Delete, s.delete) }
                                }
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun Bubble(m: AssistantMessage, s: AssistantStrings) {
    val mine = m.role == AssistantRole.USER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(m.text, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content))
                if (m.sources.isNotEmpty()) {
                    Text(
                        "${s.sources} : ${m.sources.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall.copy(textDirection = TextDirection.Content),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                m.referral?.let { ReferralCard(it, s) }
            }
        }
    }
}

/** Service administratif à contacter quand la réponse n'est pas dans les documents validés. */
@Composable
private fun ReferralCard(r: Referral, s: AssistantStrings) {
    val uri = LocalUriHandler.current
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Column(Modifier.padding(10.dp)) {
            Text(s.contactService, style = MaterialTheme.typography.labelSmall)
            Text(r.name, style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Content))
            listOfNotNull(r.hours, r.location).forEach {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Content))
            }
            Row {
                r.email?.let { mail ->
                    TextButton(onClick = { runCatching { uri.openUri("mailto:$mail") } }) { Text(s.write) }
                }
                r.phone?.let { phone ->
                    TextButton(onClick = { runCatching { uri.openUri("tel:$phone") } }) { Text(s.call) }
                }
            }
        }
    }
}
