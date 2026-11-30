package com.campusconnect.app.data;

import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import java.util.Collections;
import java.util.List;

public final class QueryListeners {
    private QueryListeners() {}

    /**
     * Écoute une requête et renvoie la liste d'objets à chaque changement (équivalent de l'ancienne extension
     * {@code Query.asFlow()}). Une erreur (réseau, droits) est transmise à {@code listener.onError}.
     */
    public static <T> ListenerRegistration listenObjects(Query query, final Class<T> type, final Listener<List<T>> listener) {
        return query.addSnapshotListener((snapshot, error) -> {
            if (error != null) {
                listener.onError(error);
                return;
            }
            listener.onValue(snapshot != null ? snapshot.toObjects(type) : Collections.<T>emptyList());
        });
    }

    /** Registration sans effet (écoute terminée immédiatement). */
    public static ListenerRegistration noop() {
        return () -> { };
    }
}
