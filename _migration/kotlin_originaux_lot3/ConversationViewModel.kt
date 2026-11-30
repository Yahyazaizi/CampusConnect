package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.ChatLimits
import com.campusconnect.app.data.MessagingLogic
import com.campusconnect.app.data.ChatRepository
import com.campusconnect.app.data.Conversation
import com.campusconnect.app.data.PrivateMessage
import com.campusconnect.app.data.toFrenchMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/** Une discussion : messages en temps réel (dernière page) + historique paginé vers le passé. */
class ConversationViewModel(
    val conversationId: String,
    private val repo: ChatRepository = ChatRepository()
) : ViewModel() {

    val uid: String get() = repo.uid

    var conversation by mutableStateOf<Conversation?>(null)
        private set
    var messages by mutableStateOf<List<PrivateMessage>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var loadingOlder by mutableStateOf(false)
        private set
    var sendError by mutableStateOf<String?>(null)
        private set

    private var active = false
    private var marking = false
    private var firstSnapshot = true
    private var jobs: List<Job> = emptyList()

    init { start() }

    fun start() {
        jobs.forEach { it.cancel() }
        loading = messages.isEmpty()
        error = null
        firstSnapshot = messages.isEmpty()
        jobs = listOf(
            viewModelScope.launch {
                repo.conversation(conversationId)
                    .catch { e -> error = e.toFrenchMessage(); loading = false }
                    .collect { conversation = it; markReadIfNeeded() }
            },
            viewModelScope.launch {
                repo.latestMessages(conversationId)
                    .catch { e -> error = e.toFrenchMessage(); loading = false }
                    .collect {
                        // Fusion cumulative : les messages plus anciens déjà chargés ne disparaissent jamais.
                        messages = MessagingLogic.merge(messages, it.items)
                        if (firstSnapshot) { hasMore = it.items.size >= ChatLimits.PAGE_SIZE; firstSnapshot = false }
                        loading = false; error = null
                        markReadIfNeeded()
                    }
            }
        )
    }

    /** L'écran est visible : les messages reçus sont marqués comme lus. */
    fun setActive(value: Boolean) {
        active = value
        if (value) markReadIfNeeded()
    }

    private fun markReadIfNeeded() {
        val c = conversation ?: return
        if (!active || marking || MessagingLogic.unreadFor(c, uid) == 0) return
        marking = true
        viewModelScope.launch {
            try { repo.markRead(conversationId) } catch (e: CancellationException) { throw e } catch (_: Exception) { /* réessayé au prochain message */ }
            finally { marking = false }
        }
    }

    fun loadOlder() {
        if (!hasMore || loadingOlder || loading) return
        val oldest = messages.firstOrNull { it.createdAt != null } ?: return
        loadingOlder = true
        viewModelScope.launch {
            try {
                val page = repo.olderMessages(conversationId, oldest)
                messages = MessagingLogic.merge(messages, page.items)
                hasMore = page.hasMore
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                sendError = e.toFrenchMessage()
                hasMore = false   // évite une boucle ; « Réessayer » relance tout
            } finally {
                loadingOlder = false
            }
        }
    }

    /** Retourne true si le texte a été accepté (le champ de saisie peut alors être vidé). */
    fun send(text: String): Boolean {
        val clean = MessagingLogic.cleanText(text)
        if (clean == null) {
            if (text.trim().length > ChatLimits.TEXT_MAX) sendError = "Message trop long (${ChatLimits.TEXT_MAX} caractères maximum)."
            return false
        }
        sendError = null
        repo.send(conversationId, clean) { sendError = it.toFrenchMessage() }
        return true
    }

    fun clearSendError() { sendError = null }
}
