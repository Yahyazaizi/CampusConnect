package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.MutableLiveData;
import com.campusconnect.app.data.Listener;
import com.google.firebase.firestore.ListenerRegistration;

/**
 * LiveData alimenté par une écoute temps réel Firestore à valeur unique ({@link Listener}).
 * Reproduit {@code flow.catch { emit(null) }.stateIn(scope, WhileSubscribed(5000), null)} : écoute démarrée à la première
 * observation active, arrêtée 5 s après la dernière, dernière valeur conservée, toute erreur publie {@code null}.
 */
final class ValueListenerLiveData<T> extends MutableLiveData<T> {
    interface Source<T> {
        ListenerRegistration register(Listener<T> listener);
    }

    static final long STOP_TIMEOUT_MS = 5_000L;

    private final Source<T> source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ListenerRegistration registration;
    private final Runnable stopper = this::stop;

    ValueListenerLiveData(Source<T> source) {
        super(null);
        this.source = source;
    }

    @Override
    protected void onActive() {
        handler.removeCallbacks(stopper);
        if (registration == null) {
            registration = source.register(new Listener<T>() {
                @Override public void onValue(T value) { postValue(value); }
                @Override public void onError(Exception error) {
                    postValue(null);
                    registration = null; // un nouvel abonné relancera l'écoute
                }
                @Override public void onComplete() { }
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
