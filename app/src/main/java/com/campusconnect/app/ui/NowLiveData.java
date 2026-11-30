package com.campusconnect.app.ui;

import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;

/** Heure courante rafraîchie toutes les 30 s tant qu'elle est observée (ancien rememberNow()). */
final class NowLiveData extends LiveData<Long> {
    private static final long PERIOD_MS = 30_000L;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            setValue(System.currentTimeMillis());
            handler.postDelayed(this, PERIOD_MS);
        }
    };

    NowLiveData() {
        super(System.currentTimeMillis());
    }

    @Override protected void onActive() {
        setValue(System.currentTimeMillis());
        handler.postDelayed(tick, PERIOD_MS);
    }

    @Override protected void onInactive() {
        handler.removeCallbacks(tick);
    }
}
