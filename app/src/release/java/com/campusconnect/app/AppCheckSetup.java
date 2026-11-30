package com.campusconnect.app;

import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory;

/** Build release : attestation Play Integrity (l'app doit être distribuée via Google Play). */
public final class AppCheckSetup {
    private AppCheckSetup() {}

    public static void install() {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance());
    }
}
