package com.campusconnect.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.AiRepository
import com.campusconnect.app.data.AssistantErrorKind
import com.campusconnect.app.data.AssistantErrors
import com.campusconnect.app.data.AssistantException
import com.campusconnect.app.data.AssistantFailure
import com.campusconnect.app.data.AssistantLang
import com.campusconnect.app.data.AssistantMessage
import com.campusconnect.app.data.AssistantRole
import com.campusconnect.app.data.ChatLogic
import com.campusconnect.app.data.ChatSummary
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** État de la conversation avec l'assistant. Une instance par utilisateur (voir la clé dans MainScaffold). */
class AssistantViewModel(private val ai: AiRepository = AiRepository()) : ViewModel() {

    var lang by mutableStateOf(if (Locale.getDefault().language == "ar") AssistantLang.AR else AssistantLang.FR)
        private set
    val messages = mutableStateListOf<AssistantMessage>()
    var thinking by mutableStateOf(false)
        private set
    var failure by mutableStateOf<AssistantFailure?>(null)
        private set

    /** Secondes restantes avant de pouvoir reposer une question (limite de cadence imposée par le serveur). */
    var cooldownSec by mutableStateOf(0)
        private set
    var remaining by mutableStateOf<Int?>(null)
        private set

    val chats: StateFlow<List<ChatSummary>> = ai.chats()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var chatId: String? = null
    private var pending: Pair<String, String?>? = null
    private var cooldownJob: Job? = null

    fun setLanguage(l: AssistantLang) {
        lang = l
    }

    fun ask(text: String, topic: String? = null) {
        val question = text.trim()
        if (!ChatLogic.canSend(question, thinking, cooldownSec)) return
        failure = null
        messages.add(AssistantMessage(AssistantRole.USER, question, System.currentTimeMillis()))
        send(question, topic)
    }

    /** Renvoie la dernière question restée sans réponse, sans la réafficher une seconde fois. */
    fun retry() {
        val p = pending ?: return
        if (thinking || cooldownSec > 0) return
        failure = null
        send(p.first, p.second)
    }

    private fun send(question: String, topic: String?) {
        pending = question to topic
        thinking = true
        viewModelScope.launch {
            try {
                val reply = ai.ask(question, AssistantLang.detect(question, lang), chatId, topic)
                chatId = reply.chatId.ifBlank { chatId }
                remaining = reply.remaining
                messages.add(
                    AssistantMessage(
                        AssistantRole.ASSISTANT, reply.text, System.currentTimeMillis(), reply.status, reply.sources, reply.referral
                    )
                )
                pending = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: AssistantException) {
                fail(e.failure)
            } catch (e: Exception) {
                fail(AssistantErrors.unknown(lang))
            } finally {
                thinking = false
            }
        }
    }

    private fun fail(f: AssistantFailure) {
        failure = f
        if (!f.retryable) pending = null // inutile de proposer « Réessayer » pour une limite quotidienne ou une configuration absente
        if (f.kind == AssistantErrorKind.RATE_LIMIT && f.retryAfterSec > 0) startCooldown(f.retryAfterSec)
    }

    private fun startCooldown(seconds: Int) {
        cooldownJob?.cancel()
        cooldownSec = seconds
        cooldownJob = viewModelScope.launch {
            while (cooldownSec > 0) {
                delay(1_000)
                cooldownSec -= 1
            }
        }
    }

    fun newChat() {
        if (thinking) return
        messages.clear()
        chatId = null
        pending = null
        failure = null
    }

    fun openChat(id: String) {
        if (thinking) return
        viewModelScope.launch {
            try {
                val loaded = ai.loadChat(id)
                messages.clear()
                messages.addAll(loaded)
                chatId = id
                pending = null
                failure = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = AssistantErrors.network(lang)
            }
        }
    }

    fun deleteChat(id: String) {
        ai.deleteChat(id)
        if (id == chatId) newChat()
    }

    fun dismissFailure() {
        failure = null
    }
}
