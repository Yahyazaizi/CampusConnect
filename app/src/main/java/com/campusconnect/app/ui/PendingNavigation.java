package com.campusconnect.app.ui;

import androidx.annotation.Nullable;
import androidx.lifecycle.MutableLiveData;

/**
 * Pont entre une notification (intent de MainActivity) et la navigation.
 * Lot 4 : l'ancien {@code MutableStateFlow} (collecté par MainScaffold) est remplacé par un {@link MutableLiveData}
 * observé par MainActivity. Valeur posée sur le thread principal uniquement.
 */
public final class PendingNavigation {
    private PendingNavigation() {}

    /** Conversation à ouvrir (posée par MainActivity à partir de l'extra de la notification, consommée par MainActivity). */
    public static final MutableLiveData<String> conversationId = new MutableLiveData<>(null);

    /** Conversation actuellement affichée : sa notification est alors inutile. */
    @Nullable
    public static volatile String activeConversationId = null;
}
