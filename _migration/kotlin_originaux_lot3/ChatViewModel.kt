package com.campusconnect.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.data.CampusRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(private val repo: CampusRepository = CampusRepository()) : ViewModel() {
    private val roomId = "general"

    val messages = repo.messages(roomId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uid get() = repo.currentUid()

    fun send(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch { runCatching { repo.sendMessage(roomId, text) } }
    }
}
