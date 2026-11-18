package com.campusconnect.app.ui

import kotlinx.coroutines.flow.MutableStateFlow

/** Pont entre une notification (intent de MainActivity) et la navigation Compose. */
object PendingNavigation {
    /** Conversation à ouvrir (posée par MainActivity à partir de l'extra de la notification, consommée par MainScaffold). */
    val conversationId = MutableStateFlow<String?>(null)

    /** Conversation actuellement affichée : sa notification est alors inutile. */
    @Volatile
    var activeConversationId: String? = null
}
