package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import com.campusconnect.app.data.Listener;
import com.google.firebase.firestore.ListenerRegistration;
import java.util.List;

/**
 * LiveData alimenté par une écoute temps réel Firestore ([Listener]).
 * Reproduit {@code flow.catch { emit(emptyList()) }.stateIn(scope, WhileSubscribed(5000), emptyList())} :
 * l'écoute démarre à la première observation active, s'arrête 5 s après la dernière, la dernière valeur est conservée,
 * et toute erreur publie une liste vide.
 */
final class ListenerLiveData<T> extends MutableLiveData<List<T>> {
    interface Source<T> {
        ListenerRegistration register(Listener<List<T>> listener);
    }

    static final long STOP_TIMEOUT_MS = 5_000L;

    private final Source<T> source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ListenerRegistration registration;
    private final Runnable stopper = this::stop;

    ListenerLiveData(Source<T> source) {
        super(java.util.Collections.<T>emptyList());
        this.source = source;
    }

    @Override
    protected void onActive() {
        handler.removeCallbacks(stopper);
        if (registration == null) {
            registration = source.register(new Listener<List<T>>() {
                @Override public void onValue(List<T> value) {
                    postValue(value == null ? java.util.Collections.<T>emptyList() : value);
                }
                @Override public void onError(Exception error) {
                    postValue(java.util.Collections.<T>emptyList());
                    registration = null; // un nouvel abonné relancera l'écoute (comme WhileSubscribed)
                }
                @Override public void onComplete() {
                    // fin normale : la dernière valeur est conservée
                }
            });
        }
    }

    @Override
    protected void onInactive() {
        handler.postDelayed(stopper, STOP_TIMEOUT_MS);
    }

    private void stop() {
        if (registration != null) {
            try { registration.remove(); } catch (RuntimeException ignored) { }
            registration = null;
        }
    }
}
