package com.campusconnect.app.data;

import androidx.annotation.Nullable;

/**
 * Écouteur temps réel neutre (remplace callbackFlow/Flow dans le code Java).
 * onError met fin à l'écoute ; onComplete signale une fin normale (ex. utilisateur non connecté).
 */
public interface Listener<T> {
    void onValue(@Nullable T value);

    void onError(Exception error);

    void onComplete();
}
