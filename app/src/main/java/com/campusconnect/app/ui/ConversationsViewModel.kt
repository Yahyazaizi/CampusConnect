package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.MessagingLogic
import com.campusconnect.app.data.ChatRepository
import com.campusconnect.app.data.Conversation
import com.campusconnect.app.data.DirectoryEntry
import com.campusconnect.app.data.toFrenchMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Liste des conversations + recherche d'un étudiant. Un ViewModel par utilisateur (clé = uid dans MainScaffold). */
class ConversationsViewModel(private val repo: ChatRepository = ChatRepository()) : ViewModel() {

    val uid: String get() = repo.uid

    var conversations by mutableStateOf<List<Conversation>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var skipped by mutableStateOf(0)
        private set
    val totalUnread: Int get() = MessagingLogic.totalUnread(conversations, uid)

    private var listJob: Job? = null

    init { reload() }

    fun reload() {
        listJob?.cancel()
        loading = conversations.isEmpty()
        error = null
        listJob = viewModelScope.launch {
            repo.conversations()
                .catch { e -> error = e.toFrenchMessage(); loading = false }
                .collect { conversations = MessagingLogic.visible(it.items, uid); skipped = it.skipped; loading = false; error = null }
        }
    }

    // --- Nouvelle conversation ---

    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<DirectoryEntry>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set
    var searchError by mutableStateOf<String?>(null)
        private set
    var opening by mutableStateOf(false)
        private set
    private var searchJob: Job? = null

    fun resetSearch() {
        searchJob?.cancel()
        query = ""; results = emptyList(); searching = false; searchError = null
    }

    fun onQueryChange(text: String) {
        query = text
        searchJob?.cancel()
        searchError = null
        val prefix = MessagingLogic.searchPrefix(text)
        if (prefix == null) { results = emptyList(); searching = false; return }
        searching = true
        searchJob = viewModelScope.launch {
            delay(300)   // évite une requête à chaque frappe
            try {
                results = repo.searchDirectory(prefix)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchError = e.toFrenchMessage()
            } finally {
                searching = false
            }
        }
    }

    /** Crée ou ouvre la conversation (serveur) puis appelle [onReady] avec son identifiant. */
    fun openWith(otherUid: String, onReady: (String) -> Unit) {
        if (opening) return
        opening = true
        viewModelScope.launch {
            try {
                onReady(repo.openConversation(otherUid))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                searchError = e.toFrenchMessage()
            } finally {
                opening = false
            }
        }
    }
}
